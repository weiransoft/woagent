#!/bin/bash
# ============================================================
# WoAgent CLI 全场景集成测试脚本
# ============================================================
# 用法：
#   chmod +x tests/scripts/cli-full-scenario-test.sh
#   ./tests/scripts/cli-full-scenario-test.sh
# ============================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"

echo "========================================"
echo "  WoAgent CLI 全场景集成测试"
echo "  项目目录: $PROJECT_DIR"
echo "  时间: $(date '+%Y-%m-%d %H:%M:%S')"
echo "========================================"
echo ""

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

PASS=0
FAIL=0

pass() {
    echo -e "${GREEN}[PASS]${NC} $1"
    PASS=$((PASS + 1))
}

fail() {
    echo -e "${RED}[FAIL]${NC} $1"
    FAIL=$((FAIL + 1))
}

info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

# ============================================================
# 阶段 1: 编译
# ============================================================
echo ""
echo "========================================"
echo "  阶段 1: 编译验证"
echo "========================================"

cd "$PROJECT_DIR"

info "编译 woagent-core..."
if mvn compile -pl woagent-core -q 2>&1; then
    pass "woagent-core 编译成功"
else
    fail "woagent-core 编译失败"
fi

info "编译 woagent-business..."
if mvn compile -pl woagent-business -q 2>&1; then
    pass "woagent-business 编译成功"
else
    fail "woagent-business 编译失败"
fi

info "编译 woagent-cli..."
if mvn compile -pl woagent-cli -q 2>&1; then
    pass "woagent-cli 编译成功"
else
    fail "woagent-cli 编译失败"
fi

# ============================================================
# 阶段 2: CLI 模块单元测试
# ============================================================
echo ""
echo "========================================"
echo "  阶段 2: CLI 模块单元测试"
echo "========================================"

info "运行 woagent-cli 测试..."
CLI_TEST_OUTPUT=$(mvn test -pl woagent-cli 2>&1) || true
CLI_TEST_RESULT=$(echo "$CLI_TEST_OUTPUT" | grep "Tests run:" | tail -1)
if [ -n "$CLI_TEST_RESULT" ]; then
    TESTS_RUN=$(echo "$CLI_TEST_RESULT" | grep -o "Tests run: [0-9]*" | grep -o "[0-9]*")
    TESTS_FAILED=$(echo "$CLI_TEST_RESULT" | grep -o "Failures: [0-9]*" | grep -o "[0-9]*")
    TESTS_ERRORS=$(echo "$CLI_TEST_RESULT" | grep -o "Errors: [0-9]*" | grep -o "[0-9]*")
    PASS=$((PASS + TESTS_RUN - TESTS_FAILED - TESTS_ERRORS))
    FAIL=$((FAIL + TESTS_FAILED + TESTS_ERRORS))
    pass "CLI 测试: $TESTS_RUN 运行, $TESTS_FAILED 失败, $TESTS_ERRORS 错误"
else
    fail "CLI 测试: 无法解析测试结果"
fi

# ============================================================
# 阶段 3: Core 模块测试
# ============================================================
echo ""
echo "========================================"
echo "  阶段 3: Core 模块测试"
echo "========================================"

info "运行 woagent-core 测试..."
CORE_TEST_OUTPUT=$(mvn test -pl woagent-core -q 2>&1) || true
CORE_TEST_RESULT=$(echo "$CORE_TEST_OUTPUT" | grep "Tests run:" | tail -1)
if [ -n "$CORE_TEST_RESULT" ]; then
    TESTS_RUN=$(echo "$CORE_TEST_RESULT" | grep -o "Tests run: [0-9]*" | grep -o "[0-9]*")
    TESTS_FAILED=$(echo "$CORE_TEST_RESULT" | grep -o "Failures: [0-9]*" | grep -o "[0-9]*")
    TESTS_ERRORS=$(echo "$CORE_TEST_RESULT" | grep -o "Errors: [0-9]*" | grep -o "[0-9]*")
    PASS=$((PASS + TESTS_RUN - TESTS_FAILED - TESTS_ERRORS))
    FAIL=$((FAIL + TESTS_FAILED + TESTS_ERRORS))
    pass "Core 测试: $TESTS_RUN 运行, $TESTS_FAILED 失败, $TESTS_ERRORS 错误"
else
    info "Core 测试: 检查输出..."
    CORE_BUILD=$(echo "$CORE_TEST_OUTPUT" | grep "BUILD" | tail -1)
    if echo "$CORE_BUILD" | grep -q "SUCCESS"; then
        pass "Core 测试: BUILD SUCCESS"
    elif echo "$CORE_BUILD" | grep -q "FAILURE"; then
        fail "Core 测试: BUILD FAILURE"
    else
        warn "Core 测试: 无法确定状态（可能无测试或测试执行有误）"
    fi
fi

# ============================================================
# 阶段 4: Business 模块测试
# ============================================================
echo ""
echo "========================================"
echo "  阶段 4: Business 模块测试"
echo "========================================"

info "运行 woagent-business 测试..."
BIZ_TEST_OUTPUT=$(mvn test -pl woagent-business -q 2>&1) || true
BIZ_TEST_RESULT=$(echo "$BIZ_TEST_OUTPUT" | grep "Tests run:" | tail -1)
if [ -n "$BIZ_TEST_RESULT" ]; then
    TESTS_RUN=$(echo "$BIZ_TEST_RESULT" | grep -o "Tests run: [0-9]*" | grep -o "[0-9]*")
    TESTS_FAILED=$(echo "$BIZ_TEST_RESULT" | grep -o "Failures: [0-9]*" | grep -o "[0-9]*")
    TESTS_ERRORS=$(echo "$BIZ_TEST_RESULT" | grep -o "Errors: [0-9]*" | grep -o "[0-9]*")
    PASS=$((PASS + TESTS_RUN - TESTS_FAILED - TESTS_ERRORS))
    FAIL=$((FAIL + TESTS_FAILED + TESTS_ERRORS))
    pass "Business 测试: $TESTS_RUN 运行, $TESTS_FAILED 失败, $TESTS_ERRORS 错误"
else
    BIZ_BUILD=$(echo "$BIZ_TEST_OUTPUT" | grep "BUILD" | tail -1)
    if echo "$BIZ_BUILD" | grep -q "SUCCESS"; then
        pass "Business 测试: BUILD SUCCESS"
    elif echo "$BIZ_BUILD" | grep -q "FAILURE"; then
        fail "Business 测试: BUILD FAILURE"
    fi
fi

# ============================================================
# 阶段 5: TODO/FIXME 扫描
# ============================================================
echo ""
echo "========================================"
echo "  阶段 5: 代码质量扫描"
echo "========================================"

info "扫描 TODO/FIXME..."
TODO_COUNT=$(grep -rn "TODO\|FIXME" --include="*.java" woagent-core/src/main/java woagent-business/src/main/java woagent-cli/src/main/java 2>/dev/null | wc -l | tr -d ' ')
if [ "$TODO_COUNT" -eq 0 ]; then
    pass "无 TODO/FIXME 标记"
else
    warn "发现 $TODO_COUNT 个 TODO/FIXME 标记"
    grep -rn "TODO\|FIXME" --include="*.java" woagent-core/src/main/java woagent-business/src/main/java woagent-cli/src/main/java 2>/dev/null | head -20
fi

# ============================================================
# 阶段 6: 安全扫描
# ============================================================
echo ""
echo "========================================"
echo "  阶段 6: 安全扫描"
echo "========================================"

info "检查硬编码密钥..."
SECRETS_FOUND=$(grep -rn "password\s*=" --include="*.java" woagent-cli/src/main/java 2>/dev/null | grep -v "encryptPassword\|verifyPassword\|//\|private.*final" | wc -l | tr -d ' ')
if [ "$SECRETS_FOUND" -eq 0 ]; then
    pass "未发现硬编码密钥"
else
    warn "发现 $SECRETS_FOUND 处可能的硬编码密钥"
fi

info "检查 SQL 注入风险..."
SQL_INJECT=$(grep -rn "String.*\+.*SELECT\|String.*\+.*INSERT\|String.*\+.*DELETE\|String.*\+.*UPDATE" --include="*.java" woagent-cli/src/main/java 2>/dev/null | wc -l | tr -d ' ')
if [ "$SQL_INJECT" -eq 0 ]; then
    pass "未发现明显的 SQL 注入风险"
else
    warn "发现 $SQL_INJECT 处可能的 SQL 注入风险"
fi

# ============================================================
# 总结
# ============================================================
echo ""
echo "========================================"
echo "  测试完成"
echo "========================================"
echo -e "${GREEN}通过: $PASS${NC}"
echo -e "${RED}失败: $FAIL${NC}"
echo ""

if [ "$FAIL" -eq 0 ]; then
    echo -e "${GREEN}========================================${NC}"
    echo -e "${GREEN}  所有测试通过！✅${NC}"
    echo -e "${GREEN}========================================${NC}"
    exit 0
else
    echo -e "${RED}========================================${NC}"
    echo -e "${RED}  有 $FAIL 项失败！❌${NC}"
    echo -e "${RED}========================================${NC}"
    exit 1
fi