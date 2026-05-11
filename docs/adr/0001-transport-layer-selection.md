# ADR-0001：传输层选型 — JDK 21 虚拟线程 + NIO vs Netty

- **Status**：Accepted
- **Date**：2026-05-11
- **Deciders**：项目维护者
- **Tags**：transport, performance, jdk21, netty, virtual-threads

---

## 1. Context（背景）

本项目是从零重写的 Java SIP 协议栈。短期目标是 **GB28181 信令网关**（安防场景），长期目标是 **通用 SIP 协议栈**（覆盖 UAC / UAS / Registrar / Proxy / B2BUA）。

传输层是协议栈的承载层，其选型决定了：

- 上层（事务、对话、UA）的**编程模型**（同步 vs 异步）
- 协议栈的**性能上限**
- 项目的**依赖体积、构建时间、可维护性**
- 团队**学习曲线**和**人才匹配度**

旧实现（已删除）基于 Netty + Spring Boot 一锅炖，痛点：
- 协议层和网络库深度耦合，无法做层与层之间的强隔离
- Netty 的回调模型让 SIP 多层状态机变得难以维护
- 测试必须依赖 `EmbeddedChannel`，单测心智负担大
- 启动时间与 jar 体积偏大，不适合作为"纯库"

本 ADR 记录这次重写时关于传输层的关键选型。

---

## 2. Options Considered（候选方案）

### Option A：Netty 4.x（事件驱动，业界主流）

**优点**

- 极致性能：零拷贝、对象池（`PooledByteBufAllocator`）、批量写、`epoll`/`io_uring` 原生支持。HTTP/2 实测 100W+ QPS，SIP 实测 50W+ 信令/秒。
- 可控性极强：自管 EventLoopGroup、`SO_REUSEPORT` 分流、CPU 亲和性。
- 生态成熟：HTTP/1.1、HTTP/2、HTTP/3、SCTP、WebSocket、KQUIC 都自带，文档与社区资料海量。
- 老人多，招聘 / 协作友好。
- 长寿命 TCP 连接处理是 Netty 强项。

**缺点**

- **编程模型不友好**：所有"等待"必须回调或 `ChannelFuture.addListener(...)`；跨 handler 传状态要走 `ChannelHandlerContext.attr()`；SIP 11 个定时器全部得走 `EventLoop#schedule()`。
- **SIP 多层 FSM（事务 / 对话 / UA）用回调链表达非常痛苦**，代码量约同等功能的 1.5×–2×。
- **调试困难**：堆栈跨 EventLoop 断开，异常上下文丢失。
- **UDP 模式不契合**：`ByteToMessageDecoder` 是为 TCP framing 设计的，UDP 直接用反而别扭。
- **依赖体积**：约 4.5 MB 核心 jar，实际生产 8 MB+。
- **启动慢**：初始化 EventLoopGroup、内存池、native epoll 需几十到几百 ms。
- **Netty 5.x 难产**多年，Netty 4 的设计在虚拟线程时代显得过时。
- `ByteBuf` 引用计数容易内存泄漏。

### Option B：JDK 21 虚拟线程 + NIO（本项目所选）

**优点**

- **同步代码即可表达异步语义**：每个事务一个虚拟线程，状态机隐藏在调用栈里；`Thread.sleep()` 不占用 OS 线程。
- **SIP 状态机表达极简**：
  ```java
  public SipResponse invite(SipRequest req) throws InterruptedException {
      transport.send(req, peer);
      SipResponse resp = awaitProvisional(timerA);
      if (resp == null) {
          transport.send(req, peer);
          resp = awaitProvisional(timerB);
      }
      // ...
  }
  ```
- **零运行时依赖**（除可选的 SLF4J），整个栈 jar 总和 <200 KB。
- **启动毫秒级**，适合嵌入式和库形态分发。
- **调试容易**：一根堆栈到底。
- **单测简单**：普通 JUnit + 内存版 `Transport` 即可，无需 `EmbeddedChannel`。
- **JVM 持续优化**：任何 JIT / GC 改进都自动受益；JDK 21+ 是官方主推方向。
- **TCP 长连接处理**：一连接一虚拟线程，天然契合。
- **定时器**：可直接 `Thread.sleep(timerB)`，不必维护 `HashedWheelTimer`。

**缺点**

- **PPS 单点天花板较低**：UDP 单 `DatagramChannel` 受单线程 PPS 限制（约 50W–100W PPS）。**注意：可通过 `SO_REUSEPORT` 多通道横向扩展。**
- **栈内存**：每个虚拟线程默认起步几 KB（按需扩展），10W 并发约 100 MB 栈内存（可调优）。
- **`synchronized` pinning**：JDK 21 在 `synchronized` 块内 IO 等待会 pin 住载体线程；**JDK 24 起改善，JDK 25 LTS 已基本解决**。需要在代码规范中明确"协议核心不用 `synchronized`，改用 `ReentrantLock`"。
- **缺少 io_uring 原生支持**（仅 epoll，对 SIP 影响极小）。
- **生态尚薄**：Loom 案例还在累积期，找不到太多 SIP 场景的现成参考。
- **早期采用者风险**：踩坑要自己解决。

### Option C：Vert.x 5（基于 Netty 的响应式封装）

**优点**：API 比 Netty 更友好；事件总线适合做服务化。

**缺点**：对 SIP 来说是过度封装，仍然是异步思维，本质和 Netty 一样痛苦。**不予考虑**。

---

## 3. Decision（决策）

**选择 Option B：JDK 21 虚拟线程 + NIO**。

**核心理由**：

1. **SIP 协议栈追求的是正确性，不是极限吞吐**。本项目目标场景（B 优先：GB28181，A 终态：通用栈）都落在虚拟线程的甜区——绝大多数 SIP 场景吞吐需求 <10W QPS。
2. **SIP 多层 FSM 是虚拟线程的最佳应用之一**：事务、对话、UA 三层状态机用同步代码表达后，代码量、调试难度、可测试性都比 Netty 版有数量级改善。
3. **架构留有后路**：本项目通过 `sip-transport-api` 模块抽出**纯 SPI**。如果未来真的撞上虚拟线程 PPS 瓶颈，再写一个 `sip-transport-netty` 模块即可，**协议核心一行不改**。
4. **纯库定位**：项目要被第三方依赖，**轻量**优先于"极限性能"。
5. **拥抱平台**：JDK 25 LTS 已经发布，虚拟线程是 Java 平台的未来。绑定老式异步框架不利于长期演进。

---

## 4. Consequences（决策带来的影响）

### 正面

- 协议核心（`sip-message`、`sip-codec`）零运行时依赖。
- 事务 / 对话层可以用同步代码 + record + sealed pattern matching 写出教科书式实现。
- 启动毫秒级、jar 体积 <200 KB。
- 单测 / 集成测试用内存版 `Transport`，速度快、稳定性高。
- 项目对第三方友好（任何 JDK 21+ 项目都能直接用）。

### 负面

- 团队需要熟悉 JDK 21+ 特性（虚拟线程、Sealed、Records、Pattern Matching、Scoped Values）。
- 在 PPS 峰值 >50W 的场景需要额外调优（`SO_REUSEPORT` 多通道并行）。
- 早期可能在性能微调上踩坑，需要自己探索（业界 SIP-on-Loom 案例少）。
- **不可使用 `synchronized` 持有锁跨 IO 等待**，需要团队规范保证（可加 SpotBugs / ArchUnit 规则强制）。

### 中性

- 老 Netty 经验在本项目里**不直接复用**，但 Netty 调试技能（抓包、wire-level 分析）仍然有用。

---

## 5. Implementation Notes（实现要点）

### UDP（`NioUdpTransport`）
- 一个 `DatagramChannel` 绑定一个本地端点。
- 一个 dedicated **平台线程** 跑接收循环（虚拟线程不适合做忙循环）。
- 每个收到的 datagram → 投递到**虚拟线程池**做解析 + 分发。
- 出站走 `DatagramChannel.send(ByteBuffer, SocketAddress)`，非阻塞。
- MTU 监控：超过 1300 字节的请求在上层触发降级到 TCP（RFC 3261 §18.1.1）。

### TCP / TLS（`NioTcpTransport`）
- `ServerSocket.accept()` 在一个虚拟线程里循环。
- 每个 accepted 连接派一个虚拟线程，循环 `read` / 调用 codec / 派发。
- 出站也用虚拟线程，遵循 RFC 5923 连接复用规则。
- 不要用 `synchronized`，全部 `ReentrantLock`。

### 定时器
- 协议核心**不维护时间轮**，直接 `Thread.sleep(timerXxx)` 在事务虚拟线程里。
- 取消用 `Thread.interrupt()` + `InterruptedException`。
- 这样事务 FSM 完全是顺序代码，11 个 SIP 定时器各对应一段 `try/sleep/catch`。

### 跨平台
- 主要目标 Linux（生产）。
- macOS / Windows 用于开发，性能差异可忽略。
- 不依赖 io_uring；如需要，后续再补 `sip-transport-iouring` SPI 实现。

---

## 6. When to Reconsider（何时重评估）

出现以下情况之一时，建议触发本 ADR 的重审：

1. **单实例 PPS > 50W 持续打不上去**，且 `SO_REUSEPORT` 多通道扩展也无法解决。
2. **目标转向 IMS 运营商级网关**（百万并发会话 + 全局负载均衡）。
3. **需要 SIP 之外的协议生态联动**（HTTP/2、QUIC、SCTP）且要复用同一 I/O 框架。
4. **JDK 长期路线发生重大变化**（虚拟线程被弃用或重写——目前看不会）。
5. **WebRTC ↔ SIP 网关 + 媒体转码** 成为主要场景（Netty 在 RTP/SRTP 生态稍占优）。

重评估时优先方案：**新增 `sip-transport-netty` 实现**，作为可选模块共存，不替换默认实现。

---

## 7. Trade-off 速查表

| 维度 | Netty | Virtual Threads + NIO |
| --- | --- | --- |
| 编程模型 | 异步 / 回调 | 同步 / 直来直去 |
| SIP FSM 表达 | 状态机 + 回调驱动 | 状态机隐藏在调用栈 |
| 学习曲线 | 陡（需要懂 EventLoop / Pipeline / Promise） | 平（写普通同步代码即可） |
| 调试 | 难（堆栈断开） | 易（一根堆栈到底） |
| 单测 | 需 `EmbeddedChannel` | 普通 JUnit |
| 启动时间 | 几十到几百 ms | 毫秒级 |
| 依赖体积 | 4.5 MB+ | 0（仅 SLF4J） |
| 单机吞吐峰值 | 50W–100W+ QPS | 10W–50W QPS |
| 单机会话数 | 百万 | 十万–百万（可调优） |
| UDP 适配 | 模式不太契合 | 直接 NIO 即可 |
| TCP 长连接 | 强项 | 一连接一虚拟线程，天然契合 |
| 11 个 SIP 定时器 | `HashedWheelTimer` | `Thread.sleep` 即可 |
| 重传逻辑 | 必须事件驱动 | 循环 + sleep 即可 |
| NAT 穿越 | 成熟 | 够用 |
| io_uring | 原生 | 缺 |
| 生态成熟度 | ★★★★★ | ★★★ |
| Java 平台演进契合度 | 中（Netty 5.x 难产） | 高（官方主推） |

---

## 8. 适用场景判断（决策树）

```
你的项目是？
├── 嵌入式 UA（IoT / 对讲机 / 单一场景）
│   └── ✅ Virtual Threads（依赖体积、启动时间是核心）
│
├── GB28181 / 安防信令网关
│   └── ✅ Virtual Threads（PPS 需求低，吞吐够用，代码可维护性收益巨大）
│
├── 通用 SIP 协议栈库
│   └── ✅ Virtual Threads + 预留 Netty SPI（默认轻量，按需扩展）
│
├── 企业级 VoIP（万级并发）
│   └── ✅ Virtual Threads 优先；如压测不过再上 Netty
│
├── 电信级 IMS / 运营商级软交换（百万并发）
│   └── ⚠️ Netty 优先（且别做通用栈，做专用网关）
│
└── WebRTC ↔ SIP 媒体网关 + 转码
    └── ⚠️ Netty 优先（生态对 RTP/SRTP 友好）
```

**本项目（B → A）的位置**：第二、三两条同时命中 → 选 Virtual Threads。

---

## 9. References（参考资料）

### JDK / 虚拟线程
- [JEP 444: Virtual Threads](https://openjdk.org/jeps/444)
- [JEP 453: Structured Concurrency](https://openjdk.org/jeps/453)
- [JEP 464: Scoped Values](https://openjdk.org/jeps/464)
- [Inside Java — Virtual Threads](https://inside.java/tag/virtualthreads)

### Netty
- [Netty 4.x User Guide](https://netty.io/wiki/user-guide-for-4.x.html)
- [Netty in Action（Norman Maurer）](https://www.manning.com/books/netty-in-action)

### SIP 性能基线
- RFC 3261 — SIP 核心
- RFC 7118 — SIP over WebSocket
- [Kamailio Performance Benchmarks](https://www.kamailio.org/w/documentation/)

### 同类项目参考
- **JAIN-SIP**（NIST，基于阻塞 IO + 线程池，参考但不照搬）
- **sipstack.io / pkts**（Pål-Kristian Engstad，基于 Netty）
- **resgate**（基于 Netty，做 SIP Proxy）

---

## 10. 变更记录

| 日期 | 变更 | 作者 |
| --- | --- | --- |
| 2026-05-11 | 创建并记为 Accepted | 项目维护者 |
