# SIP Netty Spring Boot

Java 17+、Netty、Spring Boot をベースにした高性能 SIP プロトコルスタック実装。

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Java Version](https://img.shields.io/badge/Java-17%2B-blue)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2%2B-green)]()
[![License](https://img.shields.io/badge/License-MIT-yellow)]()

**🌍 言語**: [English](README.en.md) | **日本語** | [Français](README.fr.md) | [Deutsch](README.de.md) | [한국어](README.ko.md) | [हिन्दी](README.hi.md) | [简体中文](README.md)

---

## 特徴

- **高性能**: Netty 4.x ノンブロッキング I/O ベース、**10,000+ リクエスト/秒** のスループット
- **低レイテンシ**: 平均処理遅延 **< 1ms**
- **マルチプロトコル対応**: UDP、TCP、WebSocket トランスポート
- **Spring Boot 統合**: 自動設定、設定プロパティ、イベント駆動
- **JDK 17+**: モダン Java 機能を活用
- **使いやすさ**: アノテーション駆動ハンドラー、フルーエントビルダー API
- **完全な SIP サポート**: INVITE、REGISTER、BYE、ACK、CANCEL、OPTIONS、MESSAGE など

## パフォーマンス指標

| 指標 | 値 | 備考 |
|------|-----|------|
| スループット | **~10,000+ req/s** | マルチクライアント並列 |
| 単一リクエスト遅延 | **< 1ms** | OPTIONS リクエスト |
| P99 レイテンシ | **< 10ms** | 高負荷時 |
| 同時接続数 | **10,000+** | TCP/WebSocket |

> 詳細なパフォーマンスデータは [ベンチマークレポート](docs/BENCHMARK.md) を参照してください。

## ドキュメント

| ドキュメント | 説明 |
|-------------|------|
| [統合ガイド](docs/INTEGRATION_GUIDE.md) | 使用方法、API リファレンス、ベストプラクティス |
| [開発ガイド](docs/DEVELOPMENT_GUIDE.md) | アーキテクチャ、拡張開発、高度なトピック |
| [ベンチマークレポート](docs/BENCHMARK.md) | パフォーマンステスト結果、最適化の推奨事項 |
| [SIPp テストガイド](test/sipp/README.md) | 自動化テストシナリオと使用方法 |

## クイックスタート

### 1. 依存関係の追加

```xml
<dependency>
    <groupId>com.sip</groupId>
    <artifactId>sip-netty-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. SIP サーバーの有効化

```java
@SpringBootApplication
@EnableSipServer
public class MyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyApplication.class, args);
    }
}
```

### 3. 設定 (application.yml)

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

### 4. SIP メッセージの処理

#### 方法 1: Spring イベントリスナー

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

#### 方法 2: アノテーション駆動ハンドラー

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

## SIP クライアントの使用

```java
@Autowired
private SipClient sipClient;

public void makeCall() {
    sipClient.start().join();
    
    // REGISTER 送信
    SIPResponse response = sipClient.sendRegister(
        "sip:registrar.example.com",
        "sip:user@example.com",
        3600
    ).get();
    
    // INVITE 送信
    sipClient.sendInvite("sip:callee@example.com", "sip:caller@example.com", sdpBody)
        .thenAccept(resp -> {
            if (resp.isSuccess()) {
                System.out.println("通話接続成功！");
            }
        });
}
```

## ビルダー API

```java
// リクエスト構築
SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
    .from("sip:alice@atlanta.com")
    .to("sip:bob@biloxi.com")
    .via("192.168.1.1", 5060)
    .sdp(sdpBody)
    .build();

// レスポンス構築
SIPResponse response = SipResponseBuilder.from(request)
    .ok()
    .contact("<sip:server@example.com>")
    .build();

// URI 解析
SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
```

## 設定プロパティ

| プロパティ | 説明 | デフォルト値 |
|-----------|------|-------------|
| `sip.server.enabled` | SIP サーバーを有効化 | `true` |
| `sip.server.host` | バインドアドレス | `0.0.0.0` |
| `sip.server.udp-port` | UDP ポート | `5060` |
| `sip.server.tcp-port` | TCP ポート | `5060` |
| `sip.server.ws-port` | WebSocket ポート | `5066` |
| `sip.transport.udp-enabled` | UDP を有効化 | `true` |
| `sip.transport.tcp-enabled` | TCP を有効化 | `true` |
| `sip.transport.ws-enabled` | WebSocket を有効化 | `false` |

## ビルドとテスト

```bash
# コンパイル
mvn compile

# テスト
mvn test

# パッケージ
mvn package

# サーバー起動
mvn spring-boot:run
```

## 要件

- JDK 17 以上
- Maven 3.6+
- Spring Boot 3.2+

## プロジェクト状態

- ✅ コアプロトコルスタック実装
- ✅ Spring Boot 自動設定
- ✅ UDP/TCP/WebSocket トランスポート
- ✅ イベント駆動メッセージ処理
- ✅ 統合テストとパフォーマンステスト
- 🚧 TLS サポート（開発中）
- 🚧 SIP 認証（開発中）

## ライセンス

MIT License
