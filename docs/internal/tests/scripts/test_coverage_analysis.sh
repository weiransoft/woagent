#!/bin/bash

# 测试覆盖情况分析脚本
# 分析测试代码与实现代码的覆盖情况

echo "========================================"
echo "测试覆盖情况分析"
echo "========================================"
echo ""

# 获取测试文件列表
TEST_FILES=$(find /Users/wangwei/claw/WoAgent/WoAgent-core/src/test/java/com/WoAgent/core -name "*Test.java" -type f | sort)
IMPLEMENTATION_DIR="/Users/wangwei/claw/WoAgent/WoAgent-core/src/main/java/com/WoAgent/core"

echo "测试文件数量: $(echo "$TEST_FILES" | wc -l)"
echo ""

# 创建分析报告
REPORT_FILE="/Users/wangwei/claw/WoAgent/tests/test_coverage_analysis.md"
echo "# 测试覆盖情况分析报告" > "$REPORT_FILE"
echo "" >> "$REPORT_FILE"
echo "生成时间: $(date '+%Y-%m-%d %H:%M:%S')" >> "$REPORT_FILE"
echo "" >> "$REPORT_FILE"

echo "## 测试文件清单" >> "$REPORT_FILE"
echo "" >> "$REPORT_FILE"
echo "| 测试文件 | 对应实现 | 测试状态 | 备注 |" >> "$REPORT_FILE"
echo "|---------|---------|---------|------|" >> "$REPORT_FILE"

# 统计信息
TOTAL_TESTS=0
COVERED_CLASSES=0
UNCOVERED_CLASSES=0
PARTIALLY_COVERED_CLASSES=0

# 遍历测试文件
while IFS= read -r test_file; do
    # 提取测试类名
    test_class=$(basename "$test_file" .java)
    
    # 提取对应的实现类名（去掉Test后缀）
    if [[ "$test_class" == *Test ]]; then
        impl_class="${test_class%Test}"
    else
        impl_class="$test_class"
    fi
    
    # 查找对应的实现文件
    impl_file=$(find "$IMPLEMENTATION_DIR" -name "${impl_class}.java" -type f 2>/dev/null | head -1)
    
    if [ -n "$impl_file" ]; then
        echo "| [$test_class]($test_file) | [$impl_class]($impl_file) | 待分析 | |" >> "$REPORT_FILE"
        ((COVERED_CLASSES++))
    else
        echo "| [$test_class]($test_file) | 未找到 | 待分析 | 可能是集成测试或辅助测试 |" >> "$REPORT_FILE"
        ((UNCOVERED_CLASSES++))
    fi
    
    ((TOTAL_TESTS++))
done <<< "$TEST_FILES"

echo "" >> "$REPORT_FILE"
echo "## 统计摘要" >> "$REPORT_FILE"
echo "" >> "$REPORT_FILE"
echo "- 测试文件总数: $TOTAL_TESTS" >> "$REPORT_FILE"
echo "- 已覆盖的类: $COVERED_CLASSES" >> "$REPORT_FILE"
echo "- 未覆盖的类: $UNCOVERED_CLASSES" >> "$REPORT_FILE"
echo "- 部分覆盖的类: $PARTIALLY_COVERED_CLASSES" >> "$REPORT_FILE"
echo ""

echo "分析完成！报告已保存到: $REPORT_FILE"
