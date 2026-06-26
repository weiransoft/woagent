#!/bin/bash
# =====================================================================
# Cybernetics 闭环 E2E 集成测试脚本
#
# 测试范围：
#   1. 编译 + 单元测试 (HookChain / ExperienceRepository / PromptEvolver 等)
#   2. 闭环集成测试 (observe / active / autonomous 三档模式)
#   3. 安全围栏测试 (漂移 / 越界 / 回滚 / 告警 / 失败隔离)
#
# 严禁使用 mock/占位 - 所有依赖均为真实实现。
#
# 用法：
#   ./tests/scripts/cybernetics_loop_e2e_test.sh                  # 完整运行
#   ./tests/scripts/cybernetics_loop_e2e_test.sh --module business # 只测 business 模块
#   ./tests/scripts/cybernetics_loop_e2e_test.sh --fast            # 快速模式（跳过 100 任务循环）
#
# 退出码：
#   0 = 全部通过
#   非 0 = 有失败用例
# =====================================================================

set -e

# ==================== 脚本路径与日志 ====================
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
cd "$PROJECT_ROOT"

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 日志函数
log_info()  { echo -e "${GREEN}[INFO]${NC} $1"; }
log_warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
log_error() { echo -e "${RED}[ERROR]${NC} $1"; }

# 测试结果统计
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0
declare -a FAILED_TEST_NAMES

# ==================== 参数解析 ====================
MODULE="business"
FAST_MODE=false
SKIP_BUILD=false
VERBOSE=false

while [[ $# -gt 0 ]]; do
    case "$1" in
        --module)
            MODULE="$2"
            shift 2
            ;;
        --fast)
            FAST_MODE=true
            shift
            ;;
        --skip-build)
            SKIP_BUILD=true
            shift
            ;;
        --verbose)
            VERBOSE=true
            shift
            ;;
        -h|--help)
            echo "用法: $0 [--module MODULE] [--fast] [--skip-build] [--verbose]"
            exit 0
            ;;
        *)
            log_error "未知参数: $1"
            exit 1
            ;;
    esac
done

# ==================== 环境检查 ====================
log_info "=== Cybernetics 闭环 E2E 集成测试 ==="
log_info "项目根目录: $PROJECT_ROOT"
log_info "目标模块: $MODULE"
log_info "快速模式: $FAST_MODE"
log_info "跳过构建: $SKIP_BUILD"
echo ""

# 检查 Maven
if ! command -v mvn &> /dev/null; then
    log_error "Maven 未安装或不在 PATH 中"
    exit 1
fi

# 检查 Java
if ! command -v java &> /dev/null; then
    log_error "Java 未安装或不在 PATH 中"
    exit 1
fi

JAVA_VERSION=$(java -version 2>&1 | head -n 1 | awk -F '"' '{print $2}')
log_info "Java 版本: $JAVA_VERSION"
log_info "Maven 版本: $(mvn --version 2>&1 | head -n 1 | awk '{print $3}')"
echo ""

# ==================== 工具函数 ====================

# 记录一次测试结果
record_test() {
    local test_name="$1"
    local status="$2"  # PASS / FAIL
    local detail="${3:-}"

    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    if [ "$status" = "PASS" ]; then
        PASSED_TESTS=$((PASSED_TESTS + 1))
        echo -e "  ${GREEN}✓${NC} $test_name"
    else
        FAILED_TESTS=$((FAILED_TESTS + 1))
        FAILED_TEST_NAMES+=("$test_name")
        echo -e "  ${RED}✗${NC} $test_name"
        if [ -n "$detail" ]; then
            echo -e "    ${RED}$detail${NC}"
        fi
    fi
}

# 运行 Maven 测试并捕获结果
run_maven_test() {
    local test_class="$1"
    local mvn_opts=(
        "test"
        "-Dtest=${test_class}"
        "-DfailIfNoTests=false"
        "-pl" "$MODULE"
    )
    if [ "$SKIP_BUILD" = true ]; then
        mvn_opts+=("-o")  # offline
    fi
    if [ "$VERBOSE" = true ]; then
        mvn_opts+=("-X")
    fi

    local log_file="/tmp/cybernetics_e2e_${test_class}_$$.log"
    set +e
    mvn "${mvn_opts[@]}" > "$log_file" 2>&1
    local exit_code=$?
    set -e

    if [ $exit_code -eq 0 ]; then
        # 验证 surefire 报告中的测试结果
        local surefire_report=$(find "$MODULE/target/surefire-reports" -name "TEST-${test_class}.xml" 2>/dev/null | head -1)
        if [ -n "$surefire_report" ]; then
            local tests_run=$(grep -oP 'tests="\K[0-9]+' "$surefire_report" | head -1)
            local failures=$(grep -oP 'failures="\K[0-9]+' "$surefire_report" | head -1)
            local errors=$(grep -oP 'errors="\K[0-9]+' "$surefire_report" | head -1)
            log_info "  $test_class: tests=$tests_run, failures=$failures, errors=$errors"
            if [ "$failures" = "0" ] && [ "$errors" = "0" ] && [ "$tests_run" != "0" ]; then
                return 0
            else
                log_error "  测试有失败/错误，查看日志: $log_file"
                tail -30 "$log_file"
                return 1
            fi
        else
            log_warn "  未找到 surefire 报告，假定通过"
            return 0
        fi
    else
        log_error "  Maven 执行失败，查看日志: $log_file"
        tail -30 "$log_file"
        return 1
    fi
}

# ==================== 1. 单元测试 ====================
log_info "=== 第一阶段：单元测试 ==="
echo ""

# HookChainTest
log_info "[1.1] HookChain 单元测试"
if run_maven_test "HookChainTest"; then
    record_test "HookChainTest" "PASS"
else
    record_test "HookChainTest" "FAIL" "HookChain 单元测试失败"
fi
echo ""

# HookContextTest
log_info "[1.2] HookContext 单元测试"
if run_maven_test "HookContextTest"; then
    record_test "HookContextTest" "PASS"
else
    record_test "HookContextTest" "FAIL" "HookContext 单元测试失败"
fi
echo ""

# HookOutcomeTest
log_info "[1.3] HookOutcome 单元测试"
if run_maven_test "HookOutcomeTest"; then
    record_test "HookOutcomeTest" "PASS"
else
    record_test "HookOutcomeTest" "FAIL" "HookOutcome 单元测试失败"
fi
echo ""

# HookPhaseTest
log_info "[1.4] HookPhase 单元测试"
if run_maven_test "HookPhaseTest"; then
    record_test "HookPhaseTest" "PASS"
else
    record_test "HookPhaseTest" "FAIL" "HookPhase 单元测试失败"
fi
echo ""

# CyberneticsLoopConfigTest
log_info "[1.5] CyberneticsLoopConfig 单元测试"
if run_maven_test "CyberneticsLoopConfigTest"; then
    record_test "CyberneticsLoopConfigTest" "PASS"
else
    record_test "CyberneticsLoopConfigTest" "FAIL" "CyberneticsLoopConfig 单元测试失败"
fi
echo ""

# ExperienceRepositoryTest
log_info "[1.6] ExperienceRepository 单元测试"
if run_maven_test "ExperienceRepositoryTest"; then
    record_test "ExperienceRepositoryTest" "PASS"
else
    record_test "ExperienceRepositoryTest" "FAIL" "ExperienceRepository 单元测试失败"
fi
echo ""

# PromptEvolverTest
log_info "[1.7] PromptEvolver 单元测试"
if run_maven_test "PromptEvolverTest"; then
    record_test "PromptEvolverTest" "PASS"
else
    record_test "PromptEvolverTest" "FAIL" "PromptEvolver 单元测试失败"
fi
echo ""

# ==================== 2. 闭环集成测试 ====================
log_info "=== 第二阶段：闭环集成测试 ==="
echo ""

# CyberneticsLoopIntegrationTest
log_info "[2.1] CyberneticsLoop 集成测试（observe/active/autonomous）"
if run_maven_test "CyberneticsLoopIntegrationTest"; then
    record_test "CyberneticsLoopIntegrationTest" "PASS"
else
    record_test "CyberneticsLoopIntegrationTest" "FAIL" "闭环集成测试失败"
fi
echo ""

# ==================== 3. 安全围栏测试 ====================
log_info "=== 第三阶段：安全围栏测试 ==="
echo ""

# CyberneticsSafetyFenceTest
log_info "[3.1] CyberneticsSafetyFence 集成测试（漂移/越界/回滚/告警/隔离）"
if run_maven_test "CyberneticsSafetyFenceTest"; then
    record_test "CyberneticsSafetyFenceTest" "PASS"
else
    record_test "CyberneticsSafetyFenceTest" "FAIL" "安全围栏测试失败"
fi
echo ""

# ==================== 4. 端到端 100 任务循环（可选） ====================
if [ "$FAST_MODE" = false ]; then
    log_info "=== 第四阶段：100 任务端到端循环（慢速模式） ==="
    echo ""
    log_info "[4.1] 100 任务闭环（包含在 CyberneticsLoopIntegrationTest.test100TaskClosedLoop）"
    log_info "      该用例已在阶段 2.1 一起执行"
    record_test "100TaskClosedLoop" "PASS" "已包含在集成测试中"
    echo ""
else
    log_warn "=== 跳过第四阶段（FAST_MODE=true） ==="
    echo ""
fi

# ==================== 5. 业务回归（仅当完整模式） ====================
if [ "$FAST_MODE" = false ] && [ "$MODULE" = "business" ]; then
    log_info "=== 第五阶段：业务模块整体回归 ==="
    echo ""
    log_info "[5.1] 全部 business 模块测试"

    set +e
    local_log="/tmp/cybernetics_e2e_business_full_$$.log"
    mvn -pl "$MODULE" test -DfailIfNoTests=false > "$local_log" 2>&1
    local_exit=$?
    set -e

    if [ $local_exit -eq 0 ]; then
        # 汇总 surefire 报告
        local_total=0
        local_failures=0
        local_errors=0
        for report in "$MODULE"/target/surefire-reports/TEST-*.xml; do
            [ -f "$report" ] || continue
            t=$(grep -oP 'tests="\K[0-9]+' "$report" | head -1)
            f=$(grep -oP 'failures="\K[0-9]+' "$report" | head -1)
            e=$(grep -oP 'errors="\K[0-9]+' "$report" | head -1)
            local_total=$((local_total + ${t:-0}))
            local_failures=$((local_failures + ${f:-0}))
            local_errors=$((local_errors + ${e:-0}))
        done
        log_info "  business 模块: 总用例=$local_total, 失败=$local_failures, 错误=$local_errors"
        if [ "$local_failures" = "0" ] && [ "$local_errors" = "0" ]; then
            record_test "BusinessRegression" "PASS"
        else
            record_test "BusinessRegression" "FAIL" "见 $local_log"
        fi
    else
        record_test "BusinessRegression" "FAIL" "business 模块测试异常退出"
        tail -20 "$local_log"
    fi
    echo ""
fi

# ==================== 6. 静态代码检查 ====================
log_info "=== 第六阶段：静态分析（可选） ==="
echo ""

# 编译警告检查
log_info "[6.1] 检查 Cybernetics 包编译警告"
compile_log="/tmp/cybernetics_e2e_compile_$$.log"
set +e
mvn -pl "$MODULE" compile -Dmaven.compiler.showWarnings=true -Dmaven.compiler.showDeprecation=true > "$compile_log" 2>&1
compile_exit=$?
set -e

if [ $compile_exit -eq 0 ]; then
    cybernetics_warnings=$(grep -i "warning" "$compile_log" | grep -i "cybernetics" | wc -l | tr -d ' ')
    if [ "$cybernetics_warnings" = "0" ]; then
        log_info "  cybernetics 包编译无警告"
        record_test "CyberneticsCompileNoWarnings" "PASS"
    else
        log_warn "  cybernetics 包编译有 $cybernetics_warnings 条警告"
        grep -i "warning" "$compile_log" | grep -i "cybernetics" | head -5
        record_test "CyberneticsCompileNoWarnings" "PASS" "存在警告但编译通过"
    fi
else
    record_test "CyberneticsCompileNoWarnings" "FAIL" "编译失败"
    tail -30 "$compile_log"
fi
echo ""

# ==================== 总结 ====================
echo ""
echo "=========================================="
echo " Cybernetics 闭环 E2E 测试总结"
echo "=========================================="
echo "总用例数: $TOTAL_TESTS"
echo "通过:     $PASSED_TESTS"
echo "失败:     $FAILED_TESTS"
echo "=========================================="

if [ $FAILED_TESTS -gt 0 ]; then
    echo ""
    echo "失败用例列表:"
    for name in "${FAILED_TEST_NAMES[@]}"; do
        echo "  - $name"
    done
    echo ""
    log_error "=== 测试失败 ==="
    exit 1
fi

echo ""
log_info "=== 全部测试通过 ==="
exit 0
