package com.weiransoft.woagent.core.prompt;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

/**
 * Token 预算管理器
 * 负责精确的 Token 预算分配和控制
 * 
 * 预算分配策略：
 * - 系统提示词: ~30%
 * - 上下文注入: ~40% (依赖产出物 40%, 记忆 20%, 知识 20%, 经验 20%)
 * - 对话历史: ~20%
 * - 响应预留: ~10%
 */
@Component
public class TokenBudgetManager {

    /**
     * 默认最大 Token 数
     */
    private static final int DEFAULT_MAX_TOKENS = 4096;

    /**
     * 预算分配比例常量
     */
    private static final double SYSTEM_PROMPT_RATIO = 0.30;
    private static final double CONTEXT_INJECTION_RATIO = 0.40;
    private static final double CONVERSATION_HISTORY_RATIO = 0.20;
    private static final double RESPONSE_RESERVE_RATIO = 0.10;

    /**
     * 上下文注入子项比例
     */
    private static final double DEPENDENCY_OUTPUT_RATIO = 0.40;
    private static final double MEMORY_RATIO = 0.20;
    private static final double KNOWLEDGE_RATIO = 0.20;
    private static final double EXPERIENCE_RATIO = 0.20;

    /**
     * 最大 Token 数
     */
    private int maxTokens = DEFAULT_MAX_TOKENS;

    /**
     * 自定义预算比例（可覆盖默认值）
     */
    private final Map<String, Double> customRatios = new HashMap<>();

    /**
     * 设置最大 Token 数
     * @param maxTokens 最大 Token 数（安全范围: 100-100000）
     */
    public void setMaxTokens(int maxTokens) {
        if (maxTokens < 100 || maxTokens > 100000) {
            throw new IllegalArgumentException("最大 Token 数必须在 100-100000 范围内");
        }
        this.maxTokens = maxTokens;
    }

    /**
     * 获取最大 Token 数
     * @return 最大 Token 数
     */
    public int getMaxTokens() {
        return maxTokens;
    }

    /**
     * 计算系统提示词预算
     * @return 系统提示词可用的 Token 数
     */
    public int getSystemPromptBudget() {
        return safeBudget(SYSTEM_PROMPT_RATIO);
    }

    /**
     * 计算上下文注入预算
     * @return 上下文注入可用的 Token 数
     */
    public int getContextInjectionBudget() {
        return safeBudget(CONTEXT_INJECTION_RATIO);
    }

    /**
     * 计算对话历史预算
     * @return 对话历史可用的 Token 数
     */
    public int getConversationHistoryBudget() {
        return safeBudget(CONVERSATION_HISTORY_RATIO);
    }

    /**
     * 计算响应预留预算
     * @return 响应预留的 Token 数
     */
    public int getResponseReserveBudget() {
        return safeBudget(RESPONSE_RESERVE_RATIO);
    }

    /**
     * 计算依赖产出物预算（上下文注入子项）
     * @return 依赖产出物可用的 Token 数
     */
    public int getDependencyOutputBudget() {
        int contextBudget = getContextInjectionBudget();
        return safeBudgetFromBase(contextBudget, DEPENDENCY_OUTPUT_RATIO);
    }

    /**
     * 计算记忆预算（上下文注入子项）
     * @return 记忆可用的 Token 数
     */
    public int getMemoryBudget() {
        int contextBudget = getContextInjectionBudget();
        return safeBudgetFromBase(contextBudget, MEMORY_RATIO);
    }

    /**
     * 计算知识预算（上下文注入子项）
     * @return 知识可用的 Token 数
     */
    public int getKnowledgeBudget() {
        int contextBudget = getContextInjectionBudget();
        return safeBudgetFromBase(contextBudget, KNOWLEDGE_RATIO);
    }

    /**
     * 计算经验预算（上下文注入子项）
     * @return 经验可用的 Token 数
     */
    public int getExperienceBudget() {
        int contextBudget = getContextInjectionBudget();
        return safeBudgetFromBase(contextBudget, EXPERIENCE_RATIO);
    }

    /**
     * 安全地获取预算值
     * 使用整数运算避免浮点数精度问题
     * @param ratio 预算比例（0.0-1.0）
     * @return 预算 Token 数（最小为 1）
     */
    public int safeBudget(double ratio) {
        double safeRatio = Math.max(0.0, Math.min(1.0, ratio));
        int ratioMillis = (int) Math.round(safeRatio * 1000);
        return Math.max(1, maxTokens * ratioMillis / 1000);
    }

    /**
     * 从基础预算中安全地获取子预算
     * @param baseBudget 基础预算
     * @param ratio 子预算比例
     * @return 子预算 Token 数
     */
    private int safeBudgetFromBase(int baseBudget, double ratio) {
        double safeRatio = Math.max(0.0, Math.min(1.0, ratio));
        int ratioMillis = (int) Math.round(safeRatio * 1000);
        return Math.max(1, baseBudget * ratioMillis / 1000);
    }

    /**
     * 设置自定义预算比例
     * @param key 预算项名称
     * @param ratio 比例值
     */
    public void setCustomRatio(String key, double ratio) {
        if (ratio < 0.0 || ratio > 1.0) {
            throw new IllegalArgumentException("预算比例必须在 0.0-1.0 范围内");
        }
        customRatios.put(key, ratio);
    }

    /**
     * 获取自定义预算比例
     * @param key 预算项名称
     * @return 比例值，如果不存在则返回 null
     */
    public Double getCustomRatio(String key) {
        return customRatios.get(key);
    }

    /**
     * 根据任务类型获取预算分配
     * @param taskType 任务类型
     * @return 预算分配详情
     */
    public Mono<BudgetAllocation> getBudgetAllocation(TaskType taskType) {
        return Mono.fromCallable(() -> {
            BudgetAllocation allocation = new BudgetAllocation();
            allocation.setMaxTokens(maxTokens);
            allocation.setTaskType(taskType);
            
            // 根据任务类型调整预算分配
            switch (taskType) {
                case QUICK:
                case SIMPLE:
                    // 快速任务：减少上下文注入，增加响应预留
                    allocation.setSystemPromptTokens(safeBudget(0.25));
                    allocation.setContextInjectionTokens(safeBudget(0.30));
                    allocation.setConversationHistoryTokens(safeBudget(0.15));
                    allocation.setResponseReserveTokens(safeBudget(0.30));
                    break;
                case COMPLEX:
                case TECHNICAL:
                case ORCHESTRATOR:
                    // 复杂任务：增加上下文注入，减少响应预留
                    allocation.setSystemPromptTokens(safeBudget(0.20));
                    allocation.setContextInjectionTokens(safeBudget(0.50));
                    allocation.setConversationHistoryTokens(safeBudget(0.20));
                    allocation.setResponseReserveTokens(safeBudget(0.10));
                    break;
                default:
                    // 标准分配
                    allocation.setSystemPromptTokens(getSystemPromptBudget());
                    allocation.setContextInjectionTokens(getContextInjectionBudget());
                    allocation.setConversationHistoryTokens(getConversationHistoryBudget());
                    allocation.setResponseReserveTokens(getResponseReserveBudget());
            }
            
            // 设置上下文注入子项预算
            int contextBudget = allocation.getContextInjectionTokens();
            allocation.setDependencyOutputTokens(safeBudgetFromBase(contextBudget, DEPENDENCY_OUTPUT_RATIO));
            allocation.setMemoryTokens(safeBudgetFromBase(contextBudget, MEMORY_RATIO));
            allocation.setKnowledgeTokens(safeBudgetFromBase(contextBudget, KNOWLEDGE_RATIO));
            allocation.setExperienceTokens(safeBudgetFromBase(contextBudget, EXPERIENCE_RATIO));
            
            return allocation;
        });
    }

    /**
     * 检查 Token 使用是否超出预算
     * @param usedTokens 已使用的 Token 数
     * @param budgetType 预算类型
     * @return 检查结果
     */
    public Mono<BudgetCheckResult> checkBudget(int usedTokens, String budgetType) {
        return Mono.fromCallable(() -> {
            int budget = getBudgetByType(budgetType);
            double usagePercent = (double) usedTokens / budget * 100;
            
            BudgetCheckResult result = new BudgetCheckResult();
            result.setBudgetType(budgetType);
            result.setUsedTokens(usedTokens);
            result.setBudgetTokens(budget);
            result.setUsagePercent(usagePercent);
            
            if (usedTokens > budget) {
                result.setStatus(BudgetStatus.EXCEEDED);
                result.setMessage(String.format("Token 使用超出预算: 已用 %d, 预算 %d", usedTokens, budget));
            } else if (usagePercent >= 90) {
                result.setStatus(BudgetStatus.WARNING);
                result.setMessage(String.format("Token 使用接近预算上限: %.1f%%", usagePercent));
            } else {
                result.setStatus(BudgetStatus.OK);
                result.setMessage(String.format("Token 使用正常: %.1f%%", usagePercent));
            }
            
            return result;
        });
    }

    /**
     * 根据类型获取预算
     * @param budgetType 预算类型
     * @return 预算 Token 数
     */
    private int getBudgetByType(String budgetType) {
        switch (budgetType.toLowerCase()) {
            case "system":
            case "system_prompt":
                return getSystemPromptBudget();
            case "context":
            case "context_injection":
                return getContextInjectionBudget();
            case "history":
            case "conversation_history":
                return getConversationHistoryBudget();
            case "response":
            case "response_reserve":
                return getResponseReserveBudget();
            case "memory":
                return getMemoryBudget();
            case "knowledge":
                return getKnowledgeBudget();
            case "experience":
                return getExperienceBudget();
            case "dependency":
            case "dependency_output":
                return getDependencyOutputBudget();
            default:
                return maxTokens;
        }
    }

    /**
     * 预算分配详情
     */
    public static class BudgetAllocation {
        private int maxTokens;
        private TaskType taskType;
        private int systemPromptTokens;
        private int contextInjectionTokens;
        private int conversationHistoryTokens;
        private int responseReserveTokens;
        private int dependencyOutputTokens;
        private int memoryTokens;
        private int knowledgeTokens;
        private int experienceTokens;

        public int getMaxTokens() {
            return maxTokens;
        }

        public void setMaxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
        }

        public TaskType getTaskType() {
            return taskType;
        }

        public void setTaskType(TaskType taskType) {
            this.taskType = taskType;
        }

        public int getSystemPromptTokens() {
            return systemPromptTokens;
        }

        public void setSystemPromptTokens(int systemPromptTokens) {
            this.systemPromptTokens = systemPromptTokens;
        }

        public int getContextInjectionTokens() {
            return contextInjectionTokens;
        }

        public void setContextInjectionTokens(int contextInjectionTokens) {
            this.contextInjectionTokens = contextInjectionTokens;
        }

        public int getConversationHistoryTokens() {
            return conversationHistoryTokens;
        }

        public void setConversationHistoryTokens(int conversationHistoryTokens) {
            this.conversationHistoryTokens = conversationHistoryTokens;
        }

        public int getResponseReserveTokens() {
            return responseReserveTokens;
        }

        public void setResponseReserveTokens(int responseReserveTokens) {
            this.responseReserveTokens = responseReserveTokens;
        }

        public int getDependencyOutputTokens() {
            return dependencyOutputTokens;
        }

        public void setDependencyOutputTokens(int dependencyOutputTokens) {
            this.dependencyOutputTokens = dependencyOutputTokens;
        }

        public int getMemoryTokens() {
            return memoryTokens;
        }

        public void setMemoryTokens(int memoryTokens) {
            this.memoryTokens = memoryTokens;
        }

        public int getKnowledgeTokens() {
            return knowledgeTokens;
        }

        public void setKnowledgeTokens(int knowledgeTokens) {
            this.knowledgeTokens = knowledgeTokens;
        }

        public int getExperienceTokens() {
            return experienceTokens;
        }

        public void setExperienceTokens(int experienceTokens) {
            this.experienceTokens = experienceTokens;
        }

        @Override
        public String toString() {
            return String.format(
                "BudgetAllocation{maxTokens=%d, taskType=%s, system=%d, context=%d, history=%d, response=%d}",
                maxTokens, taskType, systemPromptTokens, contextInjectionTokens, 
                conversationHistoryTokens, responseReserveTokens
            );
        }
    }

    /**
     * 预算检查结果
     */
    public static class BudgetCheckResult {
        private String budgetType;
        private int usedTokens;
        private int budgetTokens;
        private double usagePercent;
        private BudgetStatus status;
        private String message;

        public String getBudgetType() {
            return budgetType;
        }

        public void setBudgetType(String budgetType) {
            this.budgetType = budgetType;
        }

        public int getUsedTokens() {
            return usedTokens;
        }

        public void setUsedTokens(int usedTokens) {
            this.usedTokens = usedTokens;
        }

        public int getBudgetTokens() {
            return budgetTokens;
        }

        public void setBudgetTokens(int budgetTokens) {
            this.budgetTokens = budgetTokens;
        }

        public double getUsagePercent() {
            return usagePercent;
        }

        public void setUsagePercent(double usagePercent) {
            this.usagePercent = usagePercent;
        }

        public BudgetStatus getStatus() {
            return status;
        }

        public void setStatus(BudgetStatus status) {
            this.status = status;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    /**
     * 预算状态枚举
     */
    public enum BudgetStatus {
        OK,         // 正常
        WARNING,    // 警告（接近上限）
        EXCEEDED    // 超出预算
    }
}
