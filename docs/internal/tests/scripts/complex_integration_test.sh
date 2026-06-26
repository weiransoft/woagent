#!/bin/bash

# WoAgent 复杂集成场景测试脚本
# 完整验证工作流、智能体团队协同、交付物、任务管理、记忆、知识库经验等组件的运作

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
MAGENTA='\033[0;35m'
NC='\033[0m'

# 测试统计
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# 测试报告文件
TEST_REPORT_FILE="test-results/complex_integration_test_report_$(date +%Y%m%d_%H%M%S).txt"
mkdir -p test-results

# Gateway URL
GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"

# 全局变量
PAIRING_TOKEN=""
WORKFLOW_ID=""
AGENT_ID=""

# 初始化报告
init_report() {
    echo "WoAgent 复杂集成场景测试报告" > "$TEST_REPORT_FILE"
    echo "==========================" >> "$TEST_REPORT_FILE"
    echo "测试时间: $(date)" >> "$TEST_REPORT_FILE"
    echo "Gateway URL: $GATEWAY_URL" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"
}

# 打印函数
print_info() { echo -e "${BLUE}[INFO]${NC} $1"; }
print_success() { echo -e "${GREEN}[PASS]${NC} $1"; echo "[PASS] $1" >> "$TEST_REPORT_FILE"; }
print_error() { echo -e "${RED}[FAIL]${NC} $1"; echo "[FAIL] $1" >> "$TEST_REPORT_FILE"; }
print_warning() { echo -e "${YELLOW}[WARN]${NC} $1"; echo "[WARN] $1" >> "$TEST_REPORT_FILE"; }
print_scenario() { 
    echo ""; 
    echo -e "${CYAN}==================== $1 ====================${NC}"; 
    echo "" >> "$TEST_REPORT_FILE"; 
    echo "==================== $1 ====================" >> "$TEST_REPORT_FILE"; 
}
print_subscenario() {
    echo -e "${MAGENTA}>>> $1${NC}"
    echo ">>> $1" >> "$TEST_REPORT_FILE"
}

# 执行 curl 请求
do_curl() {
    local method="$1"
    local url="$2"
    local data="$3"
    local content_type="$4"
    local full_url="${GATEWAY_URL}${url}"
    
    if [ -n "$PAIRING_TOKEN" ]; then
        if [ "$method" = "GET" ]; then
            curl -s -H "X-Pairing-Token: $PAIRING_TOKEN" "$full_url"
        elif [ -n "$data" ]; then
            if [ -n "$content_type" ]; then
                curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -H "Content-Type: $content_type" -d "$data" "$full_url"
            else
                curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -d "$data" "$full_url"
            fi
        else
            curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" "$full_url"
        fi
    else
        if [ "$method" = "GET" ]; then
            curl -s "$full_url"
        elif [ -n "$data" ]; then
            if [ -n "$content_type" ]; then
                curl -s -X "$method" -H "Content-Type: $content_type" -d "$data" "$full_url"
            else
                curl -s -X "$method" -d "$data" "$full_url"
            fi
        else
            curl -s -X "$method" "$full_url"
        fi
    fi
}

# 测试函数
run_test() {
    local test_name="$1"
    local response="$2"
    local pattern="$3"
    local show_response="${4:-false}"
    
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    print_info "执行测试: $test_name"
    
    if [ "$show_response" = "true" ]; then
        print_info "响应: $response"
    fi
    
    if echo "$response" | grep -qE "$pattern"; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "$test_name"
        return 0
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        print_error "$test_name"
        print_error "响应: $response"
        return 1
    fi
}

# 检查 Gateway 健康状态
check_gateway_health() {
    print_info "检查 Gateway 健康状态..."
    local health_response=$(curl -s "$GATEWAY_URL/api/health")
    if echo "$health_response" | grep -q '"status":"UP"'; then
        print_success "Gateway 健康检查通过"
        return 0
    else
        print_error "Gateway 健康检查失败"
        exit 1
    fi
}

# 获取配对码和 Token
authenticate() {
    print_scenario "认证初始化"
    
    # 获取配对码
    local pairing_response=$(do_curl "GET" "/api/pair/code")
    run_test "获取配对码" "$pairing_response" '"success":true'
    
    local pairing_code=$(echo "$pairing_response" | grep -o '"pairingCode":"[^"]*' | cut -d'"' -f4)
    print_info "配对码: $pairing_code"
    
    # 使用配对码获取 Token
    local token_response=$(curl -s -X POST "$GATEWAY_URL/api/pair" -H "X-Pairing-Code: $pairing_code")
    run_test "使用配对码获取 Token" "$token_response" '"success":true'
    
    PAIRING_TOKEN=$(echo "$token_response" | grep -o '"token":"[^"]*' | cut -d'"' -f4)
    print_info "Token: ${PAIRING_TOKEN:0:30}..."
    
    # 验证 Token
    local verify_response=$(do_curl "GET" "/api/workflows")
    run_test "验证 Token 有效性" "$verify_response" '"code":"200"|"workflowId"'
}

# 场景 1: 工作流全生命周期管理
scenario_1_workflow_lifecycle() {
    print_scenario "场景 1: 工作流全生命周期管理"
    
    print_subscenario "1.1 创建复杂工作流"
    local timestamp=$(date +%s)
    WORKFLOW_ID="complex-workflow-${timestamp}"
    
    local create_response=$(do_curl "POST" "/api/workflows?workflowId=${WORKFLOW_ID}&name=ECommerceOrderWorkflow&description=OrderProcessingFlow")
    run_test "创建复杂工作流" "$create_response" '"code":"200"' true
    
    print_subscenario "1.2 获取工作流详情"
    local get_response=$(do_curl "GET" "/api/workflows/${WORKFLOW_ID}")
    run_test "获取工作流详情" "$get_response" '"workflowId":"'${WORKFLOW_ID}'"'
    
    print_subscenario "1.3 更新工作流"
    local update_response=$(do_curl "PUT" "/api/workflows/${WORKFLOW_ID}?name=ECommerceOrderWorkflowV2&description=OptimizedOrderProcessing")
    run_test "更新工作流" "$update_response" '"code":"200"'
    
    print_subscenario "1.4 验证工作流版本"
    local version_response=$(do_curl "GET" "/api/workflows/${WORKFLOW_ID}")
    run_test "验证工作流更新" "$version_response" '"name":"ECommerceOrderWorkflowV2"'
    
    print_subscenario "1.5 执行工作流"
    local execute_response=$(do_curl "POST" "/api/workflows/${WORKFLOW_ID}/execute" '{"orderId":"ORD-001","amount":199.99}' "application/json")
    run_test "执行工作流" "$execute_response" '"code":"200"|"executionId"' true
    
    print_subscenario "1.6 获取所有工作流"
    local list_response=$(do_curl "GET" "/api/workflows")
    run_test "获取工作流列表" "$list_response" '"'${WORKFLOW_ID}'"'
}

# 场景 2: 智能体团队协同
scenario_2_agent_team_collaboration() {
    print_scenario "场景 2: 智能体团队协同"
    
    print_subscenario "2.1 获取智能体列表"
    local agent_list_response=$(do_curl "GET" "/api/agents")
    run_test "获取智能体列表" "$agent_list_response" '"code":"200"'
    
    print_subscenario "2.2 获取智能体详情"
    # 检查响应中是否有智能体数据
    local data_content=$(echo "$agent_list_response" | grep -o '"data":{[^}]*}')
    if [ "$data_content" != '"data":{}' ]; then
        # 从列表中获取第一个智能体ID
        local first_agent_id=$(echo "$agent_list_response" | grep -o '"data":{[^}]*"[^"]*":{' | head -1 | grep -o '"[a-zA-Z0-9_-]*":{' | tail -1 | tr -d '":{' | tr -d ' ')
        if [ -n "$first_agent_id" ] && [ "$first_agent_id" != "data" ]; then
            AGENT_ID="$first_agent_id"
            print_info "找到智能体ID: $AGENT_ID"
            local agent_detail_response=$(do_curl "GET" "/api/agents/${AGENT_ID}")
            run_test "获取智能体详情" "$agent_detail_response" '"code":"200"'
        else
            print_warning "无法提取智能体ID，跳过智能体详情测试"
            AGENT_ID=""
        fi
    else
        print_warning "系统中没有智能体，跳过智能体相关测试"
        AGENT_ID=""
    fi
    
    print_subscenario "2.3 启动智能体"
    if [ -n "$AGENT_ID" ]; then
        local start_response=$(do_curl "POST" "/api/agents/${AGENT_ID}/start")
        run_test "启动智能体" "$start_response" '"code":"200"|"success":true'
    fi
    
    print_subscenario "2.4 执行智能体任务"
    if [ -n "$AGENT_ID" ]; then
        local task_response=$(do_curl "POST" "/api/agents/${AGENT_ID}/execute" '{"taskType":"analysis","content":"Analyze user order data","priority":"high"}' "application/json")
        run_test "执行智能体任务" "$task_response" '"code":"200"' true
    fi
    
    print_subscenario "2.5 停止智能体"
    if [ -n "$AGENT_ID" ]; then
        local stop_response=$(do_curl "POST" "/api/agents/${AGENT_ID}/stop")
        run_test "停止智能体" "$stop_response" '"code":"200"|"success":true'
    fi
}

# 场景 3: 任务管理系统
scenario_3_task_management() {
    print_scenario "场景 3: 任务管理系统"
    
    print_subscenario "3.1 LLM 任务处理"
    local llm_response=$(do_curl "POST" "/api/llm/chat" '{"messages":[{"role":"user","content":"Create a task: analyze weekly sales data"}],"model":"glm-5","stream":false}' "application/json")
    run_test "LLM 任务创建请求" "$llm_response" '"code":"200"|"content"' true
    
    print_subscenario "3.2 获取模型列表"
    local models_response=$(do_curl "GET" "/api/llm/models")
    run_test "获取 LLM 模型列表" "$models_response" '"code":"200"'
}

# 场景 4: 知识库管理
scenario_4_knowledge_base() {
    print_scenario "场景 4: 知识库管理"
    
    print_subscenario "4.1 获取 Prompt 列表"
    local prompts_response=$(do_curl "GET" "/api/prompts")
    run_test "获取 Prompt 列表" "$prompts_response" '"code":"200"'
    
    print_subscenario "4.2 获取特定 Prompt"
    local prompt_response=$(do_curl "GET" "/api/prompts/system")
    run_test "获取系统 Prompt" "$prompt_response" '"code":"200"'
    
    print_subscenario "4.3 获取技能列表"
    local skills_response=$(do_curl "GET" "/api/skills")
    run_test "获取技能列表" "$skills_response" '"code":"200"'
}

# 场景 5: 工作流与智能体集成
scenario_5_workflow_agent_integration() {
    print_scenario "场景 5: 工作流与智能体集成"
    
    print_subscenario "5.1 在工作流中调用智能体"
    if [ -n "$WORKFLOW_ID" ] && [ -n "$AGENT_ID" ]; then
        local integration_response=$(do_curl "POST" "/api/workflows/${WORKFLOW_ID}/execute" "{\"agentId\":\"${AGENT_ID}\",\"task\":\"process_order\",\"context\":{\"orderId\":\"ORD-002\"}}" "application/json")
        run_test "工作流调用智能体" "$integration_response" '"code":"200"' true
    else
        print_warning "工作流ID或智能体ID为空，跳过集成测试"
    fi
}

# 场景 6: 并发压力测试
scenario_6_concurrent_stress_test() {
    print_scenario "场景 6: 并发压力测试"
    
    print_subscenario "6.1 并发创建工作流"
    local pids=()
    local concurrent_count=5
    
    for i in $(seq 1 $concurrent_count); do
        local wf_id="concurrent-wf-$(date +%s)-${i}"
        (do_curl "POST" "/api/workflows?workflowId=${wf_id}&name=ConcurrentWorkflow${i}&description=ConcurrentTest") &
        pids+=($!)
    done
    
    local success_count=0
    for pid in "${pids[@]}"; do
        if wait $pid; then
            ((success_count++))
        fi
    done
    
    if [ $success_count -eq $concurrent_count ]; then
        print_success "并发创建工作流 (${concurrent_count}个)"
    else
        print_error "并发创建工作流 (成功: ${success_count}/${concurrent_count})"
    fi
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    print_subscenario "6.2 并发 API 调用"
    local api_pids=()
    
    for i in $(seq 1 10); do
        (do_curl "GET" "/api/health" > /dev/null) &
        api_pids+=($!)
    done
    
    local api_success=0
    for pid in "${api_pids[@]}"; do
        if wait $pid; then
            ((api_success++))
        fi
    done
    
    if [ $api_success -eq 10 ]; then
        print_success "并发 API 调用 (10次)"
    else
        print_error "并发 API 调用 (成功: ${api_success}/10)"
    fi
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
}

# 场景 7: 错误处理和边界测试
scenario_7_error_handling() {
    print_scenario "场景 7: 错误处理和边界测试"
    
    print_subscenario "7.1 访问不存在的工作流"
    local not_found_response=$(do_curl "GET" "/api/workflows/non-existent-workflow-id")
    run_test "不存在的工作流处理" "$not_found_response" '"code":"[45]'
    
    print_subscenario "7.2 访问不存在的智能体"
    local agent_not_found=$(do_curl "GET" "/api/agents/non-existent-agent")
    run_test "不存在的智能体处理" "$agent_not_found" '"code":"[45]'
    
    print_subscenario "7.3 删除不存在的工作流"
    local delete_not_exist=$(do_curl "DELETE" "/api/workflows/non-existent-workflow")
    run_test "删除不存在的工作流" "$delete_not_exist" '"code":"[45]'
}

# 场景 8: 数据一致性和清理
scenario_8_data_cleanup() {
    print_scenario "场景 8: 数据一致性和清理"
    
    print_subscenario "8.1 删除测试工作流"
    if [ -n "$WORKFLOW_ID" ]; then
        local delete_response=$(do_curl "DELETE" "/api/workflows/${WORKFLOW_ID}")
        run_test "删除测试工作流" "$delete_response" '"code":"200"|"data":true'
        
        local verify_delete=$(do_curl "GET" "/api/workflows/${WORKFLOW_ID}")
        run_test "验证工作流已删除" "$verify_delete" '"code":"[45]'
    fi
    
    print_subscenario "8.2 清理并发测试数据"
    local workflows_response=$(do_curl "GET" "/api/workflows")
    local concurrent_workflows=$(echo "$workflows_response" | grep -o '"concurrent-wf-[^"]*"' | tr -d '"' || true)
    
    local cleanup_count=0
    for wf_id in $concurrent_workflows; do
        do_curl "DELETE" "/api/workflows/${wf_id}" > /dev/null 2>&1
        ((cleanup_count++))
    done
    
    print_info "清理了 ${cleanup_count} 个并发测试工作流"
}

# 场景 9: 性能基准测试
scenario_9_performance_benchmark() {
    print_scenario "场景 9: 性能基准测试"
    
    print_subscenario "9.1 API 响应时间测试"
    local start_time=$(date +%s%N)
    local health_response=$(do_curl "GET" "/api/health")
    local end_time=$(date +%s%N)
    local duration=$(( (end_time - start_time) / 1000000 ))
    
    if [ $duration -lt 1000 ]; then
        print_success "API 响应时间 (${duration}ms < 1000ms)"
    else
        print_error "API 响应时间 (${duration}ms >= 1000ms)"
    fi
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    print_subscenario "9.2 工作流操作响应时间"
    local timestamp=$(date +%s)
    local perf_wf_id="perf-test-${timestamp}"
    
    start_time=$(date +%s%N)
    local perf_create=$(do_curl "POST" "/api/workflows?workflowId=${perf_wf_id}&name=PerfTest&description=Test")
    end_time=$(date +%s%N)
    local create_duration=$(( (end_time - start_time) / 1000000 ))
    
    if [ $create_duration -lt 2000 ]; then
        print_success "工作流创建响应时间 (${create_duration}ms < 2000ms)"
    else
        print_error "工作流创建响应时间 (${create_duration}ms >= 2000ms)"
    fi
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    do_curl "DELETE" "/api/workflows/${perf_wf_id}" > /dev/null 2>&1
}

# 场景 10: 端到端业务流程
scenario_10_end_to_end_business_flow() {
    print_scenario "场景 10: 端到端业务流程"
    
    print_subscenario "10.1 完整业务流程"
    
    local e2e_timestamp=$(date +%s)
    local e2e_workflow_id="e2e-workflow-${e2e_timestamp}"
    
    local create_wf=$(do_curl "POST" "/api/workflows?workflowId=${e2e_workflow_id}&name=EndToEndTestWorkflow&description=CompleteBusinessFlowTest")
    run_test "E2E: 创建工作流" "$create_wf" '"code":"200"'
    
    local get_wf=$(do_curl "GET" "/api/workflows/${e2e_workflow_id}")
    run_test "E2E: 获取工作流" "$get_wf" '"workflowId":"'${e2e_workflow_id}'"'
    
    local exec_wf=$(do_curl "POST" "/api/workflows/${e2e_workflow_id}/execute" '{"businessType":"order_processing","data":{"customerId":"C001","items":[{"sku":"SKU001","qty":2}]}}' "application/json")
    run_test "E2E: 执行工作流" "$exec_wf" '"code":"200"'
    
    local update_wf=$(do_curl "PUT" "/api/workflows/${e2e_workflow_id}?name=EndToEndTestWorkflowCompleted&description=FlowExecuted")
    run_test "E2E: 更新工作流状态" "$update_wf" '"code":"200"'
    
    local delete_wf=$(do_curl "DELETE" "/api/workflows/${e2e_workflow_id}")
    run_test "E2E: 删除工作流" "$delete_wf" '"code":"200"'
    
    print_subscenario "10.2 验证业务流程数据一致性"
    local verify_deleted=$(do_curl "GET" "/api/workflows/${e2e_workflow_id}")
    run_test "E2E: 验证数据清理" "$verify_deleted" '"code":"[45]'
}

# 生成测试报告
print_test_summary() {
    echo ""
    echo -e "${CYAN}==================== 测试统计 ====================${NC}"
    echo ""
    
    local pass_rate=0
    if [ $TOTAL_TESTS -gt 0 ]; then
        pass_rate=$(( PASSED_TESTS * 100 / TOTAL_TESTS ))
    fi
    
    echo -e "总测试数: ${TOTAL_TESTS}"
    echo -e "通过: ${GREEN}${PASSED_TESTS}${NC}"
    echo -e "失败: ${RED}${FAILED_TESTS}${NC}"
    echo -e "通过率: ${pass_rate}%"
    echo ""
    
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 测试统计 ====================" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"
    echo "总测试数: $TOTAL_TESTS" >> "$TEST_REPORT_FILE"
    echo "通过: $PASSED_TESTS" >> "$TEST_REPORT_FILE"
    echo "失败: $FAILED_TESTS" >> "$TEST_REPORT_FILE"
    echo "通过率: ${pass_rate}%" >> "$TEST_REPORT_FILE"
    
    if [ $FAILED_TESTS -eq 0 ]; then
        echo -e "${GREEN}所有测试通过!${NC}"
        echo "" >> "$TEST_REPORT_FILE"
        echo "所有测试通过!" >> "$TEST_REPORT_FILE"
        return 0
    else
        echo -e "${YELLOW}有 ${FAILED_TESTS} 个测试失败，请检查日志${NC}"
        echo "" >> "$TEST_REPORT_FILE"
        echo "有 ${FAILED_TESTS} 个测试失败，请检查日志" >> "$TEST_REPORT_FILE"
        return 1
    fi
}

# 主函数
main() {
    echo "WoAgent 复杂集成场景测试"
    echo "======================"
    echo ""
    
    init_report
    check_gateway_health
    authenticate
    
    scenario_1_workflow_lifecycle
    scenario_2_agent_team_collaboration
    scenario_3_task_management
    scenario_4_knowledge_base
    scenario_5_workflow_agent_integration
    scenario_6_concurrent_stress_test
    scenario_7_error_handling
    scenario_8_data_cleanup
    scenario_9_performance_benchmark
    scenario_10_end_to_end_business_flow
    
    print_test_summary
    
    echo ""
    echo -e "${BLUE}测试报告已保存到: ${TEST_REPORT_FILE}${NC}"
    
    if [ $FAILED_TESTS -eq 0 ]; then
        exit 0
    else
        exit 1
    fi
}

main "$@"
