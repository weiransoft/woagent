package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Prompt 模板编排器（Facade 门面类）
 *
 * 核心职责：
 * 1. 统一管理分层模板生成和优化
 * 2. 协调 LayeredPromptTemplateManager 和 PromptOptimizer
 * 3. 提供统一的 Prompt 构建接口
 *
 * 设计模式：
 * - Facade 模式：简化与子系统的交互
 * - 协调 LayeredPromptTemplateManager（模板生成）
 * - 委托 PromptOptimizer（压缩优化）
 *
 * 使用流程：
 * 1. 根据 agentType 和 taskType 生成分层模板
 * 2. 使用 PromptOptimizer 对模板进行压缩优化
 * 3. 返回最终的优化结果
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class PromptTemplateComposer {

    private static final Logger log = LoggerFactory.getLogger(PromptTemplateComposer.class);

    /**
     * 分层模板管理器
     */
    private final LayeredPromptTemplateManager layeredPromptManager;

    /**
     * Prompt 优化器
     */
    private final PromptOptimizer promptOptimizer;

    /**
     * 构造函数
     * @param layeredPromptManager 分层模板管理器
     * @param promptOptimizer Prompt 优化器
     */
    public PromptTemplateComposer(LayeredPromptTemplateManager layeredPromptManager,
                                   PromptOptimizer promptOptimizer) {
        this.layeredPromptManager = layeredPromptManager;
        this.promptOptimizer = promptOptimizer;
        log.info("PromptTemplateComposer 初始化完成");
    }

    /**
     * 构建并优化分层 Prompt
     *
     * 完整流程：
     * 1. 根据 agentType 和 taskType 生成分层模板
     * 2. 使用 PromptOptimizer 进行压缩优化
     * 3. 返回优化后的结果
     *
     * @param agentType 智能体类型
     * @param taskType 任务类型
     * @param userMessage 用户消息
     * @param context 上下文信息
     * @return 优化后的 Prompt 结果
     */
    public PromptOptimizer.OptimizedPrompt composeAndOptimize(String agentType,
                                                                TaskType taskType,
                                                                String userMessage,
                                                                Map<String, Object> context) {
        log.debug("构建分层 Prompt: agentType={}, taskType={}", agentType, taskType);

        // 1. 生成分层模板
        String layeredPrompt = layeredPromptManager.getLayeredPrompt(agentType, taskType);

        // 2. 调用 PromptOptimizer 进行优化
        PromptOptimizer.OptimizedPrompt result = promptOptimizer
                .optimize(layeredPrompt, userMessage, context)
                .block();

        log.debug("Prompt 构建完成: taskType={}, actualTokens={}",
                result != null ? result.getTaskType() : "unknown",
                result != null ? result.getActualTokens() : 0);

        return result;
    }

    /**
     * 构建分层 Prompt（不优化）
     *
     * @param agentType 智能体类型
     * @param taskType 任务类型
     * @return 分层模板字符串
     */
    public String buildLayeredPrompt(String agentType, TaskType taskType) {
        return layeredPromptManager.getLayeredPrompt(agentType, taskType);
    }

    /**
     * 构建分层 Prompt（包含能力详情）
     *
     * @param agentType 智能体类型
     * @param taskType 任务类型
     * @param includeCapabilities 是否包含能力详情
     * @return 分层模板字符串
     */
    public String buildLayeredPrompt(String agentType, TaskType taskType,
                                       boolean includeCapabilities) {
        return layeredPromptManager.getLayeredPrompt(agentType, taskType, includeCapabilities);
    }

    /**
     * 获取分层模板管理器
     * @return 分层模板管理器实例
     */
    public LayeredPromptTemplateManager getLayeredPromptManager() {
        return layeredPromptManager;
    }

    /**
     * 获取 Prompt 优化器
     * @return Prompt 优化器实例
     */
    public PromptOptimizer getPromptOptimizer() {
        return promptOptimizer;
    }
}