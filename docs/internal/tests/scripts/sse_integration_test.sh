#!/bin/bash

# SSE 流式响应集成测试脚本
# 测试 LLM 控制器的 SSE 流式响应功能

set -e

# 配置参数
API_BASE_URL=${API_BASE_URL:-"http://localhost:8080"}
SERVICE_NAME=${SERVICE_NAME:-"openai"}
TIMEOUT=${TIMEOUT:-30}

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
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

log_test() {
    echo -e "${BLUE}[TEST]${NC} $1"
}

# 检查依赖
check_dependencies() {
    log_info "检查依赖..."
    
    if ! command -v curl &> /dev/null; then
        log_error "curl 未安装"
        exit 1
    fi
    
    if ! command -v jq &> /dev/null; then
        log_error "jq 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install jq"
        log_info "  Ubuntu/Debian: sudo apt-get install jq"
        log_info "  CentOS/RHEL: sudo yum install jq"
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

# 测试获取服务列表
test_get_services() {
    log_test "测试获取服务列表"
    
    local response=$(curl -s -X GET "${API_BASE_URL}/api/llm/services" \
        -H "Content-Type: application/json" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local data=$(echo "$response" | jq -r '.data')
    
    if [ "$code" = "200" ]; then
        log_info "获取服务列表成功"
        log_info "  响应码: $code"
        log_info "  服务列表: $data"
        return 0
    else
        log_error "获取服务列表失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试获取模型列表
test_get_models() {
    log_test "测试获取模型列表"
    
    local response=$(curl -s -X GET "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/models" \
        -H "Content-Type: application/json" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local model_count=$(echo "$response" | jq -r '.data | length')
    
    if [ "$code" = "200" ] && [ "$model_count" -gt 0 ]; then
        log_info "获取模型列表成功"
        log_info "  响应码: $code"
        log_info "  模型数量: $model_count"
        return 0
    else
        log_error "获取模型列表失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试获取当前模型
test_get_current_model() {
    log_test "测试获取当前模型"
    
    local response=$(curl -s -X GET "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/model/current" \
        -H "Content-Type: application/json" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local model_name=$(echo "$response" | jq -r '.data.name')
    
    if [ "$code" = "200" ]; then
        log_info "获取当前模型成功"
        log_info "  响应码: $code"
        log_info "  当前模型: $model_name"
        return 0
    else
        log_error "获取当前模型失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试设置模型
test_set_model() {
    log_test "测试设置模型"
    
    local model_name=${1:-"gpt-4o"}
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/model" \
        -H "Content-Type: application/json" \
        -d "{\"modelName\":\"${model_name}\"}" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local message=$(echo "$response" | jq -r '.message')
    
    if [ "$code" = "200" ]; then
        log_info "设置模型成功"
        log_info "  响应码: $code"
        log_info "  消息: $message"
        return 0
    else
        log_error "设置模型失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试单轮对话（非流式）
test_chat() {
    log_test "测试单轮对话（非流式）"
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/chat" \
        -H "Content-Type: application/json" \
        -d '{"systemPrompt":"You are a helpful assistant.","userMessage":"Hello"}' \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local content=$(echo "$response" | jq -r '.data.content')
    local model=$(echo "$response" | jq -r '.data.model')
    
    if [ "$code" = "200" ]; then
        log_info "单轮对话成功"
        log_info "  响应码: $code"
        log_info "  模型: $model"
        log_info "  内容: $content"
        return 0
    else
        log_error "单轮对话失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试单轮对话（SSE 流式）
test_chat_stream() {
    log_test "测试单轮对话（SSE 流式）"
    
    local temp_file=$(mktemp)
    
    curl -s -N -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/chat/stream" \
        -H "Content-Type: application/json" \
        -H "Accept: text/event-stream" \
        -d '{"systemPrompt":"You are a helpful assistant.","userMessage":"Hello"}' \
        --max-time $TIMEOUT \
        > "$temp_file"
    
    local line_count=$(wc -l < "$temp_file")
    
    if [ "$line_count" -gt 0 ]; then
        log_info "SSE 流式对话成功"
        log_info "  接收到 $line_count 行数据"
        log_info "  数据片段:"
        head -n 5 "$temp_file" | while IFS= read -r line; do
            echo "    $line"
        done
        rm -f "$temp_file"
        return 0
    else
        log_error "SSE 流式对话失败"
        log_error "  未接收到数据"
        rm -f "$temp_file"
        return 1
    fi
}

# 测试多轮对话（非流式）
test_multi_chat() {
    log_test "测试多轮对话（非流式）"
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/chat/multi" \
        -H "Content-Type: application/json" \
        -d '{
            "messages": [
                {"role":"system","content":"You are a helpful assistant."},
                {"role":"user","content":"Hello"},
                {"role":"user","content":"Can you help me?"}
            ],
            "parameters": {"temperature":0.7}
        }' \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local content=$(echo "$response" | jq -r '.data.content')
    local model=$(echo "$response" | jq -r '.data.model')
    
    if [ "$code" = "200" ]; then
        log_info "多轮对话成功"
        log_info "  响应码: $code"
        log_info "  模型: $model"
        log_info "  内容: $content"
        return 0
    else
        log_error "多轮对话失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试多轮对话（SSE 流式）
test_multi_chat_stream() {
    log_test "测试多轮对话（SSE 流式）"
    
    local temp_file=$(mktemp)
    
    curl -s -N -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/chat/multi/stream" \
        -H "Content-Type: application/json" \
        -H "Accept: text/event-stream" \
        -d '{
            "messages": [
                {"role":"system","content":"You are a helpful assistant."},
                {"role":"user","content":"Hello"}
            ]
        }' \
        --max-time $TIMEOUT \
        > "$temp_file"
    
    local line_count=$(wc -l < "$temp_file")
    
    if [ "$line_count" -gt 0 ]; then
        log_info "SSE 多轮流式对话成功"
        log_info "  接收到 $line_count 行数据"
        log_info "  数据片段:"
        head -n 5 "$temp_file" | while IFS= read -r line; do
            echo "    $line"
        done
        rm -f "$temp_file"
        return 0
    else
        log_error "SSE 多轮流式对话失败"
        log_error "  未接收到数据"
        rm -f "$temp_file"
        return 1
    fi
}

# 测试计算 Token 数量（文本）
test_count_tokens_text() {
    log_test "测试计算 Token 数量（文本）"
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/tokens/count" \
        -H "Content-Type: application/json" \
        -d '{"text":"Hello, this is a test message."}' \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local token_count=$(echo "$response" | jq -r '.data')
    
    if [ "$code" = "200" ]; then
        log_info "计算 Token 数量（文本）成功"
        log_info "  响应码: $code"
        log_info "  Token 数量: $token_count"
        return 0
    else
        log_error "计算 Token 数量（文本）失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试计算 Token 数量（消息列表）
test_count_tokens_messages() {
    log_test "测试计算 Token 数量（消息列表）"
    
    local response=$(curl -s -X POST "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/tokens/count" \
        -H "Content-Type: application/json" \
        -d '{
            "messages": [
                {"role":"system","content":"You are a helpful assistant."},
                {"role":"user","content":"Hello"}
            ]
        }' \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local token_count=$(echo "$response" | jq -r '.data')
    
    if [ "$code" = "200" ]; then
        log_info "计算 Token 数量（消息列表）成功"
        log_info "  响应码: $code"
        log_info "  Token 数量: $token_count"
        return 0
    else
        log_error "计算 Token 数量（消息列表）失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试服务健康检查
test_check_service_health() {
    log_test "测试服务健康检查"
    
    local response=$(curl -s -X GET "${API_BASE_URL}/api/llm/services/${SERVICE_NAME}/health" \
        -H "Content-Type: application/json" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    local is_healthy=$(echo "$response" | jq -r '.data')
    
    if [ "$code" = "200" ]; then
        log_info "服务健康检查成功"
        log_info "  响应码: $code"
        log_info "  健康状态: $is_healthy"
        return 0
    else
        log_error "服务健康检查失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 测试错误处理（服务不存在）
test_service_not_found() {
    log_test "测试错误处理（服务不存在）"
    
    local response=$(curl -s -X GET "${API_BASE_URL}/api/llm/services/nonexistent/models" \
        -H "Content-Type: application/json" \
        --max-time $TIMEOUT)
    
    local code=$(echo "$response" | jq -r '.code')
    
    if [ "$code" = "500" ]; then
        log_info "错误处理测试成功"
        log_info "  响应码: $code"
        log_info "  正确返回了错误响应"
        return 0
    else
        log_error "错误处理测试失败"
        log_error "  响应码: $code"
        log_error "  响应体: $response"
        return 1
    fi
}

# 主测试流程
main() {
    log_info "========================================"
    log_info "SSE 流式响应集成测试"
    log_info "========================================"
    log_info "API 基础 URL: $API_BASE_URL"
    log_info "服务名称: $SERVICE_NAME"
    log_info "超时时间: ${TIMEOUT}s"
    log_info "========================================"
    echo ""
    
    # 检查依赖
    check_dependencies
    
    # 健康检查
    health_check
    
    # 测试结果目录
    local results_dir="./test-results/sse-integration"
    mkdir -p "$results_dir"
    
    log_info "测试结果将保存到: $results_dir"
    echo ""
    
    # 执行测试
    local total_tests=0
    local passed_tests=0
    local failed_tests=0
    
    # 测试获取服务列表
    total_tests=$((total_tests + 1))
    if test_get_services; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试获取模型列表
    total_tests=$((total_tests + 1))
    if test_get_models; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试获取当前模型
    total_tests=$((total_tests + 1))
    if test_get_current_model; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试设置模型
    total_tests=$((total_tests + 1))
    if test_set_model; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试单轮对话（非流式）
    total_tests=$((total_tests + 1))
    if test_chat; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试单轮对话（SSE 流式）
    total_tests=$((total_tests + 1))
    if test_chat_stream; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试多轮对话（非流式）
    total_tests=$((total_tests + 1))
    if test_multi_chat; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试多轮对话（SSE 流式）
    total_tests=$((total_tests + 1))
    if test_multi_chat_stream; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试计算 Token 数量（文本）
    total_tests=$((total_tests + 1))
    if test_count_tokens_text; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试计算 Token 数量（消息列表）
    total_tests=$((total_tests + 1))
    if test_count_tokens_messages; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试服务健康检查
    total_tests=$((total_tests + 1))
    if test_check_service_health; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 测试错误处理（服务不存在）
    total_tests=$((total_tests + 1))
    if test_service_not_found; then
        passed_tests=$((passed_tests + 1))
    else
        failed_tests=$((failed_tests + 1))
    fi
    echo ""
    
    # 输出测试结果摘要
    log_info "========================================"
    log_info "测试结果摘要"
    log_info "========================================"
    log_info "总测试数: $total_tests"
    log_info "通过测试: $passed_tests"
    log_info "失败测试: $failed_tests"
    log_info "========================================"
    
    # 保存测试结果
    local result_file="$results_dir/sse-integration-test-result-$(date +%Y%m%d-%H%M%S).txt"
    cat > "$result_file" << EOF
SSE 流式响应集成测试结果
测试时间: $(date)
API 基础 URL: $API_BASE_URL
服务名称: $SERVICE_NAME
超时时间: ${TIMEOUT}s

测试结果摘要:
总测试数: $total_tests
通过测试: $passed_tests
失败测试: $failed_tests
EOF
    
    log_info "测试结果已保存到: $result_file"
    log_info "========================================"
    
    # 返回退出码
    if [ $failed_tests -eq 0 ]; then
        exit 0
    else
        exit 1
    fi
}

# 执行主流程
main
