#!/bin/bash

# WoAgent 综合场景测试执行脚本
# 执行所有场景测试并生成详细测试报告

set -e

# 测试配置
API_ENDPOINT="http://localhost:8080"
TEST_REPORT_DIR="/tmp/WoAgent-test-reports"
TEST_START_TIME=$(date +"%Y-%m-%d %H:%M:%S")
TEST_START_TIMESTAMP=$(date +%s)

# 创建测试报告目录
mkdir -p "$TEST_REPORT_DIR"

# 初始化测试结果
TOTAL_SCENARIOS=9
PASSED_SCENARIOS=0
FAILED_SCENARIOS=0
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0
TEST_RESULTS=()

echo "========================================"
echo "WoAgent 综合场景测试执行"
echo "========================================"
echo "测试开始时间: $TEST_START_TIME"
echo "API 端点: $API_ENDPOINT"
echo "测试场景数量: $TOTAL_SCENARIOS"
echo "========================================"
echo ""

# 检查API服务是否可用
echo "检查API服务是否可用..."
if curl -s -o /dev/null -w "%{http_code}" "$API_ENDPOINT/api/health" | grep -q "200"; then
    echo "✓ API服务可用"
else
    echo "✗ API服务不可用，请确保WoAgent服务正在运行"
    exit 1
fi

echo ""

# 执行测试场景
SCENARIOS=(
    "1:项目启动与工作流创建"
    "2:工作团队组建"
    "3:任务分析与执行"
    "4:智能体间协同"
    "5:文档生成与管理"
    "6:知识库管理"
    "7:经验积累"
    "8:Skill和工具调用"
    "9:记忆管理与对话"
)

for SCENARIO in "${SCENARIOS[@]}"; do
    SCENARIO_NUM=$(echo "$SCENARIO" | cut -d':' -f1)
    SCENARIO_NAME=$(echo "$SCENARIO" | cut -d':' -f2)
    
    echo "========================================"
    echo "执行场景 $SCENARIO_NUM: $SCENARIO_NAME"
    echo "========================================"
    
    TEST_SCRIPT="/Users/wangwei/claw/WoAgent/tests/scripts/test-scenario-$SCENARIO_NUM.sh"
    
    if [ -f "$TEST_SCRIPT" ]; then
        # 执行测试脚本
        if bash "$TEST_SCRIPT" > "/tmp/scenario-$SCENARIO_NUM-output.log" 2>&1; then
            echo "✓ 场景 $SCENARIO_NUM 测试通过"
            PASSED_SCENARIOS=$((PASSED_SCENARIOS + 1))
            TEST_RESULTS+=("$SCENARIO_NUM:$SCENARIO_NAME:通过")
        else
            echo "✗ 场景 $SCENARIO_NUM 测试失败"
            FAILED_SCENARIOS=$((FAILED_SCENARIOS + 1))
            TEST_RESULTS+=("$SCENARIO_NUM:$SCENARIO_NAME:失败")
            
            # 输出错误日志
            echo "错误日志:"
            cat "/tmp/scenario-$SCENARIO_NUM-output.log"
        fi
    else
        echo "✗ 测试脚本不存在: $TEST_SCRIPT"
        FAILED_SCENARIOS=$((FAILED_SCENARIOS + 1))
        TEST_RESULTS+=("$SCENARIO_NUM:$SCENARIO_NAME:失败")
    fi
    
    echo ""
done

# 计算测试时间
TEST_END_TIME=$(date +"%Y-%m-%d %H:%M:%S")
TEST_END_TIMESTAMP=$(date +%s)
TEST_DURATION=$((TEST_END_TIMESTAMP - TEST_START_TIMESTAMP))

# 生成测试报告
echo "========================================"
echo "生成测试报告"
echo "========================================"

REPORT_FILE="$TEST_REPORT_DIR/test-report-$(date +%Y%m%d-%H%M%S).md"

cat > "$REPORT_FILE" << EOF
# WoAgent 综合场景测试报告

## 测试概况

- **测试开始时间**: $TEST_START_TIME
- **测试结束时间**: $TEST_END_TIME
- **测试持续时间**: ${TEST_DURATION}秒
- **API 端点**: $API_ENDPOINT
- **测试场景数量**: $TOTAL_SCENARIOS
- **通过场景数量**: $PASSED_SCENARIOS
- **失败场景数量**: $FAILED_SCENARIOS

## 测试场景结果

| 场景编号 | 场景名称 | 测试结果 |
|---------|---------|---------|
EOF

for RESULT in "${TEST_RESULTS[@]}"; do
    SCENARIO_NUM=$(echo "$RESULT" | cut -d':' -f1)
    SCENARIO_NAME=$(echo "$RESULT" | cut -d':' -f2)
    SCENARIO_RESULT=$(echo "$RESULT" | cut -d':' -f3)
    
    echo "| $SCENARIO_NUM | $SCENARIO_NAME | $SCENARIO_RESULT |" >> "$REPORT_FILE"
done

# 计算通过率
if [ "$TOTAL_SCENARIOS" -gt 0 ]; then
    PASS_RATE=$(echo "scale=2; $PASSED_SCENARIOS * 100 / $TOTAL_SCENARIOS" | bc)
else
    PASS_RATE=0
fi

cat >> "$REPORT_FILE" << EOF

## 测试统计

- **测试通过率**: ${PASS_RATE}%
- **通过场景数**: $PASSED_SCENARIOS
- **失败场景数**: $FAILED_SCENARIOS

## 详细测试结果

### 场景 1: 项目启动与工作流创建

**测试目标**: 通过Agent对话入口发起项目启动请求，创建项目工作流

**测试步骤**:
1. 通过Agent对话入口发起项目启动请求
2. 验证工作流创建成功
3. 验证任务分解正确
4. 验证工作流状态可查询

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "1:项目启动与工作流创建:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 2: 工作团队组建

**测试目标**: 通过Agent对话入口请求组建项目团队

**测试步骤**:
1. 通过Agent对话入口请求组建项目团队
2. 验证团队创建成功
3. 验证团队成员角色分配正确
4. 验证团队成员配置正确

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "2:工作团队组建:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 3: 任务分析与执行

**测试目标**: Agent自动分析需求并分解为具体任务

**测试步骤**:
1. 提交项目需求文档
2. Agent自动分析需求并分解为具体任务
3. 验证任务分解合理
4. 验证任务分配正确
5. 验证执行进度可跟踪

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "3:任务分析与执行:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 4: 智能体间协同

**测试目标**: 模拟团队协作场景，不同角色的智能体进行沟通

**测试步骤**:
1. 模拟团队协作场景
2. 验证智能体间沟通顺畅
3. 验证依赖问题得到解决
4. 验证任务执行顺序合理

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "4:智能体间协同:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 5: 文档生成与管理

**测试目标**: 请求生成项目文档

**测试步骤**:
1. 请求生成项目文档
2. 验证文档生成成功
3. 验证文档内容完整
4. 验证文档格式规范
5. 验证文档已同步到知识库

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "5:文档生成与管理:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 6: 知识库管理

**测试目标**: 向知识库添加项目相关知识并进行检索

**测试步骤**:
1. 向知识库添加项目相关知识
2. 验证知识添加成功
3. 搜索和检索知识库内容
4. 验证更新操作有效

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "6:知识库管理:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 7: 经验积累

**测试目标**: 完成项目任务并记录经验

**测试步骤**:
1. 完成项目任务
2. 验证经验记录成功
3. 验证经验内容完整
4. 验证经验可被检索

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "7:经验积累:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 8: Skill和工具调用

**测试目标**: 调用代码生成工具、测试工具、部署工具

**测试步骤**:
1. 调用代码生成工具
2. 验证工具调用成功
3. 调用测试工具
4. 调用部署工具
5. 验证工具集成顺畅

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "8:Skill和工具调用:通过" > /dev/null && echo "通过" || echo "失败")

### 场景 9: 记忆管理与对话

**测试目标**: 通过Agent对话入口进行多轮对话，验证记忆管理能力

**测试步骤**:
1. 通过Agent对话入口进行多轮对话
2. 验证Agent能够记住之前的对话内容
3. 验证Agent能够基于历史记忆进行推理
4. 验证记忆的持久化存储
5. 验证记忆检索准确
6. 验证记忆更新操作有效

**测试结果**: $(echo "${TEST_RESULTS[@]}" | grep "9:记忆管理与对话:通过" > /dev/null && echo "通过" || echo "失败")

## 问题与改进建议

### 发现的问题

EOF

# 添加发现的问题
for RESULT in "${TEST_RESULTS[@]}"; do
    SCENARIO_NUM=$(echo "$RESULT" | cut -d':' -f1)
    SCENARIO_NAME=$(echo "$RESULT" | cut -d':' -f2)
    SCENARIO_RESULT=$(echo "$RESULT" | cut -d':' -f3)
    
    if [ "$SCENARIO_RESULT" = "失败" ]; then
        echo "- 场景 $SCENARIO_NUM ($SCENARIO_NAME): 测试失败" >> "$REPORT_FILE"
    fi
done

cat >> "$REPORT_FILE" << EOF

### 改进建议

1. **功能增强**:
   - 增加更多行业特定的模板和工具
   - 增强智能体的领域知识

2. **性能优化**:
   - 优化模型调用性能
   - 改进任务调度算法

3. **用户体验**:
   - 优化对话界面
   - 提供更直观的任务管理视图

4. **系统集成**:
   - 增加更多第三方工具集成
   - 提供标准化的 API 接口

## 测试结论

- **测试通过率**: ${PASS_RATE}%
- **总体评价**: $(if [ "$FAILED_SCENARIOS" -eq 0 ]; then echo "测试通过，系统功能正常"; else echo "测试失败，存在功能问题"; fi)

---

**测试执行时间**: $TEST_END_TIME
**测试负责人**: WoAgent 测试团队
**测试环境**: 本地开发环境

EOF

echo "测试报告已生成: $REPORT_FILE"
echo ""

# 输出测试结果摘要
echo "========================================"
echo "测试结果摘要"
echo "========================================"
echo "测试场景数量: $TOTAL_SCENARIOS"
echo "通过场景数量: $PASSED_SCENARIOS"
echo "失败场景数量: $FAILED_SCENARIOS"
echo "测试通过率: ${PASS_RATE}%"
echo "测试持续时间: ${TEST_DURATION}秒"
echo "========================================"

if [ "$FAILED_SCENARIOS" -eq 0 ]; then
    echo "测试结果：全部通过 ✓"
    exit 0
else
    echo "测试结果：存在失败场景 ✗"
    exit 1
fi
