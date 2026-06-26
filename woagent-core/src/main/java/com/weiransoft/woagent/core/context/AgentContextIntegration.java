package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.prompt.ContextCompressionEnhancer;
import com.weiransoft.woagent.core.prompt.TokenBudgetManager;
import com.weiransoft.woagent.core.soul.Soul;
import com.weiransoft.woagent.core.soul.SoulPersonalityEnhancer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 上下文集成器
 * 整合 SoulPersonalityEnhancer、ContextCompressionEnhancer、ProgressiveContextLoader
 * 提供统一的 Agent 上下文构建接口
 *
 * 功能特性：
 * - 渐进式上下文加载（Metadata → Instruction → Resource）
 * - 人格驱动的提示词增强
 * - 智能上下文压缩
 * - Token 预算控制
 *
 * 使用示例：
 * ```java
 * AgentContextIntegration integration = new AgentContextIntegration(
 *     soulPersonalityEnhancer,
 *     progressiveContextLoader,
 *     contextCompressionEnhancer,
 *     tokenBudgetManager
 * );
 * IntegratedContext ctx = integration.buildIntegratedContext(soul, taskContext);
 * ```
 */
@Component
public class AgentContextIntegration {

    private static final Logger log = LoggerFactory.getLogger(AgentContextIntegration.class);

    private final SoulPersonalityEnhancer soulPersonalityEnhancer;
    private final ProgressiveContextLoader progressiveContextLoader;
    private final ContextCompressionEnhancer contextCompressionEnhancer;
    private final TokenBudgetManager tokenBudgetManager;

    public AgentContextIntegration(
            SoulPersonalityEnhancer soulPersonalityEnhancer,
            ProgressiveContextLoader progressiveContextLoader,
            ContextCompressionEnhancer contextCompressionEnhancer,
            TokenBudgetManager tokenBudgetManager) {
        this.soulPersonalityEnhancer = soulPersonalityEnhancer;
        this.progressiveContextLoader = progressiveContextLoader;
        this.contextCompressionEnhancer = contextCompressionEnhancer;
        this.tokenBudgetManager = tokenBudgetManager;
    }

    /**
     * 构建集成的 Agent 上下文
     *
     * @param soul 灵魂实例（可为空）
     * @param taskContext 任务上下文
     * @return 集成的上下文
     */
    public IntegratedContext buildIntegratedContext(Soul soul, TaskContext taskContext) {
        return buildIntegratedContext(soul, taskContext, com.weiransoft.woagent.core.prompt.TaskType.STANDARD);
    }

    /**
     * 构建集成的 Agent 上下文
     *
     * @param soul 灵魂实例（可为空）
     * @param taskContext 任务上下文
     * @param taskType 任务类型
     * @return 集成的上下文
     */
    public IntegratedContext buildIntegratedContext(
            Soul soul, TaskContext taskContext, com.weiransoft.woagent.core.prompt.TaskType taskType) {

        IntegratedContext result = new IntegratedContext();

        // 1. 获取渐进式上下文（三层加载）
        ProgressiveContextLoader.ContextLayers layers = progressiveContextLoader.loadLayers(taskContext, taskType);
        result.setMetadataLayer(layers.getMetadata());
        result.setInstructionLayer(layers.getInstruction());
        result.setResourceLayer(layers.getResource());
        result.setTotalBudget(layers.getTotalBudget());

        // 2. 人格上下文增强
        if (soul != null) {
            Map<String, Object> personalityContext = soulPersonalityEnhancer.getPersonalityContext(soul);
            result.setPersonalityContext(personalityContext);

            // 增强系统提示词
            String enhancedSystemPrompt = soulPersonalityEnhancer.enhancePrompt(soul, "");
            result.setEnhancedSystemPrompt(enhancedSystemPrompt);
        }

        // 3. Token 预算信息
        TokenBudgetManager.BudgetAllocation allocation = tokenBudgetManager
                .getBudgetAllocation(taskType)
                .block();
        if (allocation != null) {
            result.setTokenBudget(allocation.getMaxTokens());
            result.setBudgetAllocation(allocation);
        }

        // 4. 压缩统计
        result.setMetadataTokens(layers.getMetadata() != null ? layers.getMetadata().getEstimatedTokens() : 0);
        result.setInstructionTokens(layers.getInstruction() != null ? layers.getInstruction().getEstimatedTokens() : 0);
        result.setResourceTokens(layers.getResource() != null ? layers.getResource().getEstimatedTokens() : 0);

        log.debug("构建集成上下文完成 - Soul: {}, TaskType: {}, TotalBudget: {}",
                soul != null ? soul.getSoulId() : "null", taskType, result.getTotalBudget());

        return result;
    }

    /**
     * 估算当前上下文 Token 数
     */
    public int estimateContextTokens(IntegratedContext context) {
        int total = 0;
        total += context.getMetadataTokens();
        total += context.getInstructionTokens();
        total += context.getResourceTokens();
        if (context.getEnhancedSystemPrompt() != null) {
            total += contextCompressionEnhancer.estimateTokens(context.getEnhancedSystemPrompt());
        }
        return total;
    }

    /**
     * 检查是否需要压缩
     */
    public boolean needsCompression(IntegratedContext context) {
        int used = estimateContextTokens(context);
        return used > context.getTotalBudget();
    }

    /**
     * 压缩上下文到预算内
     */
    public IntegratedContext compressToBudget(IntegratedContext context) {
        int budget = context.getTotalBudget();
        int used = estimateContextTokens(context);

        if (used <= budget) {
            return context;
        }

        IntegratedContext compressed = new IntegratedContext();
        compressed.setPersonalityContext(context.getPersonalityContext());
        compressed.setEnhancedSystemPrompt(context.getEnhancedSystemPrompt());
        compressed.setTokenBudget(context.getTokenBudget());
        compressed.setBudgetAllocation(context.getBudgetAllocation());

        // 计算可用预算
        int available = budget;
        if (context.getEnhancedSystemPrompt() != null) {
            available -= contextCompressionEnhancer.estimateTokens(context.getEnhancedSystemPrompt());
        }

        // 压缩元数据层
        if (context.getMetadataLayer() != null && available > 0) {
            int metaBudget = available / 3;
            compressed.setMetadataTokens(metaBudget);
        }

        // 压缩指令层
        if (context.getInstructionLayer() != null && available > 0) {
            int instrBudget = available * 2 / 3;
            compressed.setInstructionTokens(instrBudget);
        }

        // 资源层使用剩余预算
        compressed.setResourceTokens(Math.max(0, available - compressed.getMetadataTokens() - compressed.getInstructionTokens()));

        log.info("上下文压缩: {} tokens -> {} tokens", used, budget);

        return compressed;
    }

    /**
     * 集成的上下文
     */
    public static class IntegratedContext {
        private ProgressiveContextLoader.MetadataLayer metadataLayer;
        private ProgressiveContextLoader.InstructionLayer instructionLayer;
        private ProgressiveContextLoader.ResourceLayer resourceLayer;
        private Map<String, Object> personalityContext;
        private String enhancedSystemPrompt;
        private int totalBudget;
        private int tokenBudget;
        private TokenBudgetManager.BudgetAllocation budgetAllocation;
        private int metadataTokens;
        private int instructionTokens;
        private int resourceTokens;

        public ProgressiveContextLoader.MetadataLayer getMetadataLayer() { return metadataLayer; }
        public void setMetadataLayer(ProgressiveContextLoader.MetadataLayer metadataLayer) { this.metadataLayer = metadataLayer; }
        public ProgressiveContextLoader.InstructionLayer getInstructionLayer() { return instructionLayer; }
        public void setInstructionLayer(ProgressiveContextLoader.InstructionLayer instructionLayer) { this.instructionLayer = instructionLayer; }
        public ProgressiveContextLoader.ResourceLayer getResourceLayer() { return resourceLayer; }
        public void setResourceLayer(ProgressiveContextLoader.ResourceLayer resourceLayer) { this.resourceLayer = resourceLayer; }
        public Map<String, Object> getPersonalityContext() { return personalityContext; }
        public void setPersonalityContext(Map<String, Object> personalityContext) { this.personalityContext = personalityContext; }
        public String getEnhancedSystemPrompt() { return enhancedSystemPrompt; }
        public void setEnhancedSystemPrompt(String enhancedSystemPrompt) { this.enhancedSystemPrompt = enhancedSystemPrompt; }
        public int getTotalBudget() { return totalBudget; }
        public void setTotalBudget(int totalBudget) { this.totalBudget = totalBudget; }
        public int getTokenBudget() { return tokenBudget; }
        public void setTokenBudget(int tokenBudget) { this.tokenBudget = tokenBudget; }
        public TokenBudgetManager.BudgetAllocation getBudgetAllocation() { return budgetAllocation; }
        public void setBudgetAllocation(TokenBudgetManager.BudgetAllocation budgetAllocation) { this.budgetAllocation = budgetAllocation; }
        public int getMetadataTokens() { return metadataTokens; }
        public void setMetadataTokens(int metadataTokens) { this.metadataTokens = metadataTokens; }
        public int getInstructionTokens() { return instructionTokens; }
        public void setInstructionTokens(int instructionTokens) { this.instructionTokens = instructionTokens; }
        public int getResourceTokens() { return resourceTokens; }
        public void setResourceTokens(int resourceTokens) { this.resourceTokens = resourceTokens; }

        public int getTotalUsedTokens() {
            return metadataTokens + instructionTokens + resourceTokens;
        }

        public String toSummary() {
            return String.format("IntegratedContext(tokens=%d/%d, metadata=%d, instruction=%d, resource=%d)",
                    getTotalUsedTokens(), totalBudget, metadataTokens, instructionTokens, resourceTokens);
        }
    }
}