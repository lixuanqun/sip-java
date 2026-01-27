# SIP Netty Spring Boot

A high-performance SIP protocol stack implementation based on Java 17+, Netty, and Spring Boot.

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

**🌍 Languages**: **English** | [日本語](README.ja.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [한국어](README.ko.md) | [हिन्दी](README.hi.md) | [简体中文](README.md)

---

## Features

- **High Performance**: Built on Netty 4.x non-blocking I/O, achieving **10,000+ requests/second**
- **Low Latency**: Average processing latency **< 1ms**
- **Multi-Protocol Support**: UDP, TCP, WebSocket transports
- **Spring Boot Integration**: Auto-configuration, configuration properties, event-driven
- **JDK 17+**: Leveraging modern Java features
- **Easy to Use**: Annotation-driven handlers, fluent builder API
- **Full SIP Support**: INVITE, REGISTER, BYE, ACK, CANCEL, OPTIONS, MESSAGE, and more

## Performance Metrics

| Metric | Value | Notes |
|--------|-------|-------|
| Throughput | **~10,000+ req/s** | Multi-client concurrent |
| Single Request Latency | **< 1ms** | OPTIONS request |
| P99 Latency | **< 10ms** | Under high load |
| Concurrent Connections | **10,000+** | TCP/WebSocket |

> See [Benchmark Report](docs/BENCHMARK.md) for detailed performance data.

## Documentation

| Document | Description |
|----------|-------------|
| [Integration Guide](docs/INTEGRATION_GUIDE.md) | Usage documentation, API reference, best practices |
| [Development Guide](docs/DEVELOPMENT_GUIDE.md) | Architecture, extension development, advanced topics |
| [Benchmark Report](docs/BENCHMARK.md) | Performance test results, optimization recommendations |
| [SIPp Test Guide](test/sipp/README.md) | Automated test scenarios and usage |

## Quick Start

### 1. Add Dependency

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. Enable SIP Server

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. Configuration (application.yml)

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

### 4. Handle SIP Messages

#### Option 1: Spring Event Listeners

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
            SIPResponse response = SipResponseBuilder.from(request)
                .ok()
                .build();
            sipServer.send(response, remoteAddress, transport);
        }
    }
}
```

#### Option 2: Annotation-Driven Handlers

```java
@SipHandler
public class MySipHandler {
    
    @Autowired
    private SipServer sipServer;
    
    @SipMethod("INVITE")
    public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(SipResponseBuilder.from(request).trying().build(), remoteAddress, transport);
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
    
    @SipMethod("REGISTER")
    public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        sipServer.send(SipResponseBuilder.from(request).ok().build(), remoteAddress, transport);
    }
}
```

## Using the SIP Client

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    sipClient.start().join();
    
    // Send REGISTER
    SIPResponse response = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    ).get();
    
    // Send INVITE
    sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody)
        .thenAccept(resp -> {
            if (resp.isSuccess()) {
                System.out.println("Call connected!");
            }
        });
}
```

## Builder API

```java
// Request building
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .sdp(sdpBody)
    .build();

// Response building
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// URI parsing
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
```

## Configuration Properties

| Property | Description | Default |
|----------|-------------|---------|
| `sip.server.enabled` | Enable SIP server | `true` |
| `sip.server.host` | Bind address | `0.0.0.0` |
| `sip.server.udp-port` | UDP port | `5060` |
| `sip.server.tcp-port` | TCP port | `5060` |
| `sip.server.ws-port` | WebSocket port | `5066` |
| `sip.transport.udp-enabled` | Enable UDP | `true` |
| `sip.transport.tcp-enabled` | Enable TCP | `true` |
| `sip.transport.ws-enabled` | Enable WebSocket | `false` |

## Build & Test

```bash
# Compile
mvn compile

# Test
mvn test

# Package
mvn package

# Run server
mvn spring-boot:run
```

## Requirements

- JDK 17 or higher
- Maven 3.6+
- Spring Boot 3.2+

## Project Status

- ✅ Core protocol stack implementation
- ✅ Spring Boot auto-configuration
- ✅ UDP/TCP/WebSocket transports
- ✅ Event-driven message handling
- ✅ Integration and performance tests
- 🚧 TLS support (in progress)
- 🚧 SIP authentication (in progress)

## License

MIT License
