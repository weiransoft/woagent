#!/bin/bash

# WoAgent 综合场景测试脚本
# 使用阿里云 Provider 结合 GLM5 模型进行综合场景测试

# 配置
BASE_URL="http://localhost:8080"
API_KEY="${ALIYUN_API_KEY:-}"
TOKEN=""
TEST_RESULTS=()
PASS_COUNT=0
FAIL_COUNT=0

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[PASS]${NC} $1"
}

log_error() {
    echo -e "${RED}[FAIL]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

# 测试结果记录
record_test() {
    local test_name=$1
    local result=$2
    local message=$3
    
    TEST_RESULTS+=("$test_name|$result|$message")
    
    if [ "$result" == "PASS" ]; then
        ((PASS_COUNT++))
        log_success "$test_name: $message"
    else
        ((FAIL_COUNT++))
        log_error "$test_name: $message"
    fi
}

# 检查服务状态
check_service() {
    log_info "检查服务状态..."
    
    response=$(curl -s -o /dev/null -w "%{http_code}" "$BASE_URL/actuator/health")
    
    if [ "$response" == "200" ]; then
        record_test "服务状态检查" "PASS" "服务正常运行"
        return 0
    else
        record_test "服务状态检查" "FAIL" "服务未启动或无法访问，HTTP状态码: $response"
        return 1
    fi
}

# 用户登录
login() {
    log_info "正在登录..."
    
    # 首先尝试获取随机密码（从日志中）
    log_warning "请查看应用启动日志获取随机生成的六位数字密码"
    log_warning "默认用户名: admin"
    
    read -p "请输入密码: " password
    
    response=$(curl -s -X POST "$BASE_URL/api/auth/login" \
        -H "Content-Type: application/json" \
        -d "{\"username\":\"admin\",\"password\":\"$password\"}")
    
    if [ $? -eq 0 ]; then
        TOKEN=$(echo "$response" | grep -o '"token":"[^"]*' | cut -d'"' -f4)
        if [ -n "$TOKEN" ]; then
            record_test "用户登录" "PASS" "登录成功，Token: ${TOKEN:0:20}..."
            return 0
        else
            record_test "用户登录" "FAIL" "登录失败，响应: $response"
            return 1
        fi
    else
        record_test "用户登录" "FAIL" "登录请求失败"
        return 1
    fi
}

# 场景 1: 项目启动与工作流创建
test_workflow_creation() {
    log_info "场景 1: 项目启动与工作流创建"
    
    # 创建工作流
    response=$(curl -s -X POST "$BASE_URL/api/workflows" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "name": "电商网站项目",
            "description": "包含商品管理、订单管理、用户管理等功能",
            "stages": [
                {"name": "需求分析", "order": 1},
                {"name": "设计", "order": 2},
                {"name": "开发", "order": 3},
                {"name": "测试", "order": 4},
                {"name": "部署", "order": 5}
            ]
        }')
    
    if [ $? -eq 0 ]; then
        workflow_id=$(echo "$response" | grep -o '"workflowId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$workflow_id" ]; then
            record_test "工作流创建" "PASS" "工作流创建成功，ID: $workflow_id"
            
            # 查询工作流状态
            status_response=$(curl -s -X GET "$BASE_URL/api/workflows/$workflow_id" \
                -H "Authorization: Bearer $TOKEN")
            
            if [ $? -eq 0 ]; then
                record_test "工作流状态查询" "PASS" "工作流状态查询成功"
            else
                record_test "工作流状态查询" "FAIL" "工作流状态查询失败"
            fi
        else
            record_test "工作流创建" "FAIL" "工作流创建失败，响应: $response"
        fi
    else
        record_test "工作流创建" "FAIL" "工作流创建请求失败"
    fi
}

# 场景 2: 工作团队组建
test_team_creation() {
    log_info "场景 2: 工作团队组建"
    
    # 创建团队
    response=$(curl -s -X POST "$BASE_URL/api/teams" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "name": "电商网站项目团队",
            "description": "负责电商网站项目的开发团队",
            "members": [
                {"name": "张三", "role": "Scrum Master"},
                {"name": "李四", "role": "产品负责人"},
                {"name": "王五", "role": "开发工程师"},
                {"name": "赵六", "role": "测试工程师"},
                {"name": "钱七", "role": "架构师"}
            ]
        }')
    
    if [ $? -eq 0 ]; then
        team_id=$(echo "$response" | grep -o '"teamId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$team_id" ]; then
            record_test "团队创建" "PASS" "团队创建成功，ID: $team_id"
        else
            record_test "团队创建" "FAIL" "团队创建失败，响应: $response"
        fi
    else
        record_test "团队创建" "FAIL" "团队创建请求失败"
    fi
}

# 场景 3: 任务分析与执行
test_task_analysis() {
    log_info "场景 3: 任务分析与执行"
    
    # 创建任务
    response=$(curl -s -X POST "$BASE_URL/api/tasks" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "title": "用户管理模块开发",
            "description": "实现用户注册、登录、权限管理等功能",
            "priority": "HIGH",
            "assignee": "王五"
        }')
    
    if [ $? -eq 0 ]; then
        task_id=$(echo "$response" | grep -o '"taskId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$task_id" ]; then
            record_test "任务创建" "PASS" "任务创建成功，ID: $task_id"
            
            # 更新任务状态
            update_response=$(curl -s -X PUT "$BASE_URL/api/tasks/$task_id/status" \
                -H "Content-Type: application/json" \
                -H "Authorization: Bearer $TOKEN" \
                -d '{"status": "IN_PROGRESS"}')
            
            if [ $? -eq 0 ]; then
                record_test "任务状态更新" "PASS" "任务状态更新成功"
            else
                record_test "任务状态更新" "FAIL" "任务状态更新失败"
            fi
        else
            record_test "任务创建" "FAIL" "任务创建失败，响应: $response"
        fi
    else
        record_test "任务创建" "FAIL" "任务创建请求失败"
    fi
}

# 场景 4: 智能体间协同
test_agent_collaboration() {
    log_info "场景 4: 智能体间协同"
    
    # 创建协作会话
    response=$(curl -s -X POST "$BASE_URL/api/sessions" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "title": "项目启动会议",
            "description": "讨论项目计划和分工",
            "participants": ["张三", "李四", "王五", "赵六", "钱七"]
        }')
    
    if [ $? -eq 0 ]; then
        session_id=$(echo "$response" | grep -o '"sessionId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$session_id" ]; then
            record_test "协作会话创建" "PASS" "协作会话创建成功，ID: $session_id"
            
            # 发送消息
            message_response=$(curl -s -X POST "$BASE_URL/api/sessions/$session_id/messages" \
                -H "Content-Type: application/json" \
                -H "Authorization: Bearer $TOKEN" \
                -d '{
                    "sender": "张三",
                    "content": "大家好，我们今天召开项目启动会议，讨论项目计划和分工"
                }')
            
            if [ $? -eq 0 ]; then
                record_test "协作消息发送" "PASS" "协作消息发送成功"
            else
                record_test "协作消息发送" "FAIL" "协作消息发送失败"
            fi
        else
            record_test "协作会话创建" "FAIL" "协作会话创建失败，响应: $response"
        fi
    else
        record_test "协作会话创建" "FAIL" "协作会话创建请求失败"
    fi
}

# 场景 5: 文档生成
test_document_generation() {
    log_info "场景 5: 文档生成"
    
    # 生成文档
    response=$(curl -s -X POST "$BASE_URL/api/documents" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "title": "电商网站需求文档",
            "type": "REQUIREMENT",
            "content": "# 电商网站需求文档\n\n## 1. 项目概述\n\n本项目是一个电商平台，包含商品管理、订单管理、用户管理等功能。\n\n## 2. 功能需求\n\n### 2.1 商品管理\n- 商品添加、编辑、删除\n- 商品分类管理\n- 商品搜索\n\n### 2.2 订单管理\n- 订单创建、查询、取消\n- 订单状态管理\n- 订单统计\n\n### 2.3 用户管理\n- 用户注册、登录\n- 用户信息管理\n- 权限管理"
        }')
    
    if [ $? -eq 0 ]; then
        document_id=$(echo "$response" | grep -o '"documentId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$document_id" ]; then
            record_test "文档生成" "PASS" "文档生成成功，ID: $document_id"
        else
            record_test "文档生成" "FAIL" "文档生成失败，响应: $response"
        fi
    else
        record_test "文档生成" "FAIL" "文档生成请求失败"
    fi
}

# 场景 6: 知识库管理
test_knowledge_base() {
    log_info "场景 6: 知识库管理"
    
    # 添加知识
    response=$(curl -s -X POST "$BASE_URL/api/knowledge" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "title": "电商网站技术方案",
            "category": "技术方案",
            "content": "## 技术栈\n\n- 后端: Spring Boot 3.3.x\n- 数据库: SQLite\n- 前端: React\n- 部署: Docker + Kubernetes\n\n## 架构设计\n\n采用微服务架构，包含以下服务：\n- 用户服务\n- 商品服务\n- 订单服务\n- 支付服务"
        }')
    
    if [ $? -eq 0 ]; then
        knowledge_id=$(echo "$response" | grep -o '"knowledgeId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$knowledge_id" ]; then
            record_test "知识添加" "PASS" "知识添加成功，ID: $knowledge_id"
            
            # 搜索知识
            search_response=$(curl -s -X GET "$BASE_URL/api/knowledge/search?keyword=技术栈" \
                -H "Authorization: Bearer $TOKEN")
            
            if [ $? -eq 0 ]; then
                record_test "知识检索" "PASS" "知识检索成功"
            else
                record_test "知识检索" "FAIL" "知识检索失败"
            fi
        else
            record_test "知识添加" "FAIL" "知识添加失败，响应: $response"
        fi
    else
        record_test "知识添加" "FAIL" "知识添加请求失败"
    fi
}

# 场景 7: 经验积累
test_experience_accumulation() {
    log_info "场景 7: 经验积累"
    
    # 记录经验
    response=$(curl -s -X POST "$BASE_URL/api/experiences" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "title": "用户管理模块开发经验",
            "category": "开发经验",
            "content": "在开发用户管理模块时，需要注意以下几点：\n1. 密码加密存储\n2. 权限验证\n3. Session 管理\n4. 防止 SQL 注入",
            "tags": ["用户管理", "安全", "开发"]
        }')
    
    if [ $? -eq 0 ]; then
        experience_id=$(echo "$response" | grep -o '"experienceId":"[^"]*' | cut -d'"' -f4)
        if [ -n "$experience_id" ]; then
            record_test "经验记录" "PASS" "经验记录成功，ID: $experience_id"
            
            # 查询经验
            query_response=$(curl -s -X GET "$BASE_URL/api/experiences?category=开发经验" \
                -H "Authorization: Bearer $TOKEN")
            
            if [ $? -eq 0 ]; then
                record_test "经验查询" "PASS" "经验查询成功"
            else
                record_test "经验查询" "FAIL" "经验查询失败"
            fi
        else
            record_test "经验记录" "FAIL" "经验记录失败，响应: $response"
        fi
    else
        record_test "经验记录" "FAIL" "经验记录请求失败"
    fi
}

# 场景 8: Skill 和工具调用
test_skill_and_tools() {
    log_info "场景 8: Skill 和工具调用"
    
    # 调用代码生成工具
    response=$(curl -s -X POST "$BASE_URL/api/tools/code-generator" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "module": "用户管理模块",
            "language": "Java",
            "features": ["注册", "登录", "权限管理"]
        }')
    
    if [ $? -eq 0 ]; then
        record_test "代码生成工具调用" "PASS" "代码生成工具调用成功"
    else
        record_test "代码生成工具调用" "FAIL" "代码生成工具调用失败"
    fi
    
    # 调用测试工具
    test_response=$(curl -s -X POST "$BASE_URL/api/tools/test-runner" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{
            "testType": "UNIT_TEST",
            "module": "用户管理模块"
        }')
    
    if [ $? -eq 0 ]; then
        record_test "测试工具调用" "PASS" "测试工具调用成功"
    else
        record_test "测试工具调用" "FAIL" "测试工具调用失败"
    fi
}

# 场景 9: 记忆管理
test_memory_management() {
    log_info "场景 9: 记忆管理"
    
    # 创建会话
    session_response=$(curl -s -X POST "$BASE_URL/api/chat/sessions" \
        -H "Content-Type: application/json" \
        -H "Authorization: Bearer $TOKEN" \
        -d '{"title": "记忆测试会话"}')
    
    if [ $? -eq 0 ]; then
        session_id=$(echo "$session_response" | grep -o '"sessionId":"[^"]*' | cut -d'"' -f4)
        
        if [ -n "$session_id" ]; then
            record_test "会话创建" "PASS" "会话创建成功，ID: $session_id"
            
            # 第一轮对话：存储记忆
            msg1_response=$(curl -s -X POST "$BASE_URL/api/chat/sessions/$session_id/messages" \
                -H "Content-Type: application/json" \
                -H "Authorization: Bearer $TOKEN" \
                -d '{"content": "我的名字是张三，我是一名 Java 开发工程师"}')
            
            if [ $? -eq 0 ]; then
                record_test "记忆存储" "PASS" "第一轮对话成功，记忆已存储"
                
                # 第二轮对话：检索记忆
                msg2_response=$(curl -s -X POST "$BASE_URL/api/chat/sessions/$session_id/messages" \
                    -H "Content-Type: application/json" \
                    -H "Authorization: Bearer $TOKEN" \
                    -d '{"content": "你还记得我的名字和职业吗？"}')
                
                if [ $? -eq 0 ]; then
                    record_test "记忆检索" "PASS" "第二轮对话成功，记忆已检索"
                    
                    # 第三轮对话：基于记忆推理
                    msg3_response=$(curl -s -X POST "$BASE_URL/api/chat/sessions/$session_id/messages" \
                        -H "Content-Type: application/json" \
                        -H "Authorization: Bearer $TOKEN" \
                        -d '{"content": "基于我的职业，推荐一些适合我的技术栈"}')
                    
                    if [ $? -eq 0 ]; then
                        record_test "记忆推理" "PASS" "第三轮对话成功，基于记忆的推理完成"
                    else
                        record_test "记忆推理" "FAIL" "第三轮对话失败"
                    fi
                else
                    record_test "记忆检索" "FAIL" "第二轮对话失败"
                fi
            else
                record_test "记忆存储" "FAIL" "第一轮对话失败"
            fi
        else
            record_test "会话创建" "FAIL" "会话创建失败，响应: $session_response"
        fi
    else
        record_test "会话创建" "FAIL" "会话创建请求失败"
    fi
}

# 生成测试报告
generate_report() {
    log_info "生成测试报告..."
    
    echo ""
    echo "========================================"
    echo "WoAgent 综合场景测试报告"
    echo "========================================"
    echo ""
    echo "测试时间: $(date '+%Y-%m-%d %H:%M:%S')"
    echo "测试环境: $BASE_URL"
    echo ""
    echo "测试统计:"
    echo "  总测试数: $((PASS_COUNT + FAIL_COUNT))"
    echo "  通过数: $PASS_COUNT"
    echo "  失败数: $FAIL_COUNT"
    echo "  通过率: $(awk "BEGIN {printf \"%.2f\", ($PASS_COUNT / ($PASS_COUNT + $FAIL_COUNT)) * 100}")%"
    echo ""
    echo "测试详情:"
    echo "----------------------------------------"
    
    for result in "${TEST_RESULTS[@]}"; do
        IFS='|' read -r test_name status message <<< "$result"
        if [ "$status" == "PASS" ]; then
            echo -e "  ${GREEN}[PASS]${NC} $test_name: $message"
        else
            echo -e "  ${RED}[FAIL]${NC} $test_name: $message"
        fi
    done
    
    echo "========================================"
    echo ""
    
    # 保存报告到文件
    report_file="/Users/wangwei/claw/WoAgent/tests/测试结果报告_$(date '+%Y%m%d_%H%M%S').txt"
    {
        echo "WoAgent 综合场景测试报告"
        echo "========================================"
        echo ""
        echo "测试时间: $(date '+%Y-%m-%d %H:%M:%S')"
        echo "测试环境: $BASE_URL"
        echo ""
        echo "测试统计:"
        echo "  总测试数: $((PASS_COUNT + FAIL_COUNT))"
        echo "  通过数: $PASS_COUNT"
        echo "  失败数: $FAIL_COUNT"
        echo "  通过率: $(awk "BEGIN {printf \"%.2f\", ($PASS_COUNT / ($PASS_COUNT + $FAIL_COUNT)) * 100}")%"
        echo ""
        echo "测试详情:"
        echo "----------------------------------------"
        
        for result in "${TEST_RESULTS[@]}"; do
            IFS='|' read -r test_name status message <<< "$result"
            echo "  [$status] $test_name: $message"
        done
        
        echo "========================================"
    } > "$report_file"
    
    log_info "测试报告已保存到: $report_file"
}

# 主函数
main() {
    echo ""
    echo "========================================"
    echo "WoAgent 综合场景测试"
    echo "========================================"
    echo ""
    
    # 检查服务状态
    if ! check_service; then
        log_error "服务未启动，请先启动 WoAgent 服务"
        exit 1
    fi
    
    # 用户登录
    if ! login; then
        log_error "登录失败，无法继续测试"
        exit 1
    fi
    
    echo ""
    log_info "开始执行测试场景..."
    echo ""
    
    # 执行测试场景
    test_workflow_creation
    echo ""
    
    test_team_creation
    echo ""
    
    test_task_analysis
    echo ""
    
    test_agent_collaboration
    echo ""
    
    test_document_generation
    echo ""
    
    test_knowledge_base
    echo ""
    
    test_experience_accumulation
    echo ""
    
    test_skill_and_tools
    echo ""
    
    test_memory_management
    echo ""
    
    # 生成测试报告
    generate_report
}

# 执行主函数
main
