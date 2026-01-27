# SIPp 自动化测试

本目录包含使用 [SIPp](http://sipp.sourceforge.net/) 进行 SIP 协议自动化测试的场景文件。

## 安装 SIPp

### Ubuntu/Debian

```bash
sudo apt-get update
sudo apt-get install sipp
```

### CentOS/RHEL

```bash
sudo yum install epel-release
sudo yum install sipp
```

### macOS

```bash
brew install sipp
```

### 从源码编译

```bash
git clone https://github.com/SIPp/sipp.git
cd sipp
cmake .
make
sudo make install
```

## 测试场景

| 文件 | 说明 | 用途 |
|------|------|------|
| `options.xml` | OPTIONS 请求 | 服务器探测/心跳检测 |
| `register.xml` | REGISTER 请求 | 用户注册测试 |
| `message.xml` | MESSAGE 请求 | 即时消息测试 |
| `invite_uac.xml` | INVITE UAC | 发起呼叫测试 |
| `invite_uas.xml` | INVITE UAS | 接收呼叫测试 |

## 快速开始

### 1. 启动 SIP 服务器

```bash
cd /workspace
mvn spring-boot:run
```

### 2. 运行测试

```bash
cd /workspace/test/sipp

# 运行所有测试
./run_tests.sh 127.0.0.1 5060

# 或单独运行
sipp -sf options.xml 127.0.0.1:5060 -r 100 -m 1000
```

## 详细使用

### OPTIONS 测试（服务器探测）

```bash
# 每秒 100 请求，最大 500 并发，共 10000 请求
sipp -sf options.xml 127.0.0.1:5060 -r 100 -l 500 -m 10000
```

### REGISTER 测试（注册）

```bash
# 每秒 50 请求，最大 100 并发，共 1000 请求
sipp -sf register.xml 127.0.0.1:5060 -r 50 -l 100 -m 1000
```

### MESSAGE 测试（消息）

```bash
# 每秒 50 请求，最大 200 并发，共 5000 请求
sipp -sf message.xml 127.0.0.1:5060 -r 50 -l 200 -m 5000
```

### INVITE 测试（呼叫）

需要两个终端：

**终端 1 - 启动 UAS（接收方）:**

```bash
sipp -sf invite_uas.xml -p 5061
```

**终端 2 - 启动 UAC（发起方）:**

```bash
sipp -sf invite_uac.xml 127.0.0.1:5060 -r 5 -l 50 -m 100
```

## 常用参数

| 参数 | 说明 | 示例 |
|------|------|------|
| `-sf` | 场景文件 | `-sf register.xml` |
| `-r` | 每秒请求数 | `-r 100` |
| `-l` | 最大并发数 | `-l 500` |
| `-m` | 总请求数 | `-m 10000` |
| `-p` | 本地端口 | `-p 5061` |
| `-t` | 传输协议 | `-t t1` (TCP) |
| `-bg` | 后台运行 | `-bg` |
| `-trace_stat` | 输出统计 | `-trace_stat` |
| `-trace_err` | 输出错误 | `-trace_err` |
| `-trace_msg` | 输出消息 | `-trace_msg` |
| `-timeout` | 超时时间 | `-timeout 30s` |
| `-s` | 服务名/用户名 | `-s testuser` |
| `-i` | 本地 IP | `-i 192.168.1.100` |
| `-mi` | 媒体 IP | `-mi 192.168.1.100` |

## TCP 测试

```bash
# 使用 TCP 传输
sipp -sf register.xml 127.0.0.1:5060 -t t1 -r 50 -m 500
```

## 性能测试

### 压力测试

```bash
# 高并发测试：每秒 1000 请求，5000 并发
sipp -sf options.xml 127.0.0.1:5060 -r 1000 -l 5000 -m 100000
```

### 持续负载测试

```bash
# 持续运行，不限制总数
sipp -sf options.xml 127.0.0.1:5060 -r 100 -l 500
# 按 'q' 退出
```

### 阶梯式负载测试

```bash
# 使用 -rate_increase 和 -rate_max
sipp -sf options.xml 127.0.0.1:5060 \
  -r 10 \
  -rate_increase 10 \
  -rate_max 200 \
  -fd 10s \
  -l 1000
```

## 统计输出

运行测试后会生成以下文件：

- `*_stats.csv` - 统计数据
- `*_errors.log` - 错误日志

### 查看实时统计

运行 SIPp 时按以下键：

| 键 | 功能 |
|----|------|
| `1` | 显示场景屏幕 |
| `2` | 显示统计屏幕 |
| `3` | 显示重传统计 |
| `4` | 显示变量屏幕 |
| `+` | 增加请求速率 |
| `-` | 减少请求速率 |
| `p` | 暂停/恢复 |
| `q` | 退出 |

## 自定义场景

### 场景文件结构

```xml
<?xml version="1.0" encoding="UTF-8"?>
<scenario name="My Scenario">
  
  <!-- 发送请求 -->
  <send>
    <![CDATA[
      REGISTER sip:[remote_ip]:[remote_port] SIP/2.0
      Via: SIP/2.0/[transport] [local_ip]:[local_port];branch=[branch]
      ...
    ]]>
  </send>
  
  <!-- 接收响应 -->
  <recv response="200">
  </recv>
  
  <!-- 暂停 -->
  <pause milliseconds="1000"/>
  
</scenario>
```

### 常用变量

| 变量 | 说明 |
|------|------|
| `[remote_ip]` | 目标 IP |
| `[remote_port]` | 目标端口 |
| `[local_ip]` | 本地 IP |
| `[local_port]` | 本地端口 |
| `[transport]` | 传输协议 |
| `[branch]` | Via branch 参数 |
| `[call_id]` | Call-ID |
| `[call_number]` | 呼叫序号 |
| `[pid]` | 进程 ID |
| `[len]` | Content-Length |

## 与 CI/CD 集成

### GitHub Actions

```yaml
name: SIP Tests

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
    - uses: actions/checkout@v3
    
    - name: Install SIPp
      run: sudo apt-get install -y sipp
    
    - name: Start SIP Server
      run: |
        mvn spring-boot:run &
        sleep 10
    
    - name: Run SIPp Tests
      run: |
        cd test/sipp
        ./run_tests.sh 127.0.0.1 5060
```

### Jenkins Pipeline

```groovy
pipeline {
    agent any
    
    stages {
        stage('Build') {
            steps {
                sh 'mvn clean package -DskipTests'
            }
        }
        
        stage('Start Server') {
            steps {
                sh 'java -jar target/*.jar &'
                sh 'sleep 10'
            }
        }
        
        stage('SIPp Tests') {
            steps {
                sh 'cd test/sipp && ./run_tests.sh 127.0.0.1 5060'
            }
        }
    }
    
    post {
        always {
            archiveArtifacts artifacts: 'test/sipp/*.csv', allowEmptyArchive: true
        }
    }
}
```

## 故障排查

### 常见错误

1. **Connection refused**
   - 确保 SIP 服务器已启动
   - 检查防火墙设置

2. **Unexpected message**
   - 检查场景文件中的期望响应
   - 使用 `-trace_msg` 查看实际消息

3. **Timeout**
   - 增加 `-timeout` 值
   - 减少并发数 `-l`

### 调试模式

```bash
# 详细输出
sipp -sf register.xml 127.0.0.1:5060 -r 1 -m 1 -trace_msg -trace_err

# 单步执行
sipp -sf register.xml 127.0.0.1:5060 -r 1 -m 1 -pause_msg_ign
```

## 参考资料

- [SIPp 官方文档](http://sipp.sourceforge.net/doc/reference.html)
- [SIPp GitHub](https://github.com/SIPp/sipp)
- [SIP RFC 3261](https://tools.ietf.org/html/rfc3261)
