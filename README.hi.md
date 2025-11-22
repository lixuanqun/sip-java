# SIP Java प्रोटोकॉल स्टैक

Java 17 और Netty पर आधारित SIP (Session Initiation Protocol) प्रोटोकॉल स्टैक लाइब्रेरी।

**अन्य भाषाएँ / Other Languages:**
- [中文](README.md) | [English](README.en.md) | [日本語](README.ja.md) | [한국어](README.ko.md)

## सुविधाएँ

- ✅ पूर्ण SIP संदेश पार्सिंग और निर्माण
- ✅ Netty आधारित उच्च-प्रदर्शन परिवहन परत (UDP/TCP)
- ✅ SIP लेनदेन प्रबंधन
- ✅ उपयोगकर्ता एजेंट (UA) कार्यक्षमता
- ✅ सामान्य SIP विधियों का समर्थन: INVITE, REGISTER, BYE, ACK, CANCEL
- ✅ अतुल्यकालिक गैर-अवरुद्ध API
- ✅ पूर्ण उदाहरण कोड

## प्रौद्योगिकी स्टैक

- **Java 17**
- **Netty 4.1.104**
- **SLF4J** (लॉगिंग)

## परियोजना संरचना

```
src/main/java/com/sip/
├── core/              # कोर SIP संदेश मॉडल
│   ├── SIPMessage.java
│   ├── SIPRequest.java
│   ├── SIPResponse.java
│   └── SIPHeader.java
├── parser/            # SIP संदेश पार्सर
│   └── SIPParser.java
├── transport/         # Netty आधारित परिवहन परत
│   ├── SIPTransport.java
│   ├── SIPUDPHandler.java
│   └── SIPTCPHandler.java
├── transaction/       # लेनदेन प्रबंधन
│   ├── SIPTransaction.java
│   └── SIPTransactionManager.java
├── ua/                # उपयोगकर्ता एजेंट
│   └── SIPUserAgent.java
└── example/           # बुनियादी उदाहरण कोड
    ├── SIPClientExample.java
    └── SIPServerExample.java
examples/              # पूर्ण उदाहरण निर्देशिका
├── README.md          # उदाहरण दस्तावेज़
├── run-example.sh     # Linux/Mac चलाने की स्क्रिप्ट
├── run-example.bat    # Windows चलाने की स्क्रिप्ट
└── src/main/java/com/sip/examples/
    ├── BasicExample.java
    ├── RegisterExample.java
    ├── CallExample.java
    ├── CustomMessageExample.java
    ├── MultiClientExample.java
    └── ProxyExample.java
```

## त्वरित प्रारंभ

### 1. परियोजना बनाएँ

```bash
mvn clean compile
```

### 2. उदाहरण चलाएँ

#### बुनियादी उदाहरण (src/main/java/com/sip/example/)

```bash
# SIP सर्वर उदाहरण
mvn exec:java -Dexec.mainClass="com.sip.example.SIPServerExample"

# SIP क्लाइंट उदाहरण
mvn exec:java -Dexec.mainClass="com.sip.example.SIPClientExample"
```

#### पूर्ण उदाहरण (examples/ निर्देशिका)

`examples/` निर्देशिका में अधिक विस्तृत उदाहरण कोड शामिल है:

- **BasicExample** - बुनियादी उपयोग उदाहरण
- **RegisterExample** - SIP पंजीकरण उदाहरण
- **CallExample** - पूर्ण SIP कॉल प्रवाह उदाहरण
- **CustomMessageExample** - कस्टम संदेश हैंडलिंग उदाहरण
- **MultiClientExample** - बहु-क्लाइंट सर्वर उदाहरण
- **ProxyExample** - SIP प्रॉक्सी सर्वर उदाहरण

उदाहरण चलाएँ:

```bash
# Linux/Mac
cd examples
./run-example.sh BasicExample

# Windows
cd examples
run-example.bat BasicExample

# या Maven का उपयोग करें
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

अधिक उदाहरण दस्तावेज़ीकरण के लिए, [examples/README.md](examples/README.md) देखें।

## उपयोग गाइड

### SIP उपयोगकर्ता एजेंट बनाएँ

```java
// उपयोगकर्ता एजेंट बनाएँ, स्थानीय पता और पोर्ट पर बाइंड करें
SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);

// उपयोगकर्ता एजेंट शुरू करें
ua.start().thenRun(() -> {
    System.out.println("SIP UA शुरू हो गया");
});
```

### SIP अनुरोध भेजें

```java
// REGISTER अनुरोध भेजें
String registrarUri = "sip:registrar.example.com";
String fromUri = "sip:alice@example.com";
String contactUri = "sip:alice@127.0.0.1:5060";

CompletableFuture<SIPResponse> future = ua.sendRegister(
    registrarUri, fromUri, contactUri, 3600);

future.thenAccept(response -> {
    System.out.println("प्रतिक्रिया: " + response.getStatusCode() + " " + response.getReasonPhrase());
});
```

### प्राप्त संदेशों को संभालें

```java
ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
    @Override
    public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        System.out.println("अनुरोध प्राप्त: " + request.getMethod());
        
        // प्रतिक्रिया भेजें
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = new SIPResponse(200, "OK");
            // आवश्यक हेडर सेट करें...
            ua.sendResponse(response, remoteAddress, transport);
        }
    }
    
    @Override
    public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        System.out.println("प्रतिक्रिया प्राप्त: " + response.getStatusCode());
    }
});
```

### SIP संदेश मैन्युअल रूप से बनाएँ

```java
// SIP अनुरोध बनाएँ
SIPRequest request = new SIPRequest("INVITE", "sip:bob@example.com");
request.setHeader("From", "sip:alice@example.com");
request.setHeader("To", "sip:bob@example.com");
request.setHeader("Call-ID", "call-id-123");
request.setHeader("CSeq", "1 INVITE");
request.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5060;branch=z9hG4bK123");
request.setHeader("Max-Forwards", "70");
request.setHeader("Content-Length", "0");

// SIP संदेश पार्स करें
String messageStr = request.toByteString();
SIPMessage parsed = SIPParser.parse(messageStr);
```

## API दस्तावेज़

### SIPUserAgent

उच्च-स्तरीय SIP संचालन इंटरफेस प्रदान करने वाला मुख्य उपयोगकर्ता एजेंट वर्ग।

#### मुख्य विधियाँ

- `start()` - उपयोगकर्ता एजेंट शुरू करें
- `stop()` - उपयोगकर्ता एजेंट रोकें
- `sendInvite()` - INVITE अनुरोध भेजें
- `sendRegister()` - REGISTER अनुरोध भेजें
- `sendBye()` - BYE अनुरोध भेजें
- `sendAck()` - ACK अनुरोध भेजें
- `sendCancel()` - CANCEL अनुरोध भेजें
- `sendResponse()` - प्रतिक्रिया संदेश भेजें
- `setMessageListener()` - संदेश लिसनर सेट करें

### SIPMessage / SIPRequest / SIPResponse

SIP संदेश मॉडल वर्ग।

- `getHeader()` / `setHeader()` - हेडर जानकारी प्राप्त/सेट करें
- `getBody()` / `setBody()` - संदेश बॉडी प्राप्त/सेट करें
- `toByteString()` - स्ट्रिंग प्रारूप में कनवर्ट करें

### SIPParser

SIP संदेश पार्सर।

- `parse(String)` - SIP संदेश स्ट्रिंग पार्स करें
- `parse(byte[])` - SIP संदेश बाइट सरणी पार्स करें

## विकास

### परीक्षण चलाएँ

```bash
mvn test
```

### पैकेज

```bash
mvn package
```

## लाइसेंस

विवरण के लिए [LICENSE](LICENSE) फ़ाइल देखें।

## योगदान

Issue और Pull Request का स्वागत है!

## नोट्स

1. यह लाइब्रेरी SIP प्रोटोकॉल की मुख्य कार्यक्षमता को लागू करती है लेकिन सभी SIP एक्सटेंशन सुविधाओं को शामिल नहीं कर सकती है
2. उत्पादन वातावरण में उपयोग करने से पहले कृपया पर्याप्त रूप से परीक्षण करें
3. SDP पार्सिंग, प्रमाणीकरण आदि जैसी वास्तविक आवश्यकताओं के अनुसार कार्यक्षमता का विस्तार करने की सिफारिश की जाती है

