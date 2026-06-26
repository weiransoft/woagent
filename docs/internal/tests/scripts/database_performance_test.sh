#!/bin/bash

# 数据库连接池性能测试脚本
# 测试数据库连接池在高并发情况下的性能表现

set -e

# 配置参数
DB_HOST=${DB_HOST:-"localhost"}
DB_PORT=${DB_PORT:-"5432"}
DB_NAME=${DB_NAME:-"WoAgent"}
DB_USER=${DB_USER:-"postgres"}
DB_PASSWORD=${DB_PASSWORD:-"postgres"}
CONCURRENT_CONNECTIONS=${CONCURRENT_CONNECTIONS:-100}
TOTAL_OPERATIONS=${TOTAL_OPERATIONS:-10000}
OPERATION_TYPE=${OPERATION_TYPE:-"read"} # read, write, mixed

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
    
    if ! command -v psql &> /dev/null; then
        log_error "psql 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install postgresql"
        log_info "  Ubuntu/Debian: sudo apt-get install postgresql-client"
        log_info "  CentOS/RHEL: sudo yum install postgresql"
        exit 1
    fi
    
    if ! command -v bc &> /dev/null; then
        log_error "bc 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install bc"
        log_info "  Ubuntu/Debian: sudo apt-get install bc"
        log_info "  CentOS/RHEL: sudo yum install bc"
        exit 1
    fi
    
    log_info "依赖检查完成"
}

# 测试数据库连接
test_db_connection() {
    log_info "测试数据库连接..."
    
    PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "SELECT 1;" > /dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        log_info "数据库连接成功"
        return 0
    else
        log_error "数据库连接失败"
        exit 1
    fi
}

# 创建测试表
create_test_table() {
    log_info "创建测试表..."
    
    PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "
        DROP TABLE IF EXISTS performance_test;
        CREATE TABLE performance_test (
            id SERIAL PRIMARY KEY,
            data VARCHAR(255),
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        );
        INSERT INTO performance_test (data) 
        SELECT 'Test data ' || generate_series FROM generate_series(1, 1000);
    " > /dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        log_info "测试表创建成功"
    else
        log_error "测试表创建失败"
        exit 1
    fi
}

# 执行读操作测试
test_read_operations() {
    log_info "执行读操作测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    
    for i in $(seq 1 $TOTAL_OPERATIONS); do
        PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "SELECT * FROM performance_test LIMIT 10;" > /dev/null 2>&1
        
        if [ $? -eq 0 ]; then
            success_count=$((success_count + 1))
        else
            error_count=$((error_count + 1))
        fi
        
        # 显示进度
        if [ $((i % 1000)) -eq 0 ]; then
            log_info "进度: $i/$TOTAL_OPERATIONS"
        fi
    done
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    local ops_per_sec=$(echo "scale=2; $TOTAL_OPERATIONS / $duration" | bc)
    
    log_info "读操作测试完成"
    log_info "  成功: $success_count"
    log_info "  失败: $error_count"
    log_info "  耗时: ${duration}s"
    log_info "  吞吐量: ${ops_per_sec} ops/sec"
    
    echo "$success_count,$error_count,$duration,$ops_per_sec"
}

# 执行写操作测试
test_write_operations() {
    log_info "执行写操作测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    
    for i in $(seq 1 $TOTAL_OPERATIONS); do
        PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "INSERT INTO performance_test (data) VALUES ('Test data $i');" > /dev/null 2>&1
        
        if [ $? -eq 0 ]; then
            success_count=$((success_count + 1))
        else
            error_count=$((error_count + 1))
        fi
        
        # 显示进度
        if [ $((i % 1000)) -eq 0 ]; then
            log_info "进度: $i/$TOTAL_OPERATIONS"
        fi
    done
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    local ops_per_sec=$(echo "scale=2; $TOTAL_OPERATIONS / $duration" | bc)
    
    log_info "写操作测试完成"
    log_info "  成功: $success_count"
    log_info "  失败: $error_count"
    log_info "  耗时: ${duration}s"
    log_info "  吞吐量: ${ops_per_sec} ops/sec"
    
    echo "$success_count,$error_count,$duration,$ops_per_sec"
}

# 执行混合操作测试
test_mixed_operations() {
    log_info "执行混合操作测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    local read_count=0
    local write_count=0
    
    for i in $(seq 1 $TOTAL_OPERATIONS); do
        if [ $((i % 2)) -eq 0 ]; then
            # 读操作
            PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "SELECT * FROM performance_test LIMIT 10;" > /dev/null 2>&1
            read_count=$((read_count + 1))
        else
            # 写操作
            PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "INSERT INTO performance_test (data) VALUES ('Test data $i');" > /dev/null 2>&1
            write_count=$((write_count + 1))
        fi
        
        if [ $? -eq 0 ]; then
            success_count=$((success_count + 1))
        else
            error_count=$((error_count + 1))
        fi
        
        # 显示进度
        if [ $((i % 1000)) -eq 0 ]; then
            log_info "进度: $i/$TOTAL_OPERATIONS"
        fi
    done
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    local ops_per_sec=$(echo "scale=2; $TOTAL_OPERATIONS / $duration" | bc)
    
    log_info "混合操作测试完成"
    log_info "  成功: $success_count"
    log_info "  失败: $error_count"
    log_info "  读操作: $read_count"
    log_info "  写操作: $write_count"
    log_info "  耗时: ${duration}s"
    log_info "  吞吐量: ${ops_per_sec} ops/sec"
    
    echo "$success_count,$error_count,$duration,$ops_per_sec,$read_count,$write_count"
}

# 执行并发连接测试
test_concurrent_connections() {
    log_info "执行并发连接测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    
    # 使用后台进程模拟并发连接
    for i in $(seq 1 $CONCURRENT_CONNECTIONS); do
        (
            PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "SELECT pg_sleep(1);" > /dev/null 2>&1
            if [ $? -eq 0 ]; then
                echo "success" > /tmp/db_test_$i.tmp
            else
                echo "error" > /tmp/db_test_$i.tmp
            fi
        ) &
    done
    
    # 等待所有后台进程完成
    wait
    
    # 统计结果
    for i in $(seq 1 $CONCURRENT_CONNECTIONS); do
        if [ -f "/tmp/db_test_$i.tmp" ]; then
            local result=$(cat /tmp/db_test_$i.tmp)
            if [ "$result" = "success" ]; then
                success_count=$((success_count + 1))
            else
                error_count=$((error_count + 1))
            fi
            rm -f /tmp/db_test_$i.tmp
        fi
    done
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    
    log_info "并发连接测试完成"
    log_info "  成功: $success_count"
    log_info "  失败: $error_count"
    log_info "  耗时: ${duration}s"
    log_info "  并发数: $CONCURRENT_CONNECTIONS"
    
    echo "$success_count,$error_count,$duration,$CONCURRENT_CONNECTIONS"
}

# 清理测试数据
cleanup_test_data() {
    log_info "清理测试数据..."
    
    PGPASSWORD=$DB_PASSWORD psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME -c "DROP TABLE IF EXISTS performance_test;" > /dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        log_info "测试数据清理完成"
    else
        log_warn "测试数据清理失败"
    fi
}

# 生成测试报告
generate_report() {
    local results_file=$1
    local report_file=$2
    
    log_info "生成测试报告..."
    
    cat > "$report_file" << EOF
# 数据库连接池性能测试报告

## 测试配置

- 数据库主机: $DB_HOST:$DB_PORT
- 数据库名称: $DB_NAME
- 并发连接数: $CONCURRENT_CONNECTIONS
- 总操作数: $TOTAL_OPERATIONS
- 操作类型: $OPERATION_TYPE

## 测试结果

EOF
    
    cat "$results_file" >> "$report_file"
    
    log_info "测试报告已生成: $report_file"
}

# 主测试流程
main() {
    log_info "========================================"
    log_info "数据库连接池性能测试"
    log_info "========================================"
    log_info "数据库主机: $DB_HOST:$DB_PORT"
    log_info "数据库名称: $DB_NAME"
    log_info "并发连接数: $CONCURRENT_CONNECTIONS"
    log_info "总操作数: $TOTAL_OPERATIONS"
    log_info "操作类型: $OPERATION_TYPE"
    log_info "========================================"
    echo ""
    
    # 检查依赖
    check_dependencies
    
    # 测试数据库连接
    test_db_connection
    
    # 创建测试表
    create_test_table
    
    # 测试结果目录
    local results_dir="./test-results/database-performance"
    mkdir -p "$results_dir"
    
    log_info "测试结果将保存到: $results_dir"
    echo ""
    
    local results_file="$results_dir/test_results.csv"
    local report_file="$results_dir/test_report.md"
    
    # 执行测试
    case $OPERATION_TYPE in
        "read")
            test_read_operations | tee -a "$results_file"
            ;;
        "write")
            test_write_operations | tee -a "$results_file"
            ;;
        "mixed")
            test_mixed_operations | tee -a "$results_file"
            ;;
        *)
            log_error "未知的操作类型: $OPERATION_TYPE"
            exit 1
            ;;
    esac
    
    # 执行并发连接测试
    test_concurrent_connections | tee -a "$results_file"
    
    # 生成测试报告
    generate_report "$results_file" "$report_file"
    
    # 清理测试数据
    cleanup_test_data
    
    log_info "========================================"
    log_info "数据库连接池性能测试完成"
    log_info "========================================"
    log_info "测试结果已保存到: $results_dir"
    log_info "========================================"
}

# 执行主流程
main
