# SIP Java Protocol Stack

基于 Java 17 和 Netty 实现的 SIP（Session Initiation Protocol）协议栈库。

**其他语言 / Other Languages:**
- [English](README.en.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [हिंदी](README.hi.md)

## 特性

- ✅ 完整的 SIP 消息解析和构建
- ✅ 基于 Netty 的高性能传输层（UDP/TCP）
- ✅ SIP 事务管理
- ✅ 用户代理（UA）功能
- ✅ 支持常见 SIP 方法：INVITE, REGISTER, BYE, ACK, CANCEL
- ✅ 异步非阻塞 API
- ✅ 完整的示例代码

## 技术栈

- **Java 17**
- **Netty 4.1.104**
- **SLF4J** (日志)

## 项目结构

```
src/main/java/com/sip/
├── core/              # 核心 SIP 消息模型
│   ├── SIPMessage.java
│   ├── SIPRequest.java
│   ├── SIPResponse.java
│   └── SIPHeader.java
├── parser/            # SIP 消息解析器
│   └── SIPParser.java
├── transport/         # 基于 Netty 的传输层
│   ├── SIPTransport.java
│   ├── SIPUDPHandler.java
│   └── SIPTCPHandler.java
├── transaction/       # 事务管理
│   ├── SIPTransaction.java
│   └── SIPTransactionManager.java
├── ua/                # 用户代理
│   └── SIPUserAgent.java
└── example/           # 基础示例代码
    ├── SIPClientExample.java
    └── SIPServerExample.java
examples/              # 完整示例目录
├── README.md          # 示例说明文档
├── run-example.sh     # Linux/Mac 运行脚本
├── run-example.bat    # Windows 运行脚本
└── src/main/java/com/sip/examples/
    ├── BasicExample.java
    ├── RegisterExample.java
    ├── CallExample.java
    ├── CustomMessageExample.java
    ├── MultiClientExample.java
    └── ProxyExample.java
```

## 快速开始

### 1. 构建项目

```bash
mvn clean compile
```

### 2. 运行示例

#### 基础示例（src/main/java/com/sip/example/）

```bash
# SIP 服务器示例
mvn exec:java -Dexec.mainClass="com.sip.example.SIPServerExample"

# SIP 客户端示例
mvn exec:java -Dexec.mainClass="com.sip.example.SIPClientExample"
```

#### 完整示例（examples/ 目录）

`examples/` 目录包含更多详细的示例代码：

- **BasicExample** - 基本使用示例
- **RegisterExample** - SIP 注册示例
- **CallExample** - 完整的 SIP 呼叫流程示例
- **CustomMessageExample** - 自定义消息处理示例
- **MultiClientExample** - 多客户端服务器示例
- **ProxyExample** - SIP 代理服务器示例

运行示例：

```bash
# Linux/Mac
cd examples
./run-example.sh BasicExample

# Windows
cd examples
run-example.bat BasicExample

# 或使用 Maven
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

更多示例说明请查看 [examples/README.md](examples/README.md)

## 使用指南

### 创建 SIP 用户代理

```java
// 创建用户代理，绑定到本地地址和端口
SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);

// 启动用户代理
ua.start().thenRun(() -> {
    System.out.println("SIP UA 已启动");
});
```

### 发送 SIP 请求

```java
// 发送 REGISTER 请求
String registrarUri = "sip:registrar.example.com";
String fromUri = "sip:alice@example.com";
String contactUri = "sip:alice@127.0.0.1:5060";

CompletableFuture<SIPResponse> future = ua.sendRegister(
    registrarUri, fromUri, contactUri, 3600);

future.thenAccept(response -> {
    System.out.println("响应: " + response.getStatusCode() + " " + response.getReasonPhrase());
});
```

### 处理接收到的消息

```java
ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
    @Override
    public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        System.out.println("收到请求: " + request.getMethod());
        
        // 发送响应
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = new SIPResponse(200, "OK");
            // 设置必要的头信息...
            ua.sendResponse(response, remoteAddress, transport);
        }
    }
    
    @Override
    public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        System.out.println("收到响应: " + response.getStatusCode());
    }
});
```

### 手动构建 SIP 消息

```java
// 创建 SIP 请求
SIPRequest request = new SIPRequest("INVITE", "sip:bob@example.com");
request.setHeader("From", "sip:alice@example.com");
request.setHeader("To", "sip:bob@example.com");
request.setHeader("Call-ID", "call-id-123");
request.setHeader("CSeq", "1 INVITE");
request.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5060;branch=z9hG4bK123");
request.setHeader("Max-Forwards", "70");
request.setHeader("Content-Length", "0");

// 解析 SIP 消息
String messageStr = request.toByteString();
SIPMessage parsed = SIPParser.parse(messageStr);
```

## API 文档

### SIPUserAgent

主要的用户代理类，提供高级 SIP 操作接口。

#### 主要方法

- `start()` - 启动用户代理
- `stop()` - 停止用户代理
- `sendInvite()` - 发送 INVITE 请求
- `sendRegister()` - 发送 REGISTER 请求
- `sendBye()` - 发送 BYE 请求
- `sendAck()` - 发送 ACK 请求
- `sendCancel()` - 发送 CANCEL 请求
- `sendResponse()` - 发送响应消息
- `setMessageListener()` - 设置消息监听器

### SIPMessage / SIPRequest / SIPResponse

SIP 消息模型类。

- `getHeader()` / `setHeader()` - 获取/设置头信息
- `getBody()` / `setBody()` - 获取/设置消息体
- `toByteString()` - 转换为字符串格式

### SIPParser

SIP 消息解析器。

- `parse(String)` - 解析 SIP 消息字符串
- `parse(byte[])` - 解析 SIP 消息字节数组

## 开发

### 运行测试

```bash
mvn test
```

### 打包

```bash
mvn package
```

## 许可证

查看 [LICENSE](LICENSE) 文件了解详情。

## 贡献

欢迎提交 Issue 和 Pull Request！

## 注意事项

1. 本库实现了 SIP 协议的核心功能，但可能不包含所有 SIP 扩展功能
2. 生产环境使用前请进行充分测试
3. 建议根据实际需求扩展功能，如 SDP 解析、认证等
