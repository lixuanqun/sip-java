# SIP Netty Spring Boot 使用与集成指南

## 目录

1. [概述](#概述)
2. [环境要求](#环境要求)
3. [快速开始](#快速开始)
4. [配置详解](#配置详解)
5. [服务端开发](#服务端开发)
6. [客户端开发](#客户端开发)
7. [消息处理](#消息处理)
8. [事件系统](#事件系统)
9. [工具类使用](#工具类使用)
10. [最佳实践](#最佳实践)
11. [常见问题](#常见问题)

---

## 概述

SIP Netty Spring Boot 是一个基于 Java 17+、Netty 4.x 和 Spring Boot 3.x 的高性能 SIP 协议栈实现。它提供了完整的 SIP 协议支持，包括：

- **传输层**: UDP、TCP、WebSocket
- **SIP 方法**: INVITE、REGISTER、BYE、ACK、CANCEL、OPTIONS、MESSAGE、SUBSCRIBE、NOTIFY、REFER、UPDATE、PRACK、INFO
- **事务管理**: 完整的客户端事务支持
- **Spring 集成**: 自动配置、事件驱动、注解支持

### 架构图

```
┌─────────────────────────────────────────────────────────────┐
│                    Spring Boot Application                   │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │ @SipHandler │  │ @EventListener│  │ SipMessageProcessor│  │
│  │   注解处理   │  │   事件监听    │  │     自定义处理器    │  │
│  └──────┬──────┘  └──────┬──────┘  └──────────┬──────────┘  │
│         │                │                     │             │
│         └────────────────┼─────────────────────┘             │
│                          ▼                                   │
│  ┌───────────────────────────────────────────────────────┐  │
│  │                   SIP Event System                     │  │
│  │   SipRequestEvent | SipResponseEvent | SipServerEvent  │  │
│  └───────────────────────────┬───────────────────────────┘  │
│                              │                               │
├──────────────────────────────┼───────────────────────────────┤
│                              ▼                               │
│  ┌───────────────────────────────────────────────────────┐  │
│  │                     SipServer                          │  │
│  │  ┌─────────┐  ┌─────────┐  ┌─────────────────────┐    │  │
│  │  │   UDP   │  │   TCP   │  │     WebSocket       │    │  │
│  │  │ Channel │  │ Server  │  │      Server         │    │  │
│  │  └────┬────┘  └────┬────┘  └──────────┬──────────┘    │  │
│  └───────┼────────────┼──────────────────┼───────────────┘  │
│          │            │                  │                   │
├──────────┼────────────┼──────────────────┼───────────────────┤
│          └────────────┼──────────────────┘                   │
│                       ▼                                      │
│  ┌───────────────────────────────────────────────────────┐  │
│  │                  Netty I/O Layer                       │  │
│  │        EventLoopGroup | Channel | Pipeline             │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

---

## 环境要求

| 组件 | 版本要求 |
|------|----------|
| JDK | 17 或更高 |
| Maven | 3.6+ |
| Spring Boot | 3.2+ |
| Netty | 4.1.x |

---

## 快速开始

### 步骤 1: 添加依赖

**Maven:**

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

**Gradle:**

```groovy
implementation 'com.sip:sip-netty-spring-boot:1.0.0'
```

### 步骤 2: 创建 Spring Boot 应用

```java
package com.example;

import com.sip.annotation.EnableSipServer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableSipServer  // 启用 SIP 服务器
public class SipApplication {
    public static void main(String[] args) {
        SpringApplication.run(SipApplication.class, args);
    }
}
```

### 步骤 3: 配置应用

创建 `application.yml`:

```yaml
sip:
  server:
    enabled: true
    host: 0.0.0.0
    udp-port: 5060
    tcp-port: 5060
  transport:
    udp-enabled: true
    tcp-enabled: true
```

### 步骤 4: 创建消息处理器

```java
package com.example;

import com.sip.core.SIPRequest;
import com.sip.event.SipRequestEvent;
import com.sip.server.SipServer;
import com.sip.util.SipResponseBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @EventListener
    public void handleRequest(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        
        switch (request.getMethod()) {
            case "REGISTER":
                handleRegister(event);
                break;
            case "INVITE":
                handleInvite(event);
                break;
            default:
                handleDefault(event);
        }
    }
    
    private void handleRegister(SipRequestEvent event) {
        // 返回 200 OK
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).ok().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
    }
    
    private void handleInvite(SipRequestEvent event) {
        // 发送 100 Trying
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).trying().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 发送 180 Ringing
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).ringing().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
        
        // 发送 200 OK
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).ok().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
    }
    
    private void handleDefault(SipRequestEvent event) {
        sipServer.send(
            SipResponseBuilder.from(event.getRequest()).notImplemented().build(),
            event.getRemoteAddress(),
            event.getTransport()
        );
    }
}
```

### 步骤 5: 运行应用

```bash
mvn spring-boot:run
```

---

## 配置详解

### 完整配置示例

```yaml
sip:
  # 服务器配置
  server:
    # 是否启用 SIP 服务器
    enabled: true
    # 绑定地址 (0.0.0.0 表示所有网络接口)
    host: 0.0.0.0
    # UDP 监听端口
    udp-port: 5060
    # TCP 监听端口
    tcp-port: 5060
    # WebSocket 监听端口
    ws-port: 5066
    # TLS 监听端口
    tls-port: 5061
    # 服务器域名 (用于生成 Contact 头等)
    domain: sip.example.com
    # Netty Boss 线程数
    boss-threads: 1
    # Netty Worker 线程数 (0 = CPU核心数 * 2)
    worker-threads: 0

  # 传输层配置
  transport:
    # 启用 UDP 传输
    udp-enabled: true
    # 启用 TCP 传输
    tcp-enabled: true
    # 启用 WebSocket 传输
    ws-enabled: false
    # 启用 TLS 传输
    tls-enabled: false
    # TCP 保活开关
    tcp-keep-alive: true
    # TCP 空闲超时
    tcp-timeout: 30s
    # 接收缓冲区大小
    receive-buffer-size: 65536
    # 发送缓冲区大小
    send-buffer-size: 65536

  # 事务层配置
  transaction:
    # 事务超时时间
    timeout: 32s
    # 过期事务清理间隔
    cleanup-interval: 30s
    # 最大重传次数 (UDP)
    max-retransmits: 7
    # T1 定时器 (RTT 估计)
    t1: 500ms
    # T2 定时器 (最大重传间隔)
    t2: 4s
    # T4 定时器 (消息最大存活时间)
    t4: 5s

  # 用户代理配置
  user-agent:
    # User-Agent 头的值
    name: SIP-Netty-SpringBoot/1.0
    # Max-Forwards 头的默认值
    max-forwards: 70
    # 会话过期时间
    session-expires: 30m
    # 注册过期时间
    register-expires: 1h

  # 安全配置
  security:
    # 是否启用认证
    auth-enabled: false
    # 认证域
    realm: sip.example.com
    # TLS 密钥库路径
    key-store-path: /path/to/keystore.jks
    # TLS 密钥库密码
    key-store-password: changeit
    # 允许的客户端 IP (空 = 允许所有)
    allowed-clients: []
```

### 配置属性说明

#### 服务器配置 (sip.server.*)

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| enabled | boolean | true | 是否启用 SIP 服务器 |
| host | String | 0.0.0.0 | 绑定的 IP 地址 |
| udp-port | int | 5060 | UDP 端口 |
| tcp-port | int | 5060 | TCP 端口 |
| ws-port | int | 5066 | WebSocket 端口 |
| tls-port | int | 5061 | TLS 端口 |
| domain | String | localhost | 服务器域名 |
| boss-threads | int | 1 | Boss 线程数 |
| worker-threads | int | 0 | Worker 线程数 |

#### 传输配置 (sip.transport.*)

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| udp-enabled | boolean | true | 启用 UDP |
| tcp-enabled | boolean | true | 启用 TCP |
| ws-enabled | boolean | false | 启用 WebSocket |
| tls-enabled | boolean | false | 启用 TLS |
| tcp-keep-alive | boolean | true | TCP 保活 |
| tcp-timeout | Duration | 30s | TCP 超时 |

#### 事务配置 (sip.transaction.*)

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| timeout | Duration | 32s | 事务超时 |
| cleanup-interval | Duration | 30s | 清理间隔 |
| max-retransmits | int | 7 | 最大重传次数 |
| t1 | Duration | 500ms | T1 定时器 |
| t2 | Duration | 4s | T2 定时器 |
| t4 | Duration | 5s | T4 定时器 |

---

## 服务端开发

### SipServer 核心 API

```java
@Autowired
private SipServer sipServer;

// 检查服务器状态
boolean running = sipServer.isRunning();

// 获取连接数
int tcpConnections = sipServer.getTcpConnectionCount();
int wsConnections = sipServer.getWsConnectionCount();

// 发送消息
sipServer.sendUdp(response, remoteAddress);   // 通过 UDP 发送
sipServer.sendTcp(response, remoteAddress);   // 通过 TCP 发送
sipServer.sendWs(response, connectionId);     // 通过 WebSocket 发送
sipServer.send(response, remoteAddress, "UDP"); // 自动选择传输

// 手动启动/停止
sipServer.start();
sipServer.stop();
```

### 自定义消息处理器

如果需要完全控制消息处理逻辑，可以实现 `SipMessageProcessor` 接口：

```java
@Component
public class CustomSipMessageProcessor implements SipMessageProcessor {
    
    @Autowired
    private SipServer sipServer;
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        // 自定义请求处理逻辑
        log.info("收到请求: {} from {}", request.getMethod(), remoteAddress);
        
        // 根据方法处理
        switch (request.getMethod()) {
            case "REGISTER":
                processRegister(request, remoteAddress, transport);
                break;
            case "INVITE":
                processInvite(request, remoteAddress, transport);
                break;
            // ... 其他方法
        }
    }
    
    @Override
    public void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport) {
        // 自定义响应处理逻辑
        log.info("收到响应: {} from {}", response.getStatusCode(), remoteAddress);
    }
    
    @Override
    public void processError(Throwable error, InetSocketAddress remoteAddress, String transport) {
        // 错误处理
        log.error("处理错误: {}", error.getMessage());
    }
    
    private void processRegister(SIPRequest request, InetSocketAddress addr, String transport) {
        // 实现注册逻辑
        // ...
        
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .contact(request.getContact())
            .header("Expires", request.getHeader("Expires"))
            .build();
        
        sipServer.send(response, addr, transport);
    }
    
    private void processInvite(SIPRequest request, InetSocketAddress addr, String transport) {
        // 实现呼叫逻辑
        // ...
    }
}
```

**注意**: 当定义自定义 `SipMessageProcessor` Bean 时，默认的事件发布处理器将不会被创建。

---

## 客户端开发

### SipClient 核心 API

```java
@Autowired
private SipClient sipClient;

// 启动客户端
sipClient.start().join();
sipClient.start("192.168.1.100", 5070).join(); // 指定本地地址和端口

// 获取客户端信息
String localHost = sipClient.getLocalHost();
int localPort = sipClient.getLocalPort();
boolean running = sipClient.isRunning();

// 发送请求
CompletableFuture<SIPResponse> future;

// REGISTER
future = sipClient.sendRegister("sip:registrar.example.com", "sip:user@example.com", 3600);

// INVITE
byte[] sdpBody = createSdp();
future = sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody);

// BYE
future = sipClient.sendBye("sip:callee@example.com", "sip:caller@example.com", 
    callId, toTag, fromTag, cseq);

// ACK (不需要响应)
sipClient.sendAck("sip:callee@example.com", "sip:caller@example.com",
    callId, toTag, fromTag, cseq);

// CANCEL
future = sipClient.sendCancel("sip:callee@example.com", "sip:caller@example.com",
    callId, toTag, fromTag, cseq);

// OPTIONS
future = sipClient.sendOptions("sip:server.example.com");

// MESSAGE
future = sipClient.sendMessage("sip:user@example.com", "sip:sender@example.com",
    "text/plain", "Hello".getBytes());

// SUBSCRIBE
future = sipClient.sendSubscribe("sip:user@example.com", "sip:watcher@example.com",
    "presence", 3600);

// 自定义请求
SIPRequest customRequest = SipRequestBuilder.method("CUSTOM", "sip:target@example.com")
    .from("sip:sender@example.com")
    .to("sip:target@example.com")
    .via(localHost, localPort)
    .build();
future = sipClient.sendRequest(customRequest);

// 停止客户端
sipClient.stop();
```

### 处理响应

```java
// 同步等待
try {
    SIPResponse response = sipClient.sendRegister(...).get();
    if (response.isSuccess()) {
        log.info("注册成功");
    } else {
        log.error("注册失败: {} {}", response.getStatusCode(), response.getReasonPhrase());
    }
} catch (Exception e) {
    log.error("请求失败", e);
}

// 异步处理
sipClient.sendInvite(toUri, fromUri, sdpBody)
    .thenAccept(response -> {
        if (response.isSuccess()) {
            log.info("呼叫成功");
            // 发送 ACK
            sipClient.sendAck(...);
        } else if (response.isBusyHere()) {
            log.info("对方忙");
        } else if (response.isUnauthorized()) {
            log.info("需要认证");
            // 处理认证...
        }
    })
    .exceptionally(e -> {
        log.error("呼叫失败", e);
        return null;
    });

// 带超时的等待
try {
    SIPResponse response = sipClient.sendOptions(uri)
        .get(5, TimeUnit.SECONDS);
} catch (TimeoutException e) {
    log.error("请求超时");
}
```

### 完整呼叫流程示例

```java
@Service
public class CallService {
    
    @Autowired
    private SipClient sipClient;
    
    private String currentCallId;
    private String fromTag;
    private String toTag;
    private int cseq = 1;
    
    public void makeCall(String callee, String caller) {
        // 1. 发送 INVITE
        byte[] sdp = createSdpOffer();
        
        sipClient.sendInvite("sip:" + callee, "sip:" + caller, sdp)
            .thenAccept(response -> {
                if (response.isProvisional()) {
                    log.info("收到临时响应: {}", response.getStatusCode());
                }
                
                if (response.isSuccess()) {
                    // 保存呼叫信息
                    currentCallId = response.getCallId();
                    fromTag = extractTag(response.getFrom());
                    toTag = extractTag(response.getTo());
                    
                    // 2. 发送 ACK
                    sipClient.sendAck("sip:" + callee, "sip:" + caller,
                        currentCallId, toTag, fromTag, cseq);
                    
                    log.info("呼叫建立成功");
                }
            });
    }
    
    public void endCall(String callee, String caller) {
        if (currentCallId == null) {
            return;
        }
        
        cseq++;
        
        // 发送 BYE
        sipClient.sendBye("sip:" + callee, "sip:" + caller,
            currentCallId, toTag, fromTag, cseq)
            .thenAccept(response -> {
                if (response.isSuccess()) {
                    log.info("呼叫结束");
                    currentCallId = null;
                }
            });
    }
    
    private byte[] createSdpOffer() {
        String sdp = """
            v=0
            o=- 0 0 IN IP4 %s
            s=SIP Call
            c=IN IP4 %s
            t=0 0
            m=audio 5004 RTP/AVP 0 8 101
            a=rtpmap:0 PCMU/8000
            a=rtpmap:8 PCMA/8000
            a=rtpmap:101 telephone-event/8000
            a=sendrecv
            """.formatted(sipClient.getLocalHost(), sipClient.getLocalHost());
        return sdp.getBytes();
    }
    
    private String extractTag(String header) {
        if (header != null && header.contains("tag=")) {
            int start = header.indexOf("tag=") + 4;
            int end = header.indexOf(";", start);
            return end > 0 ? header.substring(start, end) : header.substring(start);
        }
        return null;
    }
}
```

---

## 消息处理

### 方式一：事件监听 (@EventListener)

最简单的方式，使用 Spring 的事件机制：

```java
@Component
public class SipEventHandler {
    
    @Autowired
    private SipServer sipServer;
    
    // 处理所有请求
    @EventListener
    public void handleAllRequests(SipRequestEvent event) {
        log.info("收到 {} 请求", event.getMethod());
    }
    
    // 条件监听 - 只处理 INVITE
    @EventListener(condition = "#event.invite")
    public void handleInvite(SipRequestEvent event) {
        log.info("收到 INVITE 请求");
    }
    
    // 条件监听 - 只处理 REGISTER
    @EventListener(condition = "#event.method == 'REGISTER'")
    public void handleRegister(SipRequestEvent event) {
        log.info("收到 REGISTER 请求");
    }
    
    // 处理所有响应
    @EventListener
    public void handleAllResponses(SipResponseEvent event) {
        log.info("收到 {} 响应", event.getStatusCode());
    }
    
    // 条件监听 - 只处理成功响应
    @EventListener(condition = "#event.success")
    public void handleSuccessResponse(SipResponseEvent event) {
        log.info("收到成功响应: {}", event.getStatusCode());
    }
    
    // 处理连接事件
    @EventListener
    public void handleConnection(SipConnectionEvent event) {
        if (event.isConnected()) {
            log.info("新连接: {}", event.getRemoteAddress());
        } else {
            log.info("连接断开: {}", event.getRemoteAddress());
        }
    }
    
    // 处理服务器事件
    @EventListener
    public void handleServerEvent(SipServerEvent event) {
        log.info("服务器事件: {} - {}", event.getType(), event.getMessage());
    }
}
```

### 方式二：注解驱动 (@SipHandler + @SipMethod)

更清晰的结构，类似于 Spring MVC：

```java
@SipHandler
public class AnnotationBasedHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @SipMethod("INVITE")
    public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        // 发送临时响应
        sipServer.send(SipResponseBuilder.from(request).trying().build(), remoteAddress, transport);
        sipServer.send(SipResponseBuilder.from(request).ringing().build(), remoteAddress, transport);
        
        // 处理呼叫逻辑...
        
        // 发送最终响应
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
    
    @SipMethod("REGISTER")
    public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        // 验证用户...
        
        sipServer.send(
            SipResponseBuilder.from(request)
                .ok()
                .contact(request.getContact())
                .header("Expires", request.getHeader("Expires"))
                .build(),
            remoteAddress,
            transport
        );
    }
    
    @SipMethod("BYE")
    public void handleBye(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
    
    @SipMethod("OPTIONS")
    public void handleOptions(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(
            SipResponseBuilder.from(request)
                .ok()
                .header("Allow", "INVITE, ACK, CANCEL, BYE, REGISTER, OPTIONS, MESSAGE")
                .header("Accept", "application/sdp, text/plain")
                .header("Accept-Encoding", "identity")
                .header("Accept-Language", "en")
                .build(),
            remoteAddress,
            transport
        );
    }
    
    @SipMethod("MESSAGE")
    public void handleMessage(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        // 获取消息内容
        byte[] body = request.getBody();
        String contentType = request.getHeader("Content-Type");
        
        if (body != null && "text/plain".equals(contentType)) {
            String message = new String(body);
            log.info("收到消息: {}", message);
        }
        
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
}
```

### 方式三：自定义 SipMessageProcessor

完全控制消息处理流程：

```java
@Component
public class CustomMessageProcessor implements SipMessageProcessor {
    
    @Autowired
    private SipServer sipServer;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private CallService callService;
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        try {
            switch (request.getMethod()) {
                case "REGISTER" -> processRegister(request, remoteAddress, transport);
                case "INVITE" -> processInvite(request, remoteAddress, transport);
                case "BYE" -> processBye(request, remoteAddress, transport);
                case "ACK" -> processAck(request, remoteAddress, transport);
                case "CANCEL" -> processCancel(request, remoteAddress, transport);
                default -> processUnknown(request, remoteAddress, transport);
            }
        } catch (Exception e) {
            log.error("处理请求失败", e);
            sendError(request, remoteAddress, transport, 500, "Server Internal Error");
        }
    }
    
    @Override
    public void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport) {
        // 处理响应
    }
    
    private void processRegister(SIPRequest request, InetSocketAddress addr, String transport) {
        String aor = extractAor(request.getTo());
        String contact = request.getContact();
        int expires = parseExpires(request);
        
        if (expires == 0) {
            // 注销
            userService.unregister(aor);
        } else {
            // 注册
            userService.register(aor, contact, addr, expires);
        }
        
        sendOk(request, addr, transport);
    }
    
    // ... 其他方法实现
}
```

---

## 事件系统

### 事件类型

| 事件类 | 触发时机 | 主要属性 |
|--------|----------|----------|
| `SipRequestEvent` | 收到 SIP 请求 | request, remoteAddress, transport, method |
| `SipResponseEvent` | 收到 SIP 响应 | response, remoteAddress, transport, statusCode |
| `SipConnectionEvent` | TCP/WS 连接变化 | type, remoteAddress, transport |
| `SipServerEvent` | 服务器状态变化 | type, message, error |

### SipRequestEvent 便捷方法

```java
event.getMessage()       // 获取 SIPMessage
event.getRequest()       // 获取 SIPRequest
event.getRemoteAddress() // 获取远程地址
event.getTransport()     // 获取传输协议
event.getMethod()        // 获取请求方法

// 判断方法类型
event.isInvite()
event.isRegister()
event.isBye()
event.isAck()
event.isCancel()
event.isOptions()
event.isMessage()
event.isSubscribe()
event.isNotify()
event.isRefer()
event.isUpdate()
event.isPrack()
event.isInfo()
event.isMethod("CUSTOM")  // 自定义方法
```

### SipResponseEvent 便捷方法

```java
event.getResponse()      // 获取 SIPResponse
event.getStatusCode()    // 获取状态码

// 判断响应类型
event.isProvisional()    // 1xx
event.isSuccess()        // 2xx
event.isRedirect()       // 3xx
event.isClientError()    // 4xx
event.isServerError()    // 5xx
event.isGlobalError()    // 6xx
event.isError()          // 3xx-6xx

// 判断具体状态
event.isTrying()         // 100
event.isRinging()        // 180
event.isSessionProgress() // 183
event.isOk()             // 200
event.isUnauthorized()   // 401
event.isProxyAuthRequired() // 407
event.isBusyHere()       // 486
event.isRequestTerminated() // 487
event.isDecline()        // 603
```

### 异步事件处理

```java
@Component
public class AsyncSipHandler {
    
    @Async
    @EventListener
    public void handleInviteAsync(SipRequestEvent event) {
        if (event.isInvite()) {
            // 异步处理，不阻塞主线程
            processInviteAsync(event);
        }
    }
}

// 需要启用异步支持
@Configuration
@EnableAsync
public class AsyncConfig {
    @Bean
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("sip-async-");
        executor.initialize();
        return executor;
    }
}
```

---

## 工具类使用

### SipRequestBuilder

```java
// INVITE
SIPRequest invite = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .fromTag("1928301774")
    .to("sip:bob@biloxi.com")
    .via("pc33.atlanta.com", 5060)
    .viaTransport("UDP")
    .viaBranch("z9hG4bK776asdhds")
    .contact("sip:alice@pc33.atlanta.com")
    .callId("a84b4c76e66710@pc33.atlanta.com")
    .cseq(314159)
    .maxForwards(70)
    .userAgent("MySipClient/1.0")
    .header("Subject", "Test Call")
    .sdp(sdpBody)
    .build();

// REGISTER
SIPRequest register = SipRequestBuilder.register("sip:registrar.biloxi.com")
    .from("sip:bob@biloxi.com")
    .to("sip:bob@biloxi.com")
    .via("bobspc.biloxi.com", 5060)
    .contact("sip:bob@192.0.2.4")
    .expires(7200)
    .build();

// MESSAGE
SIPRequest message = SipRequestBuilder.message("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("pc33.atlanta.com", 5060)
    .textBody("Hello, World!")
    .build();

// SUBSCRIBE
SIPRequest subscribe = SipRequestBuilder.subscribe("sip:presentity@example.com")
    .from("sip:watcher@example.com")
    .to("sip:presentity@example.com")
    .via("watcher.example.com", 5060)
    .header("Event", "presence")
    .header("Accept", "application/pidf+xml")
    .expires(3600)
    .build();

// 自定义方法
SIPRequest custom = SipRequestBuilder.method("PUBLISH", "sip:server.example.com")
    .from("sip:user@example.com")
    .to("sip:server@example.com")
    .via("client.example.com", 5060)
    .header("Event", "presence")
    .body(pidfBody, "application/pidf+xml")
    .build();
```

### SipResponseBuilder

```java
// 从请求创建响应
SIPRequest request = ...;

// 1xx 响应
SIPResponse trying = SipResponseBuilder.from(request).trying().build();
SIPResponse ringing = SipResponseBuilder.from(request).ringing().build();
SIPResponse sessionProgress = SipResponseBuilder.from(request)
    .sessionProgress()
    .sdp(earlyMediaSdp)
    .build();

// 2xx 响应
SIPResponse ok = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:bob@192.0.2.4>")
    .header("Allow", "INVITE, ACK, CANCEL, BYE")
    .sdp(answerSdp)
    .build();

// 3xx 响应
SIPResponse redirect = SipResponseBuilder.from(request)
    .movedTemporarily()
    .contact("<sip:bob@newlocation.com>")
    .build();

// 4xx 响应
SIPResponse notFound = SipResponseBuilder.from(request).notFound().build();
SIPResponse busy = SipResponseBuilder.from(request).busyHere().build();
SIPResponse unauthorized = SipResponseBuilder.from(request)
    .unauthorized()
    .header("WWW-Authenticate", "Digest realm=\"sip.example.com\", nonce=\"...\", algorithm=MD5")
    .build();

// 5xx 响应
SIPResponse serverError = SipResponseBuilder.from(request).serverInternalError().build();
SIPResponse serviceUnavailable = SipResponseBuilder.from(request)
    .serviceUnavailable()
    .header("Retry-After", "3600")
    .build();

// 6xx 响应
SIPResponse decline = SipResponseBuilder.from(request).decline().build();

// 自定义状态码
SIPResponse custom = SipResponseBuilder.from(request)
    .status(488, "Not Acceptable Here")
    .header("Warning", "399 example.com \"Incompatible media format\"")
    .build();
```

### SipUri

```java
// 解析 URI
SipUri uri = SipUri.parse("sip:alice:secret@atlanta.com:5060;transport=tcp;lr?header=value");

uri.getScheme();           // "sip"
uri.getUser();             // "alice"
uri.getPassword();         // "secret"
uri.getHost();             // "atlanta.com"
uri.getPort();             // 5060
uri.hasPort();             // true
uri.getTransport();        // "TCP"
uri.getParameter("lr");    // ""
uri.getParameter("transport"); // "tcp"
uri.getHeader("header");   // "value"
uri.isSecure();            // false

// 构建 URI
String uri = SipUri.builder()
    .sip()                        // 或 .sips()
    .user("alice")
    .host("atlanta.com")
    .port(5060)
    .parameter("transport", "tcp")
    .parameter("lr", "")
    .build();
// 结果: sip:alice@atlanta.com:5060;transport=tcp;lr

// 转为 Contact 格式
SipUri sipUri = SipUri.parse("sip:user@example.com");
String contact = sipUri.toContactString(); // "<sip:user@example.com>"
```

---

## 最佳实践

### 1. 线程安全

```java
// SipServer 和 SipClient 是线程安全的
// 可以在多线程环境中安全使用

@Component
public class ThreadSafeHandler {
    @Autowired
    private SipServer sipServer;
    
    // 这是安全的
    @Async
    @EventListener
    public void handleRequest(SipRequestEvent event) {
        sipServer.send(response, event.getRemoteAddress(), event.getTransport());
    }
}
```

### 2. 连接管理

```java
@Component
public class ConnectionManager {
    
    @Autowired
    private SipServer sipServer;
    
    private final Map<String, UserInfo> registeredUsers = new ConcurrentHashMap<>();
    
    @EventListener
    public void onConnection(SipConnectionEvent event) {
        String key = event.getRemoteAddress().toString();
        
        if (event.isDisconnected()) {
            // 连接断开时清理注册信息
            registeredUsers.remove(key);
            log.info("用户下线: {}", key);
        }
    }
    
    @EventListener
    public void onRegister(SipRequestEvent event) {
        if (!event.isRegister()) return;
        
        String aor = extractAor(event.getRequest());
        String key = event.getRemoteAddress().toString();
        
        int expires = parseExpires(event.getRequest());
        if (expires > 0) {
            registeredUsers.put(key, new UserInfo(aor, event.getRemoteAddress(), event.getTransport()));
        } else {
            registeredUsers.remove(key);
        }
    }
}
```

### 3. 错误处理

```java
@Component
public class ErrorHandlingProcessor implements SipMessageProcessor {
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress addr, String transport) {
        try {
            // 处理逻辑
            doProcess(request, addr, transport);
        } catch (IllegalArgumentException e) {
            // 客户端错误
            sendResponse(request, addr, transport, 400, "Bad Request");
        } catch (AuthenticationException e) {
            // 认证错误
            sendResponse(request, addr, transport, 401, "Unauthorized");
        } catch (NotFoundException e) {
            // 找不到
            sendResponse(request, addr, transport, 404, "Not Found");
        } catch (Exception e) {
            // 服务器错误
            log.error("处理请求异常", e);
            sendResponse(request, addr, transport, 500, "Server Internal Error");
        }
    }
    
    @Override
    public void processError(Throwable error, InetSocketAddress addr, String transport) {
        log.error("传输层错误: {} from {}", error.getMessage(), addr);
        // 可以发送告警、记录指标等
    }
}
```

### 4. 性能优化

```yaml
sip:
  server:
    # 根据 CPU 核心数调整
    worker-threads: 16
  transport:
    # 增大缓冲区
    receive-buffer-size: 131072
    send-buffer-size: 131072
    # 启用 TCP 保活
    tcp-keep-alive: true
```

```java
@Configuration
public class PerformanceConfig {
    
    @Bean
    public SipMessageProcessor asyncProcessor(ApplicationEventPublisher publisher) {
        // 使用异步处理器
        return new AsyncMessageProcessor(publisher);
    }
}

public class AsyncMessageProcessor implements SipMessageProcessor {
    
    private final ExecutorService executor = Executors.newFixedThreadPool(
        Runtime.getRuntime().availableProcessors() * 2
    );
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress addr, String transport) {
        executor.submit(() -> {
            // 异步处理
        });
    }
}
```

---

## 常见问题

### Q1: 端口被占用怎么办？

```yaml
sip:
  server:
    udp-port: 5070  # 更换端口
    tcp-port: 5070
```

或检查并释放占用的端口：

```bash
# Linux
sudo lsof -i :5060
sudo kill -9 <PID>

# Windows
netstat -ano | findstr :5060
taskkill /F /PID <PID>
```

### Q2: 如何调试 SIP 消息？

```yaml
logging:
  level:
    com.sip: DEBUG
    com.sip.codec: TRACE  # 查看编解码细节
    io.netty: DEBUG
```

### Q3: 如何处理认证？

```java
@SipMethod("REGISTER")
public void handleRegister(SIPRequest request, InetSocketAddress addr, String transport) {
    String authHeader = request.getHeader("Authorization");
    
    if (authHeader == null) {
        // 发送 401 要求认证
        SIPResponse response = SipResponseBuilder.from(request)
            .unauthorized()
            .header("WWW-Authenticate", 
                "Digest realm=\"sip.example.com\", nonce=\"" + generateNonce() + "\", algorithm=MD5")
            .build();
        sipServer.send(response, addr, transport);
        return;
    }
    
    // 验证认证信息
    if (validateAuth(authHeader, request)) {
        sipServer.send(SipResponseBuilder.from(request).ok().build(), addr, transport);
    } else {
        sipServer.send(SipResponseBuilder.from(request).forbidden().build(), addr, transport);
    }
}
```

### Q4: 如何处理 NAT 穿透？

```java
@SipMethod("REGISTER")
public void handleRegister(SIPRequest request, InetSocketAddress addr, String transport) {
    // 使用实际的远程地址而非 Contact 中的地址
    String receivedIp = addr.getAddress().getHostAddress();
    int receivedPort = addr.getPort();
    
    // 更新 Via 头的 received 和 rport 参数
    String via = request.getVia();
    via += ";received=" + receivedIp + ";rport=" + receivedPort;
    
    // 保存真实地址用于后续消息路由
    registerUser(extractAor(request), addr, transport);
    
    // ... 发送响应
}
```

### Q5: 如何实现呼叫转移？

```java
@SipMethod("REFER")
public void handleRefer(SIPRequest request, InetSocketAddress addr, String transport) {
    String referTo = request.getHeader("Refer-To");
    
    if (referTo == null) {
        sipServer.send(SipResponseBuilder.from(request).badRequest().build(), addr, transport);
        return;
    }
    
    // 发送 202 Accepted
    sipServer.send(SipResponseBuilder.from(request).accepted().build(), addr, transport);
    
    // 发送 NOTIFY 通知转移状态
    sendReferNotify(request, addr, transport, "SIP/2.0 100 Trying");
    
    // 执行转移逻辑...
    
    // 转移成功后发送最终 NOTIFY
    sendReferNotify(request, addr, transport, "SIP/2.0 200 OK");
}
```

---

如有更多问题，请参考 [二次开发指南](DEVELOPMENT_GUIDE.md) 或提交 Issue。
