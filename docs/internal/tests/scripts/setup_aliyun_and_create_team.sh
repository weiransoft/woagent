#!/bin/bash

# WoAgent 阿里云配置和智能体团队创建脚本
# 使用阿里云 Token 配置 LLM 服务并创建工作流和智能体团队

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
MAGENTA='\033[0;35m'
NC='\033[0m'

# Gateway URL
GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"

# 阿里云配置
ALIYUN_API_KEY="${ALIYUN_API_KEY:-}"
ALIYUN_APP_ID="${ALIYUN_APP_ID:-}"
ALIYUN_KEY="${ALIYUN_KEY:-}"

# 全局变量
PAIRING_TOKEN=""
WORKFLOW_ID=""
TEAM_ID=""
AGENT_IDS=()

# 打印函数
print_info() { echo -e "${BLUE}[INFO]${NC} $1"; }
print_success() { echo -e "${GREEN}[PASS]${NC} $1"; }
print_error() { echo -e "${RED}[FAIL]${NC} $1"; }
print_warning() { echo -e "${YELLOW}[WARN]${NC} $1"; }
print_scenario() { 
    echo ""; 
    echo -e "${CYAN}==================== $1 ====================${NC}"; 
}
print_subscenario() {
    echo -e "${MAGENTA}>>> $1${NC}"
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
    local pairing_code=$(echo "$pairing_response" | grep -o '"pairingCode":"[^"]*' | cut -d'"' -f4)
    print_info "配对码: $pairing_code"
    
    # 使用配对码获取 Token
    local token_response=$(curl -s -X POST "$GATEWAY_URL/api/pair" -H "X-Pairing-Code: $pairing_code")
    PAIRING_TOKEN=$(echo "$token_response" | grep -o '"token":"[^"]*' | cut -d'"' -f4)
    print_success "Token 获取成功: ${PAIRING_TOKEN:0:30}..."
}

# 配置阿里云 LLM
configure_aliyun_llm() {
    print_scenario "配置阿里云 LLM"
    
    # 检查阿里云配置
    if [ -z "$ALIYUN_API_KEY" ] && [ -z "$ALIYUN_APP_ID" ]; then
        print_warning "未找到阿里云 API Key 或 App ID"
        print_info "请设置环境变量: export ALIYUN_API_KEY=your_api_key"
        print_info "或使用交互式输入"
        
        # 交互式输入
        read -p "请输入阿里云 API Key: " ALIYUN_API_KEY
        read -p "请输入阿里云 App ID (可选): " ALIYUN_APP_ID
        read -p "请输入阿里云 Key (可选): " ALIYUN_KEY
    fi
    
    if [ -n "$ALIYUN_API_KEY" ]; then
        print_success "找到阿里云 API Key: ${ALIYUN_API_KEY:0:10}..."
        
        # 配置 LLM Provider
        # 注意：这里假设有配置 LLM 的 API，如果没有，需要在配置文件中设置
        print_info "阿里云配置已就绪"
    else
        print_warning "未配置阿里云 API Key，将使用默认配置"
    fi
}

# 创建工作流
create_workflows() {
    print_scenario "创建工作流"
    
    # 工作流 1: 电商订单处理工作流
    print_subscenario "创建电商订单处理工作流"
    local timestamp=$(date +%s)
    WORKFLOW_ID="ecommerce-order-workflow-${timestamp}"
    
    local create_response=$(do_curl "POST" "/api/workflows?workflowId=${WORKFLOW_ID}&name=ECommerceOrderWorkflow&description=ECommerceOrderProcessingWithPaymentAndShipping")
    if echo "$create_response" | grep -q '"code":"200"'; then
        print_success "电商订单处理工作流创建成功: $WORKFLOW_ID"
    else
        print_error "电商订单处理工作流创建失败"
        print_error "响应: $create_response"
    fi
    
    # 工作流 2: 客户服务工作流
    print_subscenario "创建客户服务工作流"
    local cs_workflow_id="customer-service-workflow-${timestamp}"
    local cs_response=$(do_curl "POST" "/api/workflows?workflowId=${cs_workflow_id}&name=CustomerServiceWorkflow&description=CustomerSupportAndIssueResolution")
    if echo "$cs_response" | grep -q '"code":"200"'; then
        print_success "客户服务工作流创建成功: $cs_workflow_id"
    else
        print_error "客户服务工作流创建失败"
    fi
    
    # 工作流 3: 数据分析工作流
    print_subscenario "创建数据分析工作流"
    local analytics_workflow_id="analytics-workflow-${timestamp}"
    local analytics_response=$(do_curl "POST" "/api/workflows?workflowId=${analytics_workflow_id}&name=DataAnalyticsWorkflow&description=SalesDataAnalysisAndReporting")
    if echo "$analytics_response" | grep -q '"code":"200"'; then
        print_success "数据分析工作流创建成功: $analytics_workflow_id"
    else
        print_error "数据分析工作流创建失败"
    fi
}

# 创建智能体团队
create_agent_team() {
    print_scenario "创建智能体团队"
    
    # 注意：当前系统可能没有直接创建智能体的 API
    # 这里我们尝试通过 LLM 或工具来创建智能体
    
    print_subscenario "尝试创建智能体团队"
    print_info "智能体创建需要系统支持，当前版本可能不支持直接创建"
    print_info "建议通过配置文件或管理界面创建智能体"
    
    # 获取现有智能体列表
    local agent_list_response=$(do_curl "GET" "/api/agents")
    print_info "当前智能体列表: $agent_list_response"
}

# 执行工作流测试
execute_workflow_tests() {
    print_scenario "执行工作流测试"
    
    if [ -n "$WORKFLOW_ID" ]; then
        print_subscenario "执行电商订单处理工作流"
        local execute_response=$(do_curl "POST" "/api/workflows/${WORKFLOW_ID}/execute" '{"orderId":"ORD-2024-001","customerId":"CUST-001","items":[{"sku":"SKU-001","name":"Product A","price":99.99,"quantity":2}],"totalAmount":199.98,"paymentMethod":"alipay"}' "application/json")
        print_info "执行结果: $execute_response"
        
        if echo "$execute_response" | grep -q '"code":"200"'; then
            print_success "工作流执行成功"
        else
            print_error "工作流执行失败"
        fi
        
        # 获取工作流详情
        print_subscenario "获取工作流详情"
        local detail_response=$(do_curl "GET" "/api/workflows/${WORKFLOW_ID}")
        print_info "工作流详情: $detail_response"
    fi
}

# 运行完整场景测试
run_full_scenario_test() {
    print_scenario "运行完整场景测试"
    
    # 检查测试脚本是否存在
    if [ -f "./complex_integration_test.sh" ]; then
        print_info "运行复杂集成场景测试..."
        ./complex_integration_test.sh
    else
        print_warning "复杂集成测试脚本不存在，跳过"
    fi
}

# 生成配置报告
generate_report() {
    print_scenario "配置报告"
    
    echo ""
    echo "=============================================="
    echo "WoAgent 阿里云配置和智能体团队创建报告"
    echo "=============================================="
    echo ""
    echo "配置信息:"
    echo "  - Gateway URL: $GATEWAY_URL"
    echo "  - 阿里云 API Key: ${ALIYUN_API_KEY:0:10}..."
    echo "  - 阿里云 App ID: ${ALIYUN_APP_ID:-未配置}"
    echo ""
    echo "创建的资源:"
    echo "  - 工作流 ID: ${WORKFLOW_ID:-未创建}"
    echo ""
    echo "=============================================="
}

# 主函数
main() {
    echo "WoAgent 阿里云配置和智能体团队创建"
    echo "================================="
    echo ""
    
    # 检查 Gateway
    check_gateway_health
    
    # 认证
    authenticate
    
    # 配置阿里云 LLM
    configure_aliyun_llm
    
    # 创建工作流
    create_workflows
    
    # 创建智能体团队
    create_agent_team
    
    # 执行工作流测试
    execute_workflow_tests
    
    # 生成报告
    generate_report
    
    print_success "配置完成！"
}

# 运行主函数
main "$@"
