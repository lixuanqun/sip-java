# SIP Netty Spring Boot 二次开发指南

## 目录

1. [项目架构](#项目架构)
2. [源码结构](#源码结构)
3. [核心组件详解](#核心组件详解)
4. [扩展点说明](#扩展点说明)
5. [自定义开发](#自定义开发)
6. [高级主题](#高级主题)
7. [测试指南](#测试指南)
8. [发布与部署](#发布与部署)

---

## 项目架构

### 整体架构

```
┌─────────────────────────────────────────────────────────────────────────┐
│                           Application Layer                              │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────────────┐  │
│  │  @EventListener │  │   @SipHandler   │  │  SipMessageProcessor   │  │
│  │     事件监听     │  │    注解处理器    │  │       自定义处理器       │  │
│  └────────┬────────┘  └────────┬────────┘  └────────────┬────────────┘  │
│           │                    │                        │                │
│           └────────────────────┼────────────────────────┘                │
│                                ▼                                         │
├─────────────────────────────────────────────────────────────────────────┤
│                            Event Layer                                   │
│  ┌────────────────┐ ┌────────────────┐ ┌────────────────┐              │
│  │ SipRequestEvent│ │SipResponseEvent│ │SipServerEvent  │              │
│  └────────────────┘ └────────────────┘ └────────────────┘              │
├─────────────────────────────────────────────────────────────────────────┤
│                           Server Layer                                   │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │                          SipServer                               │   │
│  │  ┌──────────────┐ ┌──────────────┐ ┌──────────────────────────┐ │   │
│  │  │  UDP Server  │ │  TCP Server  │ │    WebSocket Server      │ │   │
│  │  └──────┬───────┘ └──────┬───────┘ └────────────┬─────────────┘ │   │
│  └─────────┼────────────────┼──────────────────────┼───────────────┘   │
│            │                │                      │                    │
├────────────┼────────────────┼──────────────────────┼────────────────────┤
│            │         Handler Layer                 │                    │
│  ┌─────────▼────────┐ ┌─────▼──────┐ ┌─────────────▼─────────────┐     │
│  │  SipUdpHandler   │ │SipChannel  │ │   SipWebSocketHandler     │     │
│  │                  │ │  Handler   │ │                           │     │
│  └─────────┬────────┘ └─────┬──────┘ └─────────────┬─────────────┘     │
│            │                │                      │                    │
├────────────┼────────────────┼──────────────────────┼────────────────────┤
│            │          Codec Layer                  │                    │
│  ┌─────────▼────────┐ ┌─────▼──────┐ ┌─────────────▼─────────────┐     │
│  │ SipDatagramCodec │ │ SipMessage │ │    SipWebSocketCodec      │     │
│  │ Encoder/Decoder  │ │Encoder/Dec │ │    Encoder/Decoder        │     │
│  └─────────┬────────┘ └─────┬──────┘ └─────────────┬─────────────┘     │
│            │                │                      │                    │
├────────────┼────────────────┼──────────────────────┼────────────────────┤
│            │          Parser Layer                 │                    │
│            └────────────────┼──────────────────────┘                    │
│                             ▼                                           │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                         SIPParser                                 │  │
│  │              parse() -> SIPRequest | SIPResponse                  │  │
│  └──────────────────────────────────────────────────────────────────┘  │
├─────────────────────────────────────────────────────────────────────────┤
│                            Core Layer                                    │
│  ┌────────────────┐ ┌────────────────┐ ┌────────────────────────────┐  │
│  │  SIPMessage    │ │  SIPRequest    │ │      SIPResponse           │  │
│  │    (抽象基类)   │ │   (请求消息)    │ │       (响应消息)            │  │
│  └────────────────┘ └────────────────┘ └────────────────────────────┘  │
├─────────────────────────────────────────────────────────────────────────┤
│                          Transport Layer                                 │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                      Netty I/O                                    │  │
│  │     NioEventLoopGroup | Channel | ChannelPipeline                 │  │
│  └──────────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────┘
```

### 模块依赖

```
                    ┌─────────────────┐
                    │   sip-example   │
                    │    (示例应用)    │
                    └────────┬────────┘
                             │
                             ▼
┌──────────────────────────────────────────────────────────────┐
│                    sip-netty-spring-boot                      │
│                       (核心模块)                               │
├──────────────────────────────────────────────────────────────┤
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐   │
│  │  sip-server  │  │  sip-client  │  │  sip-autoconfigure│   │
│  └──────────────┘  └──────────────┘  └──────────────────┘   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐   │
│  │  sip-codec   │  │  sip-event   │  │    sip-util      │   │
│  └──────────────┘  └──────────────┘  └──────────────────┘   │
│  ┌──────────────┐  ┌──────────────┐                         │
│  │  sip-core    │  │  sip-parser  │                         │
│  └──────────────┘  └──────────────┘                         │
└──────────────────────────────────────────────────────────────┘
                             │
              ┌──────────────┼──────────────┐
              ▼              ▼              ▼
        ┌──────────┐  ┌──────────────┐  ┌────────────┐
        │  Netty   │  │ Spring Boot  │  │    SLF4J   │
        │  4.1.x   │  │    3.2.x     │  │   2.0.x    │
        └──────────┘  └──────────────┘  └────────────┘
```

---

## 源码结构

```
src/main/java/com/sip/
├── annotation/                    # 注解定义
│   ├── EnableSipServer.java       # 启用 SIP 服务器注解
│   ├── SipHandler.java            # SIP 处理器注解
│   └── SipMethod.java             # SIP 方法处理注解
│
├── autoconfigure/                 # Spring Boot 自动配置
│   ├── SipAutoConfiguration.java  # 自动配置类
│   └── SipServerRunner.java       # 服务器启动器
│
├── client/                        # 客户端组件
│   └── SipClient.java             # SIP 客户端
│
├── codec/                         # Netty 编解码器
│   ├── SipDatagramDecoder.java    # UDP 解码器
│   ├── SipDatagramEncoder.java    # UDP 编码器
│   ├── SipMessageDecoder.java     # TCP 解码器
│   ├── SipMessageEncoder.java     # TCP 编码器
│   ├── SipWebSocketDecoder.java   # WebSocket 解码器
│   └── SipWebSocketEncoder.java   # WebSocket 编码器
│
├── config/                        # 配置类
│   └── SipProperties.java         # 配置属性
│
├── core/                          # 核心消息类
│   ├── SIPHeader.java             # 头部解析工具
│   ├── SIPMessage.java            # 消息基类
│   ├── SIPRequest.java            # 请求消息
│   └── SIPResponse.java           # 响应消息
│
├── event/                         # 事件类
│   ├── SipConnectionEvent.java    # 连接事件
│   ├── SipEvent.java              # 事件基类
│   ├── SipRequestEvent.java       # 请求事件
│   ├── SipResponseEvent.java      # 响应事件
│   └── SipServerEvent.java        # 服务器事件
│
├── handler/                       # Netty 处理器
│   ├── SipChannelHandler.java     # TCP 通道处理器
│   ├── SipUdpHandler.java         # UDP 处理器
│   └── SipWebSocketHandler.java   # WebSocket 处理器
│
├── parser/                        # 消息解析器
│   └── SIPParser.java             # SIP 消息解析器
│
├── server/                        # 服务端组件
│   ├── DefaultSipMessageProcessor.java  # 默认消息处理器
│   ├── SipMessageProcessor.java   # 消息处理器接口
│   └── SipServer.java             # SIP 服务器
│
├── support/                       # 辅助组件
│   └── SipMethodHandlerPostProcessor.java  # 注解处理器
│
├── transaction/                   # 事务管理
│   ├── SIPTransaction.java        # 事务类
│   └── SIPTransactionManager.java # 事务管理器
│
├── transport/                     # 传输层（旧版，保留兼容）
│   ├── SIPTCPHandler.java
│   ├── SIPTransport.java
│   └── SIPUDPHandler.java
│
├── ua/                            # 用户代理（旧版）
│   └── SIPUserAgent.java
│
├── util/                          # 工具类
│   ├── SipRequestBuilder.java     # 请求构建器
│   ├── SipResponseBuilder.java    # 响应构建器
│   └── SipUri.java                # URI 工具
│
└── example/                       # 示例代码
    ├── SipAnnotationHandler.java  # 注解处理器示例
    ├── SipClientExample.java      # 客户端示例
    ├── SipEventHandler.java       # 事件处理器示例
    └── SipServerApplication.java  # 示例应用

src/main/resources/
├── META-INF/
│   ├── spring/
│   │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│   └── additional-spring-configuration-metadata.json
└── application.yml                # 默认配置

src/test/java/com/sip/
├── SipBuilderTest.java            # 构建器测试
├── SipParserTest.java             # 解析器测试
└── SipUriTest.java                # URI 工具测试
```

---

## 核心组件详解

### 1. SIPMessage (消息基类)

```java
public abstract class SIPMessage {
    protected String version = "SIP/2.0";
    protected Map<String, List<String>> headers;
    protected byte[] body;
    
    // 头部操作
    public void addHeader(String name, String value);    // 添加头（可多值）
    public void setHeader(String name, String value);    // 设置头（覆盖）
    public String getHeader(String name);                // 获取单个值
    public List<String> getHeaders(String name);         // 获取所有值
    public void removeHeader(String name);               // 移除头
    
    // 消息体
    public byte[] getBody();
    public void setBody(byte[] body);
    
    // 序列化
    public abstract String getStartLine();               // 抽象：获取起始行
    public String toByteString();                        // 转为字符串
}
```

**扩展要点**:
- 继承此类创建自定义消息类型
- 实现 `getStartLine()` 方法
- 头部名称在内部转为小写存储

### 2. SIPRequest (请求消息)

```java
public class SIPRequest extends SIPMessage {
    private String method;      // 请求方法 (INVITE, REGISTER, etc.)
    private String requestUri;  // 请求 URI
    
    // 便捷方法
    public String getCallId();
    public String getFrom();
    public String getTo();
    public String getVia();
    public String getContact();
    public String getCSeq();
    
    @Override
    public String getStartLine() {
        return method + " " + requestUri + " " + version;
    }
}
```

### 3. SIPResponse (响应消息)

```java
public class SIPResponse extends SIPMessage {
    private int statusCode;       // 状态码 (100-699)
    private String reasonPhrase;  // 原因短语
    
    // 状态判断
    public boolean isProvisional();  // 1xx
    public boolean isSuccess();      // 2xx
    public boolean isError();        // 3xx-6xx
    
    @Override
    public String getStartLine() {
        return version + " " + statusCode + " " + reasonPhrase;
    }
}
```

### 4. SIPParser (消息解析器)

```java
public class SIPParser {
    // 解析入口
    public static SIPMessage parse(byte[] data) throws SIPParseException;
    public static SIPMessage parse(String message) throws SIPParseException;
    
    // 内部方法
    private static SIPRequest parseRequest(String startLine, String[] lines);
    private static SIPResponse parseResponse(String startLine, String[] lines);
    private static void parseHeaders(SIPMessage message, String[] lines);
    
    // 正则模式
    private static final Pattern REQUEST_LINE_PATTERN = 
        Pattern.compile("^([A-Z]+)\\s+(\\S+)\\s+(SIP/\\d\\.\\d)$");
    private static final Pattern RESPONSE_LINE_PATTERN = 
        Pattern.compile("^(SIP/\\d\\.\\d)\\s+(\\d{3})\\s+(.+)$");
}
```

**扩展要点**:
- 支持多行头部（续行以空格/制表符开头）
- 自动处理消息体（根据 Content-Length）
- 抛出 `SIPParseException` 表示解析错误

### 5. SipServer (服务器)

```java
public class SipServer {
    // 配置
    private final SipProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final SipMessageProcessor messageProcessor;
    
    // Netty 组件
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel udpChannel;
    private Channel tcpChannel;
    private Channel wsChannel;
    
    // 连接管理
    private final Map<String, Channel> tcpConnections;
    private final Map<String, Channel> wsConnections;
    
    // 生命周期
    public CompletableFuture<Void> start();
    public void stop();
    public boolean isRunning();
    
    // 发送消息
    public void sendUdp(SIPMessage message, InetSocketAddress recipient);
    public void sendTcp(SIPMessage message, InetSocketAddress recipient);
    public void sendWs(SIPMessage message, String connectionId);
    public void send(SIPMessage message, InetSocketAddress recipient, String transport);
}
```

**扩展要点**:
- 实现 `@PreDestroy` 自动停止
- 支持 TCP 连接复用
- 发送失败会记录日志但不抛异常

### 6. SipClient (客户端)

```java
public class SipClient {
    // 事务管理
    private final SIPTransactionManager transactionManager;
    
    // 本地信息
    private String localHost;
    private int localPort;
    
    // 生命周期
    public CompletableFuture<Void> start();
    public CompletableFuture<Void> start(String host, int port);
    public void stop();
    
    // 发送请求
    public CompletableFuture<SIPResponse> sendRegister(...);
    public CompletableFuture<SIPResponse> sendInvite(...);
    public CompletableFuture<SIPResponse> sendBye(...);
    public void sendAck(...);  // ACK 不需要响应
    public CompletableFuture<SIPResponse> sendRequest(SIPRequest request);
}
```

### 7. SipMessageProcessor (消息处理器接口)

```java
public interface SipMessageProcessor {
    void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport);
    void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport);
    default void processError(Throwable error, InetSocketAddress remoteAddress, String transport) {}
}
```

**默认实现**: `DefaultSipMessageProcessor` - 发布 Spring 事件

### 8. SIPTransaction (事务)

```java
public class SIPTransaction {
    public enum TransactionState {
        TRYING,      // 初始状态
        PROCEEDING,  // 收到临时响应
        COMPLETED,   // 收到最终响应
        TERMINATED   // 事务结束
    }
    
    private String transactionId;
    private SIPRequest request;
    private SIPResponse response;
    private TransactionState state;
    private CompletableFuture<SIPResponse> responseFuture;
    
    // 事务 ID 生成规则
    private String generateTransactionId(SIPRequest request) {
        return request.getMethod() + "-" + callId + "-" + cseq + "-" + via;
    }
}
```

---

## 扩展点说明

### 1. 自定义消息处理器

实现 `SipMessageProcessor` 接口替换默认处理器：

```java
@Component
@Primary  // 标记为主要 Bean，覆盖默认实现
public class CustomMessageProcessor implements SipMessageProcessor {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private RegistrationService registrationService;
    
    @Autowired
    private CallService callService;
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress addr, String transport) {
        // 完全自定义的处理逻辑
        
        // 1. 日志记录
        logRequest(request, addr);
        
        // 2. 安全检查
        if (!securityCheck(request, addr)) {
            sendForbidden(request, addr, transport);
            return;
        }
        
        // 3. 路由到不同服务
        switch (request.getMethod()) {
            case "REGISTER" -> registrationService.handle(request, addr, transport);
            case "INVITE", "BYE", "ACK", "CANCEL" -> callService.handle(request, addr, transport);
            default -> sendNotImplemented(request, addr, transport);
        }
    }
    
    @Override
    public void processResponse(SIPResponse response, InetSocketAddress addr, String transport) {
        // 自定义响应处理
    }
    
    @Override
    public void processError(Throwable error, InetSocketAddress addr, String transport) {
        // 自定义错误处理
        metricsService.recordError(error, addr);
        alertService.sendAlert(error);
    }
}
```

### 2. 自定义编解码器

创建自定义编解码器处理特殊格式：

```java
// 自定义解码器
public class CustomSipDecoder extends ByteToMessageDecoder {
    
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
        // 自定义解码逻辑
        // 例如：添加压缩支持、自定义协议扩展等
    }
}

// 自定义编码器
public class CustomSipEncoder extends MessageToByteEncoder<SIPMessage> {
    
    @Override
    protected void encode(ChannelHandlerContext ctx, SIPMessage msg, ByteBuf out) {
        // 自定义编码逻辑
    }
}

// 注册自定义编解码器
@Configuration
public class CustomCodecConfig {
    
    @Bean
    public ChannelInitializer<SocketChannel> customChannelInitializer() {
        return new ChannelInitializer<>() {
            @Override
            protected void initChannel(SocketChannel ch) {
                ch.pipeline()
                    .addLast("decoder", new CustomSipDecoder())
                    .addLast("encoder", new CustomSipEncoder())
                    .addLast("handler", new SipChannelHandler(...));
            }
        };
    }
}
```

### 3. 自定义事件

创建业务相关的自定义事件：

```java
// 自定义事件
public class CallEstablishedEvent extends ApplicationEvent {
    private final String callId;
    private final String caller;
    private final String callee;
    
    public CallEstablishedEvent(Object source, String callId, String caller, String callee) {
        super(source);
        this.callId = callId;
        this.caller = caller;
        this.callee = callee;
    }
    
    // getters...
}

// 发布事件
@Component
public class CallManager {
    
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    
    public void onCallEstablished(String callId, String caller, String callee) {
        eventPublisher.publishEvent(
            new CallEstablishedEvent(this, callId, caller, callee)
        );
    }
}

// 监听事件
@Component
public class CallStatistics {
    
    @EventListener
    public void onCallEstablished(CallEstablishedEvent event) {
        log.info("呼叫建立: {} -> {}", event.getCaller(), event.getCallee());
        metricsService.incrementCallCount();
    }
}
```

### 4. 自定义注解处理

扩展注解处理机制：

```java
// 新注解
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface SipStatusHandler {
    int[] value();  // 处理的状态码
}

// 扩展处理器
@Component
public class SipStatusHandlerPostProcessor implements BeanPostProcessor, ApplicationListener<SipResponseEvent> {
    
    private final Map<Integer, List<MethodHandler>> handlers = new ConcurrentHashMap<>();
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        for (Method method : bean.getClass().getDeclaredMethods()) {
            SipStatusHandler annotation = method.getAnnotation(SipStatusHandler.class);
            if (annotation != null) {
                for (int statusCode : annotation.value()) {
                    handlers.computeIfAbsent(statusCode, k -> new ArrayList<>())
                        .add(new MethodHandler(bean, method));
                }
            }
        }
        return bean;
    }
    
    @Override
    public void onApplicationEvent(SipResponseEvent event) {
        List<MethodHandler> list = handlers.get(event.getStatusCode());
        if (list != null) {
            for (MethodHandler handler : list) {
                handler.invoke(event);
            }
        }
    }
}

// 使用
@Component
public class ResponseHandler {
    
    @SipStatusHandler({401, 407})
    public void handleAuthChallenge(SipResponseEvent event) {
        // 处理认证挑战
    }
    
    @SipStatusHandler(200)
    public void handleOk(SipResponseEvent event) {
        // 处理成功响应
    }
}
```

### 5. 自定义传输层

添加新的传输协议支持：

```java
// 自定义传输（例如 SCTP）
public class SctpTransport {
    
    private final SipProperties properties;
    private Channel sctpChannel;
    
    public CompletableFuture<Void> start(int port) {
        // 实现 SCTP 服务器启动逻辑
    }
    
    public void send(SIPMessage message, InetSocketAddress recipient) {
        // 实现 SCTP 发送逻辑
    }
}

// 集成到 SipServer
@Component
public class ExtendedSipServer extends SipServer {
    
    private final SctpTransport sctpTransport;
    
    @Override
    public CompletableFuture<Void> start() {
        return super.start().thenCompose(v -> {
            if (properties.getTransport().isSctpEnabled()) {
                return sctpTransport.start(properties.getServer().getSctpPort());
            }
            return CompletableFuture.completedFuture(null);
        });
    }
    
    @Override
    public void send(SIPMessage message, InetSocketAddress recipient, String transport) {
        if ("SCTP".equals(transport)) {
            sctpTransport.send(message, recipient);
        } else {
            super.send(message, recipient, transport);
        }
    }
}
```

---

## 自定义开发

### 1. 实现注册服务器

```java
@Service
public class RegistrationService {
    
    @Autowired
    private SipServer sipServer;
    
    // 注册表：AOR -> 注册信息
    private final Map<String, RegistrationInfo> registrations = new ConcurrentHashMap<>();
    
    @EventListener(condition = "#event.register")
    public void handleRegister(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        InetSocketAddress addr = event.getRemoteAddress();
        String transport = event.getTransport();
        
        String aor = extractAor(request.getTo());
        String contact = request.getContact();
        int expires = parseExpires(request);
        
        if (expires == 0) {
            // 注销
            registrations.remove(aor);
            log.info("用户注销: {}", aor);
        } else {
            // 注册
            RegistrationInfo info = new RegistrationInfo(
                aor, contact, addr, transport, 
                System.currentTimeMillis() + expires * 1000L
            );
            registrations.put(aor, info);
            log.info("用户注册: {} -> {}", aor, contact);
        }
        
        // 发送 200 OK
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .contact(contact)
            .header("Expires", String.valueOf(expires))
            .build();
        sipServer.send(response, addr, transport);
    }
    
    // 查找用户
    public Optional<RegistrationInfo> findUser(String aor) {
        RegistrationInfo info = registrations.get(aor);
        if (info != null && !info.isExpired()) {
            return Optional.of(info);
        }
        return Optional.empty();
    }
    
    // 定时清理过期注册
    @Scheduled(fixedRate = 60000)
    public void cleanupExpired() {
        registrations.entrySet().removeIf(entry -> entry.getValue().isExpired());
    }
    
    private String extractAor(String header) {
        SipUri uri = SipUri.parse(header);
        return "sip:" + uri.getUser() + "@" + uri.getHost();
    }
    
    private int parseExpires(SIPRequest request) {
        String expires = request.getHeader("Expires");
        if (expires != null) {
            try {
                return Integer.parseInt(expires.trim());
            } catch (NumberFormatException e) {
                return 3600;
            }
        }
        return 3600;
    }
    
    @Data
    @AllArgsConstructor
    public static class RegistrationInfo {
        private String aor;
        private String contact;
        private InetSocketAddress address;
        private String transport;
        private long expiresAt;
        
        public boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
```

### 2. 实现呼叫代理

```java
@Service
public class CallProxyService {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private RegistrationService registrationService;
    
    // 活跃呼叫
    private final Map<String, CallInfo> activeCalls = new ConcurrentHashMap<>();
    
    @EventListener(condition = "#event.invite")
    public void handleInvite(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        
        String callee = extractAor(request.getTo());
        
        // 查找被叫用户
        Optional<RegistrationService.RegistrationInfo> target = 
            registrationService.findUser(callee);
        
        if (target.isEmpty()) {
            // 用户不在线
            sipServer.send(
                SipResponseBuilder.from(request).notFound().build(),
                event.getRemoteAddress(),
                event.getTransport()
            );
            return;
        }
        
        // 保存呼叫信息
        String callId = request.getCallId();
        activeCalls.put(callId, new CallInfo(
            callId,
            event.getRemoteAddress(),
            event.getTransport(),
            target.get().getAddress(),
            target.get().getTransport()
        ));
        
        // 发送 100 Trying 给主叫
        sipServer.send(
            SipResponseBuilder.from(request).trying().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 转发 INVITE 给被叫
        SIPRequest forwardedRequest = modifyRequestForForward(request, target.get());
        sipServer.send(forwardedRequest, target.get().getAddress(), target.get().getTransport());
    }
    
    @EventListener
    public void handleResponse(SipResponseEvent event) {
        SIPResponse response = event.getResponse();
        String callId = response.getCallId();
        
        CallInfo call = activeCalls.get(callId);
        if (call == null) {
            return;
        }
        
        // 判断响应来源并转发
        if (isFromCallee(event, call)) {
            // 转发给主叫
            sipServer.send(response, call.getCallerAddress(), call.getCallerTransport());
        } else {
            // 转发给被叫
            sipServer.send(response, call.getCalleeAddress(), call.getCalleeTransport());
        }
        
        // 呼叫结束时清理
        if (response.getStatusCode() >= 200 && !response.isSuccess()) {
            activeCalls.remove(callId);
        }
    }
    
    @EventListener(condition = "#event.bye")
    public void handleBye(SipRequestEvent event) {
        String callId = event.getRequest().getCallId();
        CallInfo call = activeCalls.remove(callId);
        
        if (call == null) {
            sipServer.send(
                SipResponseBuilder.from(event.getRequest()).callDoesNotExist().build(),
                event.getRemoteAddress(),
                event.getTransport()
            );
            return;
        }
        
        // 发送 200 OK
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).ok().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 转发 BYE 给对方
        InetSocketAddress target = isFromCaller(event, call) ? 
            call.getCalleeAddress() : call.getCallerAddress();
        String transport = isFromCaller(event, call) ?
            call.getCalleeTransport() : call.getCallerTransport();
        
        sipServer.send(event.getRequest(), target, transport);
    }
    
    // 辅助方法...
}
```

### 3. 实现会议桥接

```java
@Service
public class ConferenceService {
    
    @Autowired
    private SipServer sipServer;
    
    // 会议室
    private final Map<String, Conference> conferences = new ConcurrentHashMap<>();
    
    public String createConference() {
        String conferenceId = UUID.randomUUID().toString();
        conferences.put(conferenceId, new Conference(conferenceId));
        return conferenceId;
    }
    
    @EventListener(condition = "#event.invite")
    public void handleInvite(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        String to = request.getTo();
        
        // 检查是否是加入会议请求
        if (!to.contains("conference=")) {
            return;
        }
        
        String conferenceId = extractConferenceId(to);
        Conference conference = conferences.get(conferenceId);
        
        if (conference == null) {
            sipServer.send(
                SipResponseBuilder.from(request).notFound().build(),
                event.getRemoteAddress(),
                event.getTransport()
            );
            return;
        }
        
        // 添加参与者
        Participant participant = new Participant(
            request.getCallId(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        conference.addParticipant(participant);
        
        // 发送 200 OK
        sipServer.send(
            SipResponseBuilder.from(request)
                .ok()
                .sdp(generateConferenceSdp(conference))
                .build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 通知其他参与者
        notifyParticipants(conference, "User joined");
    }
    
    @Data
    public static class Conference {
        private final String id;
        private final List<Participant> participants = new CopyOnWriteArrayList<>();
        
        public void addParticipant(Participant p) {
            participants.add(p);
        }
        
        public void removeParticipant(String callId) {
            participants.removeIf(p -> p.getCallId().equals(callId));
        }
    }
    
    @Data
    @AllArgsConstructor
    public static class Participant {
        private String callId;
        private InetSocketAddress address;
        private String transport;
    }
}
```

### 4. 实现消息服务

```java
@Service
public class MessageService {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private RegistrationService registrationService;
    
    @Autowired
    private MessageRepository messageRepository;
    
    @EventListener(condition = "#event.message")
    public void handleMessage(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        
        String from = extractAor(request.getFrom());
        String to = extractAor(request.getTo());
        String contentType = request.getHeader("Content-Type");
        byte[] body = request.getBody();
        
        // 保存消息
        Message message = new Message();
        message.setFrom(from);
        message.setTo(to);
        message.setContentType(contentType);
        message.setBody(body);
        message.setTimestamp(new Date());
        messageRepository.save(message);
        
        // 发送 200 OK 给发送者
        sipServer.send(
            SipResponseBuilder.from(request).ok().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 转发给接收者
        forwardMessage(message);
    }
    
    private void forwardMessage(Message message) {
        Optional<RegistrationService.RegistrationInfo> target = 
            registrationService.findUser(message.getTo());
        
        if (target.isPresent()) {
            // 用户在线，直接转发
            SIPRequest forward = SipRequestBuilder.message(message.getTo())
                .from(message.getFrom())
                .to(message.getTo())
                .via(/* server info */)
                .body(message.getBody(), message.getContentType())
                .build();
            
            sipServer.send(forward, target.get().getAddress(), target.get().getTransport());
        } else {
            // 用户离线，存储待发送
            message.setPending(true);
            messageRepository.save(message);
        }
    }
    
    // 用户上线时发送离线消息
    @EventListener(condition = "#event.register")
    public void onUserOnline(SipRequestEvent event) {
        String aor = extractAor(event.getRequest().getTo());
        int expires = parseExpires(event.getRequest());
        
        if (expires > 0) {
            // 用户上线，发送离线消息
            List<Message> pending = messageRepository.findPendingByTo(aor);
            for (Message msg : pending) {
                forwardMessage(msg);
                msg.setPending(false);
                messageRepository.save(msg);
            }
        }
    }
}
```

---

## 高级主题

### 1. 认证实现

```java
@Service
public class DigestAuthService {
    
    @Autowired
    private UserRepository userRepository;
    
    private final SecureRandom random = new SecureRandom();
    
    // 生成 nonce
    public String generateNonce() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
    
    // 验证 Digest 认证
    public boolean validateAuth(SIPRequest request, String authHeader) {
        Map<String, String> params = parseDigestAuth(authHeader);
        
        String username = params.get("username");
        String realm = params.get("realm");
        String nonce = params.get("nonce");
        String uri = params.get("uri");
        String response = params.get("response");
        
        // 查找用户
        User user = userRepository.findByUsername(username);
        if (user == null) {
            return false;
        }
        
        // 计算预期响应
        String ha1 = md5(username + ":" + realm + ":" + user.getPassword());
        String ha2 = md5(request.getMethod() + ":" + uri);
        String expectedResponse = md5(ha1 + ":" + nonce + ":" + ha2);
        
        return expectedResponse.equals(response);
    }
    
    // 生成 WWW-Authenticate 头
    public String generateChallenge(String realm) {
        String nonce = generateNonce();
        return String.format(
            "Digest realm=\"%s\", nonce=\"%s\", algorithm=MD5, qop=\"auth\"",
            realm, nonce
        );
    }
    
    private Map<String, String> parseDigestAuth(String header) {
        Map<String, String> params = new HashMap<>();
        // 解析 Digest 认证头...
        return params;
    }
    
    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes());
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}

// 在处理器中使用
@Component
public class AuthenticatedHandler {
    
    @Autowired
    private DigestAuthService authService;
    
    @Autowired
    private SipServer sipServer;
    
    @EventListener(condition = "#event.register")
    public void handleRegister(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        String authHeader = request.getHeader("Authorization");
        
        if (authHeader == null || !authHeader.startsWith("Digest")) {
            // 发送认证挑战
            SIPResponse response = SipResponseBuilder.from(request)
                .unauthorized()
                .header("WWW-Authenticate", authService.generateChallenge("sip.example.com"))
                .build();
            sipServer.send(response, event.getRemoteAddress(), event.getTransport());
            return;
        }
        
        if (!authService.validateAuth(request, authHeader)) {
            // 认证失败
            sipServer.send(
                SipResponseBuilder.from(request).forbidden().build(),
                event.getRemoteAddress(),
                event.getTransport()
            );
            return;
        }
        
        // 认证成功，继续处理...
    }
}
```

### 2. TLS 支持

```java
@Configuration
public class TlsConfig {
    
    @Bean
    public SslContext sslContext(SipProperties properties) throws Exception {
        SipProperties.Security security = properties.getSecurity();
        
        KeyStore keyStore = KeyStore.getInstance("JKS");
        try (InputStream is = new FileInputStream(security.getKeyStorePath())) {
            keyStore.load(is, security.getKeyStorePassword().toCharArray());
        }
        
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, security.getKeyStorePassword().toCharArray());
        
        KeyStore trustStore = KeyStore.getInstance("JKS");
        try (InputStream is = new FileInputStream(security.getTrustStorePath())) {
            trustStore.load(is, security.getTrustStorePassword().toCharArray());
        }
        
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);
        
        return SslContextBuilder.forServer(kmf)
            .trustManager(tmf)
            .protocols("TLSv1.2", "TLSv1.3")
            .build();
    }
}

// 在服务器中添加 TLS 通道
public class TlsSipServer extends SipServer {
    
    @Autowired
    private SslContext sslContext;
    
    private CompletableFuture<Void> startTlsServer() {
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
            .channel(NioServerSocketChannel.class)
            .childHandler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel ch) {
                    ch.pipeline()
                        .addLast("ssl", sslContext.newHandler(ch.alloc()))
                        .addLast("decoder", new SipMessageDecoder())
                        .addLast("encoder", new SipMessageEncoder())
                        .addLast("handler", new SipChannelHandler(...));
                }
            });
        
        // ...
    }
}
```

### 3. 集群支持

```java
@Configuration
@EnableCaching
public class ClusterConfig {
    
    @Bean
    public CacheManager cacheManager() {
        // 使用 Redis 作为分布式缓存
        return new RedisCacheManager(...);
    }
}

@Service
public class ClusterRegistrationService {
    
    @Autowired
    private RedisTemplate<String, RegistrationInfo> redisTemplate;
    
    public void register(String aor, RegistrationInfo info, int expires) {
        String key = "sip:registration:" + aor;
        redisTemplate.opsForValue().set(key, info, expires, TimeUnit.SECONDS);
    }
    
    public Optional<RegistrationInfo> find(String aor) {
        String key = "sip:registration:" + aor;
        RegistrationInfo info = redisTemplate.opsForValue().get(key);
        return Optional.ofNullable(info);
    }
    
    public void unregister(String aor) {
        String key = "sip:registration:" + aor;
        redisTemplate.delete(key);
    }
}

// 集群消息广播
@Service
public class ClusterMessageBroker {
    
    @Autowired
    private RedisTemplate<String, SipClusterMessage> redisTemplate;
    
    private final String nodeId = UUID.randomUUID().toString();
    
    // 发布消息到集群
    public void publish(SIPMessage message, String targetAor) {
        SipClusterMessage clusterMsg = new SipClusterMessage(nodeId, targetAor, message);
        redisTemplate.convertAndSend("sip:cluster:messages", clusterMsg);
    }
    
    // 接收集群消息
    @RedisListener("sip:cluster:messages")
    public void onClusterMessage(SipClusterMessage msg) {
        if (msg.getSourceNode().equals(nodeId)) {
            return;  // 忽略自己发送的消息
        }
        
        // 检查目标用户是否在本节点
        RegistrationInfo info = localCache.get(msg.getTargetAor());
        if (info != null) {
            sipServer.send(msg.getMessage(), info.getAddress(), info.getTransport());
        }
    }
}
```

### 4. 监控与指标

```java
@Configuration
public class MetricsConfig {
    
    @Bean
    public MeterRegistry meterRegistry() {
        return new SimpleMeterRegistry();
    }
}

@Component
public class SipMetrics {
    
    private final Counter requestCounter;
    private final Counter responseCounter;
    private final Timer requestTimer;
    private final Gauge activeConnections;
    
    public SipMetrics(MeterRegistry registry, SipServer sipServer) {
        this.requestCounter = registry.counter("sip.requests.total");
        this.responseCounter = registry.counter("sip.responses.total");
        this.requestTimer = registry.timer("sip.request.duration");
        this.activeConnections = registry.gauge("sip.connections.active", 
            sipServer, s -> s.getTcpConnectionCount() + s.getWsConnectionCount());
    }
    
    @EventListener
    public void onRequest(SipRequestEvent event) {
        requestCounter.increment();
        
        Tags tags = Tags.of(
            "method", event.getMethod(),
            "transport", event.getTransport()
        );
        registry.counter("sip.requests", tags).increment();
    }
    
    @EventListener
    public void onResponse(SipResponseEvent event) {
        responseCounter.increment();
        
        String category = categorizeStatus(event.getStatusCode());
        Tags tags = Tags.of(
            "status", String.valueOf(event.getStatusCode()),
            "category", category,
            "transport", event.getTransport()
        );
        registry.counter("sip.responses", tags).increment();
    }
    
    private String categorizeStatus(int status) {
        if (status < 200) return "1xx";
        if (status < 300) return "2xx";
        if (status < 400) return "3xx";
        if (status < 500) return "4xx";
        if (status < 600) return "5xx";
        return "6xx";
    }
}

// Actuator 端点
@RestControllerEndpoint(id = "sip")
@Component
public class SipEndpoint {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private RegistrationService registrationService;
    
    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
            "running", sipServer.isRunning(),
            "tcpConnections", sipServer.getTcpConnectionCount(),
            "wsConnections", sipServer.getWsConnectionCount()
        );
    }
    
    @GetMapping("/registrations")
    public List<RegistrationInfo> registrations() {
        return registrationService.getAllRegistrations();
    }
}
```

---

## 测试指南

### 1. 单元测试

```java
@SpringBootTest
class SipParserTest {
    
    @Test
    void testParseInviteRequest() throws Exception {
        String message = """
            INVITE sip:bob@biloxi.com SIP/2.0\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds\r
            Max-Forwards: 70\r
            To: Bob <sip:bob@biloxi.com>\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Contact: <sip:alice@pc33.atlanta.com>\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage result = SIPParser.parse(message);
        
        assertThat(result).isInstanceOf(SIPRequest.class);
        SIPRequest request = (SIPRequest) result;
        assertThat(request.getMethod()).isEqualTo("INVITE");
        assertThat(request.getRequestUri()).isEqualTo("sip:bob@biloxi.com");
        assertThat(request.getCallId()).isEqualTo("a84b4c76e66710@pc33.atlanta.com");
    }
}
```

### 2. 集成测试

```java
@SpringBootTest
@AutoConfigureMockMvc
class SipServerIntegrationTest {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private SipClient sipClient;
    
    @Test
    void testRegister() throws Exception {
        // 启动服务器
        sipServer.start().get(5, TimeUnit.SECONDS);
        assertTrue(sipServer.isRunning());
        
        // 启动客户端
        sipClient.start().get(5, TimeUnit.SECONDS);
        
        // 发送 REGISTER
        CompletableFuture<SIPResponse> future = sipClient.sendRegister(
            "sip:127.0.0.1:5060",
            "sip:testuser@example.com",
            3600
        );
        
        SIPResponse response = future.get(5, TimeUnit.SECONDS);
        
        assertThat(response.getStatusCode()).isEqualTo(200);
    }
    
    @AfterEach
    void tearDown() {
        sipClient.stop();
        sipServer.stop();
    }
}
```

### 3. 性能测试

```java
@SpringBootTest
class SipPerformanceTest {
    
    @Autowired
    private SipServer sipServer;
    
    @Test
    void testHighConcurrency() throws Exception {
        sipServer.start().get();
        
        int numClients = 100;
        int messagesPerClient = 100;
        CountDownLatch latch = new CountDownLatch(numClients * messagesPerClient);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger failCount = new AtomicInteger();
        
        ExecutorService executor = Executors.newFixedThreadPool(numClients);
        
        long startTime = System.currentTimeMillis();
        
        for (int i = 0; i < numClients; i++) {
            final int clientId = i;
            executor.submit(() -> {
                SipClient client = new SipClient(new SipProperties(), null);
                try {
                    client.start().get();
                    
                    for (int j = 0; j < messagesPerClient; j++) {
                        try {
                            SIPResponse response = client.sendOptions("sip:127.0.0.1:5060")
                                .get(5, TimeUnit.SECONDS);
                            if (response.isSuccess()) {
                                successCount.incrementAndGet();
                            } else {
                                failCount.incrementAndGet();
                            }
                        } catch (Exception e) {
                            failCount.incrementAndGet();
                        }
                        latch.countDown();
                    }
                } catch (Exception e) {
                    for (int j = 0; j < messagesPerClient; j++) {
                        failCount.incrementAndGet();
                        latch.countDown();
                    }
                } finally {
                    client.stop();
                }
            });
        }
        
        latch.await(60, TimeUnit.SECONDS);
        long endTime = System.currentTimeMillis();
        
        double duration = (endTime - startTime) / 1000.0;
        double throughput = (numClients * messagesPerClient) / duration;
        
        System.out.printf("Total: %d, Success: %d, Failed: %d%n", 
            numClients * messagesPerClient, successCount.get(), failCount.get());
        System.out.printf("Duration: %.2f s, Throughput: %.2f msg/s%n", duration, throughput);
        
        assertThat(successCount.get()).isGreaterThan((int)(numClients * messagesPerClient * 0.95));
        
        executor.shutdown();
    }
}
```

### 4. 使用 sipp 测试

```bash
# 安装 sipp
sudo apt-get install sipp

# 创建 REGISTER 场景文件 register.xml
cat > register.xml << 'EOF'
<?xml version="1.0" encoding="ISO-8859-1" ?>
<scenario name="Register">
  <send>
    <![CDATA[
      REGISTER sip:[remote_ip]:[remote_port] SIP/2.0
      Via: SIP/2.0/[transport] [local_ip]:[local_port];branch=[branch]
      From: <sip:user[call_number]@[local_ip]>;tag=[call_number]
      To: <sip:user[call_number]@[local_ip]>
      Call-ID: [call_id]
      CSeq: 1 REGISTER
      Contact: <sip:user[call_number]@[local_ip]:[local_port]>
      Max-Forwards: 70
      Expires: 3600
      Content-Length: 0
    ]]>
  </send>
  
  <recv response="200" />
</scenario>
EOF

# 运行测试
sipp -sf register.xml 127.0.0.1:5060 -r 100 -l 1000 -m 10000

# 参数说明:
# -r 100: 每秒发送 100 个请求
# -l 1000: 最大 1000 个并发
# -m 10000: 总共发送 10000 个请求
```

---

## 发布与部署

### 1. 打包

```bash
# 打包成 JAR
mvn clean package -DskipTests

# 打包成可执行 JAR
mvn clean package spring-boot:repackage
```

### 2. Docker 部署

```dockerfile
# Dockerfile
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY target/sip-netty-spring-boot-*.jar app.jar

EXPOSE 5060/udp 5060/tcp 5066/tcp

ENTRYPOINT ["java", "-jar", "app.jar"]
```

```yaml
# docker-compose.yml
version: '3.8'

services:
  sip-server:
    build: .
    ports:
      - "5060:5060/udp"
      - "5060:5060/tcp"
      - "5066:5066"
    environment:
      - SPRING_PROFILES_ACTIVE=production
      - SIP_SERVER_HOST=0.0.0.0
    volumes:
      - ./config:/app/config
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3
```

### 3. Kubernetes 部署

```yaml
# deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: sip-server
spec:
  replicas: 3
  selector:
    matchLabels:
      app: sip-server
  template:
    metadata:
      labels:
        app: sip-server
    spec:
      containers:
      - name: sip-server
        image: sip-netty-spring-boot:latest
        ports:
        - containerPort: 5060
          protocol: UDP
        - containerPort: 5060
          protocol: TCP
        - containerPort: 5066
          protocol: TCP
        env:
        - name: SIP_SERVER_HOST
          valueFrom:
            fieldRef:
              fieldPath: status.podIP
        resources:
          requests:
            memory: "512Mi"
            cpu: "500m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
---
apiVersion: v1
kind: Service
metadata:
  name: sip-service
spec:
  type: LoadBalancer
  ports:
  - name: sip-udp
    port: 5060
    targetPort: 5060
    protocol: UDP
  - name: sip-tcp
    port: 5060
    targetPort: 5060
    protocol: TCP
  - name: sip-ws
    port: 5066
    targetPort: 5066
    protocol: TCP
  selector:
    app: sip-server
```

### 4. 生产配置

```yaml
# application-production.yml
sip:
  server:
    enabled: true
    host: 0.0.0.0
    domain: sip.example.com
    boss-threads: 2
    worker-threads: 16
  transport:
    tcp-timeout: 60s
    receive-buffer-size: 131072
    send-buffer-size: 131072
  security:
    auth-enabled: true
    realm: sip.example.com

spring:
  application:
    name: sip-server-production

logging:
  level:
    com.sip: INFO
    io.netty: WARN
  file:
    name: /var/log/sip-server/application.log
    max-size: 100MB
    max-history: 30

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,sip
  endpoint:
    health:
      show-details: always
```

---

如有更多问题，请参考 [使用与集成指南](INTEGRATION_GUIDE.md) 或提交 Issue。
