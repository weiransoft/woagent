#!/bin/bash

# 场景2：工作团队组建测试脚本
# 测试目标：通过Agent对话入口请求组建项目团队

set -e

echo "========================================"
echo "场景2：工作团队组建测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-2-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：通过Agent对话入口请求组建项目团队"
echo "----------------------------------------"

# 发起团队组建请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"为电商网站项目组建团队，包括 Scrum Master、产品负责人、开发工程师、测试工程师、架构师\",
    \"config\": {}
  }" | tee "/tmp/scenario-2-response-1.json"

echo ""
echo "步骤2：验证团队创建成功"
echo "----------------------------------------"

# 解析响应
TEAM_ID=$(cat /tmp/scenario-2-response-1.json | grep -o '"teamId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$TEAM_ID" ]; then
    echo "✓ 团队创建成功，ID: $TEAM_ID"
else
    echo "✗ 团队创建失败"
    exit 1
fi

echo ""
echo "步骤3：验证团队成员角色分配正确"
echo "----------------------------------------"

# 查询团队信息
curl -s -X GET "${API_ENDPOINT}/api/teams/${TEAM_ID}" | tee "/tmp/scenario-2-team.json"

# 验证团队成员数量
MEMBER_COUNT=$(cat /tmp/scenario-2-team.json | grep -o '"memberId":"[^"]*"' | wc -l)
if [ "$MEMBER_COUNT" -ge 5 ]; then
    echo "✓ 团队成员角色分配正确，成员数量: $MEMBER_COUNT"
else
    echo "✗ 团队成员角色分配失败，成员数量: $MEMBER_COUNT (期望至少5个)"
    exit 1
fi

echo ""
echo "步骤4：验证团队成员配置正确"
echo "----------------------------------------"

# 验证各角色存在
ROLES=("Scrum Master" "产品负责人" "开发工程师" "测试工程师" "架构师")
for ROLE in "${ROLES[@]}"; do
    if grep -q "\"role\":\"${ROLE}\"" /tmp/scenario-2-team.json; then
        echo "✓ 角色存在: $ROLE"
    else
        echo "✗ 角色不存在: $ROLE"
        exit 1
    fi
done

echo ""
echo "========================================"
echo "场景2测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-2-*.json

echo ""
echo "测试结果：通过"
echo ""
