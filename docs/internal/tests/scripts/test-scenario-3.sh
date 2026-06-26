#!/bin/bash

# 场景3：任务分析与执行测试脚本
# 测试目标：Agent自动分析需求并分解为具体任务

set -e

echo "========================================"
echo "场景3：任务分析与执行测试"
echo "========================================"

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_ID="scenario-3-$(date +%s)"

# 测试步骤
echo ""
echo "步骤1：提交项目需求文档"
echo "----------------------------------------"

# 创建需求文档
cat > "/tmp/scenario-3-requirements.md" << 'EOF'
# 电商网站需求文档

## 功能需求

### 1. 商品管理
- 商品列表展示
- 商品详情查看
- 商品搜索功能

### 2. 订单管理
- 订单创建
- 订单查询
- 订单状态更新

### 3. 用户管理
- 用户注册
- 用户登录
- 用户信息管理

## 非功能需求
- 系统响应时间 < 2秒
- 支持并发用户数 > 1000
- 数据库响应时间 < 500ms
EOF

echo "需求文档已创建: /tmp/scenario-3-requirements.md"

echo ""
echo "步骤2：Agent自动分析需求并分解为具体任务"
echo "----------------------------------------"

# 发起任务分析请求
curl -s -X POST "${API_ENDPOINT}/api/agents/default/execute" \
  -H "Content-Type: application/json" \
  -d "{
    \"taskId\": \"${TEST_ID}\",
    \"input\": \"分析电商网站的需求并分解为具体任务\",
    \"config\": {
      \"requirementsFile\": \"/tmp/scenario-3-requirements.md\"
    }
  }" | tee "/tmp/scenario-3-response-1.json"

echo ""
echo "步骤3：验证任务分解合理"
echo "----------------------------------------"

# 解析响应
TASK_ID=$(cat /tmp/scenario-3-response-1.json | grep -o '"taskId":"[^"]*"' | head -1 | cut -d'"' -f4)
if [ -n "$TASK_ID" ]; then
    echo "✓ 任务分析成功，任务ID: $TASK_ID"
else
    echo "✗ 任务分析失败"
    exit 1
fi

# 验证任务数量
TASK_COUNT=$(cat /tmp/scenario-3-response-1.json | grep -o '"subTaskId":"[^"]*"' | wc -l)
if [ "$TASK_COUNT" -ge 6 ]; then
    echo "✓ 任务分解合理，子任务数量: $TASK_COUNT"
else
    echo "✗ 任务分解不合理，子任务数量: $TASK_COUNT (期望至少6个)"
    exit 1
fi

echo ""
echo "步骤4：验证任务分配正确"
echo "----------------------------------------"

# 查询任务分配信息
curl -s -X GET "${API_ENDPOINT}/api/tasks/${TASK_ID}/assignment" | tee "/tmp/scenario-3-assignment.json"

# 验证任务分配
if grep -q '"assignee"' /tmp/scenario-3-assignment.json; then
    echo "✓ 任务分配正确"
else
    echo "✗ 任务分配失败"
    exit 1
fi

echo ""
echo "步骤5：验证执行进度可跟踪"
echo "----------------------------------------"

# 查询任务执行进度
curl -s -X GET "${API_ENDPOINT}/api/tasks/${TASK_ID}/progress" | tee "/tmp/scenario-3-progress.json"

# 验证进度信息
PROGRESS=$(cat /tmp/scenario-3-progress.json | grep -o '"progress":[0-9]*' | head -1 | cut -d':' -f2)
if [ -n "$PROGRESS" ]; then
    echo "✓ 执行进度可跟踪，进度: ${PROGRESS}%"
else
    echo "✗ 执行进度跟踪失败"
    exit 1
fi

echo ""
echo "========================================"
echo "场景3测试完成"
echo "========================================"

# 清理
rm -f /tmp/scenario-3-*.json /tmp/scenario-3-*.md

echo ""
echo "测试结果：通过"
echo ""
