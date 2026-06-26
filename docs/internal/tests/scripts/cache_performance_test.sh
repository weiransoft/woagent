#!/bin/bash

# 缓存性能测试脚本
# 测试缓存系统在高并发情况下的性能表现

set -e

# 配置参数
CACHE_TYPE=${CACHE_TYPE:-"caffeine"} # caffeine, redis
REDIS_HOST=${REDIS_HOST:-"localhost"}
REDIS_PORT=${REDIS_PORT:-"6379"}
CONCURRENT_OPERATIONS=${CONCURRENT_OPERATIONS:-100}
TOTAL_OPERATIONS=${TOTAL_OPERATIONS:-10000}
OPERATION_TYPE=${OPERATION_TYPE:-"read"} # read, write, mixed
DATA_SIZE=${DATA_SIZE:-"1024"} # 数据大小（字节）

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
    
    if ! command -v redis-cli &> /dev/null; then
        log_warn "redis-cli 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install redis"
        log_info "  Ubuntu/Debian: sudo apt-get install redis-tools"
        log_info "  CentOS/RHEL: sudo yum install redis"
    fi
    
    if ! command -v bc &> /dev/null; then
        log_error "bc 未安装"
        log_info "请使用以下命令安装："
        log_info "  macOS: brew install bc"
        log_info "  Ubuntu/Debian: sudo apt-get install bc"
        log_info "  CentOS/RHEL: sudo yum install bc"
        exit 1
    fi
    
    if ! command -v python3 &> /dev/null; then
        log_error "python3 未安装"
        exit 1
    fi
    
    log_info "依赖检查完成"
}

# 测试 Redis 连接
test_redis_connection() {
    log_info "测试 Redis 连接..."
    
    redis-cli -h $REDIS_HOST -p $REDIS_PORT PING > /dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        log_info "Redis 连接成功"
        return 0
    else
        log_error "Redis 连接失败"
        exit 1
    fi
}

# 生成测试数据
generate_test_data() {
    local size=$1
    python3 -c "import sys; print('x' * $size)"
}

# 执行读操作测试
test_read_operations() {
    log_info "执行读操作测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    
    # 预填充缓存
    log_info "预填充缓存..."
    for i in $(seq 1 1000); do
        local data=$(generate_test_data $DATA_SIZE)
        redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "key:$i" "$data" > /dev/null 2>&1
    done
    
    # 执行读操作
    for i in $(seq 1 $TOTAL_OPERATIONS); do
        local key=$((i % 1000 + 1))
        redis-cli -h $REDIS_HOST -p $REDIS_PORT GET "key:$key" > /dev/null 2>&1
        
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
        local data=$(generate_test_data $DATA_SIZE)
        redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "key:$i" "$data" > /dev/null 2>&1
        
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
            local key=$((i % 1000 + 1))
            redis-cli -h $REDIS_HOST -p $REDIS_PORT GET "key:$key" > /dev/null 2>&1
            read_count=$((read_count + 1))
        else
            # 写操作
            local data=$(generate_test_data $DATA_SIZE)
            redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "key:$i" "$data" > /dev/null 2>&1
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

# 执行并发操作测试
test_concurrent_operations() {
    log_info "执行并发操作测试..."
    
    local start_time=$(date +%s.%N)
    local success_count=0
    local error_count=0
    
    # 使用后台进程模拟并发操作
    for i in $(seq 1 $CONCURRENT_OPERATIONS); do
        (
            local data=$(generate_test_data $DATA_SIZE)
            redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "concurrent:$i" "$data" > /dev/null 2>&1
            if [ $? -eq 0 ]; then
                echo "success" > /tmp/cache_test_$i.tmp
            else
                echo "error" > /tmp/cache_test_$i.tmp
            fi
        ) &
    done
    
    # 等待所有后台进程完成
    wait
    
    # 统计结果
    for i in $(seq 1 $CONCURRENT_OPERATIONS); do
        if [ -f "/tmp/cache_test_$i.tmp" ]; then
            local result=$(cat /tmp/cache_test_$i.tmp)
            if [ "$result" = "success" ]; then
                success_count=$((success_count + 1))
            else
                error_count=$((error_count + 1))
            fi
            rm -f /tmp/cache_test_$i.tmp
        fi
    done
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    local ops_per_sec=$(echo "scale=2; $CONCURRENT_OPERATIONS / $duration" | bc)
    
    log_info "并发操作测试完成"
    log_info "  成功: $success_count"
    log_info "  失败: $error_count"
    log_info "  耗时: ${duration}s"
    log_info "  并发数: $CONCURRENT_OPERATIONS"
    log_info "  吞吐量: ${ops_per_sec} ops/sec"
    
    echo "$success_count,$error_count,$duration,$ops_per_sec,$CONCURRENT_OPERATIONS"
}

# 测试缓存命中率
test_cache_hit_rate() {
    log_info "测试缓存命中率..."
    
    local total_operations=10000
    local hit_count=0
    local miss_count=0
    
    # 预填充缓存
    log_info "预填充缓存..."
    for i in $(seq 1 1000); do
        local data=$(generate_test_data $DATA_SIZE)
        redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "hit_test:$i" "$data" > /dev/null 2>&1
    done
    
    # 执行测试
    for i in $(seq 1 $total_operations); do
        local key=$((i % 1000 + 1))
        redis-cli -h $REDIS_HOST -p $REDIS_PORT GET "hit_test:$key" > /dev/null 2>&1
        
        if [ $? -eq 0 ]; then
            hit_count=$((hit_count + 1))
        else
            miss_count=$((miss_count + 1))
        fi
    done
    
    local hit_rate=$(echo "scale=4; $hit_count / $total_operations * 100" | bc)
    
    log_info "缓存命中率测试完成"
    log_info "  总操作数: $total_operations"
    log_info "  命中次数: $hit_count"
    log_info "  未命中次数: $miss_count"
    log_info "  命中率: ${hit_rate}%"
    
    echo "$total_operations,$hit_count,$miss_count,$hit_rate"
}

# 测试缓存过期
test_cache_expiration() {
    log_info "测试缓存过期..."
    
    local start_time=$(date +%s.%N)
    
    # 设置带过期时间的键
    redis-cli -h $REDIS_HOST -p $REDIS_PORT SET "expire_test" "test_value" EX 2 > /dev/null 2>&1
    
    # 立即读取
    local value1=$(redis-cli -h $REDIS_HOST -p $REDIS_PORT GET "expire_test" 2>/dev/null)
    
    # 等待过期
    sleep 3
    
    # 再次读取
    local value2=$(redis-cli -h $REDIS_HOST -p $REDIS_PORT GET "expire_test" 2>/dev/null)
    
    local end_time=$(date +%s.%N)
    local duration=$(echo "$end_time - $start_time" | bc)
    
    log_info "缓存过期测试完成"
    log_info "  初始值: $value1"
    log_info "  过期后值: $value2"
    log_info "  耗时: ${duration}s"
    
    if [ "$value1" = "test_value" ] && [ -z "$value2" ]; then
        log_info "  结果: 通过"
        echo "success,$duration"
    else
        log_error "  结果: 失败"
        echo "failure,$duration"
    fi
}

# 清理测试数据
cleanup_test_data() {
    log_info "清理测试数据..."
    
    # 清理 Redis 测试数据
    redis-cli -h $REDIS_HOST -p $REDIS_PORT --scan --pattern "key:*" | xargs -r redis-cli -h $REDIS_HOST -p $REDIS_PORT DEL > /dev/null 2>&1
    redis-cli -h $REDIS_HOST -p $REDIS_PORT --scan --pattern "concurrent:*" | xargs -r redis-cli -h $REDIS_HOST -p $REDIS_PORT DEL > /dev/null 2>&1
    redis-cli -h $REDIS_HOST -p $REDIS_PORT --scan --pattern "hit_test:*" | xargs -r redis-cli -h $REDIS_HOST -p $REDIS_PORT DEL > /dev/null 2>&1
    redis-cli -h $REDIS_HOST -p $REDIS_PORT DEL "expire_test" > /dev/null 2>&1
    
    log_info "测试数据清理完成"
}

# 生成测试报告
generate_report() {
    local results_file=$1
    local report_file=$2
    
    log_info "生成测试报告..."
    
    cat > "$report_file" << EOF
# 缓存性能测试报告

## 测试配置

- 缓存类型: $CACHE_TYPE
- Redis 主机: $REDIS_HOST:$REDIS_PORT
- 并发操作数: $CONCURRENT_OPERATIONS
- 总操作数: $TOTAL_OPERATIONS
- 操作类型: $OPERATION_TYPE
- 数据大小: ${DATA_SIZE}B

## 测试结果

EOF
    
    cat "$results_file" >> "$report_file"
    
    log_info "测试报告已生成: $report_file"
}

# 主测试流程
main() {
    log_info "========================================"
    log_info "缓存性能测试"
    log_info "========================================"
    log_info "缓存类型: $CACHE_TYPE"
    log_info "Redis 主机: $REDIS_HOST:$REDIS_PORT"
    log_info "并发操作数: $CONCURRENT_OPERATIONS"
    log_info "总操作数: $TOTAL_OPERATIONS"
    log_info "操作类型: $OPERATION_TYPE"
    log_info "数据大小: ${DATA_SIZE}B"
    log_info "========================================"
    echo ""
    
    # 检查依赖
    check_dependencies
    
    # 测试 Redis 连接
    test_redis_connection
    
    # 测试结果目录
    local results_dir="./test-results/cache-performance"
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
    
    # 执行并发操作测试
    test_concurrent_operations | tee -a "$results_file"
    
    # 测试缓存命中率
    test_cache_hit_rate | tee -a "$results_file"
    
    # 测试缓存过期
    test_cache_expiration | tee -a "$results_file"
    
    # 生成测试报告
    generate_report "$results_file" "$report_file"
    
    # 清理测试数据
    cleanup_test_data
    
    log_info "========================================"
    log_info "缓存性能测试完成"
    log_info "========================================"
    log_info "测试结果已保存到: $results_dir"
    log_info "========================================"
}

# 执行主流程
main
