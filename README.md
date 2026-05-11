# SIP Stack

> 一个现代化、模块化、基于 JDK 21 虚拟线程的 Java SIP 协议栈。
> **纯库实现**：协议核心零运行时依赖，框架适配可选。
> **第一阶段目标**：GB28181（B 场景）。**最终目标**：通用 SIP 协议栈（A 场景）。

⚠ 项目处于**重启初期**，当前仓库只有骨架。详见 [#1 路线图](#路线图)。

---

## 设计原则

1. **协议核心不感知框架与网络库**。`sip-message`、`sip-codec` 模块零运行时依赖。
2. **分层强制隔离**。通过 Maven 多模块 + JPMS `module-info.java` 在编译期阻断脏依赖。
3. **拥抱 JDK 21**。虚拟线程让事务/对话 FSM 用同步代码即可表达，无需回调/事件循环。
4. **RFC 4475 驱动开发**。第一行测试代码就是 torture tests，逼出真正合规的解析器。
5. **可插拔传输**。默认 `sip-transport-nio`，未来可加 `sip-transport-netty` 等不破坏 SPI。

## 模块结构

```
sip-stack-parent                    POM 父模块
├── sip-message                     不可变消息模型（sealed + record）          [零依赖]
├── sip-codec                       wire-format 解析/编码（手写，RFC 3261 §25） [零依赖+sip-message]
├── sip-transport-api               传输 SPI 纯接口                              [+sip-message]
├── sip-transport-nio               JDK 21 NIO + 虚拟线程默认实现                [+slf4j]
├── sip-transaction                 事务层 FSM + 时间轮                          [+slf4j]
├── sip-dialog                      对话层                                       [+slf4j]
├── sip-ua                          高级 UA API                                  [+slf4j]
└── sip-compliance-tests            RFC 4475 / RFC 5118 合规测试                [test-only]
```

## 关键决策

| 维度        | 选择                                | 说明 |
| ----------- | ----------------------------------- | ---- |
| 项目定位    | B → A                                | 先做 GB28181 信令网关，最终做通用栈 |
| JDK         | **21 LTS**                          | 虚拟线程、Pattern Matching、Records、Sealed |
| 网络方案    | **JDK NIO + 虚拟线程**（不引入 Netty） | UDP 用 `DatagramChannel`，TCP/TLS 用 `Socket` + 虚拟线程<br/>详见 [ADR-0001](docs/adr/0001-transport-layer-selection.md) |
| 协议核心依赖 | 仅 SLF4J（且仅在需要日志的模块）       | `sip-message` / `sip-codec` 连 SLF4J 都不引入 |
| 框架适配    | 暂不做                              | 先打磨纯库；Spring Boot starter 是后续可选模块 |
| 解析器       | 手写递归下降                         | 不使用 ANTLR / 正则 / parser combinator |
| 消息模型    | 不可变 record + sealed              | 模式匹配即穷尽；后续可加更多 `permits` |

> 所有重要架构决策记录在 [`docs/adr/`](docs/adr/) 目录下，遵循 ADR (Architecture Decision Record) 格式。

## 构建

```bash
mvn -B verify
```

要求：**JDK 21+**、Maven 3.8+。

## 路线图

- [x] **Phase 0**：决策定型、骨架搭建（当前 PR）
- [ ] **Phase 1**：`sip-message` 补齐 typed headers（Via/From/To/CSeq/Contact/Route）
- [ ] **Phase 2**：`sip-codec` 手写解析器，**RFC 4475 fixture 全部通过**
- [ ] **Phase 3**：`sip-codec` 编码器，roundtrip 测试
- [ ] **Phase 4**：`sip-transport-nio` UDP 完整实现 + 集成测试
- [ ] **Phase 5**：`sip-transaction` 四个 FSM + 时间轮
- [ ] **Phase 6**：`sip-dialog` + REGISTER + Digest 鉴权
- [ ] **Phase 7**：GB28181 适配（catalog、ptz、报警等扩展消息体）
- [ ] **Phase 8**：`sip-transport-nio` TCP/TLS
- [ ] **Phase 9**：互操作测试（Kamailio / Asterisk via Testcontainers + SIPp）

## 参考规范

- RFC 3261 SIP 核心
- RFC 3263 服务器定位（DNS NAPTR/SRV）
- RFC 3264 Offer/Answer 模型
- RFC 3581 rport
- RFC 4566 / 8866 SDP
- RFC 4475 / 5118 Torture Tests
- RFC 5626 NAT outbound
- RFC 6665 SUBSCRIBE/NOTIFY
- RFC 7616 Digest Auth
- GB/T 28181-2016 安防监控国标

## 许可证

MIT
