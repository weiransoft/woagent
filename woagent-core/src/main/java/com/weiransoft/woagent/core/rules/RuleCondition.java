package com.weiransoft.woagent.core.rules;

import java.util.List;

/**
 * 规则条件
 * 定义规则的条件逻辑
 */
public class RuleCondition {

    /**
     * 条件ID
     */
    private String conditionId;

    /**
     * 条件类型：KNOWLEDGE_QUERY, EXPERIENCE_QUERY, DATA_COMPARISON, LOGICAL_OPERATOR
     */
    private ConditionType conditionType;

    /**
     * 操作符：EQUALS, NOT_EQUALS, GREATER_THAN, LESS_THAN, CONTAINS, NOT_CONTAINS, AND, OR, NOT
     */
    private Operator operator;

    /**
     * 字段名
     */
    private String field;

    /**
     * 比较值
     */
    private Object value;

    /**
     * 知识库查询（如果条件类型是 KNOWLEDGE_QUERY）
     */
    private String knowledgeQuery;

    /**
     * 经验查询（如果条件类型是 EXPERIENCE_QUERY）
     */
    private String experienceQuery;

    /**
     * 阈值（用于数值比较）
     */
    private Double threshold;

    /**
     * 是否取反
     */
    private boolean negate = false;

    /**
     * 子条件列表（用于逻辑操作符）
     */
    private List<RuleCondition> subConditions;

    /**
     * 条件类型枚举
     */
    public enum ConditionType {
        /**
         * 知识库查询
         */
        KNOWLEDGE_QUERY("知识库查询"),

        /**
         * 经验查询
         */
        EXPERIENCE_QUERY("经验查询"),

        /**
         * 数据比较
         */
        DATA_COMPARISON("数据比较"),

        /**
         * 逻辑操作符
         */
        LOGICAL_OPERATOR("逻辑操作符");

        private final String displayName;

        ConditionType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 操作符枚举
     */
    public enum Operator {
        /**
         * 等于
         */
        EQUALS("等于"),

        /**
         * 不等于
         */
        NOT_EQUALS("不等于"),

        /**
         * 大于
         */
        GREATER_THAN("大于"),

        /**
         * 小于
         */
        LESS_THAN("小于"),

        /**
         * 包含
         */
        CONTAINS("包含"),

        /**
         * 不包含
         */
        NOT_CONTAINS("不包含"),

        /**
         * 逻辑与
         */
        AND("逻辑与"),

        /**
         * 逻辑或
         */
        OR("逻辑或"),

        /**
         * 逻辑非
         */
        NOT("逻辑非");

        private final String displayName;

        Operator(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    // Getters and Setters
    public String getConditionId() {
        return conditionId;
    }

    public void setConditionId(String conditionId) {
        this.conditionId = conditionId;
    }

    public ConditionType getConditionType() {
        return conditionType;
    }

    public void setConditionType(ConditionType conditionType) {
        this.conditionType = conditionType;
    }

    public Operator getOperator() {
        return operator;
    }

    public void setOperator(Operator operator) {
        this.operator = operator;
    }

    public String getField() {
        return field;
    }

    public void setField(String field) {
        this.field = field;
    }

    public Object getValue() {
        return value;
    }

    public void setValue(Object value) {
        this.value = value;
    }

    public String getKnowledgeQuery() {
        return knowledgeQuery;
    }

    public void setKnowledgeQuery(String knowledgeQuery) {
        this.knowledgeQuery = knowledgeQuery;
    }

    public String getExperienceQuery() {
        return experienceQuery;
    }

    public void setExperienceQuery(String experienceQuery) {
        this.experienceQuery = experienceQuery;
    }

    public Double getThreshold() {
        return threshold;
    }

    public void setThreshold(Double threshold) {
        this.threshold = threshold;
    }

    public boolean getNegate() {
        return negate;
    }

    public void setNegate(boolean negate) {
        this.negate = negate;
    }

    public List<RuleCondition> getSubConditions() {
        return subConditions;
    }

    public void setSubConditions(List<RuleCondition> subConditions) {
        this.subConditions = subConditions;
    }
}
