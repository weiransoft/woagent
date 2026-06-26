#!/bin/bash

# 场景6：知识库管理测试脚本
# 测试目标：向知识库添加项目相关知识并进行检索

set -e

echo "========================================"
echo "场景6：知识库管理测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-6-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：向知识库添加项目相关知识"
echo "----------------------------------------"

# 发起知识添加请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"将电商网站的技术方案添加到知识库\",
    \"config\": {
      \"knowledgeType\": \"技术方案\",
      \"tags\": [\"电商\", \"技术栈\", \"架构设计\"],
      \"content\": \"电商网站采用微服务架构，使用Spring Boot框架，数据库采用MySQL，缓存使用Redis\"
    }
  }" | tee "/tmp/scenario-6-response-1.json"

echo ""
echo "步骤2：验证知识添加成功"
echo "----------------------------------------"

# 解析响应
KNOWLEDGE_ID=$(cat /tmp/scenario-6-response-1.json | grep -o '"knowledgeId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$KNOWLEDGE_ID" ]; then
    echo "✓ 知识添加成功，知识ID: $KNOWLEDGE_ID"
else
    echo "✗ 知识添加失败"
    exit 1
fi

echo ""
echo "步骤3：搜索和检索知识库内容"
echo "----------------------------------------"

# 发起知识检索请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-search\",
    \"input\": \"搜索电商相关技术方案\",
    \"config\": {
      \"query\": \"电商\",
      \"knowledgeType\": \"技术方案\"
    }
  }" | tee "/tmp/scenario-6-response-2.json"

# 验证检索结果
SEARCH_COUNT=$(cat /tmp/scenario-6-response-2.json | grep -o '"knowledgeId":"[^"]*"' | wc -l)
if [ "$SEARCH_COUNT" -ge 1 ]; then
    echo "✓ 检索结果准确，检索结果数量: $SEARCH_COUNT"
else
    echo "✗ 检索结果不准确，检索结果数量: $SEARCH_COUNT (期望至少1个)"
    exit 1
fi

echo ""
echo "步骤4：验证更新操作有效"
echo "----------------------------------------"

# 发起知识更新请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-update\",
    \"input\": \"更新电商网站技术方案的知识\",
    \"config\": {
      \"knowledgeId\": \"${KNOWLEDGE_ID}\",
      \"content\": \"电商网站采用微服务架构，使用Spring Boot框架，数据库采用MySQL，缓存使用Redis，消息队列使用RabbitMQ\"
    }
  }" | tee "/tmp/scenario-6-response-3.json"

# 验证更新操作
if grep -q '"updated":true' /tmp/scenario-6-response-3.json; then
    echo "✓ 更新操作有效"
else
    echo "✗ 更新操作失败"
    exit 1
fi

echo ""
echo "========================================"
echo "场景6测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-6-*.json

echo ""
echo "测试结果：通过"
echo ""
