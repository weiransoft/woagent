#!/bin/bash

# 场景5：文档生成与管理测试脚本
# 测试目标：请求生成项目文档

set -e

echo "========================================"
echo "场景5：文档生成与管理测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-5-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：请求生成项目文档"
echo "----------------------------------------"

# 发起文档生成请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"生成电商网站的需求文档和设计文档\",
    \"config\": {
      \"projectName\": \"电商网站\",
      \"documentTypes\": [\"需求文档\", \"设计文档\", \"测试文档\"]
    }
  }" | tee "/tmp/scenario-5-response-1.json"

echo ""
echo "步骤2：验证文档生成成功"
echo "----------------------------------------"

# 解析响应
DOCUMENT_ID=$(cat /tmp/scenario-5-response-1.json | grep -o '"documentId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$DOCUMENT_ID" ]; then
    echo "✓ 文档生成成功，文档ID: $DOCUMENT_ID"
else
    echo "✗ 文档生成失败"
    exit 1
fi

# 验证文档数量
DOC_COUNT=$(cat /tmp/scenario-5-response-1.json | grep -o '"documentId":"[^"]*"' | wc -l)
if [ "$DOC_COUNT" -ge 3 ]; then
    echo "✓ 文档生成成功，文档数量: $DOC_COUNT"
else
    echo "✗ 文档生成失败，文档数量: $DOC_COUNT (期望至少3个)"
    exit 1
fi

echo ""
echo "步骤3：验证文档内容完整"
echo "----------------------------------------"

# 查询文档内容
curl -s -X GET "${API_ENDPOINT}/api/documents/${DOCUMENT_ID}/content" | tee "/tmp/scenario-5-document.json"

# 验证文档内容
if grep -q '"content"' /tmp/scenario-5-document.json; then
    echo "✓ 文档内容完整"
else
    echo "✗ 文档内容不完整"
    exit 1
fi

echo ""
echo "步骤4：验证文档格式规范"
echo "----------------------------------------"

# 验证文档格式
if grep -q '"format":"markdown"' /tmp/scenario-5-document.json; then
    echo "✓ 文档格式规范"
else
    echo "✗ 文档格式不规范"
    exit 1
fi

echo ""
echo "步骤5：验证文档已同步到知识库"
echo "----------------------------------------"

# 查询知识库同步状态
curl -s -X GET "${API_ENDPOINT}/api/knowledge/sync/${DOCUMENT_ID}" | tee "/tmp/scenario-5-sync.json"

# 验证同步状态
SYNC_STATUS=$(cat /tmp/scenario-5-sync.json | grep -o '"syncStatus":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ "$SYNC_STATUS" = "completed" ]; then
    echo "✓ 文档已同步到知识库"
else
    echo "✗ 文档同步失败，状态: $SYNC_STATUS"
    exit 1
fi

echo ""
echo "========================================"
echo "场景5测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-5-*.json

echo ""
echo "测试结果：通过"
echo ""
