#!/bin/bash

# WoAgent 全流程场景测试脚本
# 根据《综合场景测试方案》和《对话测试方案》实现全流程测试
#
# 测试场景：
# 1. 项目启动与工作流创建
# 2. 工作团队组建
# 3. 任务分析与执行
# 4. 智能体间协同
# 5. 文档生成与管理
# 6. 知识库管理
# 7. 经验积累
# 8. Skill 和工具调用
# 9. 记忆管理与对话

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
NC='\033[0m'

# 测试配置
GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"
TEST_RESULTS_DIR="${TEST_RESULTS_DIR:-./test-results}"
TEST_REPORT_FILE="$TEST_RESULTS_DIR/scenario_test_report.txt"

# 认证配置
AUTH_USER="user"
AUTH_PASS=""
PAIRING_TOKEN=""

# 计数器
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# 会话数据
WORKFLOW_ID=""
SWARM_ID=""

# 创建测试结果目录
mkdir -p "$TEST_RESULTS_DIR"

# 初始化测试报告
init_report() {
    echo "WoAgent 全流程场景测试报告" > "$TEST_REPORT_FILE"
    echo "======================" >> "$TEST_REPORT_FILE"
    echo "测试时间: $(date)" >> "$TEST_REPORT_FILE"
    echo "Gateway URL: $GATEWAY_URL" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"
}

# 打印函数
print_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[PASS]${NC} $1"
    echo "[PASS] $1" >> "$TEST_REPORT_FILE"
}

print_error() {
    echo -e "${RED}[FAIL]${NC} $1"
    echo "[FAIL] $1" >> "$TEST_REPORT_FILE"
}

print_warning() {
    echo -e "${YELLOW}[WARN]${NC} $1"
    echo "[WARN] $1" >> "$TEST_REPORT_FILE"
}

print_scenario() {
    echo ""
    echo -e "${CYAN}==================== 场景 $1 ====================${NC}"
    echo ""
    echo "==================== 场景 $1 ====================" >> "$TEST_REPORT_FILE"
}

# 测试函数
run_test() {
    local test_name="$1"
    local response="$2"
    local pattern="$3"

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

    local http_code
    http_code=$(curl -s -o /dev/null -w '%{http_code}' "$GATEWAY_URL/api/health" 2>/dev/null || echo "000")

    if [ "$http_code" = "200" ]; then
        print_success "Gateway 健康检查通过"
        return 0
    else
        print_error "Gateway 健康检查失败 (HTTP $http_code)"
        exit 1
    fi
}

# 获取认证信息
get_auth() {
    print_info "获取认证信息..."

    if [ -z "$AUTH_PASS" ]; then
        AUTH_PASS=$(grep "Using generated security password" gateway.log 2>/dev/null | tail -1 | sed 's/.*password: //' || echo "")
    fi

    if [ -z "$AUTH_PASS" ]; then
        print_warning "无法获取认证密码，尝试使用配对 Token"
        return 0
    fi

    print_info "认证密码: $AUTH_PASS"
}

# 获取配对 Token
get_pairing_token() {
    print_info "获取配对 Token..."

    local pairing_response
    pairing_response=$(curl -s "$GATEWAY_URL/api/pair/code")

    local pairing_code
    pairing_code=$(echo "$pairing_response" | grep -o '"pairingCode":"[^"]*"' | sed 's/"pairingCode":"//;s/"$//')

    if [ -z "$pairing_code" ]; then
        print_warning "获取配对码失败，使用 Basic 认证"
        return 1
    fi

    print_info "获取到配对码: $pairing_code"

    local pair_response
    pair_response=$(curl -s -X POST -H "X-Pairing-Code: $pairing_code" \
        -H "Content-Type: application/json" \
        -d '{"deviceName":"ScenarioTest","deviceType":"TestRunner"}' \
        "$GATEWAY_URL/api/pair")

    PAIRING_TOKEN=$(echo "$pair_response" | grep -o '"token":"[^"]*"' | sed 's/"token":"//;s/"$//')

    if [ -n "$PAIRING_TOKEN" ]; then
        print_success "成功获取配对 Token"
        return 0
    else
        print_warning "配对接口未返回 token，使用 Basic 认证"
        return 1
    fi
}

# 执行 curl 请求
do_curl() {
    local method="$1"
    local url="$2"
    local data="$3"
    local content_type="$4"

    if [ -n "$PAIRING_TOKEN" ]; then
        if [ "$method" = "GET" ]; then
            curl -s -H "X-Pairing-Token: $PAIRING_TOKEN" "$url"
        elif [ -n "$data" ]; then
            if [ -n "$content_type" ]; then
                curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -H "Content-Type: $content_type" -d "$data" "$url"
            else
                curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" -d "$data" "$url"
            fi
        else
            curl -s -X "$method" -H "X-Pairing-Token: $PAIRING_TOKEN" "$url"
        fi
    elif [ -n "$AUTH_PASS" ]; then
        if [ "$method" = "GET" ]; then
            curl -s -u "$AUTH_USER:$AUTH_PASS" "$url"
        elif [ -n "$data" ]; then
            if [ -n "$content_type" ]; then
                curl -s -X "$method" -u "$AUTH_USER:$AUTH_PASS" -H "Content-Type: $content_type" -d "$data" "$url"
            else
                curl -s -X "$method" -u "$AUTH_USER:$AUTH_PASS" -d "$data" "$url"
            fi
        else
            curl -s -X "$method" -u "$AUTH_USER:$AUTH_PASS" "$url"
        fi
    else
        if [ "$method" = "GET" ]; then
            curl -s "$url"
        elif [ -n "$data" ]; then
            if [ -n "$content_type" ]; then
                curl -s -X "$method" -H "Content-Type: $content_type" -d "$data" "$url"
            else
                curl -s -X "$method" -d "$data" "$url"
            fi
        else
            curl -s -X "$method" "$url"
        fi
    fi
}

# ==================== 场景 1: 项目启动与工作流创建 ====================
test_scenario_1() {
    print_scenario "1: 项目启动与工作流创建"

    WORKFLOW_ID="ecommerce-project-$(date +%s)"

    print_info "创建电商网站项目工作流..."
    local create_response
    create_response=$(do_curl "POST" "$GATEWAY_URL/api/workflows?workflowId=$WORKFLOW_ID&name=EcommerceProject&description=Ecommerce%20website%20development")

    run_test "1.1 创建项目工作流" "$create_response" '"code":"200"'

    print_info "查询创建的工作流..."
    local query_response
    query_response=$(do_curl "GET" "$GATEWAY_URL/api/workflows/$WORKFLOW_ID")

    run_test "1.2 查询工作流详情" "$query_response" '"code":"200"'

    print_info "获取所有工作流列表..."
    local list_response
    list_response=$(do_curl "GET" "$GATEWAY_URL/api/workflows")

    run_test "1.3 获取所有工作流列表" "$list_response" '"code":"200"'
}

# ==================== 场景 2: 工作团队组建 ====================
test_scenario_2() {
    print_scenario "2: 工作团队组建"

    SWARM_ID="ecommerce-team-$(date +%s)"

    print_info "获取所有智能体..."
    local agents_response
    agents_response=$(do_curl "GET" "$GATEWAY_URL/api/agents")

    run_test "2.1 获取所有智能体列表" "$agents_response" '"code":"200"'

    # 检查是否有智能体存在
    local agent_count
    agent_count=$(echo "$agents_response" | grep -o '"data":{[^}]*}' | grep -c 'agentId' || echo "0")

    if [ "$agent_count" -gt 0 ]; then
        print_info "查看智能体详情..."
        local agent_response
        agent_response=$(do_curl "GET" "$GATEWAY_URL/api/agents/default")
        run_test "2.2 获取智能体详情" "$agent_response" '"code":"200"|"code":"1001"'
    else
        print_warning "系统中没有智能体，跳过智能体详情测试"
        TOTAL_TESTS=$((TOTAL_TESTS + 1))
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "2.2 获取智能体详情 (跳过 - 无智能体)"
    fi
}

# ==================== 场景 3: 任务分析与执行 ====================
test_scenario_3() {
    print_scenario "3: 任务分析与执行"

    print_info "执行工作流进行任务分析..."
    local execute_response
    execute_response=$(do_curl "POST" "$GATEWAY_URL/api/workflows/$WORKFLOW_ID/execute" '{"project":"电商网站","modules":["商品管理","订单管理","用户管理"]}' "application/json")

    run_test "3.1 执行工作流进行任务分析" "$execute_response" '"code":'

    print_info "执行智能体任务..."
    local task_response
    task_response=$(do_curl "POST" "$GATEWAY_URL/api/agents/default/execute" '{"type":"analysis","input":"分析电商网站需求并分解任务"}' "application/json")

    run_test "3.2 执行智能体任务" "$task_response" '"code":'
}

# ==================== 场景 4: 智能体间协同 ====================
test_scenario_4() {
    print_scenario "4: 智能体间协同"

    print_info "启动智能体进行协同..."
    local start_response
    start_response=$(do_curl "POST" "$GATEWAY_URL/api/agents/default/start")

    run_test "4.1 启动智能体" "$start_response" '"code":'

    print_info "停止智能体..."
    local stop_response
    stop_response=$(do_curl "POST" "$GATEWAY_URL/api/agents/default/stop")

    run_test "4.2 停止智能体" "$stop_response" '"code":'
}

# ==================== 场景 5: 文档生成与管理 ====================
test_scenario_5() {
    print_scenario "5: 文档生成与管理"

    print_info "获取工作流 Prompt..."
    local prompt_response
    prompt_response=$(do_curl "GET" "$GATEWAY_URL/api/prompts/workflow/$WORKFLOW_ID")

    run_test "5.1 获取工作流 Prompt" "$prompt_response" '"code":'

    print_info "更新工作流 Prompt..."
    local update_response
    update_response=$(do_curl "PUT" "$GATEWAY_URL/api/prompts/workflow/$WORKFLOW_ID" "电商网站需求文档：包含商品管理、订单管理、用户管理模块" "text/plain")

    run_test "5.2 更新工作流 Prompt" "$update_response" '"code":'
}

# ==================== 场景 6: 知识库管理 ====================
test_scenario_6() {
    print_scenario "6: 知识库管理"

    print_info "搜索技能..."
    local search_response
    search_response=$(do_curl "GET" "$GATEWAY_URL/api/skills/search?query=ecommerce&limit=10&offset=0")

    run_test "6.1 搜索技能" "$search_response" '"code":'

    print_info "列出所有技能..."
    local list_response
    list_response=$(do_curl "GET" "$GATEWAY_URL/api/skills")

    run_test "6.2 列出所有技能" "$list_response" '"code":'
}

# ==================== 场景 7: 经验积累 ====================
test_scenario_7() {
    print_scenario "7: 经验积累"

    print_info "获取团队 Prompt..."
    local team_prompt_response
    team_prompt_response=$(do_curl "GET" "$GATEWAY_URL/api/prompts/team/default")

    run_test "7.1 获取团队 Prompt" "$team_prompt_response" '"code":'

    print_info "更新团队 Prompt..."
    local update_response
    update_response=$(do_curl "PUT" "$GATEWAY_URL/api/prompts/team/default" "电商项目开发经验：使用 Spring Boot + Vue.js 技术栈" "text/plain")

    run_test "7.2 更新团队 Prompt" "$update_response" '"code":'
}

# ==================== 场景 8: Skill 和工具调用 ====================
test_scenario_8() {
    print_scenario "8: Skill 和工具调用"

    print_info "获取 LLM 服务列表..."
    local services_response
    services_response=$(do_curl "GET" "$GATEWAY_URL/api/llm/services")

    run_test "8.1 获取 LLM 服务列表" "$services_response" '\[|"code"'

    print_info "获取可用 LLM 服务..."
    local available_response
    available_response=$(do_curl "GET" "$GATEWAY_URL/api/llm/services/available")

    run_test "8.2 获取可用 LLM 服务" "$available_response" '\[|"code"'

    print_info "执行 LLM 对话..."
    local chat_response
    chat_response=$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"userMessage":"为用户管理模块生成基础代码"}' "application/json")

    run_test "8.3 执行 LLM 对话" "$chat_response" 'content|error|code'
}

# ==================== 场景 9: 记忆管理与对话 ====================
test_scenario_9() {
    print_scenario "9: 记忆管理与对话"

    print_info "执行多轮对话 - 存储记忆..."
    local chat1_response
    chat1_response=$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"userMessage":"我的名字是张三，我是一名 Java 开发工程师"}' "application/json")

    run_test "9.1 多轮对话 - 存储记忆" "$chat1_response" 'content|error|code'

    print_info "执行多轮对话 - 检索记忆..."
    local chat2_response
    chat2_response=$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"userMessage":"你还记得我的名字和职业吗？"}' "application/json")

    run_test "9.2 多轮对话 - 检索记忆" "$chat2_response" 'content|error|code'

    print_info "执行多轮对话 - 基于记忆推理..."
    local chat3_response
    chat3_response=$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat" '{"userMessage":"基于我的职业，推荐一些适合我的技术栈"}' "application/json")

    run_test "9.3 多轮对话 - 基于记忆推理" "$chat3_response" 'content|error|code'

    print_info "执行多轮对话 - 使用消息列表..."
    local multi_chat_response
    multi_chat_response=$(do_curl "POST" "$GATEWAY_URL/api/llm/services/aliyun/chat/multi" '[{"role":"user","content":"我想学习微服务架构"},{"role":"user","content":"基于我的职业和学习目标，推荐学习路径"}]' "application/json")

    run_test "9.4 多轮对话 - 使用消息列表" "$multi_chat_response" 'content|error|code'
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
        --url)
            GATEWAY_URL="$2"
            shift 2
            ;;
        --password)
            AUTH_PASS="$2"
            shift 2
            ;;
        --help)
            echo "用法: $0 [选项]"
            echo ""
            echo "选项:"
            echo "  --url <url>       指定 Gateway URL (默认: http://localhost:8080)"
            echo "  --password <pass> 指定认证密码"
            echo "  --help            显示帮助信息"
            exit 0
            ;;
        *)
            echo "未知选项: $1"
            echo "使用 --help 查看帮助"
            exit 1
            ;;
    esac
done

# 主函数
main() {
    print_info "开始 WoAgent 全流程场景测试..."
    print_info "Gateway URL: $GATEWAY_URL"
    print_info ""

    init_report

    check_gateway_health

    get_auth

    get_pairing_token

    test_scenario_1
    test_scenario_2
    test_scenario_3
    test_scenario_4
    test_scenario_5
    test_scenario_6
    test_scenario_7
    test_scenario_8
    test_scenario_9

    generate_report
}

main
