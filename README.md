# SIP Stack

> 现代化、模块化、基于 **JDK 21 虚拟线程** 的 Java SIP 协议栈。
> **纯库实现**：协议核心零运行时依赖，框架适配可选。
> **覆盖范围**：RFC 3261 核心 + RFC 7616 Digest + GB/T 28181-2016 国标应用层。

[![JDK](https://img.shields.io/badge/JDK-21%2B-blue)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

---

## 设计原则

1. **协议核心不感知框架与网络库**。`sip-message`、`sip-codec` 零运行时依赖。
2. **分层强制隔离**。Maven 多模块 + JPMS `module-info.java` 在编译期阻断脏依赖。
3. **拥抱 JDK 21**。虚拟线程让事务/对话 FSM 用同步代码即可表达，无需回调/事件循环。
4. **RFC 4475 驱动开发**。Torture-test fixtures 是合规闸门，每个新解析特性都先有 fixture。
5. **可插拔传输**。默认 `sip-transport-nio`（NIO + 虚拟线程），未来可加 `sip-transport-netty` 等不破坏 SPI。

## 模块结构

```
sip-stack-parent
├── sip-message              不可变消息模型（sealed + record）                       [零依赖]
├── sip-codec                wire-format 解析/编码 + typed headers + URI parser      [+sip-message]
├── sip-transport-api        传输 SPI 纯接口                                          [+sip-message]
├── sip-transport-nio        JDK 21 NIO 默认实现（UDP / TCP / TLS / WebSocket）       [+codec, +slf4j]
├── sip-transaction          RFC 3261 §17 四个事务 FSM + 时间轮                       [+transport-api]
├── sip-dialog               RFC 3261 §12 对话层（Route Set / Target Refresh）        [+transaction]
├── sip-ua                   高级 UA API（REGISTER / OPTIONS / Digest 鉴权）           [+dialog]
├── sip-gb28181              GB/T 28181-2016 应用层（MANSCDP XML）                    [+ua]
├── sip-spring-boot-starter  可选 Spring Boot 3 自动配置层                            [+ua, +spring]
├── sip-compliance-tests     RFC 4475 / RFC 5118 合规测试（默认 verify）              [test-only]
└── sip-interop-tests        Testcontainers + Kamailio 互操作测试（'interop' profile）[test-only]
```

## 关键决策

所有重要架构决策记录在 [`docs/adr/`](docs/adr/) 目录，遵循 ADR 格式。

- [ADR-0001](docs/adr/0001-transport-layer-selection.md) — 传输层：**JDK 21 虚拟线程 + NIO**（不引入 Netty）
- [ADR-0002](docs/adr/0002-transaction-layer-design.md) — 事务层：四 FSM + 时间轮 + 虚拟线程

| 维度 | 选择 |
| --- | --- |
| 项目定位 | B（GB28181）→ A（通用 SIP 栈） |
| JDK | 21 LTS |
| 网络方案 | JDK NIO + 虚拟线程 |
| 解析器 | 手写递归下降 |
| 消息模型 | 不可变 `record` + `sealed interface` |
| 模块隔离 | Maven 多模块 + JPMS `module-info.java` |
| 鉴权 | RFC 7616（SHA-256 / SHA-512-256）+ MD5 兼容 |
| 框架适配 | 暂不做（纯库优先） |

## 快速上手

### 0. Spring Boot 自动配置（推荐）

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

```yaml
# application.yml
sip:
  transport:
    udp:
      enabled: true
      host: 0.0.0.0
      port: 5060
```

容器即可注入 `Transport` / `TimerScheduler` / `RegistrationClient` / `OptionsProbe`。

### 1. 解析 / 编码

```java
SipMessage msg = SipParser.parse(bytes);
byte[] wire = SipEncoder.encode(msg);
```

### 2. 创建 UDP 传输

```java
NioUdpTransport transport = new NioUdpTransport(
        new InetSocketAddress("0.0.0.0", 5060));
transport.start().get();
transport.listener(in -> {
    SipMessage m = in.message();
    // 处理 m
});
```

### 3. 注册 + Digest 鉴权

```java
TimerScheduler timers = TimerScheduler.create();
RegistrationClient client = new RegistrationClient(transport::send, timers);

SipResponse response = client.register(
        SipUri.parse("sip:registrar.example.com"),
        SipUri.parse("sip:alice@example.com"),
        SipUri.parse("sip:alice@pc.example.com"),
        3600,
        new DigestCredentials("alice", "secret"),
        registrarEndpoint
).get();
```

### 4. 发起 OPTIONS 探测

```java
OptionsProbe probe = new OptionsProbe(transport::send, timers);
SipResponse rsp = probe.probe(targetUri, localAor, peerEndpoint).get();
```

### 5. GB28181 Keepalive

```java
String xml = GbMessages.keepaliveXml(
        GbMessages.nextSerialNumber(),
        "34020000001320000001",
        "OK");
SipRequest message = GbMessages.manscdpMessage(
        platformUri, deviceUri, platformUri,
        fromTag, callId, cseq,
        xml, "127.0.0.1:5060");
transport.send(message, platformEndpoint);
```

## 路线图

- [x] **Phase 0** — 骨架 + ADR-0001
- [x] **Phase 1** — typed headers（Via / NameAddr / CSeq / Contact / Route / 简单整数头 / Call-ID）
- [x] **Phase 2** — 解析器 + 编码器（含 SipUriParser）+ RFC 4475 闸门（12 个 fixture）
- [x] **Phase 3** — `sip-transport-nio`（UDP + TCP）
- [x] **Phase 4** — 事务层四个 FSM + 时间轮（ADR-0002）
- [x] **Phase 5** — Dialog + REGISTER + OPTIONS + Digest 鉴权（RFC 7616）
- [x] **Phase 7** — GB28181 应用层（MANSCDP XML）
- [x] **Phase 8** — TLS（RFC 5922）+ WebSocket（RFC 7118）传输
- [x] **Phase 9** — Testcontainers + Kamailio 互操作测试骨架（`-Pinterop` 触发）
- [x] **Phase 10** — Spring Boot 3 starter

## 测试

```bash
# 默认：11 modules，~225 个测试（不包含 interop）
mvn -B verify

# 启用互操作测试（需要 Docker）
mvn -B verify -Pinterop
```

要求：**JDK 21+**、Maven 3.8+。

| Module | tests |
|--------|------:|
| sip-message | 10 |
| sip-codec | 69 |
| sip-transport-api | — |
| sip-transport-nio | 12（3 UDP + 4 TCP + 2 TLS + 3 WS）|
| sip-transaction | 18 |
| sip-dialog | 5 |
| sip-ua | 12 |
| sip-gb28181 | 11 |
| sip-spring-boot-starter | 4 |
| sip-compliance-tests | 65（含 36 个动态合规闸门）|
| sip-interop-tests | 2（Docker 缺位时自动跳过）|
| **total** | **~225** |

### 合规闸门

- **RFC 4475** torture test fixtures 驻留在 `sip-compliance-tests/src/test/resources/torture/rfc4475/`
- 每个新 fixture 通过 `tools/write_fixture.py` 从 `.fixture` 源转码到 byte-exact `.raw`，杜绝 CRLF 被无声破坏
- 合规测试在 parser、parse→encode roundtrip、typed-header 解析三个层面分别验证

## 参考规范

- **RFC 3261** SIP 核心
- **RFC 3263** DNS 定位
- **RFC 3264** Offer/Answer
- **RFC 3581** rport (NAT)
- **RFC 4475 / 5118** Torture Tests
- **RFC 5626** NAT outbound
- **RFC 5923** TCP 连接复用
- **RFC 7616** Digest 鉴权（SHA-256）
- **GB/T 28181-2016** 安防监控国标

## 工程化

- `.gitattributes` 强制 `*.raw` binary
- `maven-enforcer-plugin` 强制 JDK 21、Maven 3.8+
- `-Werror`、`-Xlint:all`、`-parameters`
- GitHub Actions CI：`mvn -B verify` on JDK 21
- 所有架构决策有对应 ADR 文件

## 许可证

MIT
