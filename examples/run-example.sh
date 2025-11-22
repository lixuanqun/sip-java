#!/bin/bash

# SIP Java 协议栈示例运行脚本

if [ $# -eq 0 ]; then
    echo "用法: ./run-example.sh <示例类名> [参数...]"
    echo ""
    echo "可用示例:"
    echo "  BasicExample              - 基本使用示例"
    echo "  RegisterExample           - SIP 注册示例"
    echo "  CallExample               - SIP 呼叫示例"
    echo "  CustomMessageExample     - 自定义消息处理示例"
    echo "  MultiClientExample        - 多客户端示例"
    echo "  ProxyExample              - SIP 代理服务器示例"
    echo ""
    echo "示例:"
    echo "  ./run-example.sh BasicExample"
    echo "  ./run-example.sh RegisterExample 127.0.0.1 5060 alice"
    echo "  ./run-example.sh CallExample 127.0.0.1 5060 alice bob"
    exit 1
fi

EXAMPLE_CLASS=$1
shift
ARGS="$@"

# 切换到项目根目录
SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$( cd "$SCRIPT_DIR/.." && pwd )"
cd "$PROJECT_ROOT"

# 编译主项目
echo "正在编译主项目..."
mvn clean compile -q

if [ $? -ne 0 ]; then
    echo "编译主项目失败！"
    exit 1
fi

# 运行示例（从项目根目录）
echo "运行示例: $EXAMPLE_CLASS"
mvn exec:java -Dexec.mainClass="com.sip.examples.$EXAMPLE_CLASS" -Dexec.args="$ARGS"

