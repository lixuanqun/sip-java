# SIP Netty Spring Boot

Java 17+, Netty, Spring Boot 기반의 고성능 SIP 프로토콜 스택 구현체입니다.

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

**🌍 언어**: [English](README.en.md) | [日本語](README.ja.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | **한국어** | [हिन्दी](README.hi.md) | [简体中文](README.md)

---

## 특징

- **고성능**: Netty 4.x 논블로킹 I/O 기반, **초당 10,000+ 요청** 처리
- **저지연**: 평균 처리 지연 **< 1ms**
- **멀티 프로토콜 지원**: UDP, TCP, WebSocket 전송
- **Spring Boot 통합**: 자동 설정, 설정 속성, 이벤트 기반
- **JDK 17+**: 현대적인 Java 기능 활용
- **사용 편의성**: 어노테이션 기반 핸들러, 플루언트 빌더 API
- **완전한 SIP 지원**: INVITE, REGISTER, BYE, ACK, CANCEL, OPTIONS, MESSAGE 등

## 성능 지표

| 지표 | 값 | 비고 |
|------|-----|------|
| 처리량 | **~10,000+ req/s** | 다중 클라이언트 동시 접속 |
| 단일 요청 지연 | **< 1ms** | OPTIONS 요청 |
| P99 지연 | **< 10ms** | 고부하 상황 |
| 동시 연결 | **10,000+** | TCP/WebSocket |

> 자세한 성능 데이터는 [벤치마크 보고서](docs/BENCHMARK.md)를 참조하세요.

## 문서

| 문서 | 설명 |
|------|------|
| [통합 가이드](docs/INTEGRATION_GUIDE.md) | 사용 설명서, API 레퍼런스, 모범 사례 |
| [개발 가이드](docs/DEVELOPMENT_GUIDE.md) | 아키텍처, 확장 개발, 고급 주제 |
| [벤치마크 보고서](docs/BENCHMARK.md) | 성능 테스트 결과, 최적화 권장 사항 |
| [SIPp 테스트 가이드](test/sipp/README.md) | 자동화 테스트 시나리오 및 사용법 |

## 빠른 시작

### 1. 의존성 추가

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. SIP 서버 활성화

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. 설정 (application.yml)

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

### 4. SIP 메시지 처리

#### 방법 1: Spring 이벤트 리스너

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

#### 방법 2: 어노테이션 기반 핸들러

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

## SIP 클라이언트 사용

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    sipClient.start().join();
    
    // REGISTER 전송
    SIPResponse response = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    ).get();
    
    // INVITE 전송
    sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody)
        .thenAccept(resp -> {
            if (resp.isSuccess()) {
                System.out.println("통화 연결 성공!");
            }
        });
}
```

## 빌더 API

```java
// 요청 생성
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .sdp(sdpBody)
    .build();

// 응답 생성
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// URI 파싱
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
```

## 설정 속성

| 속성 | 설명 | 기본값 |
|------|------|--------|
| `sip.server.enabled` | SIP 서버 활성화 | `true` |
| `sip.server.host` | 바인드 주소 | `0.0.0.0` |
| `sip.server.udp-port` | UDP 포트 | `5060` |
| `sip.server.tcp-port` | TCP 포트 | `5060` |
| `sip.server.ws-port` | WebSocket 포트 | `5066` |
| `sip.transport.udp-enabled` | UDP 활성화 | `true` |
| `sip.transport.tcp-enabled` | TCP 활성화 | `true` |
| `sip.transport.ws-enabled` | WebSocket 활성화 | `false` |

## 빌드 및 테스트

```bash
# 컴파일
mvn compile

# 테스트
mvn test

# 패키지
mvn package

# 서버 실행
mvn spring-boot:run
```

## 요구 사항

- JDK 17 이상
- Maven 3.6+
- Spring Boot 3.2+

## 프로젝트 상태

- ✅ 핵심 프로토콜 스택 구현
- ✅ Spring Boot 자동 설정
- ✅ UDP/TCP/WebSocket 전송
- ✅ 이벤트 기반 메시지 처리
- ✅ 통합 및 성능 테스트
- 🚧 TLS 지원 (진행 중)
- 🚧 SIP 인증 (진행 중)

## 라이선스

MIT License
