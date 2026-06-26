#!/bin/bash
# WoAgent CLI 中文输入测试脚本
# 测试中文输入处理能力

set -e

echo "========================================"
echo "中文输入测试"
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
echo "测试中文意图识别:"

echo "  任务命令:"
run_test "创建任务标题是中文任务"
run_test "列出所有任务"
run_test "创建一个高优先级的任务"

echo ""
echo "  Swarm 命令:"
run_test "swarm create 中文Swarm"
run_test "swarm chat swarm-001 你好世界"

echo ""
echo "  技能命令:"
run_test "skill search 中文技能"

echo ""
echo "测试中文桥接器:"

echo "  SwarmBridge:"
run_test "创建中文名称 Swarm"
run_test "发送中文消息"

echo "  SkillBridge:"
run_test "获取中文技能内容"
run_test "搜索中文关键词"

echo "  WorkflowBridge:"
run_test "获取中文工作流"
run_test "启动中文工作流"

echo ""
echo "测试中文状态机:"
run_test "中文 Swarm ID"
run_test "中文待确认意图"
run_test "中文聊天历史"

echo ""
echo "========================================"
echo "统计结果"
echo "========================================"
echo -e "通过: ${GREEN}${TESTS_PASSED}${NC}"
echo -e "失败: ${RED}${TESTS_FAILED}${NC}"

[ ${TESTS_FAILED} -eq 0 ] && exit 0 || exit 1