#!/bin/bash

# API 接口性能测试脚本
# 使用 Apache Bench (ab) 进行压力测试

set -e

# 配置参数
API_BASE_URL=${API_BASE_URL:-"http://localhost:8080"}
CONCURRENT_REQUESTS=${CONCURRENT_REQUESTS:-100}
TOTAL_REQUESTS=${TOTAL_REQUESTS:-10000}
TIMEOUT=${TIMEOUT:-30}

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查依赖
check_dependencies() {
    log_info "检查依赖..."
    
    if ! command -v ab &> /dev/null; then
        log_error "Apache Bench (ab) 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install httpd"
        log_info "  Ubuntu/Debian: sudo apt-get install apache2-utils"
        log_info "  CentOS/RHEL: sudo yum install httpd-tools"
        exit 1
    fi
    
    if ! command -v curl &> /dev/null; then
        log_error "curl 未安装"
        exit 1
    fi
    
    log_info "依赖检查完成"
}

# 健康检查
health_check() {
    log_info "执行健康检查..."
    
    local max_attempts=30
    local attempt=0
    
    while [ $attempt -lt $max_attempts ]; do
        if curl -f -s "${API_BASE_URL}/actuator/health" > /dev/null 2>&1; then
            log_info "服务健康检查通过"
            return 0
        fi
        
        attempt=$((attempt + 1))
        log_warn "等待服务启动... ($attempt/$max_attempts)"
        sleep 2
    done
    
    log_error "服务健康检查失败"
    exit 1
}

# 登录获取 Token
get_auth_token() {
    log_info "获取认证 Token..."
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/auth/login" \
        -H "Content-Type: application/json" \
        -d '{"username":"admin","password":"admin123"}')
    
    local token=$(echo $response | grep -o '"data":"[^"]*"' | cut -d'"' -f4)
    
    if [ -z "$token" ]; then
        log_error "获取 Token 失败"
        log_error "响应: $response"
        exit 1
    fi
    
    log_info "Token 获取成功"
    echo "$token"
}

# 测试 API 接口
test_api_endpoint() {
    local endpoint=$1
    local method=${2:-"GET"}
    local data=${3:-""}
    local token=${4:-""}
    local description=$5
    
    log_info "测试接口: $description"
    log_info "  端点: $endpoint"
    log_info "  方法: $method"
    log_info "  并发数: $CONCURRENT_REQUESTS"
    log_info "  总请求数: $TOTAL_REQUESTS"
    
    local headers="-H 'Content-Type: application/json'"
    if [ -n "$token" ]; then
        headers="$headers -H 'Authorization: Bearer $token'"
    fi
    
    local url="${API_BASE_URL}${endpoint}"
    local cmd="ab -n $TOTAL_REQUESTS -c $CONCURRENT_REQUESTS -t $TIMEOUT $headers"
    
    if [ "$method" = "POST" ] && [ -n "$data" ]; then
        cmd="$cmd -p <(echo '$data')"
    fi
    
    cmd="$cmd '$url'"
    
    log_info "执行命令: $cmd"
    eval $cmd
    
    if [ $? -eq 0 ]; then
        log_info "接口测试完成: $description"
    else
        log_error "接口测试失败: $description"
    fi
    
    echo ""
}

# 主测试流程
main() {
    log_info "========================================"
    log_info "API 接口性能测试"
    log_info "========================================"
    log_info "API 基础 URL: $API_BASE_URL"
    log_info "并发请求数: $CONCURRENT_REQUESTS"
    log_info "总请求数: $TOTAL_REQUESTS"
    log_info "超时时间: ${TIMEOUT}s"
    log_info "========================================"
    echo ""
    
    # 检查依赖
    check_dependencies
    
    # 健康检查
    health_check
    
    # 获取认证 Token
    local token=$(get_auth_token)
    
    # 测试结果目录
    local results_dir="./test-results/api-performance"
    mkdir -p "$results_dir"
    
    log_info "测试结果将保存到: $results_dir"
    echo ""
    
    # 测试健康检查接口
    test_api_endpoint "/actuator/health" "GET" "" "" "健康检查接口"
    
    # 测试用户信息接口
    test_api_endpoint "/api/auth/me" "GET" "" "$token" "获取用户信息接口"
    
    # 测试任务列表接口
    test_api_endpoint "/api/tasks" "GET" "" "$token" "获取任务列表接口"
    
    # 测试创建任务接口
    local task_data='{"title":"测试任务","description":"这是一个测试任务","priority":"HIGH","type":"DEVELOPMENT"}'
    test_api_endpoint "/api/tasks" "POST" "$task_data" "$token" "创建任务接口"
    
    # 测试审批列表接口
    test_api_endpoint "/api/approvals" "GET" "" "$token" "获取审批列表接口"
    
    # 测试工作流列表接口
    test_api_endpoint "/api/workflows" "GET" "" "$token" "获取工作流列表接口"
    
    # 测试工具列表接口
    test_api_endpoint "/api/tools" "GET" "" "$token" "获取工具列表接口"
    
    log_info "========================================"
    log_info "API 接口性能测试完成"
    log_info "========================================"
    log_info "测试结果已保存到: $results_dir"
    log_info "========================================"
}

# 执行主流程
main
