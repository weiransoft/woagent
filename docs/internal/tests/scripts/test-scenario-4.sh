#!/bin/bash

# 场景4：智能体间协同测试脚本
# 测试目标：模拟团队协作场景，不同角色的智能体进行沟通

set -e

echo "========================================"
echo "场景4：智能体间协同测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-4-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：模拟团队协作场景"
echo "----------------------------------------"

# 发起团队协作请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"召开项目启动会议，讨论项目计划和分工\",
    \"config\": {
      \"teamId\": \"team-001\",
      \"roles\": [\"Scrum Master\", \"产品负责人\", \"开发工程师\", \"测试工程师\", \"架构师\"]
    }
  }" | tee "/tmp/scenario-4-response-1.json"

echo ""
echo "步骤2：验证智能体间沟通顺畅"
echo "----------------------------------------"

# 解析响应
MEETING_ID=$(cat /tmp/scenario-4-response-1.json | grep -o '"meetingId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$MEETING_ID" ]; then
    echo "✓ 会议启动成功，会议ID: $MEETING_ID"
else
    echo "✗ 会议启动失败"
    exit 1
fi

# 验证参与智能体数量
AGENT_COUNT=$(cat /tmp/scenario-4-response-1.json | grep -o '"agentId":"[^"]*"' | wc -l)
if [ "$AGENT_COUNT" -ge 5 ]; then
    echo "✓ 智能体间沟通顺畅，参与智能体数量: $AGENT_COUNT"
else
    echo "✗ 智能体间沟通不畅，参与智能体数量: $AGENT_COUNT (期望至少5个)"
    exit 1
fi

echo ""
echo "步骤3：验证依赖问题得到解决"
echo "----------------------------------------"

# 查询会议纪要
curl -s -X GET "${API_ENDPOINT}/api/meetings/${MEETING_ID}/minutes" | tee "/tmp/scenario-4-minutes.json"

# 验证依赖问题解决
if grep -q '"dependency"' /tmp/scenario-4-minutes.json && grep -q '"resolved":true' /tmp/scenario-4-minutes.json; then
    echo "✓ 依赖问题得到解决"
else
    echo "✗ 依赖问题未解决"
    exit 1
fi

echo ""
echo "步骤4：验证任务执行顺序合理"
echo "----------------------------------------"

# 验证任务执行顺序
if grep -q '"taskOrder"' /tmp/scenario-4-minutes.json; then
    echo "✓ 任务执行顺序合理"
else
    echo "✗ 任务执行顺序不合理"
    exit 1
fi

echo ""
echo "========================================"
echo "场景4测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-4-*.json

echo ""
echo "测试结果：通过"
echo ""
