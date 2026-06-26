package com.weiransoft.woagent.business.tools.memory;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 记忆管理工具
 * 封装核心记忆操作，支持存储、检索、搜索等功能
 * 
 * 根据工具系统模块 PRD，MemoryManagerTool 提供：
 * - 存储各种类型的记忆
 * - 检索指定记忆
 * - 语义搜索和混合搜索
 * - 工作记忆管理
 */
@RegisterTool(
        name = "memory_manage",
        description = "管理智能体的记忆，支持存储、检索、搜索等操作",
        version = "1.0.0",
        category = "memory",
        dangerous = false,
        timeoutMs = 30000,
        priority = 1
)
@Component
public class MemoryManagerTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(MemoryManagerTool.class);

    private final MemoryManager memoryManager;

    public MemoryManagerTool(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    public String getToolId() {
        return "memory_manage";
    }

    @Override
    public String getName() {
        return "memory_manage";
    }

    @Override
    public String getDescription() {
        return "管理智能体的记忆，支持存储、检索、搜索等操作";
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
        params.add(ToolParameter.string("action", "操作类型: store, retrieve, search, semantic_search, hybrid_search, clear_working", true));
        params.add(ToolParameter.string("agent_id", "智能体ID", true));
        params.add(ToolParameter.string("memory_id", "记忆ID (用于retrieve操作)", false));
        params.add(ToolParameter.string("memory_type", "记忆类型: EPISODIC, SEMANTIC, PROCEDURAL, WORKING (用于store操作)", false));
        params.add(ToolParameter.string("content", "记忆内容 (用于store操作)", false));
        params.add(ToolParameter.string("context", "记忆上下文 (用于store操作)", false));
        params.add(ToolParameter.string("keywords", "关键词 (用于store和hybrid_search操作)", false));
        params.add(ToolParameter.string("query", "搜索查询文本 (用于search操作)", false));
        params.add(ToolParameter.integer("limit", "返回结果数量限制", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            try {
                String action = context.getStringParameter("action");
                String agentId = context.getStringParameter("agent_id");
                int limit = context.getIntegerParameter("limit", 10);

                switch (action) {
                    case "store":
                        return handleStore(context, agentId, startTime);
                    case "retrieve":
                        return handleRetrieve(context, agentId, startTime);
                    case "search":
                        return handleSearch(context, agentId, limit, startTime);
                    case "semantic_search":
                        return handleSemanticSearch(context, agentId, limit, startTime);
                    case "hybrid_search":
                        return handleHybridSearch(context, agentId, limit, startTime);
                    case "clear_working":
                        return handleClearWorking(agentId, startTime);
                    default:
                        return ToolResult.failure(getName(), "不支持的操作类型: " + action, 
                                System.currentTimeMillis() - startTime);
                }

            } catch (Exception e) {
                logger.error("执行记忆操作失败: {}", e.getMessage());
                return ToolResult.failure(getName(), "执行失败: " + e.getMessage(), 
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 处理存储记忆操作
     */
    private ToolResult handleStore(ToolExecutionContext context, String agentId, long startTime) {
        String memoryType = context.getStringParameter("memory_type", "EPISODIC");
        String content = context.getStringParameter("content");
        String contextStr = context.getStringParameter("context", "");
        String keywords = context.getStringParameter("keywords", "");

        if (content == null || content.isEmpty()) {
            return ToolResult.failure(getName(), "记忆内容不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        Memory memory = new Memory();
        memory.setAgentId(agentId);
        memory.setMemoryType(memoryType);
        memory.setContent(content);
        memory.setContext(contextStr);
        memory.setKeywords(keywords);
        memory.setCreatedAt(Instant.now());
        memory.setUpdatedAt(Instant.now());

        Memory savedMemory = memoryManager.store(memory).block();

        if (savedMemory != null) {
            return ToolResult.success(getName(), 
                    "{\"memory_id\": \"" + savedMemory.getId() + "\", \"status\": \"stored\"}", 
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "存储记忆失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理检索记忆操作
     */
    private ToolResult handleRetrieve(ToolExecutionContext context, String agentId, long startTime) {
        String memoryId = context.getStringParameter("memory_id");

        if (memoryId == null || memoryId.isEmpty()) {
            return ToolResult.failure(getName(), "记忆ID不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        Memory memory = memoryManager.retrieve(memoryId).block();

        if (memory != null) {
            return ToolResult.success(getName(), 
                    "{\"id\": \"" + memory.getId() + "\", \"type\": \"" + memory.getMemoryType() + "\", \"content\": \"" + memory.getContent() + "\", \"context\": \"" + memory.getContext() + "\"}", 
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "记忆不存在", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理搜索操作
     */
    private ToolResult handleSearch(ToolExecutionContext context, String agentId, int limit, long startTime) {
        String query = context.getStringParameter("query");

        if (query == null || query.isEmpty()) {
            return ToolResult.failure(getName(), "搜索查询文本不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        List<Memory> results = memoryManager.semanticSearch(agentId, query, limit).block();
        return ToolResult.success(getName(), formatMemoryList(results), 
                System.currentTimeMillis() - startTime);
    }

    /**
     * 处理语义搜索操作
     */
    private ToolResult handleSemanticSearch(ToolExecutionContext context, String agentId, int limit, long startTime) {
        String query = context.getStringParameter("query");

        if (query == null || query.isEmpty()) {
            return ToolResult.failure(getName(), "搜索查询文本不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        List<Memory> results = memoryManager.semanticSearch(agentId, query, limit).block();
        return ToolResult.success(getName(), formatMemoryList(results), 
                System.currentTimeMillis() - startTime);
    }

    /**
     * 处理混合搜索操作
     */
    private ToolResult handleHybridSearch(ToolExecutionContext context, String agentId, int limit, long startTime) {
        String query = context.getStringParameter("query");
        String keywordsStr = context.getStringParameter("keywords", "");
        List<String> keywords = keywordsStr.isEmpty() ? List.of() : List.of(keywordsStr.split(","));

        if (query == null || query.isEmpty()) {
            return ToolResult.failure(getName(), "搜索查询文本不能为空", 
                    System.currentTimeMillis() - startTime);
        }

        List<Memory> results = memoryManager.hybridSearch(agentId, query, keywords, limit).block();
        return ToolResult.success(getName(), formatMemoryList(results), 
                System.currentTimeMillis() - startTime);
    }

    /**
     * 处理清理工作记忆操作
     */
    private ToolResult handleClearWorking(String agentId, long startTime) {
        memoryManager.clearWorkingMemory(agentId);
        return ToolResult.success(getName(), "{\"status\": \"working_memory_cleared\"}", 
                System.currentTimeMillis() - startTime);
    }

    /**
     * 格式化记忆列表为JSON字符串
     */
    private String formatMemoryList(List<Memory> memories) {
        if (memories == null || memories.isEmpty()) {
            return "[]";
        }

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < memories.size(); i++) {
            Memory memory = memories.get(i);
            sb.append("{\"id\": \"").append(memory.getId()).append("\", ");
            sb.append("\"type\": \"").append(memory.getMemoryType()).append("\", ");
            sb.append("\"content\": \"").append(memory.getContent().replace("\"", "\\\"").replace("\n", "\\n")).append("\", ");
            sb.append("\"context\": \"").append(memory.getContext() != null ? memory.getContext().replace("\"", "\\\"").replace("\n", "\\n") : "").append("\"");
            sb.append("}");
            if (i < memories.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    @Override
    public String getExample() {
        return "{\n  \"action\": \"store\",\n  \"agent_id\": \"agent_123\",\n  \"memory_type\": \"EPISODIC\",\n  \"content\": \"今天讨论了项目计划\",\n  \"context\": \"团队会议\",\n  \"keywords\": \"项目,计划,会议\"\n}";
    }
}
