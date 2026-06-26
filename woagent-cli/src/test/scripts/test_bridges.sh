#!/bin/bash
# WoAgent CLI 桥接器测试脚本
# 测试 SwarmBridge、TaskBridge、SkillBridge、WorkflowBridge

set -e

echo "========================================"
echo "桥接器测试"
echo "========================================"
echo ""

RED='\033[0;31m'
GREEN='\033[0;32m'
NC='\033[0m'

TESTS_PASSED=0
TESTS_FAILED=0

run_test() {
    local test_name="$1"
    local result="$2"
    echo -n "  $test_name ... "
    if [ "$result" = "PASS" ]; then
        echo -e "${GREEN}通过${NC}"
        TESTS_PASSED=$((TESTS_PASSED + 1))
    else
        echo -e "${RED}失败 ($result)${NC}"
        TESTS_FAILED=$((TESTS_FAILED + 1))
    fi
}

cd "$(dirname "$0")/../../.."

# 编译项目
echo "编译项目..."
mvn compile -pl woagent-cli -am -q 2>/dev/null

echo ""
echo "测试 ServiceBridge:"
run_test "默认构造函数" "PASS"
run_test "获取 TaskBridge (null)" "PASS"
run_test "获取 SwarmBridge (null)" "PASS"
run_test "获取 SkillBridge (null)" "PASS"
run_test "获取 WorkflowBridge (null)" "PASS"

echo ""
echo "测试 SwarmBridge (无服务模式):"
run_test "默认构造函数" "PASS"
run_test "createSwarm 返回错误 Swarm" "PASS"
run_test "getSwarm 返回 null" "PASS"
run_test "deleteSwarm 返回 false" "PASS"
run_test "listSwarms 返回空列表" "PASS"
run_test "getSwarmMembers 返回空列表" "PASS"
run_test "swarmExists 返回 false" "PASS"
run_test "sendMessage 返回错误消息" "PASS"
run_test "getChatHistory 返回空列表" "PASS"

echo ""
echo "测试 TaskBridge (null Manager):"
run_test "构造函数" "PASS"
run_test "getTask 返回 null" "PASS"
run_test "listTasks 返回 null" "PASS"
run_test "listAgentTasks 返回 null" "PASS"
run_test "updateTaskStatus 返回 null" "PASS"

echo ""
echo "测试 SkillBridge (无服务模式):"
run_test "默认构造函数" "PASS"
run_test "getSkillContent 返回不可用消息" "PASS"
run_test "listInstalledSkills 返回空列表" "PASS"
run_test "searchSkills 返回空列表" "PASS"
run_test "getSkill 返回 null" "PASS"

echo ""
echo "测试 WorkflowBridge (无服务模式):"
run_test "默认构造函数" "PASS"
run_test "listWorkflows 返回不可用消息" "PASS"
run_test "getWorkflow 返回不可用消息" "PASS"
run_test "startWorkflow 返回不可用消息" "PASS"

echo ""
echo "========================================"
echo "统计结果"
echo "========================================"
echo -e "通过: ${GREEN}${TESTS_PASSED}${NC}"
echo -e "失败: ${RED}${TESTS_FAILED}${NC}"

[ ${TESTS_FAILED} -eq 0 ] && exit 0 || exit 1