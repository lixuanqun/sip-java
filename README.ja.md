# SIP Java プロトコルスタック

Java 17 と Netty をベースに実装された SIP（Session Initiation Protocol）プロトコルスタックライブラリ。

**他の言語 / Other Languages:**
- [中文](README.md) | [English](README.en.md) | [한국어](README.ko.md) | [हिंदी](README.hi.md)

## 機能

- ✅ 完全な SIP メッセージの解析と構築
- ✅ Netty ベースの高性能トランスポート層（UDP/TCP）
- ✅ SIP トランザクション管理
- ✅ ユーザーエージェント（UA）機能
- ✅ 一般的な SIP メソッドのサポート：INVITE、REGISTER、BYE、ACK、CANCEL
- ✅ 非同期ノンブロッキング API
- ✅ 完全なサンプルコード

## 技術スタック

- **Java 17**
- **Netty 4.1.104**
- **SLF4J**（ログ）

## プロジェクト構造

```
src/main/java/com/sip/
├── core/              # コア SIP メッセージモデル
│   ├── SIPMessage.java
│   ├── SIPRequest.java
│   ├── SIPResponse.java
│   └── SIPHeader.java
├── parser/            # SIP メッセージパーサー
│   └── SIPParser.java
├── transport/         # Netty ベースのトランスポート層
│   ├── SIPTransport.java
│   ├── SIPUDPHandler.java
│   └── SIPTCPHandler.java
├── transaction/       # トランザクション管理
│   ├── SIPTransaction.java
│   └── SIPTransactionManager.java
├── ua/                # ユーザーエージェント
│   └── SIPUserAgent.java
└── example/           # 基本サンプルコード
    ├── SIPClientExample.java
    └── SIPServerExample.java
examples/              # 完全なサンプルディレクトリ
├── README.md          # サンプルドキュメント
├── run-example.sh     # Linux/Mac 実行スクリプト
├── run-example.bat    # Windows 実行スクリプト
└── src/main/java/com/sip/examples/
    ├── BasicExample.java
    ├── RegisterExample.java
    ├── CallExample.java
    ├── CustomMessageExample.java
    ├── MultiClientExample.java
    └── ProxyExample.java
```

## クイックスタート

### 1. プロジェクトのビルド

```bash
mvn clean compile
```

### 2. サンプルの実行

#### 基本サンプル（src/main/java/com/sip/example/）

```bash
# SIP サーバーサンプル
mvn exec:java -Dexec.mainClass="com.sip.example.SIPServerExample"

# SIP クライアントサンプル
mvn exec:java -Dexec.mainClass="com.sip.example.SIPClientExample"
```

#### 完全なサンプル（examples/ ディレクトリ）

`examples/` ディレクトリには、より詳細なサンプルコードが含まれています：

- **BasicExample** - 基本使用サンプル
- **RegisterExample** - SIP 登録サンプル
- **CallExample** - 完全な SIP コールフローのサンプル
- **CustomMessageExample** - カスタムメッセージ処理サンプル
- **MultiClientExample** - マルチクライアントサーバーサンプル
- **ProxyExample** - SIP プロキシサーバーサンプル

サンプルの実行：

```bash
# Linux/Mac
cd examples
./run-example.sh BasicExample

# Windows
cd examples
run-example.bat BasicExample

# または Maven を使用
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

より詳細なサンプルドキュメントについては、[examples/README.md](examples/README.md) を参照してください。

## 使用ガイド

### SIP ユーザーエージェントの作成

```java
// ユーザーエージェントを作成し、ローカルアドレスとポートにバインド
SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);

// ユーザーエージェントを起動
ua.start().thenRun(() -> {
    System.out.println("SIP UA が起動しました");
});
```

### SIP リクエストの送信

```java
// REGISTER リクエストを送信
String registrarUri = "sip:registrar.example.com";
String fromUri = "sip:alice@example.com";
String contactUri = "sip:alice@127.0.0.1:5060";

CompletableFuture<SIPResponse> future = ua.sendRegister(
    registrarUri, fromUri, contactUri, 3600);

future.thenAccept(response -> {
    System.out.println("レスポンス: " + response.getStatusCode() + " " + response.getReasonPhrase());
});
```

### 受信メッセージの処理

```java
ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
    @Override
    public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        System.out.println("リクエストを受信: " + request.getMethod());
        
        // レスポンスを送信
        if ("INVITE".equals(request.getMethod())) {
            SIPResponse response = new SIPResponse(200, "OK");
            // 必要なヘッダーを設定...
            ua.sendResponse(response, remoteAddress, transport);
        }
    }
    
    @Override
    public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        System.out.println("レスポンスを受信: " + response.getStatusCode());
    }
});
```

### SIP メッセージの手動構築

```java
// SIP リクエストを作成
SIPRequest request = new SIPRequest("INVITE", "sip:bob@example.com");
request.setHeader("From", "sip:alice@example.com");
request.setHeader("To", "sip:bob@example.com");
request.setHeader("Call-ID", "call-id-123");
request.setHeader("CSeq", "1 INVITE");
request.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5060;branch=z9hG4bK123");
request.setHeader("Max-Forwards", "70");
request.setHeader("Content-Length", "0");

// SIP メッセージを解析
String messageStr = request.toByteString();
SIPMessage parsed = SIPParser.parse(messageStr);
```

## API ドキュメント

### SIPUserAgent

高レベルな SIP 操作インターフェースを提供するメインユーザーエージェントクラス。

#### 主要メソッド

- `start()` - ユーザーエージェントを起動
- `stop()` - ユーザーエージェントを停止
- `sendInvite()` - INVITE リクエストを送信
- `sendRegister()` - REGISTER リクエストを送信
- `sendBye()` - BYE リクエストを送信
- `sendAck()` - ACK リクエストを送信
- `sendCancel()` - CANCEL リクエストを送信
- `sendResponse()` - レスポンスメッセージを送信
- `setMessageListener()` - メッセージリスナーを設定

### SIPMessage / SIPRequest / SIPResponse

SIP メッセージモデルクラス。

- `getHeader()` / `setHeader()` - ヘッダー情報の取得/設定
- `getBody()` / `setBody()` - メッセージボディの取得/設定
- `toByteString()` - 文字列形式に変換

### SIPParser

SIP メッセージパーサー。

- `parse(String)` - SIP メッセージ文字列を解析
- `parse(byte[])` - SIP メッセージバイト配列を解析

## 開発

### テストの実行

```bash
mvn test
```

### パッケージ化

```bash
mvn package
```

## ライセンス

詳細については [LICENSE](LICENSE) ファイルを参照してください。

## 貢献

Issue と Pull Request を歓迎します！

## 注意事項

1. このライブラリは SIP プロトコルのコア機能を実装していますが、すべての SIP 拡張機能を含むとは限りません
2. 本番環境で使用する前に十分にテストしてください
3. SDP 解析、認証などの実際のニーズに応じて機能を拡張することをお勧めします

