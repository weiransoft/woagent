package com.weiransoft.woagent.core.rules;

import java.util.Map;

/**
 * 规则动作
 * 定义规则的动作逻辑
 */
public class RuleAction {

    /**
     * 动作ID
     */
    private String actionId;

    /**
     * 动作类型：NOTIFY, APPROVE, REJECT, TRANSFORM, STORE, DELETE, UPDATE, EXECUTE_TOOL, CALL_API
     */
    private ActionType actionType;

    /**
     * 目标对象
     */
    private String target;

    /**
     * 动作参数（JSON格式）
     */
    private Map<String, Object> parameters;

    /**
     * 动作优先级
     */
    private int priority = 0;

    /**
     * 是否异步执行
     */
    private boolean async = false;

    /**
     * 重试次数
     */
    private int retryCount = 0;

    /**
     * 超时时间（毫秒）
     */
    private long timeout = 30000;

    /**
     * 动作类型枚举
     */
    public enum ActionType {
        /**
         * 通知
         */
        NOTIFY("通知"),

        /**
         * 批准
         */
        APPROVE("批准"),

        /**
         * 拒绝
         */
        REJECT("拒绝"),

        /**
         * 转换
         */
        TRANSFORM("转换"),

        /**
         * 存储
         */
        STORE("存储"),

        /**
         * 删除
         */
        DELETE("删除"),

        /**
         * 更新
         */
        UPDATE("更新"),

        /**
         * 执行工具
         */
        EXECUTE_TOOL("执行工具"),

        /**
         * 调用API
         */
        CALL_API("调用API");

        private final String displayName;

        ActionType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    // Getters and Setters
    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public void setActionType(ActionType actionType) {
        this.actionType = actionType;
    }

    public String getTarget() {
        return target;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public boolean isAsync() {
        return async;
    }

    public void setAsync(boolean async) {
        this.async = async;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public long getTimeout() {
        return timeout;
    }

    public void setTimeout(long timeout) {
        this.timeout = timeout;
    }
}
