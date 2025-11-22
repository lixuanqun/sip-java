# SIP Java Protocol Stack

A SIP (Session Initiation Protocol) protocol stack library implemented based on Java 17 and Netty.

**Other Languages / 其他语言:**
- [中文](README.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [हिंदी](README.hi.md)

## Features

- ✅ Complete SIP message parsing and construction
- ✅ High-performance transport layer based on Netty (UDP/TCP)
- ✅ SIP transaction management
- ✅ User Agent (UA) functionality
- ✅ Support for common SIP methods: INVITE, REGISTER, BYE, ACK, CANCEL
- ✅ Asynchronous non-blocking API
- ✅ Complete example code

## Technology Stack

- **Java 17**
- **Netty 4.1.104**
- **SLF4J** (Logging)

## Project Structure

```
src/main/java/com/sip/
├── core/              # Core SIP message models
│   ├── SIPMessage.java
│   ├── SIPRequest.java
│   ├── SIPResponse.java
│   └── SIPHeader.java
├── parser/            # SIP message parser
│   └── SIPParser.java
├── transport/         # Netty-based transport layer
│   ├── SIPTransport.java
│   ├── SIPUDPHandler.java
│   └── SIPTCPHandler.java
├── transaction/       # Transaction management
│   ├── SIPTransaction.java
│   └── SIPTransactionManager.java
├── ua/                # User Agent
│   └── SIPUserAgent.java
└── example/           # Basic example code
    ├── SIPClientExample.java
    └── SIPServerExample.java
examples/              # Complete examples directory
├── README.md          # Examples documentation
├── run-example.sh     # Linux/Mac run script
├── run-example.bat    # Windows run script
└── src/main/java/com/sip/examples/
    ├── BasicExample.java
    ├── RegisterExample.java
    ├── CallExample.java
    ├── CustomMessageExample.java
    ├── MultiClientExample.java
    └── ProxyExample.java
```

## Quick Start

### 1. Build the Project

```bash
mvn clean compile
```

### 2. Run Examples

#### Basic Examples (src/main/java/com/sip/example/)

```bash
# SIP Server Example
mvn exec:java -Dexec.mainClass="com.sip.example.SIPServerExample"

# SIP Client Example
mvn exec:java -Dexec.mainClass="com.sip.example.SIPClientExample"
```

#### Complete Examples (examples/ directory)

The `examples/` directory contains more detailed example code:

- **BasicExample** - Basic usage example
- **RegisterExample** - SIP registration example
- **CallExample** - Complete SIP call flow example
- **CustomMessageExample** - Custom message handling example
- **MultiClientExample** - Multi-client server example
- **ProxyExample** - SIP proxy server example

Run examples:

```bash
# Linux/Mac
cd examples
./run-example.sh BasicExample

# Windows
cd examples
run-example.bat BasicExample

# Or using Maven
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

For more example documentation, see [examples/README.md](examples/README.md)

## Usage Guide

### Create SIP User Agent

```java
// Create user agent, bind to local address and port
SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);

// Start user agent
ua.start().thenRun(() -> {
    System.out.println("SIP UA started");
});
```

### Send SIP Request

```java
// Send REGISTER request
String registrarUri = "sip:registrar.example.com";
String fromUri = "sip:alice@example.com";
String contactUri = "sip:alice@127.0.0.1:5060";

CompletableFuture<SIPResponse> future = ua.sendRegister(
    registrarUri, fromUri, contactUri, 3600);

future.thenAccept(response -> {
    System.out.println("Response: " + response.getStatusCode() + " " + response.getReasonPhrase());
});
```

### Handle Received Messages

```java
ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
    @Override
    public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        System.out.println("Received request: " + request.getMethod());
        
        // Send response
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = new SIPResponse(200, "OK");
            // Set necessary headers...
            ua.sendResponse(response, remoteAddress, transport);
        }
    }
    
    @Override
    public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        System.out.println("Received response: " + response.getStatusCode());
    }
});
```

### Manually Build SIP Messages

```java
// Create SIP request
SIPRequest request = new SIPRequest("INVITE", "sip:bob@example.com");
request.setHeader("From", "sip:alice@example.com");
request.setHeader("To", "sip:bob@example.com");
request.setHeader("Call-ID", "call-id-123");
request.setHeader("CSeq", "1 INVITE");
request.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5060;branch=z9hG4bK123");
request.setHeader("Max-Forwards", "70");
request.setHeader("Content-Length", "0");

// Parse SIP message
String messageStr = request.toByteString();
SIPMessage parsed = SIPParser.parse(messageStr);
```

## API Documentation

### SIPUserAgent

Main user agent class providing high-level SIP operation interfaces.

#### Main Methods

- `start()` - Start user agent
- `stop()` - Stop user agent
- `sendInvite()` - Send INVITE request
- `sendRegister()` - Send REGISTER request
- `sendBye()` - Send BYE request
- `sendAck()` - Send ACK request
- `sendCancel()` - Send CANCEL request
- `sendResponse()` - Send response message
- `setMessageListener()` - Set message listener

### SIPMessage / SIPRequest / SIPResponse

SIP message model classes.

- `getHeader()` / `setHeader()` - Get/set header information
- `getBody()` / `setBody()` - Get/set message body
- `toByteString()` - Convert to string format

### SIPParser

SIP message parser.

- `parse(String)` - Parse SIP message string
- `parse(byte[])` - Parse SIP message byte array

## Development

### Run Tests

```bash
mvn test
```

### Package

```bash
mvn package
```

## License

See the [LICENSE](LICENSE) file for details.

## Contributing

Issues and Pull Requests are welcome!

## Notes

1. This library implements core SIP protocol functionality but may not include all SIP extension features
2. Please test thoroughly before using in production
3. It is recommended to extend functionality according to actual needs, such as SDP parsing, authentication, etc.

