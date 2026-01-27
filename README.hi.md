# SIP Netty Spring Boot

Java 17+, Netty और Spring Boot पर आधारित उच्च-प्रदर्शन SIP प्रोटोकॉल स्टैक कार्यान्वयन।

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

**🌍 भाषाएं**: [English](README.en.md) | [日本語](README.ja.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [한국어](README.ko.md) | [简体中文](README.md) | **हिन्दी**

---

## विशेषताएं

- **उच्च प्रदर्शन**: Netty 4.x नॉन-ब्लॉकिंग I/O पर आधारित, **10,000+ अनुरोध/सेकंड** प्राप्त
- **कम विलंबता**: औसत प्रोसेसिंग विलंबता **< 1ms**
- **मल्टी-प्रोटोकॉल सपोर्ट**: UDP, TCP, WebSocket ट्रांसपोर्ट
- **Spring Boot एकीकरण**: ऑटो-कॉन्फ़िगरेशन, कॉन्फ़िगरेशन प्रॉपर्टीज़, इवेंट-ड्रिवन
- **JDK 17+**: आधुनिक Java सुविधाओं का उपयोग
- **उपयोग में आसान**: एनोटेशन-ड्रिवन हैंडलर, फ्लुएंट बिल्डर API
- **पूर्ण SIP सपोर्ट**: INVITE, REGISTER, BYE, ACK, CANCEL, OPTIONS, MESSAGE और अधिक

## प्रदर्शन मेट्रिक्स

| मेट्रिक | मान | नोट्स |
|---------|------|-------|
| थ्रूपुट | **~10,000+ req/s** | मल्टी-क्लाइंट समवर्ती |
| सिंगल रिक्वेस्ट लेटेंसी | **< 1ms** | OPTIONS रिक्वेस्ट |
| P99 लेटेंसी | **< 10ms** | उच्च लोड के तहत |
| समवर्ती कनेक्शन | **10,000+** | TCP/WebSocket |

> विस्तृत प्रदर्शन डेटा के लिए [बेंचमार्क रिपोर्ट](docs/BENCHMARK.md) देखें।

## दस्तावेज़ीकरण

| दस्तावेज़ | विवरण |
|----------|--------|
| [एकीकरण गाइड](docs/INTEGRATION_GUIDE.md) | उपयोग दस्तावेज़ीकरण, API संदर्भ, सर्वोत्तम प्रथाएं |
| [विकास गाइड](docs/DEVELOPMENT_GUIDE.md) | आर्किटेक्चर, एक्सटेंशन विकास, उन्नत विषय |
| [बेंचमार्क रिपोर्ट](docs/BENCHMARK.md) | प्रदर्शन परीक्षण परिणाम, अनुकूलन अनुशंसाएं |
| [SIPp टेस्ट गाइड](test/sipp/README.md) | स्वचालित परीक्षण परिदृश्य और उपयोग |

## त्वरित प्रारंभ

### 1. डिपेंडेंसी जोड़ें

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. SIP सर्वर सक्षम करें

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. कॉन्फ़िगरेशन (application.yml)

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

### 4. SIP संदेशों को संभालें

#### विकल्प 1: Spring इवेंट लिसनर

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

#### विकल्प 2: एनोटेशन-ड्रिवन हैंडलर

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

## SIP क्लाइंट का उपयोग

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    sipClient.start().join();
    
    // REGISTER भेजें
    SIPResponse response = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    ).get();
    
    // INVITE भेजें
    sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody)
        .thenAccept(resp -> {
            if (resp.isSuccess()) {
                System.out.println("कॉल कनेक्ट हुआ!");
            }
        });
}
```

## बिल्डर API

```java
// रिक्वेस्ट बिल्डिंग
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .sdp(sdpBody)
    .build();

// रिस्पॉन्स बिल्डिंग
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// URI पार्सिंग
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
```

## कॉन्फ़िगरेशन प्रॉपर्टीज़

| प्रॉपर्टी | विवरण | डिफ़ॉल्ट |
|----------|--------|---------|
| `sip.server.enabled` | SIP सर्वर सक्षम करें | `true` |
| `sip.server.host` | बाइंड एड्रेस | `0.0.0.0` |
| `sip.server.udp-port` | UDP पोर्ट | `5060` |
| `sip.server.tcp-port` | TCP पोर्ट | `5060` |
| `sip.server.ws-port` | WebSocket पोर्ट | `5066` |
| `sip.transport.udp-enabled` | UDP सक्षम करें | `true` |
| `sip.transport.tcp-enabled` | TCP सक्षम करें | `true` |
| `sip.transport.ws-enabled` | WebSocket सक्षम करें | `false` |

## बिल्ड और टेस्ट

```bash
# कंपाइल
mvn compile

# टेस्ट
mvn test

# पैकेज
mvn package

# सर्वर चलाएं
mvn spring-boot:run
```

## आवश्यकताएं

- JDK 17 या उच्चतर
- Maven 3.6+
- Spring Boot 3.2+

## प्रोजेक्ट स्थिति

- ✅ कोर प्रोटोकॉल स्टैक कार्यान्वयन
- ✅ Spring Boot ऑटो-कॉन्फ़िगरेशन
- ✅ UDP/TCP/WebSocket ट्रांसपोर्ट
- ✅ इवेंट-ड्रिवन मैसेज हैंडलिंग
- ✅ एकीकरण और प्रदर्शन परीक्षण
- 🚧 TLS सपोर्ट (प्रगति में)
- 🚧 SIP प्रमाणीकरण (प्रगति में)

## लाइसेंस

MIT License
