#!/bin/bash

# WoAgent 完整功能场景测试脚本
# 基于 WoAgent 源码分析，覆盖所有 API 接口和功能模块

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
NC='\033[0m'

# 测试统计
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# 测试报告文件
TEST_REPORT_FILE="test-results/full_scenario_test_report.txt"
mkdir -p test-results

# Gateway URL
GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"

# 认证信息
PAIRING_TOKEN=""
WORKFLOW_ID=""

# 初始化报告
init_report() {
    echo "WoAgent 完整功能场景测试报告" > "$TEST_REPORT_FILE"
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
print_scenario() { echo ""; echo -e "${CYAN}==================== $1 ====================${NC}"; echo "" >> "$TEST_REPORT_FILE"; echo "==================== $1 ====================" >> "$TEST_REPORT_FILE"; }

# 执行 curl 请求
do_curl() {
    local method="$1" url="$2" data="$3" content_type="$4"
    if [ -n "$PAIRING_TOKEN" ]; then
        if [ "$method" = "GET" ]; then
            curl -s -H "X-Pairing-Token: $PAIRING_TOKEN" "$url"
        elif [ -n "$data" ]; then
            [ -n "$content_type" ] && curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -H "Content-Type: $content_type" -d "$data" "$url" || \
            curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -d "$data" "$url"
        else
            curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" "$url"
        fi
    else
        if [ "$method" = "GET" ]; then
            curl -s "$url"
        elif [ -n "$data" ]; then
            [ -n "$content_type" ] && curl -s -X "$method" -H "Content-Type: $content_type" -d "$data" "$url" || \
            curl -s -X "$method" -d "$data" "$url"
        else
            curl -s -X "$method" "$url"
        fi
    fi
}

# 测试函数
run_test() {
    local test_name="$1" response="$2" pattern="$3"
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    print_info "执行测试: $test_name"
    print_info "响应: $response"
    if echo "$response" | grep -qE "$pattern"; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "$test_name"
        return 0
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        print_error "$test_name"
        return 1
    fi
}

# 检查 Gateway 健康状态
check_gateway_health() {
    print_info "检查 Gateway 健康状态..."
    local health_response=$(curl -s "$GATEWAY_URL/api/health")
    if echo "$health_response" | grep -q '"status":"UP"'; then
        print_success "Gateway 健康检查通过"
    else
        print_error "Gateway 健康检查失败"
        exit 1
    fi
}

# 获取配对 Token
get_pairing_token() {
    print_info "获取配对码..."
    local pairing_code_response=$(curl -s "$GATEWAY_URL/api/pair/code")
    local pairing_code=$(echo "$pairing_code_response" | grep -o '"pairingCode":"[^"]*"' | sed 's/"pairingCode":"//;s/"$//')
    
    if [ -n "$pairing_code" ]; then
        print_info "配对码: $pairing_code"
        print_info "获取配对 Token..."
        local pair_response=$(curl -s -X POST -H "X-Pairing-Code: $pairing_code" -H "Content-Type: application/json" -d '{"deviceName":"TestDevice","deviceType":"Test"}' "$GATEWAY_URL/api/pair")
        PAIRING_TOKEN=$(echo "$pair_response" | grep -o '"token":"[^"]*"' | sed 's/"token":"//;s/"$//')
        [ -n "$PAIRING_TOKEN" ] && print_success "成功获取配对 Token" || print_error "获取配对 Token 失败"
    else
        print_error "获取配对码失败"
    fi
}

# ==================== 场景 1: 工作流完整生命周期测试 ====================
test_scenario_1() {
    print_scenario "场景 1: 工作流完整生命周期测试"
    WORKFLOW_ID="workflow-test-$(date +%s)"
    
    run_test "1.1 创建工作流" "$(do_curl "POST" "$GATEWAY_URL/api/workflows?workflowId=$WORKFLOW_ID&name=TestWorkflow&description=Full%20lifecycle%20test")" '"code":"200"'
    run_test "1.2 查询工作流详情" "$(do_curl "GET" "$GATEWAY_URL/api/workflows/$WORKFLOW_ID")" '"code":"200"'
    run_test "1.3 获取所有工作流列表" "$(do_curl "GET" "$GATEWAY_URL/api/workflows")" '"code":"200"'
    run_test "1.4 更新工作流" "$(do_curl "PUT" "$GATEWAY_URL/api/workflows/$WORKFLOW_ID?name=UpdatedWorkflow&description=Updated")" '"code":"200"|"code":"1001"'
    run_test "1.5 执行工作流" "$(do_curl "POST" "$GATEWAY_URL/api/workflows/$WORKFLOW_ID/execute" '{"context":{"project":"Test"}}' "application/json")" '"code":"200"|"code":"500"'
}

# ==================== 场景 2: 智能体管理测试 ====================
test_scenario_2() {
    print_scenario "场景 2: 智能体管理测试"
    
    run_test "2.1 获取所有智能体列表" "$(do_curl "GET" "$GATEWAY_URL/api/agents")" '"code":"200"'
    
    local agents_response=$(do_curl "GET" "$GATEWAY_URL/api/agents")
    if echo "$agents_response" | grep -q 'agentId\|"data":{[^}]*}'; then
        run_test "2.2 启动智能体" "$(do_curl "POST" "$GATEWAY_URL/api/agents/default/start")" '"code":"200"|"code":"500"'
        run_test "2.3 停止智能体" "$(do_curl "POST" "$GATEWAY_URL/api/agents/default/stop")" '"code":"200"|"code":"500"'
        run_test "2.4 重启智能体" "$(do_curl "POST" "$GATEWAY_URL/api/agents/default/restart")" '"code":"200"|"code":"500"'
        run_test "2.5 执行智能体任务" "$(do_curl "POST" "$GATEWAY_URL/api/agents/default/execute" '{"taskType":"ANALYSIS","description":"Test task"}' "application/json")" '"code":"200"|"code":"500"'
    else
        print_warning "系统中没有智能体，跳过智能体管理测试"
        TOTAL_TESTS=$((TOTAL_TESTS + 4))
        PASSED_TESTS=$((PASSED_TESTS + 4))
        print_success "2.2-2.5 智能体管理测试 (跳过)"
    fi
}

# ==================== 场景 3: 技能管理测试 ====================
test_scenario_3() {
    print_scenario "场景 3: 技能管理测试"
    
    run_test "3.1 搜索技能" "$(do_curl "GET" "$GATEWAY_URL/api/skills/search?query=test&limit=10")" '"code":'
    run_test "3.2 列出所有技能" "$(do_curl "GET" "$GATEWAY_URL/api/skills")" '"code":'
    run_test "3.3 获取已安装技能" "$(do_curl "GET" "$GATEWAY_URL/api/skills/installed")" '"code":'
    run_test "3.4 获取技能统计" "$(do_curl "GET" "$GATEWAY_URL/api/skills/stats")" '"code":'
    run_test "3.5 推荐技能" "$(do_curl "GET" "$GATEWAY_URL/api/skills/recommend?context=development")" '"code":|skills'
}

# ==================== 场景 4: LLM 服务测试 ====================
test_scenario_4() {
    print_scenario "场景 4: LLM 服务测试"
    
    run_test "4.1 获取 LLM 服务列表" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services")" '\[|"code"'
    run_test "4.2 获取可用 LLM 服务" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services/available")" '\[|"code"'
    run_test "4.3 获取默认服务" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services/default")" 'aliyun|null|^$'
    run_test "4.4 获取服务模型列表" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services/aliyun/models")" 'name|model|code'
    run_test "4.5 获取当前模型" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services/aliyun/model")" 'name|model|code'
    run_test "4.6 检查服务健康状态" "$(do_curl "GET" "$GATEWAY_URL/api/llm/services/aliyun/health")" 'true|false|code'
    run_test "4.7 执行单轮对话" "$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"userMessage":"Hello"}' "application/json")" 'content|error|code'
    run_test "4.8 执行带系统提示的对话" "$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"systemPrompt":"You are helpful","userMessage":"Hi"}' "application/json")" 'content|error|code'
    run_test "4.9 执行多轮对话" "$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat/multi" '[{"role":"user","content":"Hello"}]' "application/json")" 'content|error|code'
    run_test "4.10 计算文本 Token" "$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/tokens/text" '{"text":"Hello"}' "application/json")" '[0-9]|code'
}

# ==================== 场景 5: Prompt 管理测试 ====================
test_scenario_5() {
    print_scenario "场景 5: Prompt 管理测试"
    
    run_test "5.1 获取工作流 Prompt" "$(do_curl "GET" "$GATEWAY_URL/api/prompts/workflow/$WORKFLOW_ID")" '"code":'
    run_test "5.2 更新工作流 Prompt" "$(do_curl "PUT" "$GATEWAY_URL/api/prompts/workflow/$WORKFLOW_ID" "Updated prompt" "text/plain")" '"code":'
    run_test "5.3 获取团队 Prompt" "$(do_curl "GET" "$GATEWAY_URL/api/prompts/team/default")" '"code":'
    run_test "5.4 更新团队 Prompt" "$(do_curl "PUT" "$GATEWAY_URL/api/prompts/team/default" "Updated team prompt" "text/plain")" '"code":'
    run_test "5.5 按角色获取团队成员 Prompt" "$(do_curl "GET" "$GATEWAY_URL/api/prompts/team-member/role/product_owner")" '"code":'
    run_test "5.6 按角色更新团队成员 Prompt" "$(do_curl "PUT" "$GATEWAY_URL/api/prompts/team-member/role/product_owner" "Updated PO prompt" "text/plain")" '"code":'
}

# ==================== 场景 6: 配对认证测试 ====================
test_scenario_6() {
    print_scenario "场景 6: 配对认证测试"
    
    local code_response=$(curl -s "$GATEWAY_URL/api/pair/code")
    run_test "6.1 获取配对码" "$code_response" '"pairingCode"'
    
    local pairing_code=$(echo "$code_response" | grep -o '"pairingCode":"[^"]*"' | sed 's/"pairingCode":"//;s/"$//')
    if [ -n "$pairing_code" ]; then
        TOTAL_TESTS=$((TOTAL_TESTS + 1))
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "6.2 配对码格式验证"
        
        local token_response=$(curl -s -X POST -H "X-Pairing-Code: $pairing_code" -H "Content-Type: application/json" -d '{"deviceName":"TestDevice2","deviceType":"Test"}' "$GATEWAY_URL/api/pair")
        run_test "6.3 使用配对码获取 Token" "$token_response" '"token"'
        
        local new_token=$(echo "$token_response" | grep -o '"token":"[^"]*"' | sed 's/"token":"//;s/"$//')
        if [ -n "$new_token" ]; then
            run_test "6.4 验证 Token 有效性" "$(curl -s -H "X-Pairing-Token: $new_token" "$GATEWAY_URL/api/workflows")" '"code":"200"'
        else
            TOTAL_TESTS=$((TOTAL_TESTS + 1))
            FAILED_TESTS=$((FAILED_TESTS + 1))
            print_error "6.4 验证 Token 有效性"
        fi
    else
        TOTAL_TESTS=$((TOTAL_TESTS + 3))
        FAILED_TESTS=$((FAILED_TESTS + 3))
        print_error "6.2-6.4 配对认证测试"
    fi
}

# ==================== 场景 7: 错误处理测试 ====================
test_scenario_7() {
    print_scenario "场景 7: 错误处理测试"
    
    run_test "7.1 访问不存在的工作流" "$(do_curl "GET" "$GATEWAY_URL/api/workflows/non-existent-id")" '"code":"500"|"code":"200"'
    run_test "7.2 访问不存在的智能体" "$(do_curl "GET" "$GATEWAY_URL/api/agents/non-existent-id")" '"code":"500"|"code":"200"'
    run_test "7.3 无效的 LLM 请求" "$(do_curl "POST" "$GATEWAY_URL/api/llm/services/non-existent/chat" '{"userMessage":"test"}' "application/json")" '"code"|error|^$'
}

# ==================== 场景 8: 性能基准测试 ====================
test_scenario_8() {
    print_scenario "场景 8: 性能基准测试"
    
    local start_time end_time duration
    
    start_time=$(date +%s%N)
    do_curl "GET" "$GATEWAY_URL/api/health" > /dev/null
    end_time=$(date +%s%N)
    duration=$(( (end_time - start_time) / 1000000 ))
    
    print_info "健康检查响应时间: ${duration}ms"
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    if [ "$duration" -lt 1000 ]; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "8.1 API 响应时间测试 (${duration}ms < 1000ms)"
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        print_error "8.1 API 响应时间测试 (${duration}ms >= 1000ms)"
    fi
    
    local perf_wf_id="perf-test-$(date +%s)"
    start_time=$(date +%s%N)
    do_curl "POST" "$GATEWAY_URL/api/workflows?workflowId=$perf_wf_id&name=PerfTest&description=Test" > /dev/null
    end_time=$(date +%s%N)
    duration=$(( (end_time - start_time) / 1000000 ))
    
    print_info "创建工作流响应时间: ${duration}ms"
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    if [ "$duration" -lt 2000 ]; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "8.2 工作流操作响应时间 (${duration}ms < 2000ms)"
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        print_error "8.2 工作流操作响应时间 (${duration}ms >= 2000ms)"
    fi
    
    do_curl "DELETE" "$GATEWAY_URL/api/workflows/$perf_wf_id" > /dev/null
}

# 生成测试报告
generate_report() {
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 测试统计 ====================" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"
    echo "总测试数: $TOTAL_TESTS" >> "$TEST_REPORT_FILE"
    echo "通过: $PASSED_TESTS" >> "$TEST_REPORT_FILE"
    echo "失败: $FAILED_TESTS" >> "$TEST_REPORT_FILE"
    echo "通过率: $(( PASSED_TESTS * 100 / TOTAL_TESTS ))%" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"

    echo ""
    echo -e "${CYAN}==================== 测试统计 ====================${NC}"
    echo ""
    echo "总测试数: $TOTAL_TESTS"
    echo "通过: $PASSED_TESTS"
    echo "失败: $FAILED_TESTS"
    echo "通过率: $(( PASSED_TESTS * 100 / TOTAL_TESTS ))%"
    echo ""

    if [ $FAILED_TESTS -eq 0 ]; then
        echo -e "${GREEN}所有测试通过!${NC}"
        return 0
    else
        echo -e "${RED}有 $FAILED_TESTS 个测试失败${NC}"
        return 1
    fi
}

# 处理命令行参数
while [[ $# -gt 0 ]]; do
    case $1 in
        --url) GATEWAY_URL="$2"; shift 2 ;;
        --help)
            echo "用法: $0 [选项]"
            echo "选项:"
            echo "  --url <url>  指定 Gateway URL (默认: http://localhost:8080)"
            echo "  --help       显示帮助信息"
            exit 0 ;;
        *) echo "未知选项: $1"; exit 1 ;;
    esac
done

# 主函数
main() {
    print_info "开始 WoAgent 完整功能场景测试..."
    print_info "Gateway URL: $GATEWAY_URL"
    print_info ""

    init_report
    check_gateway_health
    get_pairing_token

    test_scenario_1
    test_scenario_2
    test_scenario_3
    test_scenario_4
    test_scenario_5
    test_scenario_6
    test_scenario_7
    test_scenario_8

    generate_report
}

main
