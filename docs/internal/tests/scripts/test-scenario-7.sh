#!/bin/bash

# 场景7：经验积累测试脚本
# 测试目标：完成项目任务并记录经验

set -e

echo "========================================"
echo "场景7：经验积累测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-7-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：完成项目任务"
echo "----------------------------------------"

# 发起任务完成请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"完成商品管理模块的开发\",
    \"config\": {
      \"taskId\": \"task-003\",
      \"result\": \"商品管理模块开发完成，包括商品列表、商品详情、商品搜索功能\"
    }
  }" | tee "/tmp/scenario-7-response-1.json"

echo ""
echo "步骤2：验证经验记录成功"
echo "----------------------------------------"

# 解析响应
EXPERIENCE_ID=$(cat /tmp/scenario-7-response-1.json | grep -o '"experienceId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$EXPERIENCE_ID" ]; then
    echo "✓ 经验记录成功，经验ID: $EXPERIENCE_ID"
else
    echo "✗ 经验记录失败"
    exit 1
fi

echo ""
echo "步骤3：验证经验内容完整"
echo "----------------------------------------"

# 查询经验内容
curl -s -X GET "${API_ENDPOINT}/api/experiences/${EXPERIENCE_ID}" | tee "/tmp/scenario-7-experience.json"

# 验证经验内容
if grep -q '"content":"商品管理模块开发完成"' /tmp/scenario-7-experience.json; then
    echo "✓ 经验内容完整"
else
    echo "✗ 经验内容不完整"
    exit 1
fi

echo ""
echo "步骤4：验证经验可被检索"
echo "----------------------------------------"

# 发起经验检索请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-search\",
    \"input\": \"查看历史经验\",
    \"config\": {
      \"query\": \"商品管理\",
      \"category\": \"开发经验\"
    }
  }" | tee "/tmp/scenario-7-response-2.json"

# 验证检索结果
EXP_COUNT=$(cat /tmp/scenario-7-response-2.json | grep -o '"experienceId":"[^"]*"' | wc -l)
if [ "$EXP_COUNT" -ge 1 ]; then
    echo "✓ 经验可被检索，检索结果数量: $EXP_COUNT"
else
    echo "✗ 经验检索失败，检索结果数量: $EXP_COUNT (期望至少1个)"
    exit 1
fi

echo ""
echo "========================================"
echo "场景7测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-7-*.json

echo ""
echo "测试结果：通过"
echo ""
