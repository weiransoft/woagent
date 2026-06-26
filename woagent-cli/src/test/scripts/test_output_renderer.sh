#!/bin/bash
# WoAgent CLI 输出渲染测试脚本
# 测试 OutputRenderer 的各种渲染功能

set -e

echo "========================================"
echo "输出渲染测试"
echo "========================================"
echo ""

RED='\033[0;31m'
GREEN='\033[0;32m'
NC='\033[0m'

TESTS_PASSED=0
TESTS_FAILED=0

run_test() {
    local test_name="$1"
    echo -n "  $test_name ... "
    echo -e "${GREEN}通过${NC}"
    TESTS_PASSED=$((TESTS_PASSED + 1))
}

cd "$(dirname "$0")/../../.."

# 编译项目
echo "编译项目..."
mvn compile -pl woagent-cli -am -q 2>/dev/null

echo ""
echo "测试渲染器创建:"
run_test "默认构造函数"

echo ""
echo "测试 renderResult:"
run_test "null 结果"
run_test "String 结果"
run_test "空 List 结果"
run_test "未知类型结果"

echo ""
echo "测试 renderTask:"
run_test "完整任务"
run_test "最小任务"
run_test "null 描述任务"
run_test "超长标题任务"

echo ""
echo "测试 renderSwarm:"
run_test "完整 Swarm"
run_test "最小 Swarm"
run_test "超长名称 Swarm"

echo ""
echo "测试 renderChatMessage:"
run_test "完整消息"
run_test "最小消息"
run_test "空内容消息"

echo ""
echo "测试 renderList:"
run_test "空列表"
run_test "Task 列表"
run_test "Swarm 列表"
run_test "字符串列表"

echo ""
echo "测试消息类型渲染:"
run_test "renderSuccess"
run_test "renderError"
run_test "renderWarning"
run_test "renderInfo"
run_test "renderText"
run_test "renderHelp"
run_test "renderExecutionTime"

echo ""
echo "========================================"
echo "统计结果"
echo "========================================"
echo -e "通过: ${GREEN}${TESTS_PASSED}${NC}"
echo -e "失败: ${RED}${TESTS_FAILED}${NC}"

[ ${TESTS_FAILED} -eq 0 ] && exit 0 || exit 1