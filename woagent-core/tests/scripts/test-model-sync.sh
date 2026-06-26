#!/bin/bash

# 模型同步测试脚本
# 用于测试 Provider 和模型 list 的自动获取、数据库存储和定时更新功能

set -e

# 颜色定义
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

# 检查 Maven 是否安装
check_maven() {
    if ! command -v mvn &> /dev/null; then
        log_error "Maven 未安装，请先安装 Maven"
        exit 1
    fi
    log_info "Maven 已安装"
}

# 检查 Java 是否安装
check_java() {
    if ! command -v java &> /dev/null; then
        log_error "Java 未安装，请先安装 Java"
        exit 1
    fi
    log_info "Java 已安装"
}

# 编译项目
compile_project() {
    log_info "开始编译项目..."
    ./mvnw clean compile -pl WoAgent-core -DskipTests
    if [ $? -eq 0 ]; then
        log_info "项目编译成功"
    else
        log_error "项目编译失败"
        exit 1
    fi
}

# 运行模型同步测试
run_sync_tests() {
    log_info "开始运行模型同步测试..."
    
    # 运行模型同步服务测试
    log_info "运行 ModelSyncServiceTest..."
    ./mvnw test -pl WoAgent-core -Dtest=ModelSyncServiceTest
    
    if [ $? -eq 0 ]; then
        log_info "模型同步测试通过"
    else
        log_error "模型同步测试失败"
        exit 1
    fi
}

# 运行模型选择测试
run_selection_tests() {
    log_info "开始运行模型选择测试..."
    
    # 运行模型选择策略测试
    log_info "运行 ModelSelectionStrategyTest..."
    ./mvnw test -pl WoAgent-core -Dtest=ModelSelectionStrategyTest
    
    if [ $? -eq 0 ]; then
        log_info "模型选择测试通过"
    else
        log_error "模型选择测试失败"
        exit 1
    fi
}

# 运行供应商选择测试
run_provider_tests() {
    log_info "开始运行供应商选择测试..."
    
    # 运行供应商选择测试
    log_info "运行 AgentToolSelectionTest..."
    ./mvnw test -pl WoAgent-core -Dtest=AgentToolSelectionTest
    
    if [ $? -eq 0 ]; then
        log_info "供应商选择测试通过"
    else
        log_error "供应商选择测试失败"
        exit 1
    fi
}

# 运行所有测试
run_all_tests() {
    log_info "开始运行所有测试..."
    
    # 运行模型同步测试
    run_sync_tests
    
    # 运行模型选择测试
    run_selection_tests
    
    # 运行供应商选择测试
    run_provider_tests
    
    log_info "所有测试通过"
}

# 显示帮助信息
show_help() {
    echo "模型同步测试脚本"
    echo ""
    echo "用法: $0 [选项]"
    echo ""
    echo "选项:"
    echo "  -h, --help          显示帮助信息"
    echo "  -c, --compile       编译项目"
    echo "  -s, --sync          运行模型同步测试"
    echo "  -m, --model         运行模型选择测试"
    echo "  -p, --provider      运行供应商选择测试"
    echo "  -a, --all           运行所有测试"
    echo ""
    echo "示例:"
    echo "  $0 -c               # 编译项目"
    echo "  $0 -s               # 运行模型同步测试"
    echo "  $0 -a               # 运行所有测试"
}

# 主函数
main() {
    # 检查环境
    check_maven
    check_java
    
    # 解析命令行参数
    if [ $# -eq 0 ]; then
        show_help
        exit 0
    fi
    
    while [ $# -gt 0 ]; do
        case "$1" in
            -h|--help)
                show_help
                exit 0
                ;;
            -c|--compile)
                compile_project
                shift
                ;;
            -s|--sync)
                compile_project
                run_sync_tests
                shift
                ;;
            -m|--model)
                compile_project
                run_selection_tests
                shift
                ;;
            -p|--provider)
                compile_project
                run_provider_tests
                shift
                ;;
            -a|--all)
                compile_project
                run_all_tests
                shift
                ;;
            *)
                log_error "未知选项: $1"
                show_help
                exit 1
                ;;
        esac
    done
    
    log_info "测试完成"
}

# 运行主函数
main "$@"
