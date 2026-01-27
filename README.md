# SIP Netty Spring Boot

基于 Java 17+、Netty 和 Spring Boot 的高性能 SIP 协议栈实现。

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

## 特性

- **高性能**: 基于 Netty 4.x 非阻塞 I/O 实现，吞吐量可达 **10,000+ 请求/秒**
- **低延迟**: 平均处理延迟 **< 1ms**
- **多协议支持**: UDP、TCP、WebSocket 传输
- **Spring Boot 集成**: 自动配置、配置属性、事件驱动
- **JDK 17+**: 使用现代 Java 特性
- **易于使用**: 注解驱动的处理器、流式构建器 API
- **完整的 SIP 支持**: 支持 INVITE、REGISTER、BYE、ACK、CANCEL、OPTIONS、MESSAGE 等方法

## 性能指标

| 指标 | 数值 | 备注 |
|------|------|------|
| 吞吐量 | **~10,000+ req/s** | 多客户端并发 |
| 单请求延迟 | **< 1ms** | OPTIONS 请求 |
| P99 延迟 | **< 10ms** | 高负载条件 |
| 并发连接 | **10,000+** | TCP/WebSocket |

> 详细性能数据请查看 [性能基准测试报告](docs/BENCHMARK.md)

## 文档

| 文档 | 说明 |
|------|------|
| [使用与集成指南](docs/INTEGRATION_GUIDE.md) | 详细的使用文档、API 说明、最佳实践 |
| [二次开发指南](docs/DEVELOPMENT_GUIDE.md) | 架构说明、扩展开发、高级主题 |
| [性能基准测试](docs/BENCHMARK.md) | 性能测试结果、优化建议 |
| [SIPp 测试指南](test/sipp/README.md) | 自动化测试场景和使用方法 |

## 快速开始

### 1. 添加依赖

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. 启用 SIP 服务器

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. 配置 (application.yml)

```yaml
sip:
  server:
    enabled: true
    host: 0.0.0.0
    udp-port: 5060
    tcp-port: 5060
    ws-port: 5066
  transport:
    udp-enabled: true
    tcp-enabled: true
    ws-enabled: false
```

### 4. 处理 SIP 消息

#### 方式一：使用 Spring 事件监听

```java
@Component
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @EventListener
    public void handleRequest(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        InetSocketAddress remoteAddress = event.getRemoteAddress();
        String transport = event.getTransport();
        
        if ("INVITE".equals(request.getMethod())) {
            // 处理 INVITE 请求
            SIPResponse response = SipResponseBuilder.from(request)
                .ok()
                .build();
            sipServer.send(response, remoteAddress, transport);
        }
    }
    
    // 使用条件监听特定方法
    @EventListener(condition = "#event.method == 'REGISTER'")
    public void handleRegister(SipRequestEvent event) {
        // 处理 REGISTER 请求
    }
}
```

#### 方式二：使用注解驱动的处理器

```java
@SipHandler
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @SipMethod("INVITE")
    public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        // 发送 100 Trying
        sipServer.send(
            SipResponseBuilder.from(request).trying().build(),
            remoteAddress,
            transport
        );
        
        // 发送 200 OK
        sipServer.send(
            SipResponseBuilder.from(request).ok().build(),
            remoteAddress,
            transport
        );
    }
    
    @SipMethod("REGISTER")
    public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(
            SipResponseBuilder.from(request).ok().build(),
            remoteAddress,
            transport
        );
    }
}
```

## 使用 SIP 客户端

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    // 启动客户端
    sipClient.start().join();
    
    // 发送 REGISTER
    CompletableFuture<SIPResponse> future = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    );
    
    SIPResponse response = future.get();
    if (response.isSuccess()) {
        System.out.println("注册成功！");
    }
    
    // 发送 INVITE
    sipClient.sendInvite(
        "sip:callee@example.com",
        "sip:caller@example.com",
        sdpBody
    ).thenAccept(resp -> {
        if (resp.isSuccess()) {
            System.out.println("呼叫成功！");
        }
    });
}
```

## 构建器 API

### 请求构建器

```java
// 创建 INVITE 请求
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .contact("sip:alice@192.168.1.1:5060")
    .sdp(sdpBody)
    .build();

// 创建 REGISTER 请求
SIPRequest register = SipRequestBuilder.register("sip:registrar.example.com")
    .from("sip:user@example.com")
    .to("sip:user@example.com")
    .expires(3600)
    .build();

// 创建 MESSAGE 请求
SIPRequest message = SipRequestBuilder.message("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .textBody("Hello, World!")
    .build();
```

### 响应构建器

```java
// 从请求创建响应
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// 创建各种响应
SIPResponse trying = SipResponseBuilder.from(request).trying().build();
SIPResponse ringing = SipResponseBuilder.from(request).ringing().build();
SIPResponse busy = SipResponseBuilder.from(request).busyHere().build();
SIPResponse notFound = SipResponseBuilder.from(request).notFound().build();
```

### SIP URI 工具

```java
// 解析 URI
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
String host = uri.getHost();     // "example.com"
int port = uri.getPort();        // 5060
String transport = uri.getTransport(); // "TCP"

// 构建 URI
String uri = SipUri.builder()
    .sip()
    .user("alice")
    .host("atlanta.com")
    .port(5060)
    .transport("tcp")
    .build();
// 结果: sip:alice@atlanta.com:5060;transport=tcp
```

## 配置属性

| 属性 | 描述 | 默认值 |
|------|------|--------|
| `sip.server.enabled` | 是否启用 SIP 服务器 | `true` |
| `sip.server.host` | 绑定地址 | `0.0.0.0` |
| `sip.server.udp-port` | UDP 端口 | `5060` |
| `sip.server.tcp-port` | TCP 端口 | `5060` |
| `sip.server.ws-port` | WebSocket 端口 | `5066` |
| `sip.server.domain` | 服务器域名 | `localhost` |
| `sip.transport.udp-enabled` | 是否启用 UDP | `true` |
| `sip.transport.tcp-enabled` | 是否启用 TCP | `true` |
| `sip.transport.ws-enabled` | 是否启用 WebSocket | `false` |
| `sip.transaction.timeout` | 事务超时 | `32s` |
| `sip.user-agent.name` | User-Agent 名称 | `SIP-Netty-SpringBoot/1.0` |

完整配置请参考 `application.yml` 示例文件。

## 事件系统

### 可用事件

| 事件 | 描述 |
|------|------|
| `SipRequestEvent` | 接收到 SIP 请求时触发 |
| `SipResponseEvent` | 接收到 SIP 响应时触发 |
| `SipConnectionEvent` | TCP/WebSocket 连接建立或断开时触发 |
| `SipServerEvent` | 服务器启动、停止或出错时触发 |

### 请求事件便捷方法

```java
@EventListener
public void handle(SipRequestEvent event) {
    if (event.isInvite()) { /* ... */ }
    if (event.isRegister()) { /* ... */ }
    if (event.isBye()) { /* ... */ }
    if (event.isOptions()) { /* ... */ }
    if (event.isMessage()) { /* ... */ }
}
```

### 响应事件便捷方法

```java
@EventListener
public void handle(SipResponseEvent event) {
    if (event.isProvisional()) { /* 1xx */ }
    if (event.isSuccess()) { /* 2xx */ }
    if (event.isError()) { /* 3xx-6xx */ }
    if (event.isOk()) { /* 200 OK */ }
    if (event.isRinging()) { /* 180 Ringing */ }
}
```

## 项目结构

```
src/main/java/com/sip/
├── annotation/          # 注解 (@SipHandler, @SipMethod, @EnableSipServer)
├── autoconfigure/       # Spring Boot 自动配置
├── client/              # SIP 客户端
├── codec/               # Netty 编解码器
├── config/              # 配置属性
├── core/                # 核心类 (SIPMessage, SIPRequest, SIPResponse)
├── event/               # Spring 事件
├── handler/             # Netty 处理器
├── parser/              # SIP 解析器
├── server/              # SIP 服务器
├── support/             # 辅助类
├── transaction/         # 事务管理
├── transport/           # 传输层
├── ua/                  # 用户代理
└── util/                # 工具类 (SipUri, SipRequestBuilder, SipResponseBuilder)
```

## 构建

```bash
# 编译
mvn compile

# 测试
mvn test

# 打包
mvn package

# 安装到本地仓库
mvn install
```

## 运行示例

```bash
# 启动 SIP 服务器
mvn spring-boot:run

# 以客户端模式启动
mvn spring-boot:run -Dspring-boot.run.profiles=client
```

## 测试

### 单元测试

```bash
mvn test
```

### 集成测试

```bash
# 运行集成测试
mvn test -Dtest=SipServerIntegrationTest

# 运行端到端测试
mvn test -Dtest=SipEndToEndTest
```

### 性能测试 (SIPp)

```bash
# 安装 SIPp
sudo apt-get install sipp

# 启动服务器后运行测试
cd test/sipp
./run_tests.sh 127.0.0.1 5060

# 或单独运行压力测试
sipp -sf options.xml 127.0.0.1:5060 -r 1000 -l 5000 -m 100000
```

## 要求

- JDK 17 或更高版本
- Maven 3.6+
- Spring Boot 3.2+

## 项目状态

- ✅ 核心协议栈实现
- ✅ Spring Boot 自动配置
- ✅ UDP/TCP/WebSocket 传输
- ✅ 事件驱动消息处理
- ✅ 注解驱动处理器
- ✅ 集成测试和性能测试
- 🚧 TLS 支持 (进行中)
- 🚧 SIP 认证 (进行中)

## 贡献

欢迎提交 Issue 和 Pull Request！

## 许可证

MIT License
