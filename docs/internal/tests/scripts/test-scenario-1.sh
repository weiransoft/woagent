#!/bin/bash

# 场景1：项目启动与工作流创建测试脚本
# 测试目标：通过Agent对话入口发起项目启动请求，创建项目工作流

set -e

echo "========================================"
echo "场景1：项目启动与工作流创建测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-1-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：通过Agent对话入口发起项目启动请求"
echo "----------------------------------------"

# 发起项目创建请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"创建一个新的电商网站项目，包含商品管理、订单管理、用户管理等功能\",
    \"config\": {}
  }" | tee "/tmp/scenario-1-response-1.json"

echo ""
echo "步骤2：验证工作流创建成功"
echo "----------------------------------------"

# 解析响应
WORKFLOW_ID=$(cat /tmp/scenario-1-response-1.json | grep -o '"workflowId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$WORKFLOW_ID" ]; then
    echo "✓ 工作流创建成功，ID: $WORKFLOW_ID"
else
    echo "✗ 工作流创建失败"
    exit 1
fi

echo ""
echo "步骤3：验证任务分解正确"
echo "----------------------------------------"

# 查询工作流状态
curl -s -X GET "${API_ENDPOINT}/api/workflows/${WORKFLOW_ID}" | tee "/tmp/scenario-1-workflow.json"

# 验证任务数量
TASK_COUNT=$(cat /tmp/scenario-1-workflow.json | grep -o '"taskId":"[^"]*"' | wc -l)
if [ "$TASK_COUNT" -ge 6 ]; then
    echo "✓ 任务分解正确，任务数量: $TASK_COUNT"
else
    echo "✗ 任务分解失败，任务数量: $TASK_COUNT (期望至少6个)"
    exit 1
fi

echo ""
echo "步骤4：验证工作流状态可查询"
echo "----------------------------------------"

# 查询工作流状态
STATUS=$(cat /tmp/scenario-1-workflow.json | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$STATUS" ]; then
    echo "✓ 工作流状态可查询，状态: $STATUS"
else
    echo "✗ 工作流状态查询失败"
    exit 1
fi

echo ""
echo "========================================"
echo "场景1测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-1-*.json

echo ""
echo "测试结果：通过"
echo ""
