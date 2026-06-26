package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型动态选择策略
 * 根据任务复杂度、类型、token 预算等因素，在 deepseek-v4-flash 和 deepseek-v4-pro 之间动态选择模型
 *
 * 选择逻辑：
 * - 快速模型 (deepseek-v4-flash)：简单任务、低复杂度、对延迟敏感的场景
 * - 深度模型 (deepseek-v4-pro)：复杂任务、高复杂度、需要深度推理的场景
 *
 * 复杂度评估维度：
 * - 任务类型权重：规划/架构类 > 编码类 > 分析类 > 问答类
 * - 输入长度：超长上下文需要更强的理解能力
 * - 推理深度：需要多步推理的任务使用深度模型
 */
@Component
public class ModelSelectionStrategy {

    private static final Logger log = LoggerFactory.getLogger(ModelSelectionStrategy.class);

    /** 快速模型 - 适合简单任务、低延迟场景 */
    public static final String FLASH_MODEL = "deepseek-v4-flash";

    /** 深度模型 - 适合复杂任务、深度推理场景 */
    public static final String PRO_MODEL = "deepseek-v4-pro";

    /** 任务类型到复杂度权重的映射 */
    private static final Map<String, Integer> TASK_TYPE_WEIGHTS = new ConcurrentHashMap<>();

    /** 复杂度阈值：低于此值使用 flash 模型，高于此值使用 pro 模型 */
    private static final int COMPLEXITY_THRESHOLD = 5;

    /** 输入 token 数阈值：超过此值认为需要更强的理解能力 */
    private static final int LONG_INPUT_TOKEN_THRESHOLD = 8000;

    static {
        // 规划/架构类任务权重最高
        TASK_TYPE_WEIGHTS.put("planning", 8);
        TASK_TYPE_WEIGHTS.put("architecture", 9);
        TASK_TYPE_WEIGHTS.put("design", 8);
        // 编码类任务中等权重
        TASK_TYPE_WEIGHTS.put("coding", 5);
        TASK_TYPE_WEIGHTS.put("implementation", 5);
        TASK_TYPE_WEIGHTS.put("refactoring", 6);
        TASK_TYPE_WEIGHTS.put("debugging", 7);
        // 分析类任务
        TASK_TYPE_WEIGHTS.put("analysis", 6);
        TASK_TYPE_WEIGHTS.put("review", 5);
        TASK_TYPE_WEIGHTS.put("evaluation", 6);
        // 问答类任务权重最低
        TASK_TYPE_WEIGHTS.put("question", 2);
        TASK_TYPE_WEIGHTS.put("chat", 1);
        TASK_TYPE_WEIGHTS.put("translation", 3);
        TASK_TYPE_WEIGHTS.put("summarization", 4);
    }

    /**
     * 根据任务描述和上下文选择最合适的模型
     *
     * @param taskDescription 任务描述
     * @param complexity 任务复杂度评分 (1-10)
     * @param estimatedTokens 预估输入 token 数
     * @return 选择的模型名称
     */
    public String selectModel(String taskDescription, int complexity, int estimatedTokens) {
        // 综合评估：基础复杂度 + 任务类型加权 + 输入长度加权
        int adjustedComplexity = calculateAdjustedComplexity(taskDescription, complexity, estimatedTokens);

        String selectedModel = adjustedComplexity >= COMPLEXITY_THRESHOLD ? PRO_MODEL : FLASH_MODEL;

        log.debug("模型选择: taskType={}, baseComplexity={}, adjustedComplexity={}, threshold={}, selectedModel={}",
                extractTaskType(taskDescription), complexity, adjustedComplexity,
                COMPLEXITY_THRESHOLD, selectedModel);

        return selectedModel;
    }

    /**
     * 根据控制论编排器的复杂度评估选择模型
     * 与 CyberneticsOrchestrator 的双执行路径对齐：
     * - 快速路径 (complexity ≤ 3) → flash 模型
     * - 标准路径 (complexity > 3) → pro 模型
     *
     * @param complexity 控制论编排器评估的复杂度 (1-10)
     * @return 选择的模型名称
     */
    public String selectModelByComplexity(int complexity) {
        if (complexity <= 3) {
            log.debug("快速路径: complexity={}, 选择 flash 模型", complexity);
            return FLASH_MODEL;
        } else {
            log.debug("标准路径: complexity={}, 选择 pro 模型", complexity);
            return PRO_MODEL;
        }
    }

    /**
     * 计算调整后的复杂度评分
     * 综合考虑基础复杂度、任务类型权重和输入长度
     *
     * @param taskDescription 任务描述
     * @param baseComplexity 基础复杂度 (1-10)
     * @param estimatedTokens 预估输入 token 数
     * @return 调整后的复杂度评分
     */
    private int calculateAdjustedComplexity(String taskDescription, int baseComplexity, int estimatedTokens) {
        int adjusted = baseComplexity;

        // 任务类型加权
        String taskType = extractTaskType(taskDescription);
        Integer typeWeight = TASK_TYPE_WEIGHTS.getOrDefault(taskType, 4);
        adjusted = (adjusted + typeWeight) / 2;

        // 输入长度加权：超长输入需要更强的理解能力
        if (estimatedTokens > LONG_INPUT_TOKEN_THRESHOLD) {
            adjusted = Math.min(10, adjusted + 1);
        }

        return Math.max(1, Math.min(10, adjusted));
    }

    /**
     * 从任务描述中提取任务类型
     * 通过关键词匹配识别任务类型
     *
     * @param taskDescription 任务描述
     * @return 任务类型标识
     */
    private String extractTaskType(String taskDescription) {
        if (taskDescription == null || taskDescription.isEmpty()) {
            return "chat";
        }

        String lower = taskDescription.toLowerCase();

        // 规划/架构类关键词
        if (containsAny(lower, "规划", "计划", "plan", "架构", "architect", "设计", "design", "方案", "scheme")) {
            return "planning";
        }
        // 编码类关键词
        if (containsAny(lower, "编码", "实现", "code", "implement", "开发", "develop", "编写", "write", "编程")) {
            return "coding";
        }
        // 调试类关键词
        if (containsAny(lower, "调试", "修复", "debug", "fix", "排错", "troubleshoot", "bug")) {
            return "debugging";
        }
        // 分析类关键词
        if (containsAny(lower, "分析", "评估", "analyze", "evaluate", "评估", "assess", "审查", "review")) {
            return "analysis";
        }
        // 重构类关键词
        if (containsAny(lower, "重构", "refactor", "优化", "optimize", "改进", "improve")) {
            return "refactoring";
        }
        // 翻译类关键词
        if (containsAny(lower, "翻译", "translate", "转换", "convert")) {
            return "translation";
        }
        // 摘要类关键词
        if (containsAny(lower, "摘要", "总结", "summarize", "概括", "outline")) {
            return "summarization";
        }
        // 问答类关键词
        if (containsAny(lower, "问题", "回答", "question", "answer", "什么是", "如何", "怎么")) {
            return "question";
        }

        return "chat";
    }

    /**
     * 检查字符串是否包含任一关键词
     */
    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
