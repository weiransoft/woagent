#!/bin/bash

# 场景8：Skill和工具调用测试脚本
# 测试目标：调用代码生成工具、测试工具、部署工具

set -e

echo "========================================"
echo "场景8：Skill和工具调用测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-8-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：调用代码生成工具"
echo "----------------------------------------"

# 发起代码生成请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"为用户管理模块生成基础代码\",
    \"config\": {
      \"tool\": \"code-generator\",
      \"moduleName\": \"用户管理\",
      \"entityName\": \"User\",
      \"fields\": [\"id\", \"username\", \"email\", \"password\", \"createdAt\"]
    }
  }" | tee "/tmp/scenario-8-response-1.json"

echo ""
echo "步骤2：验证工具调用成功"
echo "----------------------------------------"

# 解析响应
TOOL_RESULT=$(cat /tmp/scenario-8-response-1.json | grep -o '"toolResult":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ "$TOOL_RESULT" = "success" ]; then
    echo "✓ 工具调用成功"
else
    echo "✗ 工具调用失败"
    exit 1
fi

# 验证生成的文件数量
FILE_COUNT=$(cat /tmp/scenario-8-response-1.json | grep -o '"fileName":"[^"]*"' | wc -l)
if [ "$FILE_COUNT" -ge 4 ]; then
    echo "✓ 工具执行结果正确，生成文件数量: $FILE_COUNT"
else
    echo "✗ 工具执行结果不正确，生成文件数量: $FILE_COUNT (期望至少4个)"
    exit 1
fi

echo ""
echo "步骤3：调用测试工具"
echo "----------------------------------------"

# 发起测试请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-test\",
    \"input\": \"运行用户管理模块的测试\",
    \"config\": {
      \"tool\": \"test-runner\",
      \"moduleName\": \"用户管理\",
      \"testType\": [\"unit\", \"integration\"]
    }
  }" | tee "/tmp/scenario-8-response-2.json"

# 验证测试结果
TEST_RESULT=$(cat /tmp/scenario-8-response-2.json | grep -o '"testResult":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ "$TEST_RESULT" = "success" ]; then
    echo "✓ 测试工具调用成功"
else
    echo "✗ 测试工具调用失败"
    exit 1
fi

# 验证测试覆盖率
COVERAGE=$(cat /tmp/scenario-8-response-2.json | grep -o '"coverage":[0-9]*' | head -1 | cut -d':' -f2)
if [ "$COVERAGE" -ge 80 ]; then
    echo "✓ 测试覆盖率达标: ${COVERAGE}%"
else
    echo "✗ 测试覆盖率不达标: ${COVERAGE}% (期望至少80%)"
    exit 1
fi

echo ""
echo "步骤4：调用部署工具"
echo "----------------------------------------"

# 发起部署请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}-deploy\",
    \"input\": \"部署用户管理模块\",
    \"config\": {
      \"tool\": \"deploy-tool\",
      \"moduleName\": \"用户管理\",
      \"environment\": \"test\"
    }
  }" | tee "/tmp/scenario-8-response-3.json"

# 验证部署结果
DEPLOY_RESULT=$(cat /tmp/scenario-8-response-3.json | grep -o '"deployResult":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ "$DEPLOY_RESULT" = "success" ]; then
    echo "✓ 部署工具调用成功"
else
    echo "✗ 部署工具调用失败"
    exit 1
fi

echo ""
echo "步骤5：验证工具集成顺畅"
echo "----------------------------------------"

# 验证工具调用链
if grep -q '"toolChain"' /tmp/scenario-8-response-3.json; then
    echo "✓ 工具集成顺畅"
else
    echo "✗ 工具集成不顺畅"
    exit 1
fi

echo ""
echo "========================================"
echo "场景8测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-8-*.json

echo ""
echo "测试结果：通过"
echo ""
