package com.weiransoft.woagent.core.evolution;

/**
 * Agent代码组件接口
 *
 * 定义Agent可变异代码组件的抽象。
 * 所有可变异组件（Prompt、Tool、Strategy、Workflow）都实现此接口。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public interface AgentCodeComponent {

    /**
     * 获取组件ID
     *
     * @return 组件唯一标识符
     */
    String getComponentId();

    /**
     * 获取组件类型
     *
     * @return 组件类型枚举
     */
    ComponentType getComponentType();

    /**
     * 获取组件内容
     *
     * 返回组件的原始内容，用于变异操作。
     *
     * @return 组件内容字符串
     */
    String getContent();

    /**
     * 设置组件内容
     *
     * @param content 新的组件内容
     */
    void setContent(String content);

    /**
     * 获取组件版本
     *
     * @return 版本标识符
     */
    String getVersion();

    /**
     * 获取组件描述
     *
     * @return 组件功能描述
     */
    String getDescription();

    /**
     * 设置组件描述
     *
     * @param description 组件功能描述
     */
    void setDescription(String description);

    /**
     * 深拷贝组件
     *
     * 创建一个组件的深拷贝，用于生成变体。
     *
     * @return 组件副本
     */
    AgentCodeComponent deepCopy();

    /**
     * 组件类型枚举
     */
    enum ComponentType {
        /**
         * 提示词组件
         */
        PROMPT("提示词组件", "Agent的指令和行为模式定义"),

        /**
         * 工具组件
         */
        TOOL("工具组件", "Agent可使用的工具定义"),

        /**
         * 策略组件
         */
        STRATEGY("策略组件", "问题解决策略定义"),

        /**
         * 工作流组件
         */
        WORKFLOW("工作流组件", "任务执行流程定义");

        private final String displayName;
        private final String description;

        ComponentType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }
}
