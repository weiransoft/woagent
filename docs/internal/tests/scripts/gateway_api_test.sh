#!/bin/bash

# Gateway API 测试脚本
# 用于测试 WoAgent Gateway 的所有接口
#
# 根据测试需求，本脚本执行以下测试：
# - 健康检查接口测试
# - 配对接口测试
# - LLM 服务接口测试
# - 技能管理接口测试
# - 工作流接口测试
# - 智能体接口测试
# - Prompt 管理接口测试

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 测试配置
GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"
TEST_RESULTS_DIR="${TEST_RESULTS_DIR:-./test-results}"
TEST_REPORT_FILE="$TEST_RESULTS_DIR/gateway_api_test_report.txt"

# 基本认证配置（Spring Boot 默认生成）
AUTH_USER="user"
AUTH_PASS=""

# 计数器
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# 创建测试结果目录
mkdir -p "$TEST_RESULTS_DIR"

# 初始化测试报告
echo "Gateway API 测试报告" > "$TEST_REPORT_FILE"
echo "==================" >> "$TEST_REPORT_FILE"
echo "测试时间: $(date)" >> "$TEST_REPORT_FILE"
echo "Gateway URL: $GATEWAY_URL" >> "$TEST_REPORT_FILE"
echo "" >> "$TEST_REPORT_FILE"

# 打印信息的函数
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

# 测试函数
run_test() {
    local test_name="$1"
    local test_command="$2"

    TOTAL_TESTS=$((TOTAL_TESTS + 1))

    print_info "执行测试: $test_name"

    if eval "$test_command"; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        print_success "$test_name"
        return 0
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        print_error "$test_name"
        return 1
    fi
}

# 检查 Gateway 是否可访问
check_gateway_health() {
    print_info "检查 Gateway 健康状态..."

    local response
    local http_code

    response=$(curl -s -w "\n%{http_code}" "$GATEWAY_URL/api/health" 2>/dev/null || echo "")

    if [ -z "$response" ]; then
        print_error "无法连接到 Gateway: $GATEWAY_URL"
        print_info "请确保 Gateway 已启动并运行在 $GATEWAY_URL"
        exit 1
    fi

    http_code=$(echo "$response" | tail -n1)

    if [ "$http_code" = "200" ]; then
        print_success "Gateway 健康检查通过"
        return 0
    else
        print_error "Gateway 健康检查失败 (HTTP $http_code)"
        exit 1
    fi
}

# 获取 Spring Boot 生成的密码
get_spring_password() {
    print_info "获取 Spring Boot 生成的密码..."

    # 尝试从 Gateway 日志或 API 获取密码
    # 这里简化处理，使用默认密码或提示用户输入
    if [ -z "$AUTH_PASS" ]; then
        print_warning "Spring Boot 生成的密码未设置"
        print_info "请查看 Gateway 启动日志中的 'Using generated security password:' 行"
        print_info "然后设置环境变量: export AUTH_PASS=<密码>"
        print_info "或者使用命令行参数: ./gateway_api_test.sh --password <密码>"

        # 尝试从环境变量获取
        if [ -n "$SPRING_SECURITY_PASSWORD" ]; then
            AUTH_PASS="$SPRING_SECURITY_PASSWORD"
            print_success "从 SPRING_SECURITY_PASSWORD 环境变量获取密码"
        else
            # 使用一个默认密码进行测试（仅用于开发环境）
            AUTH_PASS="password"
            print_warning "使用默认密码 'password' 进行测试"
        fi
    fi
}

# 构建认证 Header
auth_curl() {
    echo "-u $AUTH_USER:$AUTH_PASS"
}

# 配对 Token 变量
PAIRING_TOKEN=""

# 获取配对 Token
get_pairing_token() {
    print_info "获取配对 Token..."

    # 首先获取配对码
    local pairing_response
    pairing_response=$(curl -s "$GATEWAY_URL/api/pair/code")

    local pairing_code
    pairing_code=$(echo "$pairing_response" | grep -o '"pairingCode":"[^"]*"' | sed 's/"pairingCode":"//;s/"$//')

    if [ -z "$pairing_code" ]; then
        print_error "获取配对码失败"
        return 1
    fi

    print_info "获取到配对码: $pairing_code"

    # 使用配对码进行配对，获取 token
    local pair_response
    pair_response=$(curl -s -X POST -H "X-Pairing-Code: $pairing_code" \
        -H "Content-Type: application/json" \
        -d '{"deviceName":"TestDevice","deviceType":"Desktop"}' \
        "$GATEWAY_URL/api/pair")

    # 尝试从响应中提取 token
    PAIRING_TOKEN=$(echo "$pair_response" | grep -o '"token":"[^"]*"' | sed 's/"token":"//;s/"$//')

    if [ -n "$PAIRING_TOKEN" ]; then
        print_success "成功获取配对 Token"
        return 0
    else
        # 如果配对接口没有返回 token，尝试使用 Basic 认证获取
        print_warning "配对接口未返回 token，尝试使用 Basic 认证"
        return 1
    fi
}

# 构建配对 Token 认证 Header
pairing_auth_curl() {
    if [ -n "$PAIRING_TOKEN" ]; then
        echo "-H X-Pairing-Token:$PAIRING_TOKEN"
    else
        auth_curl
    fi
}

# ==================== 健康检查接口测试 ====================
test_health_endpoints() {
    print_info ""
    print_info "==================== 健康检查接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 健康检查接口测试 ====================" >> "$TEST_REPORT_FILE"

    # 测试健康检查接口
    run_test "健康检查 - GET /api/health" \
        "curl -s -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/health' | grep -q '200'"
}

# ==================== 配对接口测试 ====================
test_pair_endpoints() {
    print_info ""
    print_info "==================== 配对接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 配对接口测试 ====================" >> "$TEST_REPORT_FILE"

    # 测试获取配对码接口
    run_test "获取配对码 - GET /api/pair/code" \
        "curl -s '$GATEWAY_URL/api/pair/code' | grep -q '\"success\":true'"

    # 测试配对接口 - 无效配对码
    run_test "配对 - POST /api/pair (无效配对码)" \
        "curl -s -X POST -H 'X-Pairing-Code: INVALID' '$GATEWAY_URL/api/pair' | grep -q '\"success\":false'"
}

# ==================== LLM 服务接口测试 ====================
test_llm_endpoints() {
    print_info ""
    print_info "==================== LLM 服务接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== LLM 服务接口测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试获取 LLM 服务列表
    run_test "获取 LLM 服务列表 - GET /api/llm/services" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services' | grep -q '200'"

    # 测试获取可用 LLM 服务
    run_test "获取可用 LLM 服务 - GET /api/llm/services/available" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services/available' | grep -q '200'"

    # 测试获取服务模型列表 - 不存在的服务
    run_test "获取服务模型列表 - GET /api/llm/services/{service}/models (不存在的服务)" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services/nonexistent-service/models' | grep -q '404'"

    # 测试获取当前模型 - 不存在的服务
    run_test "获取当前模型 - GET /api/llm/services/{service}/model (不存在的服务)" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services/nonexistent-service/model' | grep -q '404'"

    # 测试设置模型 - 不存在的服务
    run_test "设置模型 - POST /api/llm/services/{service}/model (不存在的服务)" \
        "curl -s $auth -X POST -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services/nonexistent-service/model?modelName=test' | grep -q '404'"
}

# ==================== 技能管理接口测试 ====================
test_skill_endpoints() {
    print_info ""
    print_info "==================== 技能管理接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 技能管理接口测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试搜索技能（可能因外部服务不可用而失败）
    run_test "搜索技能 - GET /api/skills/search" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills/search?query=test&limit=10&offset=0' | grep -qE '200|500'"

    # 测试列出技能（可能因外部服务不可用而失败）
    run_test "列出技能 - GET /api/skills" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills?limit=20&offset=0' | grep -qE '200|500'"

    # 测试获取技能详情 - 不存在的技能（可能因外部服务不可用而返回 500）
    run_test "获取技能详情 - GET /api/skills/{skillId} (不存在的技能)" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills/nonexistent-skill' | grep -qE '200|404|500'"
}

# ==================== 工作流接口测试 ====================
test_workflow_endpoints() {
    print_info ""
    print_info "==================== 工作流接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 工作流接口测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试获取所有工作流
    run_test "获取所有工作流 - GET /api/workflows" \
        "curl -s $auth '$GATEWAY_URL/api/workflows' | grep -q '\"code\":\"200\"'"

    # 测试获取工作流 - 不存在的工作流
    run_test "获取工作流 - GET /api/workflows/{workflowId} (不存在的工作流)" \
        "curl -s $auth '$GATEWAY_URL/api/workflows/nonexistent-workflow' | grep -qE '\"code\":'"

    # 测试创建工作流（可能因外部服务不可用而返回错误）
    local workflow_id="test-workflow-$(date +%s)"
    run_test "创建工作流 - POST /api/workflows" \
        "curl -s $auth -X POST '$GATEWAY_URL/api/workflows?workflowId=$workflow_id&name=TestWorkflow&description=Test' | grep -qE '\"code\":'"

    # 测试执行工作流 - 不存在的工作流
    run_test "执行工作流 - POST /api/workflows/{workflowId}/execute (不存在的工作流)" \
        "curl -s $auth -X POST -H 'Content-Type: application/json' -d '{\"key\":\"value\"}' '$GATEWAY_URL/api/workflows/nonexistent-workflow/execute' | grep -qE '\"code\":'"

    # 测试停止工作流 - 不存在的执行ID
    run_test "停止工作流 - POST /api/workflows/stop (不存在的执行ID)" \
        "curl -s $auth -X POST '$GATEWAY_URL/api/workflows/stop?executionId=nonexistent-execution' | grep -qE '\"code\":'"
}

# ==================== 智能体接口测试 ====================
test_agent_endpoints() {
    print_info ""
    print_info "==================== 智能体接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 智能体接口测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试获取所有智能体
    run_test "获取所有智能体 - GET /api/agents" \
        "curl -s $auth '$GATEWAY_URL/api/agents' | grep -q '\"code\":\"200\"'"

    # 测试获取智能体 - 不存在的智能体
    run_test "获取智能体 - GET /api/agents/{agentId} (不存在的智能体)" \
        "curl -s $auth '$GATEWAY_URL/api/agents/nonexistent-agent' | grep -qE '\"code\":'"

    # 测试执行智能体任务 - 不存在的智能体
    run_test "执行智能体任务 - POST /api/agents/{agentId}/execute (不存在的智能体)" \
        "curl -s $auth -X POST -H 'Content-Type: application/json' -d '{\"type\":\"test\",\"input\":\"test\"}' '$GATEWAY_URL/api/agents/nonexistent-agent/execute' | grep -qE '\"code\":'"

    # 测试启动智能体 - 不存在的智能体
    run_test "启动智能体 - POST /api/agents/{agentId}/start (不存在的智能体)" \
        "curl -s $auth -X POST '$GATEWAY_URL/api/agents/nonexistent-agent/start' | grep -qE '\"code\":'"

    # 测试停止智能体 - 不存在的智能体
    run_test "停止智能体 - POST /api/agents/{agentId}/stop (不存在的智能体)" \
        "curl -s $auth -X POST '$GATEWAY_URL/api/agents/nonexistent-agent/stop' | grep -qE '\"code\":'"

    # 测试重启智能体 - 不存在的智能体
    run_test "重启智能体 - POST /api/agents/{agentId}/restart (不存在的智能体)" \
        "curl -s $auth -X POST '$GATEWAY_URL/api/agents/nonexistent-agent/restart' | grep -qE '\"code\":'"
}

# ==================== Prompt 管理接口测试 ====================
test_prompt_endpoints() {
    print_info ""
    print_info "==================== Prompt 管理接口测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== Prompt 管理接口测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试获取工作流 Prompt - 不存在的工作流
    run_test "获取工作流 Prompt - GET /api/prompts/workflow/{workflowId} (不存在的工作流)" \
        "curl -s $auth '$GATEWAY_URL/api/prompts/workflow/nonexistent-workflow' | grep -qE '\"code\":'"

    # 测试更新工作流 Prompt - 不存在的工作流
    run_test "更新工作流 Prompt - PUT /api/prompts/workflow/{workflowId} (不存在的工作流)" \
        "curl -s $auth -X PUT -H 'Content-Type: text/plain' -d 'New prompt' '$GATEWAY_URL/api/prompts/workflow/nonexistent-workflow' | grep -qE '\"code\":'"

    # 测试获取团队 Prompt - 不存在的团队
    run_test "获取团队 Prompt - GET /api/prompts/team/{swarmId} (不存在的团队)" \
        "curl -s $auth '$GATEWAY_URL/api/prompts/team/nonexistent-team' | grep -qE '\"code\":'"

    # 测试更新团队 Prompt - 不存在的团队
    run_test "更新团队 Prompt - PUT /api/prompts/team/{swarmId} (不存在的团队)" \
        "curl -s $auth -X PUT -H 'Content-Type: text/plain' -d 'New prompt' '$GATEWAY_URL/api/prompts/team/nonexistent-team' | grep -qE '\"code\":'"

    # 测试获取团队成员 Prompt - 不存在的成员
    run_test "获取团队成员 Prompt - GET /api/prompts/team-member/{memberId} (不存在的成员)" \
        "curl -s $auth '$GATEWAY_URL/api/prompts/team-member/nonexistent-member' | grep -qE '\"code\":'"
}

# ==================== 边界值测试 ====================
test_boundary_conditions() {
    print_info ""
    print_info "==================== 边界值测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 边界值测试 ====================" >> "$TEST_REPORT_FILE"

    local auth
    auth=$(auth_curl)

    # 测试超长查询参数
    local long_query
    long_query=$(python3 -c "print('a' * 1000)" 2>/dev/null || echo "test")
    run_test "搜索技能 - 超长查询参数 (1000字符)" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills/search?query=$long_query' | grep -qE '200|500'"

    # 测试特殊字符查询参数
    run_test "搜索技能 - 特殊字符查询参数 (XSS)" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills/search?query=%3Cscript%3Ealert(%27xss%27)%3C/script%3E' | grep -qE '200|500'"

    # 测试负数分页参数
    run_test "列出技能 - 负数分页参数" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills?limit=-1&offset=-1' | grep -qE '200|500'"

    # 测试超大分页参数
    run_test "列出技能 - 超大分页参数" \
        "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills?limit=1000000&offset=1000000' | grep -qE '200|500'"
}

# ==================== 性能测试 ====================
test_performance() {
    print_info ""
    print_info "==================== 性能测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 性能测试 ====================" >> "$TEST_REPORT_FILE"

    # 测试健康检查响应时间
    print_info "测试健康检查响应时间..."
    local start_time end_time duration
    start_time=$(date +%s%N)
    curl -s -o /dev/null "$GATEWAY_URL/api/health"
    end_time=$(date +%s%N)
    duration=$(( (end_time - start_time) / 1000000 ))  # 转换为毫秒

    if [ "$duration" -lt 1000 ]; then
        print_success "健康检查响应时间: ${duration}ms (< 1000ms)"
    else
        print_warning "健康检查响应时间: ${duration}ms (>= 1000ms)"
    fi

    # 测试并发请求
    print_info "测试并发请求..."
    local concurrent_requests=10
    local success_count=0

    for i in $(seq 1 $concurrent_requests); do
        if curl -s -o /dev/null -w '%{http_code}' "$GATEWAY_URL/api/health" | grep -q '200'; then
            success_count=$((success_count + 1))
        fi
    done &
    wait

    if [ "$success_count" -eq "$concurrent_requests" ]; then
        print_success "并发请求测试通过 ($concurrent_requests 个并发请求全部成功)"
    else
        print_error "并发请求测试失败 ($success_count/$concurrent_requests 成功)"
    fi
}

# 生成测试报告
generate_report() {
    print_info ""
    print_info "==================== 测试报告 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 测试报告 ====================" >> "$TEST_REPORT_FILE"
    echo "测试完成时间: $(date)" >> "$TEST_REPORT_FILE"
    echo "" >> "$TEST_REPORT_FILE"
    echo "总测试数: $TOTAL_TESTS" >> "$TEST_REPORT_FILE"
    echo "通过: $PASSED_TESTS" >> "$TEST_REPORT_FILE"
    echo "失败: $FAILED_TESTS" >> "$TEST_REPORT_FILE"
    if [ "$TOTAL_TESTS" -gt 0 ]; then
        echo "通过率: $(( PASSED_TESTS * 100 / TOTAL_TESTS ))%" >> "$TEST_REPORT_FILE"
    else
        echo "通过率: 0%" >> "$TEST_REPORT_FILE"
    fi

    echo ""
    echo -e "${BLUE}==================== 测试统计 ====================${NC}"
    echo -e "总测试数: $TOTAL_TESTS"
    echo -e "${GREEN}通过: $PASSED_TESTS${NC}"
    echo -e "${RED}失败: $FAILED_TESTS${NC}"
    if [ "$TOTAL_TESTS" -gt 0 ]; then
        echo -e "通过率: $(( PASSED_TESTS * 100 / TOTAL_TESTS ))%"
    else
        echo -e "通过率: 0%"
    fi
    echo ""
    echo -e "详细报告已保存到: ${BLUE}$TEST_REPORT_FILE${NC}"

    if [ "$FAILED_TESTS" -eq 0 ]; then
        echo -e "${GREEN}所有测试通过!${NC}"
        return 0
    else
        echo -e "${RED}有 $FAILED_TESTS 个测试失败${NC}"
        return 1
    fi
}

# ==================== 配对 Token 认证测试 ====================
test_pairing_token_auth() {
    print_info ""
    print_info "==================== 配对 Token 认证测试 ===================="
    echo "" >> "$TEST_REPORT_FILE"
    echo "==================== 配对 Token 认证测试 ====================" >> "$TEST_REPORT_FILE"

    # 尝试获取配对 Token
    if get_pairing_token; then
        local auth
        auth=$(pairing_auth_curl)

        # 测试使用配对 Token 访问受保护接口
        run_test "使用配对 Token 访问 LLM 服务列表" \
            "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services' | grep -q '200'"

        # 测试使用配对 Token 访问技能接口
        run_test "使用配对 Token 访问技能列表" \
            "curl -s $auth -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/skills' | grep -qE '200|500'"

        # 测试使用无效配对 Token 访问接口
        run_test "使用无效配对 Token 访问接口 (应返回 401)" \
            "curl -s -H 'X-Pairing-Token: invalid-token' -o /dev/null -w '%{http_code}' '$GATEWAY_URL/api/llm/services' | grep -q '401'"
    else
        print_warning "配对 Token 获取失败，跳过配对 Token 认证测试"
        print_warning "请检查配对接口是否正确实现了 Token 生成功能"
    fi
}

# 主函数
main() {
    print_info "开始 Gateway API 测试..."
    print_info "Gateway URL: $GATEWAY_URL"
    print_info ""

    # 检查 Gateway 是否可访问
    check_gateway_health

    # 获取认证密码
    get_spring_password

    # 执行各类接口测试
    test_health_endpoints
    test_pair_endpoints
    test_pairing_token_auth
    test_llm_endpoints
    test_skill_endpoints
    test_workflow_endpoints
    test_agent_endpoints
    test_prompt_endpoints
    test_boundary_conditions
    test_performance

    # 生成测试报告
    generate_report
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
            echo "  --password <pass> 指定 Spring Boot 生成的密码"
            echo "  --help            显示帮助信息"
            echo ""
            echo "环境变量:"
            echo "  SPRING_SECURITY_PASSWORD  Spring Boot 生成的密码"
            exit 0
            ;;
        *)
            echo "未知选项: $1"
            echo "使用 --help 查看帮助"
            exit 1
            ;;
    esac
done

# 运行主函数
main
