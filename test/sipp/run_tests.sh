#!/bin/bash
#
# SIPp 自动化测试脚本
#
# 使用方式:
#   ./run_tests.sh [target_ip] [target_port]
#
# 示例:
#   ./run_tests.sh 127.0.0.1 5060
#

set -e

TARGET_IP=${1:-127.0.0.1}
TARGET_PORT=${2:-5060}
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo "============================================"
echo "  SIP 自动化测试"
echo "  目标: ${TARGET_IP}:${TARGET_PORT}"
echo "============================================"
echo ""

# 检查 sipp 是否安装
if ! command -v sipp &> /dev/null; then
    echo -e "${RED}错误: sipp 未安装${NC}"
    echo "请运行: sudo apt-get install sipp"
    exit 1
fi

# 测试函数
run_test() {
    local name=$1
    local scenario=$2
    local rate=$3
    local limit=$4
    local count=$5
    
    echo -e "${YELLOW}[$name]${NC} 开始测试..."
    echo "  场景: $scenario"
    echo "  速率: $rate 请求/秒"
    echo "  并发: $limit"
    echo "  总数: $count"
    
    if sipp -sf "${SCRIPT_DIR}/${scenario}" ${TARGET_IP}:${TARGET_PORT} \
        -r $rate -l $limit -m $count \
        -trace_stat -trace_err \
        -timeout 30s \
        -bg; then
        
        # 等待后台进程完成
        wait
        echo -e "${GREEN}[$name] 测试通过${NC}"
    else
        echo -e "${RED}[$name] 测试失败${NC}"
        return 1
    fi
    echo ""
}

# 测试 1: OPTIONS 探测
echo "============================================"
echo "测试 1: OPTIONS 请求测试"
echo "============================================"
run_test "OPTIONS" "options.xml" 100 200 1000

# 测试 2: REGISTER 注册
echo "============================================"
echo "测试 2: REGISTER 注册测试"
echo "============================================"
run_test "REGISTER" "register.xml" 50 100 500

# 测试 3: MESSAGE 消息
echo "============================================"
echo "测试 3: MESSAGE 消息测试"
echo "============================================"
run_test "MESSAGE" "message.xml" 50 100 500

# 测试 4: INVITE 呼叫 (需要 UAS 配合)
# echo "============================================"
# echo "测试 4: INVITE 呼叫测试"
# echo "============================================"
# run_test "INVITE" "invite_uac.xml" 10 50 100

echo "============================================"
echo -e "${GREEN}所有测试完成!${NC}"
echo "============================================"

# 显示统计信息
if [ -f "${SCRIPT_DIR}/*.csv" ]; then
    echo ""
    echo "统计文件:"
    ls -la ${SCRIPT_DIR}/*.csv
fi
