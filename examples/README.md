# SIP Java 协议栈示例代码

本目录包含各种 SIP 协议栈的使用示例。

## 示例列表

1. **BasicExample.java** - 基本使用示例，演示如何创建和启动 SIP UA
2. **RegisterExample.java** - SIP 注册示例，演示如何向注册服务器注册
3. **CallExample.java** - SIP 呼叫示例，演示完整的呼叫流程
4. **CustomMessageExample.java** - 自定义消息处理示例
5. **MultiClientExample.java** - 多客户端示例，演示同时处理多个客户端
6. **ProxyExample.java** - SIP 代理服务器示例

## 运行示例

### 方式一：使用提供的脚本（推荐）

#### Linux/Mac

```bash
# 先编译主项目
cd ..
mvn clean package

# 然后运行示例
cd examples
./run-example.sh BasicExample
```

#### Windows

```cmd
REM 先编译主项目
cd ..
mvn clean package

REM 然后运行示例
cd examples
run-example.bat BasicExample
```

### 方式二：使用 Maven（在 examples 目录下）

```bash
# 确保主项目已编译
cd ..
mvn clean package

# 在 examples 目录下编译和运行
cd examples
mvn clean compile
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

### 方式三：从项目根目录运行

```bash
# 编译整个项目（包括示例）
mvn clean compile

# 运行示例
mvn exec:java -Dexec.mainClass="com.sip.examples.BasicExample"
```

## 注意事项

- 运行示例前请确保端口 5060 未被占用
- 某些示例需要多个终端窗口同时运行
- 建议先运行服务器端示例，再运行客户端示例

