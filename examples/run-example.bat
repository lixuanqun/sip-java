@echo off
REM SIP Java 协议栈示例运行脚本 (Windows)

if "%1"=="" (
    echo 用法: run-example.bat ^<示例类名^> [参数...]
    echo.
    echo 可用示例:
    echo   BasicExample              - 基本使用示例
    echo   RegisterExample           - SIP 注册示例
    echo   CallExample               - SIP 呼叫示例
    echo   CustomMessageExample     - 自定义消息处理示例
    echo   MultiClientExample        - 多客户端示例
    echo   ProxyExample              - SIP 代理服务器示例
    echo.
    echo 示例:
    echo   run-example.bat BasicExample
    echo   run-example.bat RegisterExample 127.0.0.1 5060 alice
    echo   run-example.bat CallExample 127.0.0.1 5060 alice bob
    exit /b 1
)

set EXAMPLE_CLASS=%1
shift
set ARGS=%*

REM 切换到项目根目录
cd /d "%~dp0\.."

REM 编译主项目
echo 正在编译主项目...
call mvn clean compile -q

if errorlevel 1 (
    echo 编译主项目失败！
    exit /b 1
)

REM 运行示例
echo 运行示例: %EXAMPLE_CLASS%
call mvn exec:java -Dexec.mainClass="com.sip.examples.%EXAMPLE_CLASS%" -Dexec.args="%ARGS%"

