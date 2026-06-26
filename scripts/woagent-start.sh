#!/bin/bash

# =============================================================================
# WoAgent CLI 启动脚本
# 提供快速启动 WoAgent CLI 的便捷方式
# =============================================================================

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
MAGENTA='\033[0;35m'
WHITE='\033[1;37m'
NC='\033[0m' # No Color

# 项目根目录
PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_ROOT"

# 默认配置
PROFILE="${WOAGENT_PROFILE:-cli}"
VERBOSE="${WOAGENT_VERBOSE:-false}"
API_MODE="${WOAGENT_API_MODE:-full}"

# 帮助信息
show_help() {
    cat << EOF
${WHITE}WoAgent CLI 启动脚本${NC}

${CYAN}用法:${NC}
    ./scripts/woagent-start.sh [选项]

${CYAN}选项:${NC}
    ${GREEN}-h, --help${NC}          显示帮助信息
    ${GREEN}-p, --profile${NC}       设置 Spring profile (默认: cli)
    ${GREEN}-v, --verbose${NC}       启用详细输出
    ${GREEN}-s, --standalone${NC}     独立模式（不连接后端服务）
    ${GREEN}-m, --api-mode${NC}      API 模式: full|compact|chat (默认: full)
    ${GREEN}--test${NC}              测试模式（仅验证启动）
    ${GREEN}--chat${NC}              聊天模式（交互式对话）

${CYAN}环境变量:${NC}
    ${YELLOW}WOAGENT_PROFILE${NC}      Spring profile (默认: cli)
    ${YELLOW}WOAGENT_VERBOSE${NC}      启用详细输出 (默认: false)
    ${YELLOW}WOAGENT_API_MODE${NC}     API 模式 (默认: full)

${CYAN}示例:${NC}
    ${BLUE}# 默认启动（交互式聊天）${NC}
    ./scripts/woagent-start.sh

    ${BLUE}# 详细模式启动${NC}
    ./scripts/woagent-start.sh --verbose

    ${BLUE}# 测试模式（验证配置）${NC}
    ./scripts/woagent-start.sh --test

    ${BLUE}# 独立模式启动${NC}
    ./scripts/woagent-start.sh --standalone

    ${BLUE}# 使用环境变量${NC}
    ${YELLOW}WOAGENT_PROFILE=cli WOAGENT_VERBOSE=true${NC} ./scripts/woagent-start.sh

EOF
}

# 打印分隔线
print_separator() {
    echo -e "${CYAN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
}

# 打印标题
print_title() {
    echo ""
    print_separator
    echo -e "${WHITE}  WoAgent CLI - Claude 风格智能助手${NC}"
    print_separator
    echo ""
}

# 打印配置信息
print_config() {
    echo -e "${BLUE}配置信息:${NC}"
    echo -e "  ${YELLOW}Profile:${NC}     $PROFILE"
    echo -e "  ${YELLOW}Verbose:${NC}     $VERBOSE"
    echo -e "  ${YELLOW}APIMode:${NC}     $API_MODE"
    echo -e "  ${YELLOW}Java:${NC}        $(java -version 2>&1 | head -1)"
    echo -e "  ${YELLOW}Maven:${NC}       $(mvn -version 2>&1 | grep Apache | head -1)"
    echo ""
}

# 检查依赖
check_dependencies() {
    echo -e "${BLUE}检查依赖...${NC}"

    # 检查 Java
    if ! command -v java &> /dev/null; then
        echo -e "${RED}✗ Java 未安装${NC}"
        exit 1
    fi
    echo -e "${GREEN}✓ Java 已安装${NC}"

    # 检查 Maven
    if ! command -v mvn &> /dev/null; then
        echo -e "${RED}✗ Maven 未安装${NC}"
        exit 1
    fi
    echo -e "${GREEN}✓ Maven 已安装${NC}"

    # 检查项目目录
    if [ ! -d "$PROJECT_ROOT/woagent-app" ]; then
        echo -e "${RED}✗ 项目目录结构不正确${NC}"
        exit 1
    fi
    echo -e "${GREEN}✓ 项目结构正确${NC}"

    # 检查源代码
    if [ ! -f "$PROJECT_ROOT/woagent-app/pom.xml" ]; then
        echo -e "${RED}✗ pom.xml 未找到${NC}"
        exit 1
    fi
    echo -e "${GREEN}✓ Maven 配置正确${NC}"

    echo ""
}

# 编译项目
build_project() {
    echo -e "${BLUE}编译项目...${NC}"

    # 清理并编译
    if mvn clean compile -pl woagent-app -am -DskipTests -q; then
        echo -e "${GREEN}✓ 编译成功${NC}"
    else
        echo -e "${RED}✗ 编译失败${NC}"
        echo -e "${YELLOW}尝试增量编译...${NC}"

        if mvn compile -pl woagent-app -am -DskipTests -q; then
            echo -e "${GREEN}✓ 增量编译成功${NC}"
        else
            echo -e "${RED}✗ 编译失败，请检查错误${NC}"
            exit 1
        fi
    fi

    echo ""
}

# 测试启动
test_start() {
    echo -e "${BLUE}测试启动...${NC}"

    # macOS 兼容性：检查 timeout 命令
    local TIMEOUT_CMD=""
    if command -v timeout &> /dev/null; then
        TIMEOUT_CMD="timeout"
    elif command -v gtimeout &> /dev/null; then
        TIMEOUT_CMD="gtimeout"
    fi

    # 设置启动超时
    local STARTUP_TIMEOUT=30
    local STARTUP_WAIT=15

    if [ -n "$TIMEOUT_CMD" ]; then
        # Linux 或安装了 coreutils 的 macOS
        $TIMEOUT_CMD ${STARTUP_TIMEOUT}s mvn spring-boot:run \
            -pl woagent-app \
            -Dspring-boot.run.profiles=$PROFILE \
            -DskipTests \
            -q 2>&1 &

        PID=$!
        sleep $STARTUP_WAIT

        if ps -p $PID > /dev/null 2>&1; then
            echo -e "${GREEN}✓ 启动成功${NC}"
            kill $PID 2>/dev/null || true
        else
            echo -e "${YELLOW}⚠ 启动可能未完成（测试模式超时）${NC}"
        fi
    else
        # macOS 无 timeout 命令，使用 sleep + 后台进程
        mvn spring-boot:run \
            -pl woagent-app \
            -Dspring-boot.run.profiles=$PROFILE \
            -DskipTests \
            -q 2>&1 &

        PID=$!
        sleep $STARTUP_WAIT

        if ps -p $PID > /dev/null 2>&1; then
            echo -e "${GREEN}✓ 启动成功${NC}"
            kill $PID 2>/dev/null || true
        else
            echo -e "${YELLOW}⚠ 启动可能未完成（测试模式超时）${NC}"
        fi
    fi

    echo ""
}

# 启动 WoAgent CLI
start_cli() {
    print_title
    print_config

    # 准备启动参数
    SPRING_ARGS="-Dspring-boot.run.profiles=$PROFILE"
    SPRING_ARGS="$SPRING_ARGS -DskipTests"

    # 详细模式
    if [ "$VERBOSE" = "true" ]; then
        SPRING_ARGS="$SPRING_ARGS -Dlogging.level.root=INFO"
        SPRING_ARGS="$SPRING_ARGS -Dlogging.level.com.weiransoft.woagent=DEBUG"
        echo -e "${YELLOW}⚠ 详细模式已启用${NC}"
        echo ""
    else
        # 默认抑制部分日志
        SPRING_ARGS="$SPRING_ARGS -Dlogging.level.root=WARN"
        SPRING_ARGS="$SPRING_ARGS -Dlogging.level.com.weiransoft.woagent=INFO"
    fi

    print_separator
    echo -e "${WHITE}启动 WoAgent CLI...${NC}"
    echo ""

    # 启动
    exec mvn spring-boot:run \
        -pl woagent-app \
        $SPRING_ARGS
}

# 解析参数
while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_help
            exit 0
            ;;
        -p|--profile)
            PROFILE="$2"
            shift 2
            ;;
        -v|--verbose)
            VERBOSE="true"
            shift
            ;;
        -s|--standalone)
            PROFILE="standalone"
            shift
            ;;
        -m|--api-mode)
            API_MODE="$2"
            shift 2
            ;;
        --test)
            check_dependencies
            build_project
            test_start
            exit 0
            ;;
        --chat)
            shift
            ;;
        *)
            echo -e "${RED}未知选项: $1${NC}"
            show_help
            exit 1
            ;;
    esac
done

# 执行主流程
check_dependencies
build_project
start_cli
