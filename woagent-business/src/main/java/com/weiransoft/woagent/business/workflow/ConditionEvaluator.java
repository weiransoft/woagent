package com.weiransoft.woagent.business.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 条件评估器
 * 用于评估工作流中的条件表达式
 * 
 * 支持的表达式类型：
 * - 基本比较操作：==, !=, >, <, >=, <=
 * - 数值比较：支持整数和浮点数比较
 * - 字符串匹配：contains, startsWith, endsWith
 * - 正则匹配：matches（正则表达式匹配）
 * - 逻辑操作：&& (AND), || (OR), ! (NOT)
 * - 括号分组：(expr)
 * - 上下文变量引用：${variable}
 * 
 * 复合条件示例：
 * - "${status} == active && ${count} > 5"
 * - "${name} contains hello || ${name} startsWith test"
 * - "${email} matches .+@.+\\.com && ${age} >= 18"
 * - "!(${status} == inactive || ${deleted} == true)"
 */
public class ConditionEvaluator {

    private static final Logger logger = LoggerFactory.getLogger(ConditionEvaluator.class);

    /**
     * 上下文变量引用模式：${variable}
     */
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

    /**
     * 评估条件表达式
     * 
     * @param condition 条件表达式
     * @param context 执行上下文
     * @return 评估结果
     */
    public boolean evaluate(String condition, Map<String, Object> context) {
        if (condition == null || condition.trim().isEmpty()) {
            return true;
        }

        try {
            /* 替换上下文变量为实际值 */
            String evaluatedCondition = replaceVariables(condition, context);
            logger.debug("条件评估: 原始='{}', 替换后='{}'", condition, evaluatedCondition);
            /* 评估替换后的表达式 */
            return evaluateExpression(evaluatedCondition);
        } catch (Exception e) {
            logger.error("条件评估失败: condition='{}', error='{}'", condition, e.getMessage());
            return false;
        }
    }

    /**
     * 替换上下文变量
     * 将 ${variableName} 替换为上下文中的实际值
     * 支持嵌套对象属性访问：${user.name}
     * 
     * @param condition 包含变量引用的条件表达式
     * @param context 执行上下文
     * @return 替换后的表达式字符串
     */
    private String replaceVariables(String condition, Map<String, Object> context) {
        if (context == null || context.isEmpty()) {
            return condition;
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(condition);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String variableName = matcher.group(1);
            Object value = resolveVariable(variableName, context);
            String replacement = formatValue(value);
            /* 对字符串值加引号保护，避免操作符冲突 */
            if (value instanceof String) {
                replacement = "\"" + replacement.replace("\"", "\\\"") + "\"";
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    /**
     * 解析变量值，支持点号分隔的嵌套属性访问
     * 
     * @param variableName 变量名（支持 user.name 格式）
     * @param context 上下文映射
     * @return 解析后的值
     */
    private Object resolveVariable(String variableName, Map<String, Object> context) {
        String[] parts = variableName.split("\\.");
        Object current = context;

        for (String part : parts) {
            if (current instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) current;
                current = map.get(part);
            } else {
                return null;
            }
            if (current == null) {
                return null;
            }
        }

        return current;
    }

    /**
     * 格式化值为字符串，用于嵌入表达式
     * 
     * @param value 原始值
     * @return 格式化后的字符串
     */
    private String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Number) {
            /* 数值类型保留原始格式，去除尾部零 */
            double d = ((Number) value).doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d)) {
                return String.valueOf((long) d);
            }
            return String.valueOf(d);
        }
        return value.toString();
    }

    /**
     * 评估表达式
     * 使用递归下降解析器评估逻辑和比较表达式
     * 优先级：括号 > NOT > AND > OR
     * 
     * @param expression 待评估的表达式字符串
     * @return 布尔评估结果
     */
    @SuppressWarnings("null")
    private boolean evaluateExpression(String expression) {
        expression = expression.trim();

        if (expression.isEmpty()) {
            return false;
        }

        /* 处理括号分组 - 匹配最外层括号 */
        if (expression.startsWith("(") && findMatchingCloseParen(expression) == expression.length() - 1) {
            return evaluateExpression(expression.substring(1, expression.length() - 1).trim());
        }

        /* 处理逻辑非 (NOT) */
        if (expression.startsWith("!")) {
            return !evaluateExpression(expression.substring(1).trim());
        }

        /* 处理逻辑或 (OR) - 优先级最低 */
        int orIndex = findOperatorIndex(expression, "||");
        if (orIndex != -1) {
            String left = expression.substring(0, orIndex).trim();
            String right = expression.substring(orIndex + 2).trim();
            /* 短路求值：左侧为 true 则直接返回 true */
            boolean leftResult = evaluateExpression(left);
            if (leftResult) {
                return true;
            }
            return evaluateExpression(right);
        }

        /* 处理逻辑与 (AND) */
        int andIndex = findOperatorIndex(expression, "&&");
        if (andIndex != -1) {
            String left = expression.substring(0, andIndex).trim();
            String right = expression.substring(andIndex + 2).trim();
            /* 短路求值：左侧为 false 则直接返回 false */
            boolean leftResult = evaluateExpression(left);
            if (!leftResult) {
                return false;
            }
            return evaluateExpression(right);
        }

        /* 处理字符串匹配操作符：contains, startsWith, endsWith */
        StringMatchResult stringMatch = tryStringMatch(expression);
        if (stringMatch != null) {
            return stringMatch.result;
        }

        /* 处理正则匹配操作符：matches */
        RegexMatchResult regexMatch = tryRegexMatch(expression);
        if (regexMatch != null) {
            return regexMatch.result;
        }

        /* 处理数值/字符串比较操作符：>=, <=, ==, !=, >, < */
        return evaluateComparison(expression);
    }

    /**
     * 查找与第一个左括号匹配的右括号位置
     * 
     * @param expression 表达式（必须以 '(' 开头）
     * @return 匹配的右括号索引，-1 表示未找到
     */
    private int findMatchingCloseParen(String expression) {
        int depth = 0;
        for (int i = 0; i < expression.length(); i++) {
            char ch = expression.charAt(i);
            if (ch == '(') {
                depth++;
            } else if (ch == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * 评估比较表达式
     * 支持数值比较（>, <, >=, <=, ==, !=）和字符串相等比较
     * 
     * @param expression 比较表达式
     * @return 比较结果
     */
    private boolean evaluateComparison(String expression) {
        /* 按操作符长度从长到短尝试匹配，避免 > 匹配到 >= */
        String[] operators = {">=", "<=", "==", "!=", ">", "<"};
        for (String operator : operators) {
            int index = findOperatorIndex(expression, operator);
            if (index != -1) {
                String[] parts = splitAtOperator(expression, operator);
                return compareWithOperator(parts[0], parts[1], operator);
            }
        }

        /* 处理布尔字面量 */
        if (expression.equalsIgnoreCase("true")) {
            return true;
        }
        if (expression.equalsIgnoreCase("false")) {
            return false;
        }

        /* 处理 null */
        if (expression.equals("null")) {
            return false;
        }

        /* 处理数字字面量（非零为 true） */
        try {
            double num = Double.parseDouble(expression);
            return num != 0.0;
        } catch (NumberFormatException e) {
            /* 非数字 */
        }

        /* 处理非空字符串 */
        return !expression.isEmpty();
    }

    /**
     * 使用指定操作符比较两个值
     * 
     * @param leftStr 左操作数字符串
     * @param rightStr 右操作数字符串
     * @param operator 比较操作符
     * @return 比较结果
     */
    private boolean compareWithOperator(String leftStr, String rightStr, String operator) {
        /* 去除字符串引号 */
        leftStr = unquote(leftStr);
        rightStr = unquote(rightStr);

        int cmp = compareValues(leftStr, rightStr);
        switch (operator) {
            case ">":
                return cmp > 0;
            case "<":
                return cmp < 0;
            case ">=":
                return cmp >= 0;
            case "<=":
                return cmp <= 0;
            case "==":
                return cmp == 0;
            case "!=":
                return cmp != 0;
            default:
                logger.warn("未知的比较操作符: {}", operator);
                return false;
        }
    }

    /**
     * 去除字符串两端的引号
     * 
     * @param value 可能带引号的值
     * @return 去除引号后的值
     */
    private String unquote(String value) {
        if (value == null) {
            return "";
        }
        value = value.trim();
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

    /**
     * 尝试执行字符串匹配
     * 支持的匹配类型：contains, startsWith, endsWith
     * 格式：leftValue <op> rightValue
     * 
     * @param expression 可能包含字符串匹配的表达式
     * @return 匹配结果，如果不匹配任何字符串操作符则返回 null
     */
    private StringMatchResult tryStringMatch(String expression) {
        /* 按关键词长度从长到短匹配 */
        String[] stringOps = {"startsWith", "endsWith", "contains"};
        for (String op : stringOps) {
            int index = findStringOperatorIndex(expression, op);
            if (index != -1) {
                String left = expression.substring(0, index).trim();
                String right = expression.substring(index + op.length()).trim();
                left = unquote(left);
                right = unquote(right);

                boolean result;
                switch (op) {
                    case "contains":
                        result = left.contains(right);
                        break;
                    case "startsWith":
                        result = left.startsWith(right);
                        break;
                    case "endsWith":
                        result = left.endsWith(right);
                        break;
                    default:
                        return null;
                }
                logger.debug("字符串匹配: '{}' {} '{}' = {}", left, op, right, result);
                return new StringMatchResult(result);
            }
        }
        /* 兼容旧版格式：使用函数名(值, 模式) */
        StringMatchResult funcResult = tryStringMatchFunction(expression);
        if (funcResult != null) {
            return funcResult;
        }
        return null;
    }

    /**
     * 尝试使用函数式格式进行字符串匹配
     * 格式：contains(value, pattern), startsWith(value, pattern), endsWith(value, pattern)
     * 
     * @param expression 表达式
     * @return 匹配结果
     */
    private StringMatchResult tryStringMatchFunction(String expression) {
        Pattern funcPattern = Pattern.compile(
                "^(contains|startsWith|endsWith)\\s*\\(\\s*(.+?)\\s*,\\s*(.+?)\\s*\\)$",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = funcPattern.matcher(expression);
        if (matcher.matches()) {
            String funcName = matcher.group(1).toLowerCase();
            String value = unquote(matcher.group(2).trim());
            String pattern = unquote(matcher.group(3).trim());

            boolean result;
            switch (funcName) {
                case "contains":
                    result = value.contains(pattern);
                    break;
                case "startswith":
                    result = value.startsWith(pattern);
                    break;
                case "endswith":
                    result = value.endsWith(pattern);
                    break;
                default:
                    return null;
            }
            logger.debug("字符串匹配(函数式): {}('{}', '{}') = {}", funcName, value, pattern, result);
            return new StringMatchResult(result);
        }
        return null;
    }

    /**
     * 尝试正则匹配表达式
     * 格式：leftValue matches regexPattern
     * 也支持：matches(value, regex) 函数格式
     * 
     * @param expression 表达式
     * @return 正则匹配结果，null 表示不是正则匹配表达式
     */
    private RegexMatchResult tryRegexMatch(String expression) {
        /* 格式1：value matches pattern */
        int matchIndex = findStringOperatorIndex(expression, "matches");
        if (matchIndex == -1) {
            /* 也尝试 =~ 作为正则匹配的简写 */
            matchIndex = findOperatorIndex(expression, "=~");
        }
        if (matchIndex != -1) {
            String operator = expression.contains("=~") ? "=~" : "matches";
            int opLen = operator.length();
            String left = expression.substring(0, matchIndex).trim();
            String right = expression.substring(matchIndex + opLen).trim();
            left = unquote(left);
            right = unquote(right);

            try {
                Pattern regex = Pattern.compile(right);
                boolean result = regex.matcher(left).find();
                logger.debug("正则匹配: '{}' matches '{}' = {}", left, right, result);
                return new RegexMatchResult(result);
            } catch (PatternSyntaxException e) {
                logger.warn("正则表达式语法错误: pattern='{}', error='{}'", right, e.getMessage());
                return new RegexMatchResult(false);
            }
        }

        /* 格式2：matches(value, pattern) 函数式 */
        Pattern funcPattern = Pattern.compile(
                "^matches\\s*\\(\\s*(.+?)\\s*,\\s*(.+?)\\s*\\)$",
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = funcPattern.matcher(expression);
        if (matcher.matches()) {
            String value = unquote(matcher.group(1).trim());
            String regexPattern = unquote(matcher.group(2).trim());

            try {
                Pattern regex = Pattern.compile(regexPattern);
                boolean result = regex.matcher(value).find();
                logger.debug("正则匹配(函数式): matches('{}', '{}') = {}", value, regexPattern, result);
                return new RegexMatchResult(result);
            } catch (PatternSyntaxException e) {
                logger.warn("正则表达式语法错误: pattern='{}', error='{}'", regexPattern, e.getMessage());
                return new RegexMatchResult(false);
            }
        }

        return null;
    }

    /**
     * 查找字符串操作符在表达式中的位置
     * 字符串操作符前后必须有空格或边界
     * 
     * @param expression 表达式
     * @param operator 字符串操作符
     * @return 操作符起始位置，-1 表示未找到
     */
    private int findStringOperatorIndex(String expression, String operator) {
        int index = 0;
        while (index < expression.length()) {
            int found = expression.indexOf(operator, index);
            if (found == -1) {
                return -1;
            }
            /* 检查前后是否为词边界 */
            boolean beforeOk = found == 0 || Character.isWhitespace(expression.charAt(found - 1));
            int afterPos = found + operator.length();
            boolean afterOk = afterPos >= expression.length() || Character.isWhitespace(expression.charAt(afterPos));

            if (beforeOk && afterOk) {
                /* 确保不在括号内 */
                if (!isInsideBrackets(expression, found)) {
                    return found;
                }
            }
            index = found + 1;
        }
        return -1;
    }

    /**
     * 检查指定位置是否在括号内部
     * 
     * @param expression 表达式
     * @param position 位置
     * @return 是否在括号内
     */
    private boolean isInsideBrackets(String expression, int position) {
        int depth = 0;
        for (int i = 0; i < position; i++) {
            char ch = expression.charAt(i);
            if (ch == '(') {
                depth++;
            } else if (ch == ')') {
                depth--;
            }
        }
        return depth > 0;
    }

    /**
     * 查找操作符在表达式中的位置，考虑括号优先级
     * 仅在括号深度为0处匹配操作符
     * 
     * @param expression 表达式
     * @param operator 操作符
     * @return 操作符位置，-1表示未找到
     */
    private int findOperatorIndex(String expression, String operator) {
        int bracketCount = 0;
        for (int i = 0; i <= expression.length() - operator.length(); i++) {
            char ch = expression.charAt(i);
            if (ch == '(') {
                bracketCount++;
            } else if (ch == ')') {
                bracketCount--;
            } else if (bracketCount == 0 && expression.substring(i, i + operator.length()).equals(operator)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 在操作符处分割表达式
     * 
     * @param expression 表达式
     * @param operator 操作符
     * @return 分割后的两部分（左值和右值）
     */
    private String[] splitAtOperator(String expression, String operator) {
        int index = findOperatorIndex(expression, operator);
        if (index == -1) {
            throw new IllegalArgumentException("操作符未找到: " + operator + " in '" + expression + "'");
        }
        String left = expression.substring(0, index).trim();
        String right = expression.substring(index + operator.length()).trim();
        return new String[]{left, right};
    }

    /**
     * 比较两个值
     * 优先进行数值比较，失败后回退到字符串比较
     * 
     * @param leftStr 左值字符串
     * @param rightStr 右值字符串
     * @return 比较结果：-1（小于）, 0（等于）, 1（大于）
     */
    private int compareValues(String leftStr, String rightStr) {
        /* 尝试作为数值比较 */
        try {
            double left = Double.parseDouble(leftStr);
            double right = Double.parseDouble(rightStr);
            return Double.compare(left, right);
        } catch (NumberFormatException e) {
            /* 数值解析失败，进行字符串比较 */
        }

        /* 布尔值比较 */
        if ("true".equalsIgnoreCase(leftStr) && "true".equalsIgnoreCase(rightStr)) {
            return 0;
        }
        if ("false".equalsIgnoreCase(leftStr) && "false".equalsIgnoreCase(rightStr)) {
            return 0;
        }
        if ("true".equalsIgnoreCase(leftStr)) {
            return 1;
        }
        if ("true".equalsIgnoreCase(rightStr)) {
            return -1;
        }

        /* null 比较 */
        if ("null".equals(leftStr) && "null".equals(rightStr)) {
            return 0;
        }
        if ("null".equals(leftStr)) {
            return -1;
        }
        if ("null".equals(rightStr)) {
            return 1;
        }

        /* 默认字符串比较 */
        return leftStr.compareTo(rightStr);
    }

    /**
     * 字符串匹配结果
     */
    private static class StringMatchResult {
        final boolean result;

        StringMatchResult(boolean result) {
            this.result = result;
        }
    }

    /**
     * 正则匹配结果
     */
    private static class RegexMatchResult {
        final boolean result;

        RegexMatchResult(boolean result) {
            this.result = result;
        }
    }
}
