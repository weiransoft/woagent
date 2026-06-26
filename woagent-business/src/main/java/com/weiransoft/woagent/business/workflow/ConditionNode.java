package com.weiransoft.woagent.business.workflow;

import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * 条件分支节点
 * 根据条件表达式决定执行哪个分支
 * 
 * 功能特性：
 * - 支持多条件分支
 * - 支持 else 默认分支
 * - 支持条件表达式求值
 * - 支持上下文变量引用
 */
public class ConditionNode extends WorkflowNode {

    /**
     * 条件分支定义
     */
    private final Map<String, Predicate<Map<String, Object>>> branches;

    /**
     * 默认分支节点 ID
     */
    private String defaultBranchId;

    /**
     * 条件求值器
     */
    private final ConditionEvaluator evaluator;

    /**
     * 构造方法
     * 
     * @param nodeId 节点 ID
     * @param name 节点名称
     */
    public ConditionNode(String nodeId, String name) {
        super(nodeId, name, "condition");
        this.branches = new java.util.concurrent.ConcurrentHashMap<>();
        this.evaluator = new ConditionEvaluator();
    }

    /**
     * 添加条件分支
     * 
     * @param branchId 分支 ID
     * @param condition 条件表达式
     * @return 当前节点（支持链式调用）
     */
    public ConditionNode addBranch(String branchId, String condition) {
        branches.put(branchId, context -> evaluator.evaluate(condition, context));
        return this;
    }

    /**
     * 添加条件分支（使用 Predicate）
     * 
     * @param branchId 分支 ID
     * @param predicate 条件谓词
     * @return 当前节点（支持链式调用）
     */
    public ConditionNode addBranch(String branchId, Predicate<Map<String, Object>> predicate) {
        branches.put(branchId, predicate);
        return this;
    }

    /**
     * 设置默认分支
     * 
     * @param branchId 分支 ID
     * @return 当前节点（支持链式调用）
     */
    public ConditionNode setDefaultBranch(String branchId) {
        this.defaultBranchId = branchId;
        return this;
    }

    /**
     * 执行条件判断
     * 
     * @param context 执行上下文
     * @return 匹配的分支 ID，如果没有匹配返回默认分支 ID
     */
    @Override
    public Object execute(Map<String, Object> context) {
        // 遍历所有分支条件
        for (Map.Entry<String, Predicate<Map<String, Object>>> entry : branches.entrySet()) {
            if (entry.getValue().test(context)) {
                // 记录匹配结果
                context.put("_conditionResult", entry.getKey());
                context.put("_conditionMatched", true);
                return entry.getKey();
            }
        }

        // 没有匹配，返回默认分支
        if (defaultBranchId != null) {
            context.put("_conditionResult", defaultBranchId);
            context.put("_conditionMatched", false);
            return defaultBranchId;
        }

        // 没有默认分支
        context.put("_conditionResult", null);
        context.put("_conditionMatched", false);
        return null;
    }

    /**
     * 获取所有分支
     * 
     * @return 分支映射
     */
    public Map<String, Predicate<Map<String, Object>>> getBranches() {
        return branches;
    }

    /**
     * 获取默认分支 ID
     * 
     * @return 默认分支 ID
     */
    public String getDefaultBranchId() {
        return defaultBranchId;
    }

    /**
     * 条件求值器
     * 支持简单的条件表达式求值
     */
    public static class ConditionEvaluator {

        /**
         * 求值条件表达式
         * 
         * @param condition 条件表达式
         * @param context 上下文
         * @return 求值结果
         */
        public boolean evaluate(String condition, Map<String, Object> context) {
            if (condition == null || condition.isEmpty()) {
                return false;
            }

            // 处理比较表达式
            if (condition.contains("==")) {
                return evaluateEquality(condition, context);
            }
            if (condition.contains("!=")) {
                return evaluateInequality(condition, context);
            }
            if (condition.contains(">=")) {
                return evaluateGreaterThanOrEqual(condition, context);
            }
            if (condition.contains("<=")) {
                return evaluateLessThanOrEqual(condition, context);
            }
            if (condition.contains(">")) {
                return evaluateGreaterThan(condition, context);
            }
            if (condition.contains("<")) {
                return evaluateLessThan(condition, context);
            }

            // 处理布尔表达式
            if (condition.equals("true")) {
                return true;
            }
            if (condition.equals("false")) {
                return false;
            }

            // 处理上下文变量
            Object value = resolveVariable(condition, context);
            if (value instanceof Boolean) {
                return (Boolean) value;
            }

            return value != null;
        }

        /**
         * 求值相等条件
         */
        private boolean evaluateEquality(String condition, Map<String, Object> context) {
            String[] parts = condition.split("==");
            if (parts.length != 2) {
                return false;
            }
            Object left = resolveValue(parts[0].trim(), context);
            Object right = resolveValue(parts[1].trim(), context);
            return Objects.equals(left, right);
        }

        /**
         * 求值不等条件
         */
        private boolean evaluateInequality(String condition, Map<String, Object> context) {
            String[] parts = condition.split("!=");
            if (parts.length != 2) {
                return false;
            }
            Object left = resolveValue(parts[0].trim(), context);
            Object right = resolveValue(parts[1].trim(), context);
            return !Objects.equals(left, right);
        }

        /**
         * 求值大于等于条件
         */
        private boolean evaluateGreaterThanOrEqual(String condition, Map<String, Object> context) {
            String[] parts = condition.split(">=");
            if (parts.length != 2) {
                return false;
            }
            return compareNumbers(parts[0].trim(), parts[1].trim(), context) >= 0;
        }

        /**
         * 求值小于等于条件
         */
        private boolean evaluateLessThanOrEqual(String condition, Map<String, Object> context) {
            String[] parts = condition.split("<=");
            if (parts.length != 2) {
                return false;
            }
            return compareNumbers(parts[0].trim(), parts[1].trim(), context) <= 0;
        }

        /**
         * 求值大于条件
         */
        private boolean evaluateGreaterThan(String condition, Map<String, Object> context) {
            String[] parts = condition.split(">");
            if (parts.length != 2) {
                return false;
            }
            return compareNumbers(parts[0].trim(), parts[1].trim(), context) > 0;
        }

        /**
         * 求值小于条件
         */
        private boolean evaluateLessThan(String condition, Map<String, Object> context) {
            String[] parts = condition.split("<");
            if (parts.length != 2) {
                return false;
            }
            return compareNumbers(parts[0].trim(), parts[1].trim(), context) < 0;
        }

        /**
         * 解析值
         */
        private Object resolveValue(String expr, Map<String, Object> context) {
            // 移除引号
            if ((expr.startsWith("\"") && expr.endsWith("\"")) ||
                (expr.startsWith("'") && expr.endsWith("'"))) {
                return expr.substring(1, expr.length() - 1);
            }

            // 尝试解析数字
            try {
                if (expr.contains(".")) {
                    return Double.parseDouble(expr);
                }
                return Long.parseLong(expr);
            } catch (NumberFormatException e) {
                // 不是数字
            }

            // 解析布尔值
            if (expr.equals("true")) {
                return true;
            }
            if (expr.equals("false")) {
                return false;
            }

            // 解析 null
            if (expr.equals("null")) {
                return null;
            }

            // 解析上下文变量
            return resolveVariable(expr, context);
        }

        /**
         * 解析变量
         */
        private Object resolveVariable(String name, Map<String, Object> context) {
            if (name.startsWith("${") && name.endsWith("}")) {
                name = name.substring(2, name.length() - 1);
            }
            return context.get(name);
        }

        /**
         * 比较数字
         */
        private int compareNumbers(String left, String right, Map<String, Object> context) {
            Object leftVal = resolveValue(left, context);
            Object rightVal = resolveValue(right, context);

            double leftNum = toNumber(leftVal);
            double rightNum = toNumber(rightVal);

            return Double.compare(leftNum, rightNum);
        }

        /**
         * 转换为数字
         */
        private double toNumber(Object value) {
            if (value instanceof Number) {
                return ((Number) value).doubleValue();
            }
            try {
                return Double.parseDouble(value.toString());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
    }
}
