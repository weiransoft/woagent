package com.weiransoft.woagent.business.tools.memory;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * 记忆卫生工具
 * 维护记忆的质量和性能，支持清理、合并和优化操作
 * 
 * 根据工具系统模块 PRD，MemoryHygieneTool 提供：
 * - 清理低重要性记忆
 * - 清理长时间未访问记忆
 * - 合并相似记忆
 * - 优化嵌入向量
 * - 执行完整的记忆卫生流程
 */
@RegisterTool(
        name = "memory_hygiene",
        description = "维护记忆的质量和性能，支持清理、合并和优化操作",
        version = "1.0.0",
        category = "memory",
        dangerous = false,
        timeoutMs = 60000,
        priority = 1
)
@Component
public class MemoryHygieneTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(MemoryHygieneTool.class);

    private final MemoryManager memoryManager;

    public MemoryHygieneTool(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    public String getToolId() {
        return "memory_hygiene";
    }

    @Override
    public String getName() {
        return "memory_hygiene";
    }

    @Override
    public String getDescription() {
        return "维护记忆的质量和性能，支持清理、合并和优化操作";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "memory";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("action", "操作类型: perform_hygiene, clean_low_importance, clean_unaccessed, merge_similar, optimize_embeddings", true));
        params.add(ToolParameter.string("agent_id", "智能体ID", true));
        params.add(ToolParameter.integer("importance_threshold", "重要性阈值 (0-100，用于 clean_low_importance 操作)", false));
        params.add(ToolParameter.integer("days_threshold", "天数阈值 (用于 clean_unaccessed 操作)", false));
        params.add(ToolParameter.integer("similarity_threshold", "相似度阈值 (0-100，用于 merge_similar 操作)", false));
        params.add(ToolParameter.integer("batch_size", "批处理大小", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            try {
                // 从上下文获取参数
                String action = context.getStringParameter("action");
                String agentId = context.getStringParameter("agent_id");
                int batchSize = context.getIntegerParameter("batch_size", 100);

                switch (action) {
                    case "perform_hygiene":
                        return handlePerformHygiene(agentId, startTime);
                    case "clean_low_importance":
                        Integer importanceThreshold = context.getIntegerParameter("importance_threshold", 30);
                        return handleCleanLowImportance(agentId, importanceThreshold, batchSize, startTime);
                    case "clean_unaccessed":
                        Integer daysThreshold = context.getIntegerParameter("days_threshold", 90);
                        return handleCleanUnaccessed(agentId, daysThreshold, batchSize, startTime);
                    case "merge_similar":
                        Integer similarityThreshold = context.getIntegerParameter("similarity_threshold", 80);
                        return handleMergeSimilar(agentId, similarityThreshold, batchSize, startTime);
                    case "optimize_embeddings":
                        return handleOptimizeEmbeddings(agentId, batchSize, startTime);
                    default:
                        return ToolResult.failure(getName(), "不支持的操作类型: " + action, 
                                System.currentTimeMillis() - startTime);
                }

            } catch (Exception e) {
                logger.error("执行记忆卫生操作失败: {}", e.getMessage());
                return ToolResult.failure(getName(), "执行失败: " + e.getMessage(), 
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 处理执行完整记忆卫生操作
     */
    private ToolResult handlePerformHygiene(String agentId, long startTime) {
        // 使用默认配置执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig();
        var result = memoryManager.performMemoryHygiene(agentId, config).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"hygiene_performed\", \"agent_id\": \"%s\", \"result\": %s}",
                            agentId, result),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "执行记忆卫生失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理清理低重要性记忆操作
     * 注意：此功能已整合到 performMemoryHygiene 中
     */
    private ToolResult handleCleanLowImportance(String agentId, int importanceThreshold, int batchSize, long startTime) {
        // 使用自定义配置执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig()
                .setCleanLowImportance(true)
                .setMinImportance(importanceThreshold)
                .setCleanUnaccessed(false)
                .setMergeSimilar(false)
                .setOptimizeEmbeddings(false);
        var result = memoryManager.performMemoryHygiene(agentId, config).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"low_importance_cleaned\", \"agent_id\": \"%s\", \"importance_threshold\": %d, \"result\": %s}",
                            agentId, importanceThreshold, result),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "清理低重要性记忆失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理清理长时间未访问记忆操作
     * 注意：此功能已整合到 performMemoryHygiene 中
     */
    private ToolResult handleCleanUnaccessed(String agentId, int daysThreshold, int batchSize, long startTime) {
        // 使用自定义配置执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig()
                .setCleanLowImportance(false)
                .setCleanUnaccessed(true)
                .setMaxUnaccessedDays(daysThreshold)
                .setMergeSimilar(false)
                .setOptimizeEmbeddings(false);
        var result = memoryManager.performMemoryHygiene(agentId, config).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"unaccessed_cleaned\", \"agent_id\": \"%s\", \"days_threshold\": %d, \"result\": %s}",
                            agentId, daysThreshold, result),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "清理未访问记忆失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理合并相似记忆操作
     * 注意：此功能已整合到 performMemoryHygiene 中
     */
    private ToolResult handleMergeSimilar(String agentId, int similarityThreshold, int batchSize, long startTime) {
        // 使用自定义配置执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig()
                .setCleanLowImportance(false)
                .setCleanUnaccessed(false)
                .setMergeSimilar(true)
                .setSimilarityThreshold(similarityThreshold / 100.0)
                .setOptimizeEmbeddings(false);
        var result = memoryManager.performMemoryHygiene(agentId, config).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"similar_merged\", \"agent_id\": \"%s\", \"similarity_threshold\": %d, \"result\": %s}",
                            agentId, similarityThreshold, result),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "合并相似记忆失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理优化嵌入向量操作
     * 注意：此功能已整合到 performMemoryHygiene 中
     */
    private ToolResult handleOptimizeEmbeddings(String agentId, int batchSize, long startTime) {
        // 使用自定义配置执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig()
                .setCleanLowImportance(false)
                .setCleanUnaccessed(false)
                .setMergeSimilar(false)
                .setOptimizeEmbeddings(true);
        var result = memoryManager.performMemoryHygiene(agentId, config).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"embeddings_optimized\", \"agent_id\": \"%s\", \"result\": %s}",
                            agentId, result),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "优化嵌入向量失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    @Override
    public String getExample() {
        return "{\n  \"action\": \"perform_hygiene\",\n  \"agent_id\": \"agent_123\"\n}";
    }
}
