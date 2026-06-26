package com.weiransoft.woagent.business.tools.memory;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * 记忆关联工具
 * 管理记忆之间的关联关系，支持关联的添加、移除、获取和自动建立
 * 
 * 根据工具系统模块 PRD，MemoryAssociationTool 提供：
 * - 记忆关联的添加和移除
 * - 关联强度管理
 * - 双向关联建立
 * - 基于相似度的自动关联
 */
@RegisterTool(
        name = "memory_associate",
        description = "管理记忆之间的关联关系，支持关联的添加、移除、获取和自动建立",
        version = "1.0.0",
        category = "memory",
        dangerous = false,
        timeoutMs = 30000,
        priority = 1
)
@Component
public class MemoryAssociationTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(MemoryAssociationTool.class);

    private final MemoryManager memoryManager;

    public MemoryAssociationTool(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    public String getToolId() {
        return "memory_associate";
    }

    @Override
    public String getName() {
        return "memory_associate";
    }

    @Override
    public String getDescription() {
        return "管理记忆之间的关联关系，支持关联的添加、移除、获取和自动建立";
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
        params.add(ToolParameter.string("action", "操作类型: add_relation, remove_relation, get_relations, auto_establish_relations, get_related_memories", true));
        params.add(ToolParameter.string("memory_id", "记忆ID", true));
        params.add(ToolParameter.string("related_memory_id", "关联记忆ID (用于 add_relation 和 remove_relation 操作)", false));
        params.add(ToolParameter.string("agent_id", "智能体ID (用于 auto_establish_relations 操作)", false));
        params.add(ToolParameter.integer("strength", "关联强度 (0-100，用于 add_relation 操作)", false));
        params.add(ToolParameter.integer("limit", "返回结果数量限制", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            try {
                // 从上下文获取参数
                String action = context.getStringParameter("action");
                String memoryId = context.getStringParameter("memory_id");
                int limit = context.getIntegerParameter("limit", 10);

                switch (action) {
                    case "add_relation":
                        String relatedMemoryId = context.getStringParameter("related_memory_id");
                        Integer strength = context.getIntegerParameter("strength", 50);
                        return handleAddRelation(memoryId, relatedMemoryId, strength, startTime);
                    case "remove_relation":
                        relatedMemoryId = context.getStringParameter("related_memory_id");
                        return handleRemoveRelation(memoryId, relatedMemoryId, startTime);
                    case "get_relations":
                        return handleGetRelations(memoryId, startTime);
                    case "auto_establish_relations":
                        String agentId = context.getStringParameter("agent_id");
                        return handleAutoEstablishRelations(agentId, memoryId, limit, startTime);
                    case "get_related_memories":
                        return handleGetRelatedMemories(memoryId, limit, startTime);
                    default:
                        return ToolResult.failure(getName(), "不支持的操作类型: " + action, 
                                System.currentTimeMillis() - startTime);
                }

            } catch (Exception e) {
                logger.error("执行关联操作失败: {}", e.getMessage());
                return ToolResult.failure(getName(), "执行失败: " + e.getMessage(), 
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 处理添加关联操作
     */
    private ToolResult handleAddRelation(String memoryId, String relatedMemoryId, int strength, long startTime) {
        if (relatedMemoryId == null || relatedMemoryId.isEmpty()) {
            return ToolResult.failure(getName(), "关联记忆ID不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        var result = memoryManager.addRelatedMemory(memoryId, relatedMemoryId, strength / 100.0).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"relation_added\", \"memory_id\": \"%s\", \"related_memory_id\": \"%s\", \"strength\": %d}",
                            memoryId, relatedMemoryId, strength),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "添加关联失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理移除关联操作
     */
    private ToolResult handleRemoveRelation(String memoryId, String relatedMemoryId, long startTime) {
        if (relatedMemoryId == null || relatedMemoryId.isEmpty()) {
            return ToolResult.failure(getName(), "关联记忆ID不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        var result = memoryManager.removeRelatedMemory(memoryId, relatedMemoryId).block();
        if (result != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"status\": \"relation_removed\", \"memory_id\": \"%s\", \"related_memory_id\": \"%s\"}",
                            memoryId, relatedMemoryId),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "移除关联失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理获取关联操作
     */
    private ToolResult handleGetRelations(String memoryId, long startTime) {
        var relations = memoryManager.getRelatedMemories(memoryId, 20).block();
        if (relations != null) {
            return ToolResult.success(getName(), formatRelatedMemories(relations), 
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "获取关联失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理自动建立关联操作
     */
    private ToolResult handleAutoEstablishRelations(String agentId, String memoryId, int limit, long startTime) {
        if (memoryId == null || memoryId.isEmpty()) {
            return ToolResult.failure(getName(), "记忆ID不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        int count = memoryManager.autoRelateMemories(memoryId, 0.7).block();
        return ToolResult.success(getName(), 
                String.format("{\"status\": \"relations_established\", \"memory_id\": \"%s\", \"count\": %d}",
                        memoryId, count),
                System.currentTimeMillis() - startTime);
    }

    /**
     * 处理获取相关记忆操作
     */
    private ToolResult handleGetRelatedMemories(String memoryId, int limit, long startTime) {
        var relatedMemories = memoryManager.getRelatedMemories(memoryId, limit).block();
        if (relatedMemories != null) {
            return ToolResult.success(getName(), formatRelatedMemories(relatedMemories), 
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "获取相关记忆失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 格式化相关记忆为JSON字符串
     */
    private String formatRelatedMemories(List<Memory> memories) {
        if (memories == null || memories.isEmpty()) {
            return "[]";
        }

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < memories.size(); i++) {
            Memory memory = memories.get(i);
            
            sb.append("{\"memory_id\": \"")
              .append(memory.getId())
              .append("\", \"content\": \"")
              .append(memory.getContent() != null ? memory.getContent().replace("\"", "\\\"").replace("\n", "\\n") : "")
              .append("\", \"type\": \"")
              .append(memory.getMemoryType())
              .append("\"}");
            if (i < memories.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    @Override
    public String getExample() {
        return "{\n  \"action\": \"add_relation\",\n  \"memory_id\": \"mem_123\",\n  \"related_memory_id\": \"mem_456\",\n  \"strength\": 80\n}";
    }
}
