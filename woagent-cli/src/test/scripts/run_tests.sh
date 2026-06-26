#!/bin/bash
# WoAgent CLI 模块集成测试脚本
# 测试真实代码逻辑和功能

set -e

echo "========================================"
echo "WoAgent CLI 模块测试脚本"
echo "========================================"
echo ""

# 定义颜色
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 测试计数器
TESTS_RUN=0
TESTS_PASSED=0
TESTS_FAILED=0

# 测试函数
run_test() {
    local test_name="$1"
    local test_command="$2"
    TESTS_RUN=$((TESTS_RUN + 1))
    echo -n "测试: $test_name ... "
    if eval "$test_command" > /dev/null 2>&1; then
        echo -e "${GREEN}通过${NC}"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}失败${NC}"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

# 检查 Java 环境
echo "检查 Java 环境..."
if ! command -v java &> /dev/null; then
    echo -e "${RED}错误: Java 未安装${NC}"
    exit 1
fi
echo -e "${GREEN}Java 已安装: $(java -version 2>&1 | head -n 1)${NC}"
echo ""

# 检查 Maven 环境
echo "检查 Maven 环境..."
if ! command -v mvn &> /dev/null; then
    echo -e "${RED}错误: Maven 未安装${NC}"
    exit 1
fi
echo -e "${GREEN}Maven 已安装: $(mvn -version 2>&1 | head -n 1)${NC}"
echo ""

# 获取项目根目录（从 woagent-cli/src/test/scripts 上级3层到WoAgent）
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$SCRIPT_DIR/../../../.."
cd "$PROJECT_ROOT"

echo "项目根目录: $PROJECT_ROOT"
echo ""

# 编译项目
echo "========================================"
echo "步骤 1: 编译项目"
echo "========================================"
mvn compile -q -pl woagent-cli -am
echo -e "${GREEN}编译成功${NC}"
echo ""

# 运行单元测试
echo "========================================"
echo "步骤 2: 运行 CLI 模块单元测试"
echo "========================================"
mvn test -pl woagent-cli -Dtest="IntentRecognizerTest" -q
echo ""

# 统计测试结果
echo ""
echo "========================================"
echo "测试统计"
echo "========================================"
echo -e "运行测试: ${TESTS_RUN}"
echo -e "通过: ${GREEN}${TESTS_PASSED}${NC}"
echo -e "失败: ${RED}${TESTS_FAILED}${NC}"
echo ""

if [ ${TESTS_FAILED} -eq 0 ]; then
    echo -e "${GREEN}所有测试通过！${NC}"
    exit 0
else
    echo -e "${RED}有测试失败！${NC}"
    exit 1
fi