# ADR-0002：事务层设计 — 四 FSM + 时间轮 + 虚拟线程

- **Status**：Accepted
- **Date**：2026-05-11
- **Deciders**：项目维护者
- **Tags**：transaction, fsm, timing, virtual-threads

---

## 1. Context

RFC 3261 §17 定义了 SIP 协议栈的核心机制 — 事务层。每个事务是一个有限状态机（FSM），跟踪一个请求-响应对的完整生命周期。RFC 同时定义了 11 个定时器（A 到 K），用于驱动重传、超时和"等待残留消息"。

设计选择决定了：
- 协议核心代码的**可读性**（同步 vs 异步表达）
- **正确性**（状态迁移和定时器交互必须严格符合 RFC）
- **可测试性**（无需真实 transport / 真实时间就能跑完所有迁移）
- **可观测性**（FSM 状态、定时器、计数器对运维至关重要）

---

## 2. Decision

### 2.1 四个独立 FSM 而非通用状态机

**实装**：
- `NonInviteClientTransaction` (§17.1.2)
- `NonInviteServerTransaction` (§17.2.2)
- `InviteClientTransaction` (§17.1.1)
- `InviteServerTransaction` (§17.2.1)

**理由**：
- 这四个 FSM 在 RFC 中是**独立定义**的，状态名虽有重叠但语义和迁移不同
- 强行"统一通用 FSM"会导致大量条件分支和 if-else，反而失去清晰度
- 共享代码（如定时器调度、终止流程）通过 helper 提取，**不是 base class**

### 2.2 时间轮：JDK `ScheduledExecutorService` + 虚拟线程派发

**实装**：
```java
public interface TimerScheduler extends AutoCloseable {
    Handle schedule(Runnable task, long delayMs);
    interface Handle { void cancel(); boolean isCancelled(); }
}
```
默认实现 = 单线程 `ScheduledExecutorService`（入队）+ 虚拟线程池（回调派发）。

**理由**：
- 即便繁忙服务器，活跃事务数也在几万量级，`ScheduledThreadPoolExecutor` 完全够用
- 把回调切到虚拟线程，**永远不阻塞 timer wheel**
- 接口很窄，将来真的撞上 PPS 瓶颈，可以替换为 `HashedWheelTimer`（Netty 风格），**调用方一行不改**

### 2.3 事务键：`(branch, sent-by, method)`

**实装**：
```java
public record TransactionKey(String branch, String sentBy, SipMethod method) { }
```

强制要求 `branch` 以 RFC 3261 magic cookie `z9hG4bK` 开头。

**特殊处理**：ACK 匹配规则（§17.1.3 末段）
- 2xx 的 ACK 是**新事务**，不应匹配现有
- 非 2xx 的 ACK 必须命中原 INVITE 服务端事务
- 通过 `TransactionKey.of(request, SipMethod.INVITE)` 显式让调用方表达意图

**理由**：
- 不支持 RFC 2543 兼容性 —— 现代 SIP 设备都用 RFC 3261 cookie
- 三元组比纯 branch 更鲁棒（理论上 sent-by 可以是同一 branch 的"伪装防御"）

### 2.4 同步代码风格的 FSM（拥抱虚拟线程）

**实装**：FSM 的状态迁移用 `AtomicReference<State>` + CAS 表达，**没有事件循环、没有回调队列**。

定时器触发回调跑在虚拟线程上，可以直接调用 `state.compareAndSet(...)` 而不必担心阻塞。

**理由**：
- SIP FSM 的状态迁移本质上是"事件→新状态"的映射，CAS 比 actor / state-machine 框架更简单
- 调用 listener 是直接函数调用 —— 调用方可以在 listener 里同步处理 `SipResponse`，包括用 `CompletableFuture.get()` 等待下游
- 这是 ADR-0001（虚拟线程）的直接收益

### 2.5 TU 通过 listener 接口而非订阅

**实装**：
- `ClientTransactionListener.onProvisional / onFinal / onTimeout / onTransportError`
- `ServerTransactionListener.onRequest / onRetransmit / onTerminate`

**理由**：
- 一个事务只有一个 TU 关心 — 不需要发布订阅
- 单 listener 接口让回调签名是**编译期类型安全**的，比 EventBus / pub-sub 灵活但易错
- 失败时 listener 抛异常被 FSM 静默捕获 + 日志，**不影响事务本身**

### 2.6 与 transport 解耦：`MessageSender` SPI

**实装**：
```java
@FunctionalInterface
public interface MessageSender {
    CompletableFuture<Void> send(SipMessage message, Endpoint peer);
}
```

事务层依赖 `MessageSender`（单方法 SPI），**不依赖 `Transport`**。

**理由**：
- 单元测试用 `RecordingSender` 把所有发送捕获到 list，不需要真实 socket
- 18 个事务测试 1.5 秒内跑完，**无任何 I/O**
- 集成测试时把真实 `NioUdpTransport::send` 作为 lambda 传入

---

## 3. Consequences

### 正面
- FSM 实现紧贴 RFC §17 状态图，代码可对照 review
- 单元测试简单（无需 mock framework，只需 RecordingSender）
- 定时器内存开销小（每个事务约 3-5 个活跃定时器，单条目 < 200 bytes）
- 与 transport 解耦使得未来切 Netty / 虚拟线程切回平台线程都不影响事务层

### 负面
- 4 个 FSM 类有 30-40% 共享逻辑（终止、CAS 状态迁移），用 helper 提取后还有少量重复
- `ScheduledExecutorService` 在万级并发下定时器精度约 ±10ms（够用，但对 IMS 级运营商场景偏低）
- 没有 transaction snapshot / replay 机制，崩溃后事务状态丢失（**生产 SIP 应用同样有这个语义**，不是 bug）

### 中性
- 不再借鉴 JAIN-SIP 的"通用 transaction state"风格，新人需要熟悉四个独立 FSM 各自的状态名

---

## 4. Key RFC 3261 §17 Behavior Captures

| 行为 | 实装位置 |
|------|---------|
| INVITE 客户端收 2xx → 立即 Terminated（TU 负责 ACK） | `InviteClientTransaction.onResponse` |
| INVITE 客户端收非 2xx → 自动构造发送 ACK（§17.1.1.3） | `InviteClientTransaction.sendAckForNonSuccess` |
| INVITE 服务端收 ACK → Completed → Confirmed | `InviteServerTransaction.onRequest` |
| Non-INVITE 服务端在 Completed 收 retransmit → 重发上一响应 | `NonInviteServerTransaction.onRequest` |
| Timer A / E / G 指数退避，封顶 T2 | `Timing.timerA/E/G(attempt)` |
| 可靠传输上 Timer D/I/J/K = 0 | `Timing.TIMER_*_MS_RELIABLE` |

---

## 5. When to Reconsider

1. 撞上**单进程 100K+ 并发事务**且 ScheduledExecutorService 时间精度成为瓶颈 → 切换 HashedWheelTimer 实现 `TimerScheduler`
2. 引入 **PRACK（RFC 3262）** / **UPDATE（RFC 3311）** —— 这两个会复用现有 FSM，但 PRACK 的"可靠 provisional"逻辑可能需要在 INVITE Server FSM 上扩展状态
3. 引入**事务状态持久化**（崩溃恢复 / 集群迁移）—— 需要把 `AtomicReference<State>` 改造为事件溯源

---

## 6. References

- RFC 3261 §17 — Transactions
- RFC 3261 §A — Timer values
- RFC 3262 — PRACK (future)
- ADR-0001 — Transport layer selection (虚拟线程基础)

## 7. 变更记录

| 日期 | 变更 | 作者 |
| --- | --- | --- |
| 2026-05-11 | 创建并记为 Accepted | 项目维护者 |
