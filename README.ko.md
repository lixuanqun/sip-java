# SIP Java 프로토콜 스택

Java 17과 Netty를 기반으로 구현된 SIP(Session Initiation Protocol) 프로토콜 스택 라이브러리입니다.

**다른 언어 / Other Languages:**
- [中文](README.md) | [English](README.en.md) | [日本語](README.ja.md) | [हिंदी](README.hi.md)

## 기능

- ✅ 완전한 SIP 메시지 파싱 및 구성
- ✅ Netty 기반 고성능 전송 계층(UDP/TCP)
- ✅ SIP 트랜잭션 관리
- ✅ 사용자 에이전트(UA) 기능
- ✅ 일반적인 SIP 메서드 지원: INVITE, REGISTER, BYE, ACK, CANCEL
- ✅ 비동기 논블로킹 API
- ✅ 완전한 예제 코드

## 기술 스택

- **Java 17**
- **Netty 4.1.104**
- **SLF4J** (로깅)

## 프로젝트 구조

```
src/main/java/com/sip/
├── core/              # 핵심 SIP 메시지 모델
│   ├── SIPMessage.java
│   ├── SIPRequest.java
│   ├── SIPResponse.java
│   └── SIPHeader.java
├── parser/            # SIP 메시지 파서
│   └── SIPParser.java
├── transport/         # Netty 기반 전송 계층
│   ├── SIPTransport.java
│   ├── SIPUDPHandler.java
│   └── SIPTCPHandler.java
├── transaction/       # 트랜잭션 관리
│   ├── SIPTransaction.java
│   └── SIPTransactionManager.java
├── ua/                # 사용자 에이전트
│   └── SIPUserAgent.java
└── example/           # 기본 예제 코드
    ├── SIPClientExample.java
    └── SIPServerExample.java
examples/              # 완전한 예제 디렉토리
├── README.md          # 예제 문서
├── run-example.sh     # Linux/Mac 실행 스크립트
├── run-example.bat    # Windows 실행 스크립트
└── src/main/java/com/sip/examples/
    ├── BasicExample.java
    ├── RegisterExample.java
    ├── CallExample.java
    ├── CustomMessageExample.java
    ├── MultiClientExample.java
    └── ProxyExample.java
```

## 빠른 시작

### 1. 프로젝트 빌드

```bash
mvn clean compile
```

### 2. 예제 실행

#### 기본 예제 (src/main/java/com/sip/example/)

```bash
# SIP 서버 예제
mvn exec:java -Dexec.mainClass="com.sip.example.SIPServerExample"

# SIP 클라이언트 예제
mvn exec:java -Dexec.mainClass="com.sip.example.SIPClientExample"
```

#### 완전한 예제 (examples/ 디렉토리)

`examples/` 디렉토리에는 더 자세한 예제 코드가 포함되어 있습니다:

- **BasicExample** - 기본 사용 예제
- **RegisterExample** - SIP 등록 예제
- **CallExample** - 완전한 SIP 호출 흐름 예제
- **CustomMessageExample** - 사용자 정의 메시지 처리 예제
- **MultiClientExample** - 다중 클라이언트 서버 예제
- **ProxyExample** - SIP 프록시 서버 예제

예제 실행:

```bash
# Linux/Mac
cd examples
./run-example.sh BasicExample

# Windows
cd examples
run-example.bat BasicExample

# 또는 Maven 사용
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

더 자세한 예제 문서는 [examples/README.md](examples/README.md)를 참조하세요.

## 사용 가이드

### SIP 사용자 에이전트 생성

```java
// 사용자 에이전트를 생성하고 로컬 주소와 포트에 바인딩
SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);

// 사용자 에이전트 시작
ua.start().thenRun(() -> {
    System.out.println("SIP UA가 시작되었습니다");
});
```

### SIP 요청 보내기

```java
// REGISTER 요청 보내기
String registrarUri = "sip:registrar.example.com";
String fromUri = "sip:alice@example.com";
String contactUri = "sip:alice@127.0.0.1:5060";

CompletableFuture<SIPResponse> future = ua.sendRegister(
    registrarUri, fromUri, contactUri, 3600);

future.thenAccept(response -> {
    System.out.println("응답: " + response.getStatusCode() + " " + response.getReasonPhrase());
});
```

### 수신된 메시지 처리

```java
ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
    @Override
    public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        System.out.println("요청 수신: " + request.getMethod());
        
        // 응답 보내기
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = new SIPResponse(200, "OK");
            // 필요한 헤더 설정...
            ua.sendResponse(response, remoteAddress, transport);
        }
    }
    
    @Override
    public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        System.out.println("응답 수신: " + response.getStatusCode());
    }
});
```

### SIP 메시지 수동 구성

```java
// SIP 요청 생성
SIPRequest request = new SIPRequest("INVITE", "sip:bob@example.com");
request.setHeader("From", "sip:alice@example.com");
request.setHeader("To", "sip:bob@example.com");
request.setHeader("Call-ID", "call-id-123");
request.setHeader("CSeq", "1 INVITE");
request.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5060;branch=z9hG4bK123");
request.setHeader("Max-Forwards", "70");
request.setHeader("Content-Length", "0");

// SIP 메시지 파싱
String messageStr = request.toByteString();
SIPMessage parsed = SIPParser.parse(messageStr);
```

## API 문서

### SIPUserAgent

고급 SIP 작업 인터페이스를 제공하는 주요 사용자 에이전트 클래스입니다.

#### 주요 메서드

- `start()` - 사용자 에이전트 시작
- `stop()` - 사용자 에이전트 중지
- `sendInvite()` - INVITE 요청 보내기
- `sendRegister()` - REGISTER 요청 보내기
- `sendBye()` - BYE 요청 보내기
- `sendAck()` - ACK 요청 보내기
- `sendCancel()` - CANCEL 요청 보내기
- `sendResponse()` - 응답 메시지 보내기
- `setMessageListener()` - 메시지 리스너 설정

### SIPMessage / SIPRequest / SIPResponse

SIP 메시지 모델 클래스입니다.

- `getHeader()` / `setHeader()` - 헤더 정보 가져오기/설정
- `getBody()` / `setBody()` - 메시지 본문 가져오기/설정
- `toByteString()` - 문자열 형식으로 변환

### SIPParser

SIP 메시지 파서입니다.

- `parse(String)` - SIP 메시지 문자열 파싱
- `parse(byte[])` - SIP 메시지 바이트 배열 파싱

## 개발

### 테스트 실행

```bash
mvn test
```

### 패키징

```bash
mvn package
```

## 라이선스

자세한 내용은 [LICENSE](LICENSE) 파일을 참조하세요.

## 기여

Issue와 Pull Request를 환영합니다!

## 주의사항

1. 이 라이브러리는 SIP 프로토콜의 핵심 기능을 구현하지만 모든 SIP 확장 기능을 포함하지는 않을 수 있습니다
2. 프로덕션 환경에서 사용하기 전에 충분히 테스트하세요
3. SDP 파싱, 인증 등 실제 요구사항에 따라 기능을 확장하는 것이 좋습니다

