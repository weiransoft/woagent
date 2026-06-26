#!/bin/bash

# 场景9：记忆管理与对话测试脚本
# 测试目标：通过Agent对话入口进行多轮对话，验证记忆管理能力

set -e

echo "========================================"
echo "场景9：记忆管理与对话测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-9-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：通过Agent对话入口进行多轮对话"
echo "----------------------------------------"

# 第一轮对话
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-1\",
    \"input\": \"我的名字是张三，我是一名 Java 开发工程师\",
    \"config\": {}
  }" | tee "/tmp/scenario-9-response-1.json"

echo ""
echo "步骤2：验证Agent能够记住之前的对话内容"
echo "----------------------------------------"

# 第二轮对话
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-2\",
    \"input\": \"你还记得我的名字和职业吗？\",
    \"config\": {}
  }" | tee "/tmp/scenario-9-response-2.json"

# 验证记忆内容
if grep -q '"name":"张三"' /tmp/scenario-9-response-2.json && grep -q '"job":"Java 开发工程师"' /tmp/scenario-9-response-2.json; then
    echo "✓ Agent能够记住之前的对话内容"
else
    echo "✗ Agent不能记住之前的对话内容"
    exit 1
fi

echo ""
echo "步骤3：验证Agent能够基于历史记忆进行推理"
echo "----------------------------------------"

# 第三轮对话
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-3\",
    \"input\": \"基于我的职业，推荐一些适合我的技术栈\",
    \"config\": {}
  }" | tee "/tmp/scenario-9-response-3.json"

# 验证推理结果
if grep -q '"recommendations"' /tmp/scenario-9-response-3.json; then
    echo "✓ Agent能够基于历史记忆进行推理"
else
    echo "✗ Agent不能基于历史记忆进行推理"
    exit 1
fi

# 验证推荐的技术栈
RECOMMENDATIONS=$(cat /tmp/scenario-9-response-3.json | grep -o '"recommendations":\[[^]]*\]' | head -1)
if echo "$RECOMMENDATIONS" | grep -q 'Spring Boot'; then
    echo "✓ 推荐的技术栈合理"
else
    echo "✗ 推荐的技术栈不合理"
    exit 1
fi

echo ""
echo "步骤4：验证记忆的持久化存储"
echo "----------------------------------------"

# 查询记忆存储状态
curl -s -X GET "${API_ENDPOINT}/api/memory/${TEST_ID}" | tee "/tmp/scenario-9-memory.json"

# 验证记忆存储
if grep -q '"memoryId":"[^"]*"' /tmp/scenario-9-memory.json; then
    echo "✓ 记忆数据持久化存储成功"
else
    echo "✗ 记忆数据未持久化存储"
    exit 1
fi

echo ""
echo "步骤5：验证记忆检索准确"
echo "----------------------------------------"

# 发起记忆检索请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-search\",
    \"input\": \"检索我的职业信息\",
    \"config\": {
      \"query\": \"职业\",
      \"memoryType\": \"user-profile\"
    }
  }" | tee "/tmp/scenario-9-response-4.json"

# 验证记忆检索
if grep -q '"job":"Java 开发工程师"' /tmp/scenario-9-response-4.json; then
    echo "✓ 记忆检索准确"
else
    echo "✗ 记忆检索不准确"
    exit 1
fi

echo ""
echo "步骤6：验证记忆更新操作有效"
echo "----------------------------------------"

# 发起记忆更新请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-update\",
    \"input\": \"我现在的职业是高级 Java 开发工程师\",
    \"config\": {
      \"memoryId\": \"${TEST_ID}\",
      \"update\": {
        \"job\": \"高级 Java 开发工程师\"
      }
    }
  }" | tee "/tmp/scenario-9-response-5.json"

# 验证记忆更新
if grep -q '"updated":true' /tmp/scenario-9-response-5.json; then
    echo "✓ 记忆更新操作有效"
else
    echo "✗ 记忆更新操作失败"
    exit 1
fi

echo ""
echo "========================================"
echo "场景9测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-9-*.json

echo ""
echo "测试结果：通过"
echo ""
