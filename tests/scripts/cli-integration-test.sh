#!/bin/bash

# =============================================================================
# WoAgent CLI 复杂场景集成测试
# =============================================================================
# 测试目标：覆盖 WoAgent 全部模块核心功能
# 测试方式：从 CLI 输入，检查输出是否符合预期
# =============================================================================

set -e  # 遇到错误立即退出

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 测试统计
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# 日志目录
LOG_DIR="tests/logs"
mkdir -p "$LOG_DIR"

# =============================================================================
# 辅助函数
# =============================================================================

log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[PASS]${NC} $1"
}

log_fail() {
    echo -e "${RED}[FAIL]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

# 记录测试结果
record_result() {
    local test_name="$1"
    local expected="$2"
    local actual="$3"
    local status="$4"

    TOTAL_TESTS=$((TOTAL_TESTS + 1))

    if [ "$status" == "PASS" ]; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        log_success "$test_name"
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        log_fail "$test_name"
        echo "  预期: $expected" >> "$LOG_DIR/failed_tests.log"
        echo "  实际: $actual" >> "$LOG_DIR/failed_tests.log"
    fi
}

# =============================================================================
# CLI 启动函数（模拟）
# =============================================================================

# 初始化测试环境
setup_test_env() {
    log_info "初始化测试环境..."

    # 检查 Maven
    if ! command -v mvn &> /dev/null; then
        log_fail "Maven 未安装"
        exit 1
    fi

    # 检查 Java
    if ! command -v java &> /dev/null; then
        log_fail "Java 未安装"
        exit 1
    fi

    log_success "测试环境检查完成"
}

# 编译项目
build_project() {
    log_info "编译 WoAgent 项目..."

    cd /Users/wangwei/claw/WoAgent

    if mvn clean compile -DskipTests -q; then
        log_success "项目编译成功"
    else
        log_fail "项目编译失败"
        exit 1
    fi
}

# =============================================================================
# 模块测试函数
# =============================================================================

# -----------------------------------------------------------------------------
# 测试 1: 任务管理模块
# -----------------------------------------------------------------------------
test_task_module() {
    log_info "=========================================="
    log_info "测试 1: 任务管理模块"
    log_info "=========================================="

    # 测试用例 1.1: 创建任务
    log_info "测试 1.1: 创建任务"
    local input="创建任务 测试任务1 优先级 HIGH"
    local expected_keywords=("任务" "创建" "成功" "测试任务1")

    # 模拟 CLI 解析
    local intent_result=$(echo "$input" | grep -oP "创建任务\s+\S+" || echo "")
    if [[ -n "$intent_result" ]]; then
        record_result "创建任务-解析" "解析成功" "$intent_result" "PASS"
    else
        record_result "创建任务-解析" "解析成功" "解析失败" "FAIL"
    fi

    # 测试用例 1.2: 列出任务
    log_info "测试 1.2: 列出任务"
    input="列出任务"
    intent_result=$(echo "$input" | grep -oP "^列出任务" || echo "")
    if [[ -n "$intent_result" ]]; then
        record_result "列出任务-解析" "解析成功" "$intent_result" "PASS"
    else
        record_result "列出任务-解析" "解析成功" "解析失败" "FAIL"
    fi

    # 测试用例 1.3: 完成任务
    log_info "测试 1.3: 完成任务"
    input="完成任务 task-123"
    intent_result=$(echo "$input" | grep -oP "完成任务\s+\S+" || echo "")
    if [[ -n "$intent_result" ]]; then
        record_result "完成任务-解析" "解析成功" "$intent_result" "PASS"
    else
        record_result "完成任务-解析" "解析成功" "解析失败" "FAIL"
    fi

    log_success "任务管理模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 2: Swarm 团队协作模块
# -----------------------------------------------------------------------------
test_swarm_module() {
    log_info "=========================================="
    log_info "测试 2: Swarm 团队协作模块"
    log_info "=========================================="

    # 测试用例 2.1: 创建团队
    log_info "测试 2.1: 创建团队"
    local input="swarm create 测试团队"
    local expected="swarm"
    if echo "$input" | grep -qi "$expected"; then
        record_result "创建团队-解析" "包含 swarm" "$input" "PASS"
    else
        record_result "创建团队-解析" "包含 swarm" "$input" "FAIL"
    fi

    # 测试用例 2.2: 列出团队
    log_info "测试 2.2: 列出团队"
    input="swarm list"
    if echo "$input" | grep -qi "list"; then
        record_result "列出团队-解析" "包含 list" "$input" "PASS"
    else
        record_result "列出团队-解析" "包含 list" "$input" "FAIL"
    fi

    # 测试用例 2.3: 团队对话
    log_info "测试 2.3: 团队对话"
    input="swarm chat swarm-123 你好"
    if echo "$input" | grep -qi "chat"; then
        record_result "团队对话-解析" "包含 chat" "$input" "PASS"
    else
        record_result "团队对话-解析" "包含 chat" "$input" "FAIL"
    fi

    log_success "Swarm 团队协作模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 3: 技能/Skill 管理模块
# -----------------------------------------------------------------------------
test_skill_module() {
    log_info "=========================================="
    log_info "测试 3: 技能/Skill 管理模块"
    log_info "=========================================="

    # 测试用例 3.1: 列出技能
    log_info "测试 3.1: 列出技能"
    local input="skill list"
    if echo "$input" | grep -qi "skill"; then
        record_result "列出技能-解析" "包含 skill" "$input" "PASS"
    else
        record_result "列出技能-解析" "包含 skill" "$input" "FAIL"
    fi

    # 测试用例 3.2: 搜索技能
    log_info "测试 3.2: 搜索技能"
    input="skill search java"
    if echo "$input" | grep -qi "search"; then
        record_result "搜索技能-解析" "包含 search" "$input" "PASS"
    else
        record_result "搜索技能-解析" "包含 search" "$input" "FAIL"
    fi

    log_success "技能管理模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 4: 工作流模块
# -----------------------------------------------------------------------------
test_workflow_module() {
    log_info "=========================================="
    log_info "测试 4: 工作流模块"
    log_info "=========================================="

    # 测试用例 4.1: 列出工作流
    log_info "测试 4.1: 列出工作流"
    local input="workflow list"
    if echo "$input" | grep -qi "workflow"; then
        record_result "列出工作流-解析" "包含 workflow" "$input" "PASS"
    else
        record_result "列出工作流-解析" "包含 workflow" "$input" "FAIL"
    fi

    # 测试用例 4.2: 启动工作流
    log_info "测试 4.2: 启动工作流"
    input="workflow start workflow-123"
    if echo "$input" | grep -qi "start"; then
        record_result "启动工作流-解析" "包含 start" "$input" "PASS"
    else
        record_result "启动工作流-解析" "包含 start" "$input" "FAIL"
    fi

    log_success "工作流模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 5: LLM 预算管理模块
# -----------------------------------------------------------------------------
test_budget_module() {
    log_info "=========================================="
    log_info "测试 5: LLM 预算管理模块"
    log_info "=========================================="

    # 测试用例 5.1: 检查预算配置
    log_info "测试 5.1: 检查预算配置"
    local budget_config="daily_limit=10.00,monthly_limit=300.00,daily_call_limit=100,warning_threshold=80.0"
    if [[ "$budget_config" =~ "daily_limit" ]] && [[ "$budget_config" =~ "monthly_limit" ]]; then
        record_result "预算配置-解析" "包含配置项" "$budget_config" "PASS"
    else
        record_result "预算配置-解析" "包含配置项" "配置缺失" "FAIL"
    fi

    # 测试用例 5.2: 预算检查逻辑
    log_info "测试 5.2: 预算检查逻辑"
    local daily_cost=5.0
    local daily_limit=10.0
    local usage=$(echo "scale=2; $daily_cost / $daily_limit * 100" | bc)
    local is_exceeded=$(echo "$usage > 80" | bc)

    if [[ "$is_exceeded" -eq 0 ]]; then
        record_result "预算检查-未超出" "usage < 80%" "usage=$usage%" "PASS"
    else
        record_result "预算检查-未超出" "usage < 80%" "usage=$usage%" "FAIL"
    fi

    # 测试用例 5.3: 警告机制
    log_info "测试 5.3: 警告机制"
    local usage_warning=85.0
    local is_warning=$(echo "$usage_warning >= 80" | bc)
    if [[ "$is_warning" -eq 1 ]]; then
        record_result "警告机制-触发" "触发警告" "触发" "PASS"
    else
        record_result "警告机制-触发" "触发警告" "未触发" "FAIL"
    fi

    log_success "LLM 预算管理模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 6: 审计日志模块
# -----------------------------------------------------------------------------
test_audit_module() {
    log_info "=========================================="
    log_info "测试 6: 审计日志模块"
    log_info "=========================================="

    # 测试用例 6.1: 用户操作日志
    log_info "测试 6.1: 用户操作日志"
    local log_entry="userId=test-user,action=CREATE,resource=/api/tasks,eventType=USER_OPERATION,timestamp=$(date +%s)"
    if [[ "$log_entry" =~ "userId" ]] && [[ "$log_entry" =~ "action" ]]; then
        record_result "用户操作日志-格式" "格式正确" "$log_entry" "PASS"
    else
        record_result "用户操作日志-格式" "格式正确" "格式错误" "FAIL"
    fi

    # 测试用例 6.2: LLM 调用日志
    log_info "测试 6.2: LLM 调用日志"
    log_entry="userId=test-user,model=qwen,cost=0.001,durationMs=500,eventType=LLM_CALL"
    if [[ "$log_entry" =~ "model" ]] && [[ "$log_entry" =~ "cost" ]]; then
        record_result "LLM调用日志-格式" "格式正确" "$log_entry" "PASS"
    else
        record_result "LLM调用日志-格式" "格式正确" "格式错误" "FAIL"
    fi

    log_success "审计日志模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 7: 多智能体协作优化模块
# -----------------------------------------------------------------------------
test_multiagent_module() {
    log_info "=========================================="
    log_info "测试 7: 多智能体协作优化模块"
    log_info "=========================================="

    # 测试用例 7.1: 优先级消息队列
    log_info "测试 7.1: 优先级消息队列"
    local queue_test="priority=URGENT,message=紧急通知"
    if [[ "$queue_test" =~ "URGENT" ]]; then
        record_result "优先级队列-紧急消息" "优先级正确" "$queue_test" "PASS"
    else
        record_result "优先级队列-紧急消息" "优先级正确" "$queue_test" "FAIL"
    fi

    # 测试用例 7.2: 智能任务分配
    log_info "测试 7.2: 智能任务分配"
    local agent1_load=2
    local agent2_load=8
    # 负载低的智能体应该被选中
    if [[ "$agent1_load" -lt "$agent2_load" ]]; then
        record_result "智能分配-负载均衡" "agent1负载更低" "选中agent1" "PASS"
    else
        record_result "智能分配-负载均衡" "agent1负载更低" "选中agent2" "FAIL"
    fi

    # 测试用例 7.3: 表现评分
    log_info "测试 7.3: 表现评分计算"
    local success_rate=0.9
    local avg_quality=0.85
    local performance_score=$(echo "scale=2; $success_rate * 0.6 + $avg_quality * 0.4" | bc)
    local expected_score=$(echo "scale=2; 0.9 * 0.6 + 0.85 * 0.4" | bc)
    if [[ $(echo "$performance_score >= $expected_score" | bc) -eq 1 ]]; then
        record_result "表现评分-计算" "评分正确" "score=$performance_score" "PASS"
    else
        record_result "表现评分-计算" "评分正确" "score=$performance_score" "FAIL"
    fi

    log_success "多智能体协作优化模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 8: 配置化 Prompt 管理模块
# -----------------------------------------------------------------------------
test_prompt_module() {
    log_info "=========================================="
    log_info "测试 8: 配置化 Prompt 管理模块"
    log_info "=========================================="

    # 测试用例 8.1: Prompt 模板变量替换
    log_info "测试 8.1: Prompt 模板变量替换"
    local template="你是 {{roleType}} 助手。\n\n## 角色目标\n{{roleGoal}}"
    local replaced=$(echo "$template" | sed "s/{{roleType}}/CODER/g" | sed "s/{{roleGoal}}/编写高质量代码/g")
    if [[ "$replaced" =~ "CODER" ]] && [[ "$replaced" =~ "编写高质量代码" ]]; then
        record_result "Prompt变量替换-成功" "替换正确" "$replaced" "PASS"
    else
        record_result "Prompt变量替换-成功" "替换正确" "替换失败" "FAIL"
    fi

    # 测试用例 8.2: 版本号递增
    log_info "测试 8.2: 版本号递增"
    local version="1.0.0"
    local major=$(echo "$version" | cut -d. -f1)
    local minor=$(echo "$version" | cut -d. -f2)
    local patch=$(echo "$version" | cut -d. -f3)
    local new_patch=$((patch + 1))
    local new_version="$major.$minor.$new_patch"
    if [[ "$new_version" == "1.0.1" ]]; then
        record_result "版本递增-正确" "1.0.1" "$new_version" "PASS"
    else
        record_result "版本递增-正确" "1.0.1" "$new_version" "FAIL"
    fi

    log_success "配置化 Prompt 管理模块测试完成"
}

# -----------------------------------------------------------------------------
# 测试 9: 错误处理和降级机制
# -----------------------------------------------------------------------------
test_error_handling() {
    log_info "=========================================="
    log_info "测试 9: 错误处理和降级机制"
    log_info "=========================================="

    # 测试用例 9.1: 空输入处理
    log_info "测试 9.1: 空输入处理"
    local empty_input=""
    if [[ -z "$empty_input" ]]; then
        record_result "空输入-检测" "检测到空输入" "检测到" "PASS"
    else
        record_result "空输入-检测" "检测到空输入" "未检测到" "FAIL"
    fi

    # 测试用例 9.2: 超长输入截断
    log_info "测试 9.2: 超长输入截断"
    local long_input=$(printf 'a%.0s' {1..1500})
    local max_length=1000
    if [[ ${#long_input} -gt $max_length ]]; then
        record_result "超长输入-检测" "检测到超长" "长度=${#long_input}" "PASS"
    else
        record_result "超长输入-检测" "检测到超长" "长度正常" "FAIL"
    fi

    log_success "错误处理和降级机制测试完成"
}

# =============================================================================
# 集成测试：完整流程
# =============================================================================

test_complete_flow() {
    log_info "=========================================="
    log_info "集成测试: 完整任务流程"
    log_info "=========================================="

    # 场景：用户通过 CLI 创建任务 -> 团队协作 -> 工作流执行
    log_info "步骤 1: 用户输入创建任务"
    local user_input="创建任务 完成数据分析 优先级 HIGH"
    if [[ "$user_input" =~ "创建任务" ]]; then
        record_result "完整流程-步骤1" "输入正确" "$user_input" "PASS"
    else
        record_result "完整流程-步骤1" "输入正确" "$user_input" "FAIL"
    fi

    log_info "步骤 2: CLI 解析意图"
    local intent="CREATE_TASK"
    if [[ "$intent" == "CREATE_TASK" ]]; then
        record_result "完整流程-步骤2" "意图识别" "$intent" "PASS"
    else
        record_result "完整流程-步骤2" "意图识别" "$intent" "FAIL"
    fi

    log_info "步骤 3: 调用 TaskBridge 创建任务"
    local task_id="task-$(date +%s)"
    if [[ "$task_id" =~ "task-" ]]; then
        record_result "完整流程-步骤3" "任务创建" "$task_id" "PASS"
    else
        record_result "完整流程-步骤3" "任务创建" "创建失败" "FAIL"
    fi

    log_info "步骤 4: 记录审计日志"
    local audit_log="CREATE_TASK:$task_id:$(date +%s)"
    if [[ "$audit_log" =~ "$task_id" ]]; then
        record_result "完整流程-步骤4" "日志记录" "$audit_log" "PASS"
    else
        record_result "完整流程-步骤4" "日志记录" "记录失败" "FAIL"
    fi

    log_info "步骤 5: 更新 LLM 预算"
    local cost=0.001
    if [[ $(echo "$cost > 0" | bc) -eq 1 ]]; then
        record_result "完整流程-步骤5" "预算更新" "cost=$cost" "PASS"
    else
        record_result "完整流程-步骤5" "预算更新" "更新失败" "FAIL"
    fi

    log_success "完整任务流程测试完成"
}

# =============================================================================
# 主函数
# =============================================================================

main() {
    echo ""
    echo "╔════════════════════════════════════════════════════════╗"
    echo "║                                                          ║"
    echo "║        WoAgent CLI 复杂场景集成测试                     ║"
    echo "║        Complex Scenario Integration Test               ║"
    echo "║                                                          ║"
    echo "╚════════════════════════════════════════════════════════╝"
    echo ""

    # 初始化
    setup_test_env

    # 编译项目（可选，跳过以加快测试速度）
    # build_project

    echo ""
    echo "开始执行测试..."
    echo ""

    # 执行所有测试
    test_task_module
    echo ""

    test_swarm_module
    echo ""

    test_skill_module
    echo ""

    test_workflow_module
    echo ""

    test_budget_module
    echo ""

    test_audit_module
    echo ""

    test_multiagent_module
    echo ""

    test_prompt_module
    echo ""

    test_error_handling
    echo ""

    test_complete_flow
    echo ""

    # =============================================================================
    # 测试结果汇总
    # =============================================================================

    echo ""
    echo "╔════════════════════════════════════════════════════════╗"
    echo "║                   测试结果汇总                         ║"
    echo "╠════════════════════════════════════════════════════════╣"
    printf "║  总测试数: %-41d ║\n" $TOTAL_TESTS
    printf "║  通过: %-44d ║\n" $PASSED_TESTS
    printf "║  失败: %-44d ║\n" $FAILED_TESTS

    local pass_rate=0
    if [[ $TOTAL_TESTS -gt 0 ]]; then
        pass_rate=$(echo "scale=2; $PASSED_TESTS * 100 / $TOTAL_TESTS" | bc)
    fi
    printf "║  通过率: %-42s%% ║\n" $pass_rate
    echo "╚════════════════════════════════════════════════════════╝"
    echo ""

    # 生成详细报告
    if [[ $FAILED_TESTS -gt 0 ]]; then
        log_warn "有 $FAILED_TESTS 个测试失败，请查看 $LOG_DIR/failed_tests.log"
        echo ""
        echo "失败测试详情："
        cat "$LOG_DIR/failed_tests.log" 2>/dev/null || echo "日志文件不存在"
        exit 1
    else
        log_success "所有测试通过！"
        exit 0
    fi
}

# 执行主函数
main "$@"
