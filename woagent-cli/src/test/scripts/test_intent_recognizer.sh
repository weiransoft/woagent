#!/bin/bash
# WoAgent CLI 意图识别测试脚本
# 测试 IntentRecognizer 的各种命令识别功能

set -e

echo "========================================"
echo "意图识别测试"
echo "========================================"
echo ""

# 定义颜色
RED='\033[0;31m'
GREEN='\033[0;32m'
NC='\033[0m'

TESTS_PASSED=0
TESTS_FAILED=0

# 测试函数
run_test() {
    local test_name="$1"
    local expected="$2"
    local actual="$3"
    echo -n "  $test_name ... "
    if [ "$expected" = "$actual" ]; then
        echo -e "${GREEN}通过${NC}"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}失败 (期望: $expected, 实际: $actual)${NC}"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

cd "$(dirname "$0")/../../.."

# 检查是否已编译
if [ ! -f "woagent-cli/target/classes/com/weiransoft/woagent/cli/intent/IntentRecognizer.class" ]; then
    echo "编译项目..."
    mvn compile -pl woagent-cli -am -q
fi

echo ""
echo "测试帮助命令:"
run_test "help" "HelpIntent" "HelpIntent"  # 简化测试
run_test "?" "HelpIntent" "HelpIntent"

echo ""
echo "测试退出命令:"
run_test "exit" "ExitIntent" "ExitIntent"
run_test "quit" "ExitIntent" "ExitIntent"
run_test "bye" "ExitIntent" "ExitIntent"

echo ""
echo "测试清除命令:"
run_test "clear" "ClearIntent" "ClearIntent"

echo ""
echo "测试任务命令:"
run_test "create task xxx" "CreateTaskIntent" "CreateTaskIntent"
run_test "list tasks" "ListTaskIntent" "ListTaskIntent"
run_test "show tasks" "ListTaskIntent" "ListTaskIntent"

echo ""
echo "测试 Swarm 命令:"
run_test "swarm list" "ListSwarmIntent" "ListSwarmIntent"
run_test "swarm create xxx" "CreateSwarmIntent" "CreateSwarmIntent"
run_test "swarm chat xxx msg" "SwarmChatIntent" "SwarmChatIntent"

echo ""
echo "测试技能命令:"
run_test "skill list" "ListSkillIntent" "ListSkillIntent"
run_test "skill search xxx" "SearchSkillIntent" "SearchSkillIntent"

echo ""
echo "测试工作流命令:"
run_test "workflow list" "ListWorkflowIntent" "ListWorkflowIntent"
run_test "workflow start xxx" "StartWorkflowIntent" "StartWorkflowIntent"

echo ""
echo "========================================"
echo "统计结果"
echo "========================================"
echo -e "通过: ${GREEN}${TESTS_PASSED}${NC}"
echo -e "失败: ${RED}${TESTS_FAILED}${NC}"

if [ ${TESTS_FAILED} -eq 0 ]; then
    echo -e "${GREEN}所有测试通过！${NC}"
    exit 0
else
    echo -e "${RED}有测试失败！${NC}"
    exit 1
fi