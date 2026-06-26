package com.weiransoft.woagent.core.prompt;

/**
 * 任务类型枚举
 * 根据任务特征自动分类，采用不同的 Prompt 策略
 */
public enum TaskType {
    
    /**
     * 快速查询
     * 特点：短问题，无需工具
     * 压缩级别：Aggressive（激进压缩）
     */
    QUICK("快速查询", "短问题，无需工具", CompressionLevel.AGGRESSIVE),
    
    /**
     * 简单操作
     * 特点：单工具调用
     * 压缩级别：Aggressive（激进压缩）
     */
    SIMPLE("简单操作", "单工具调用", CompressionLevel.AGGRESSIVE),
    
    /**
     * 标准任务
     * 特点：需要中等上下文
     * 压缩级别：Moderate（适度压缩）
     */
    STANDARD("标准任务", "需要中等上下文", CompressionLevel.MODERATE),
    
    /**
     * 复杂任务
     * 特点：多步骤，需完整上下文
     * 压缩级别：Light（轻度压缩）
     */
    COMPLEX("复杂任务", "多步骤，需完整上下文", CompressionLevel.LIGHT),
    
    /**
     * 技术任务
     * 特点：深度技术实现
     * 压缩级别：Light（轻度压缩）
     */
    TECHNICAL("技术任务", "深度技术实现", CompressionLevel.LIGHT),
    
    /**
     * 创意任务
     * 特点：内容生成
     * 压缩级别：Moderate（适度压缩）
     */
    CREATIVE("创意任务", "内容生成", CompressionLevel.MODERATE),
    
    /**
     * 对话交互
     * 特点：闲聊讨论
     * 压缩级别：Moderate（适度压缩）
     */
    CONVERSATION("对话交互", "闲聊讨论", CompressionLevel.MODERATE),
    
    /**
     * 编排任务
     * 特点：多智能体协调
     * 压缩级别：Minimal（最小压缩）
     */
    ORCHESTRATOR("编排任务", "多智能体协调", CompressionLevel.MINIMAL);

    private final String displayName;
    private final String description;
    private final CompressionLevel defaultCompressionLevel;

    TaskType(String displayName, String description, CompressionLevel defaultCompressionLevel) {
        this.displayName = displayName;
        this.description = description;
        this.defaultCompressionLevel = defaultCompressionLevel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public CompressionLevel getDefaultCompressionLevel() {
        return defaultCompressionLevel;
    }

    /**
     * 压缩级别枚举
     * 定义不同级别的压缩策略
     */
    public enum CompressionLevel {
        /**
         * 最小压缩 - 保留完整内容
         * Token 节省：0%
         */
        MINIMAL(0, "完整内容，不做压缩"),
        
        /**
         * 轻度压缩 - 保留核心内容
         * Token 节省：~30%
         */
        LIGHT(30, "精简描述，保留核心特质"),
        
        /**
         * 适度压缩 - 保留关键信息
         * Token 节省：~50%
         */
        MODERATE(50, "简化描述，仅必要参数"),
        
        /**
         * 激进压缩 - 仅保留标识
         * Token 节省：~80%
         */
        AGGRESSIVE(80, "仅保留核心标识");

        private final int tokenSavingPercent;
        private final String description;

        CompressionLevel(int tokenSavingPercent, String description) {
            this.tokenSavingPercent = tokenSavingPercent;
            this.description = description;
        }

        public int getTokenSavingPercent() {
            return tokenSavingPercent;
        }

        public String getDescription() {
            return description;
        }
    }
}
