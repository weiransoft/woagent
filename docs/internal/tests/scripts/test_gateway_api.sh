#!/bin/bash
# WoAgent Gateway API 测试脚本 (Shell 版本)
# 使用 curl 和 jq 进行接口测试

set -e

# 配置
BASE_URL="${WoAgent_BASE_URL:-http://localhost:8080}"
AUTH_TOKEN=""
PAIRING_CODE=""

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 统计
TOTAL=0
PASSED=0
FAILED=0
SKIPPED=0

# 日志函数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[✓]${NC} $1"
}

log_error() {
    echo -e "${RED}[✗]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[⚠]${NC} $1"
}

log_skip() {
    echo -e "${YELLOW}[⊘]${NC} $1"
}

# 分隔线
print_separator() {
    echo ""
    echo "================================================================================"
    echo "  $1"
    echo "================================================================================"
}

# 断言函数
assert_status() {
    local actual=$1
    local expected=$2
    local message=$3
    
    TOTAL=$((TOTAL + 1))
    
    if [ "$actual" -eq "$expected" ]; then
        log_success "$message (状态码：$actual)"
        PASSED=$((PASSED + 1))
        return 0
    else
        log_error "$message"
        log_error "  期望：$expected"
        log_error "  实际：$actual"
        FAILED=$((FAILED + 1))
        return 1
    fi
}

assert_json_path() {
    local json=$1
    local path=$2
    local expected=$3
    local message=$4
    
    TOTAL=$((TOTAL + 1))
    
    # 使用 jq 解析 JSON 路径
    local actual=$(echo "$json" | jq -r "$path" 2>/dev/null)
    
    if [ "$actual" = "$expected" ]; then
        log_success "$message"
        PASSED=$((PASSED + 1))
        return 0
    else
        log_error "$message"
        log_error "  期望：$expected"
        log_error "  实际：$actual"
        FAILED=$((FAILED + 1))
        return 1
    fi
}

# ==================== 健康检查接口测试 ====================

test_health_check() {
    print_separator "健康检查接口测试"
    
    log_info "测试 /api/health 接口"
    
    local response=$(curl -s -w "\n%{http_code}" "${BASE_URL}/api/health")
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "健康检查接口返回正常"; then
        assert_json_path "$body" ".code" "200" "响应码正确"
        assert_json_path "$body" ".message" "success" "响应消息正确"
        assert_json_path "$body" ".data.status" "UP" "服务状态正确"
        assert_json_path "$body" ".data.message" "WoAgent is running" "服务消息正确"
    fi
}

# ==================== 认证接口测试 ====================

test_auth_login() {
    print_separator "认证接口测试 - 登录"
    
    log_info "测试 /api/auth/login 接口"
    
    local response=$(curl -s -w "\n%{http_code}" \
        -X POST "${BASE_URL}/api/auth/login" \
        -H "Content-Type: application/json" \
        -d '{"username":"admin","password":"admin123"}')
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "登录接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            AUTH_TOKEN=$(echo "$body" | jq -r '.data.token')
            log_success "登录成功，获取到 token"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_error "登录失败：$message"
        fi
    fi
}

# ==================== 配对接口测试 ====================

test_pairing_create() {
    print_separator "配对接口测试 - 创建配对码"
    
    log_info "测试 POST /api/pair 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        -X POST "${BASE_URL}/api/pair" \
        "${headers[@]}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "创建配对码接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            PAIRING_CODE=$(echo "$body" | jq -r '.data.code')
            log_success "配对码创建成功：$PAIRING_CODE"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_error "配对码创建失败：$message"
        fi
    fi
}

test_pairing_verify() {
    print_separator "配对接口测试 - 验证配对码"
    
    if [ -z "$PAIRING_CODE" ]; then
        log_skip "跳过验证配对码测试（未创建配对码）"
        SKIPPED=$((SKIPPED + 1))
        return
    fi
    
    log_info "测试 POST /api/pair/verify 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        -X POST "${BASE_URL}/api/pair/verify" \
        "${headers[@]}" \
        -H "Content-Type: application/json" \
        -d "{\"code\":\"$PAIRING_CODE\"}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "验证配对码接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "配对码验证成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_error "配对码验证失败：$message"
        fi
    fi
}

# ==================== LLM 服务接口测试 ====================

test_llm_chat() {
    print_separator "LLM 服务接口测试 - 聊天"
    
    log_info "测试 POST /api/llm/chat 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        -X POST "${BASE_URL}/api/llm/chat" \
        "${headers[@]}" \
        -H "Content-Type: application/json" \
        -d '{"message":"你好，请介绍一下自己","model":"qwen-turbo"}')
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if [ "$http_code" -eq "200" ]; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "LLM 聊天成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "LLM 聊天返回错误：$message"
        fi
    else
        log_warning "LLM 聊天接口返回状态码：$http_code"
    fi
}

# ==================== 技能管理接口测试 ====================

test_skill_list() {
    print_separator "技能管理接口测试 - 列表"
    
    log_info "测试 GET /api/skills 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        "${BASE_URL}/api/skills" \
        "${headers[@]}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "技能列表接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "技能列表获取成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "技能列表返回错误：$message"
        fi
    fi
}

# ==================== 工作流接口测试 ====================

test_workflow_create() {
    print_separator "工作流接口测试 - 创建"
    
    log_info "测试 POST /api/workflows 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local workflow_name="测试工作流-$(date +%s)"
    
    local response=$(curl -s -w "\n%{http_code}" \
        -X POST "${BASE_URL}/api/workflows" \
        "${headers[@]}" \
        -H "Content-Type: application/json" \
        -d "{
            \"name\":\"$workflow_name\",
            \"description\":\"Shell 测试脚本创建的工作流\",
            \"steps\":[
                {
                    \"name\":\"步骤 1\",
                    \"type\":\"http\",
                    \"config\":{
                        \"url\":\"https://httpbin.org/get\",
                        \"method\":\"GET\"
                    }
                }
            ]
        }")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "工作流创建接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "工作流创建成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "工作流创建返回错误：$message"
        fi
    fi
}

test_workflow_list() {
    print_separator "工作流接口测试 - 列表"
    
    log_info "测试 GET /api/workflows 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        "${BASE_URL}/api/workflows" \
        "${headers[@]}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "工作流列表接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "工作流列表获取成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "工作流列表返回错误：$message"
        fi
    fi
}

# ==================== 智能体接口测试 ====================

test_agent_list() {
    print_separator "智能体接口测试 - 列表"
    
    log_info "测试 GET /api/agents 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        "${BASE_URL}/api/agents" \
        "${headers[@]}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "智能体列表接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "智能体列表获取成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "智能体列表返回错误：$message"
        fi
    fi
}

# ==================== Prompt 管理接口测试 ====================

test_prompt_list() {
    print_separator "Prompt 管理接口测试 - 列表"
    
    log_info "测试 GET /api/prompts 接口"
    
    local headers=()
    if [ -n "$AUTH_TOKEN" ]; then
        headers=(-H "Authorization: Bearer $AUTH_TOKEN")
    fi
    
    local response=$(curl -s -w "\n%{http_code}" \
        "${BASE_URL}/api/prompts" \
        "${headers[@]}")
    
    local http_code=$(echo "$response" | tail -n1)
    local body=$(echo "$response" | head -n-1)
    
    if assert_status "$http_code" "200" "Prompt 列表接口返回正常"; then
        local code=$(echo "$body" | jq -r '.code')
        if [ "$code" = "200" ]; then
            log_success "Prompt 列表获取成功"
        else
            local message=$(echo "$body" | jq -r '.message')
            log_warning "Prompt 列表返回错误：$message"
        fi
    fi
}

# ==================== 运行所有测试 ====================

run_all_tests() {
    print_separator "WoAgent Gateway API 全面测试"
    log_info "测试开始时间：$(date '+%Y-%m-%d %H:%M:%S')"
    log_info "API 基础 URL: $BASE_URL"
    
    # 1. 健康检查
    test_health_check
    
    # 2. 认证
    test_auth_login
    
    # 3. 配对
    test_pairing_create
    test_pairing_verify
    
    # 4. LLM 服务
    test_llm_chat
    
    # 5. 技能管理
    test_skill_list
    
    # 6. 工作流
    test_workflow_create
    test_workflow_list
    
    # 7. 智能体
    test_agent_list
    
    # 8. Prompt 管理
    test_prompt_list
    
    # 输出测试报告
    print_test_report
}

print_test_report() {
    print_separator "测试报告"
    
    local pass_rate=0
    if [ $TOTAL -gt 0 ]; then
        pass_rate=$(echo "scale=2; $PASSED * 100 / $TOTAL" | bc)
    fi
    
    echo ""
    echo "测试统计:"
    echo "  总测试数：$TOTAL"
    echo "  通过：$PASSED"
    echo "  失败：$FAILED"
    echo "  跳过：$SKIPPED"
    echo "  通过率：${pass_rate}%"
    
    if [ $FAILED -gt 0 ]; then
        echo ""
        log_error "有 $FAILED 个测试失败，请检查日志"
        return 1
    else
        echo ""
        log_success "所有测试通过！"
        return 0
    fi
}

# ==================== 主函数 ====================

main() {
    # 检查依赖
    if ! command -v curl &> /dev/null; then
        log_error "curl 未安装，请先安装 curl"
        exit 1
    fi
    
    if ! command -v jq &> /dev/null; then
        log_error "jq 未安装，请先安装 jq"
        exit 1
    fi
    
    if ! command -v bc &> /dev/null; then
        log_warning "bc 未安装，无法计算通过率"
    fi
    
    # 运行测试
    run_all_tests
    exit_code=$?
    
    exit $exit_code
}

# 执行主函数
main
