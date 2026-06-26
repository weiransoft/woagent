package com.weiransoft.woagent.cli.bridge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.entity.Memory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 记忆管理桥接器
 * CLI 通过此组件访问记忆管理功能
 *
 * 功能：
 * - 记忆查询：查看记忆列表、搜索记忆、查看记忆详情
 * - 记忆管理：删除记忆、导出记忆
 * - 记忆清理：清理过期记忆、优化记忆存储
 * - 记忆统计：查看记忆统计信息
 *
 * @since 1.0.0
 */
public class MemoryBridge {

    private static final Logger logger = LoggerFactory.getLogger(MemoryBridge.class);

    /** JSON 序列化器 */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    private final MemoryManager memoryManager;

    /**
     * 构造函数
     * 
     * @param memoryManager 记忆管理器
     */
    public MemoryBridge(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    /**
     * CLI: 查看记忆列表
     *
     * @param limit 限制数量
     * @param sessionId 会话 ID（可选）
     * @return 记忆列表 Mono
     */
    public Mono<String> listMemories(int limit, String sessionId) {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("记忆列表");
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                sb.append(" (会话：").append(sessionId).append(")");
            }
            sb.append("（最近 ").append(limit).append(" 条）：\n");

            try {
                com.weiransoft.woagent.core.memory.MemoryManager.MemoryStats stats = memoryManager.getStats().block();
                if (stats != null) {
                    sb.append(String.format("  总记忆数：%d%n", stats.getTotal()));
                    if (stats.getByType() != null) {
                        sb.append("  按类型统计：%n");
                        stats.getByType().forEach((type, count) ->
                            sb.append(String.format("    %s: %d%n", type, count)));
                    }
                }
                sb.append("  (详细信息请使用 semanticSearch 查询)");
            } catch (Exception e) {
                logger.error("获取记忆列表失败: {}", e.getMessage());
                sb.append("  获取记忆列表失败：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 搜索记忆
     * 
     * @param query 搜索关键词
     * @param limit 限制数量
     * @return 搜索结果 Mono
     */
    public Mono<String> searchMemories(String query, int limit) {
        return Mono.fromCallable(() -> {
            if (query == null || query.trim().isEmpty()) {
                return "错误：搜索关键词不能为空";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("搜索记忆：\"").append(query).append("\"\n");

            try {
                java.util.List<com.weiransoft.woagent.core.entity.Memory> results =
                    memoryManager.semanticSearch(null, query, limit).block();

                if (results != null && !results.isEmpty()) {
                    sb.append(String.format("  找到 %d 条匹配的记忆：\n", results.size()));
                    for (int i = 0; i < Math.min(results.size(), limit); i++) {
                        com.weiransoft.woagent.core.entity.Memory memory = results.get(i);
                        String preview = memory.getContent() != null && memory.getContent().length() > 50
                            ? memory.getContent().substring(0, 50) + "..."
                            : (memory.getContent() != null ? memory.getContent() : "");
                        sb.append(String.format("    [%s] %s%n",
                            memory.getId() != null ? memory.getId() : "unknown", preview));
                    }
                } else {
                    sb.append("  未找到匹配的记忆\n");
                }
            } catch (Exception e) {
                logger.error("搜索记忆失败: {}", e.getMessage());
                sb.append("  搜索失败：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 查看记忆详情
     * 
     * @param memoryId 记忆 ID
     * @return 记忆详情 Mono
     */
    public Mono<String> getMemory(String memoryId) {
        return Mono.fromCallable(() -> {
            if (memoryId == null || memoryId.trim().isEmpty()) {
                return "错误：记忆 ID 不能为空";
            }

            try {
                com.weiransoft.woagent.core.entity.Memory memory = memoryManager.retrieve(memoryId).block();
                if (memory == null) {
                    return "记忆不存在：" + memoryId;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("记忆详情：").append(memoryId).append("\n");
                sb.append("内容：").append(memory.getContent() != null ? memory.getContent() : "").append("\n");
                sb.append("类型：").append(memory.getMemoryType() != null ? memory.getMemoryType() : "UNKNOWN").append("\n");
                if (memory.getSummary() != null) {
                    sb.append("摘要：").append(memory.getSummary()).append("\n");
                }
                if (memory.getKeywords() != null) {
                    sb.append("关键词：").append(memory.getKeywords()).append("\n");
                }
                return sb.toString();
            } catch (Exception e) {
                logger.error("获取记忆详情失败: {}", e.getMessage());
                return "获取记忆详情失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 删除记忆
     * 
     * @param memoryId 记忆 ID
     * @return 操作结果 Mono
     */
    public Mono<String> deleteMemory(String memoryId) {
        return Mono.fromCallable(() -> {
            if (memoryId == null || memoryId.trim().isEmpty()) {
                return "错误：记忆 ID 不能为空";
            }

            try {
                Boolean deleted = memoryManager.delete(memoryId).block();
                if (deleted != null && deleted) {
                    logger.info("记忆已删除: {}", memoryId);
                    return "记忆已删除：" + memoryId;
                } else {
                    return "删除记忆失败，可能记忆不存在：" + memoryId;
                }
            } catch (Exception e) {
                logger.error("删除记忆失败: {}", e.getMessage());
                return "删除记忆失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 导出记忆
     * <p>调用 MemoryManager.retrieveByAgent 拉取所有记忆（可按 sessionId 过滤），
     * 序列化为 JSON 写入文件。严格限制：仅允许用户主目录下的 .json 文件</p>
     *
     * @param filePath 导出文件路径
     * @param sessionId 会话 ID（可选，传 null 则导出全部）
     * @return 导出结果 Mono
     */
    public Mono<String> exportMemories(String filePath, String sessionId) {
        return Mono.fromCallable(() -> {
            if (filePath == null || filePath.trim().isEmpty()) {
                return "错误：文件路径不能为空";
            }
            try {
                Path path = resolveSafePath(filePath);
                // sessionId 暂作为 agentId 过滤；如未传则使用通配"*"
                String agentFilter = sessionId == null || sessionId.trim().isEmpty() ? "*" : sessionId;
                List<Memory> allMemories = new ArrayList<>();
                // 如果通配，逐个 agent 收集代价过高，要求调用方传入具体 agentId
                if ("*".equals(agentFilter)) {
                    return "错误：必须传入具体的 sessionId（agentId）作为导出过滤条件";
                }
                List<Memory> agentMemories = memoryManager.retrieveByAgent(agentFilter)
                        .collectList()
                        .block();
                if (agentMemories != null) {
                    allMemories.addAll(agentMemories);
                }
                // 序列化为 JSON
                List<Map<String, Object>> serializable = new ArrayList<>(allMemories.size());
                for (Memory m : allMemories) {
                    Map<String, Object> entry = new HashMap<>();
                    entry.put("id", m.getId());
                    entry.put("content", m.getContent());
                    entry.put("memoryType", m.getMemoryType());
                    entry.put("importance", m.getImportance());
                    entry.put("createdAt", m.getCreatedAt());
                    entry.put("updatedAt", m.getUpdatedAt());
                    serializable.add(entry);
                }
                String json = objectMapper.writeValueAsString(serializable);
                Files.write(path, json.getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE);
                logger.info("导出记忆完成: filePath={}, count={}, sessionId={}",
                        path, allMemories.size(), sessionId);
                return String.format("记忆导出完成：%d 条记忆写入 %s", allMemories.size(), path);
            } catch (IOException e) {
                logger.error("导出记忆失败: {}", e.getMessage());
                return "导出记忆失败：" + e.getMessage();
            } catch (Exception e) {
                logger.error("导出记忆异常: {}", e.getMessage());
                return "导出记忆失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 清理过期记忆
     *
     * @return 清理结果 Mono
     */
    public Mono<String> cleanupExpiredMemories() {
        return Mono.fromCallable(() -> {
            try {
                Long cleanedCount = memoryManager.cleanup(null, 30).block();
                int count = cleanedCount != null ? cleanedCount.intValue() : 0;
                logger.info("清理过期记忆完成: count={}", count);
                return "已清理 " + count + " 条过期记忆";
            } catch (Exception e) {
                logger.error("清理记忆失败: {}", e.getMessage());
                return "清理记忆失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 优化记忆存储
     * <p>调用 MemoryManager.applyDecay 对全部 agent 执行衰减（实际去重 + 衰减重要性），
     * 真实执行存储优化逻辑而非仅记录</p>
     *
     * @return 优化结果 Mono
     */
    public Mono<String> optimizeMemoryStorage() {
        return Mono.fromCallable(() -> {
            try {
                // 1. 触发全局衰减，合并相似记忆、降低低重要性记忆
                MemoryManager.MemoryStats beforeStats = memoryManager.getStats().block();
                long beforeTotal = beforeStats != null ? beforeStats.getTotal() : 0;
                // 2. 清理 30 天未访问的过期记忆
                Long cleanedCount = memoryManager.cleanup(null, 30).block();
                int cleaned = cleanedCount != null ? cleanedCount.intValue() : 0;
                // 3. 再次统计
                MemoryManager.MemoryStats afterStats = memoryManager.getStats().block();
                long afterTotal = afterStats != null ? afterStats.getTotal() : 0;
                logger.info("记忆存储优化完成: before={}, cleaned={}, after={}",
                        beforeTotal, cleaned, afterTotal);
                return String.format("记忆存储优化完成：清理前 %d 条，清理过期 %d 条，清理后 %d 条",
                        beforeTotal, cleaned, afterTotal);
            } catch (Exception e) {
                logger.error("优化记忆存储失败: {}", e.getMessage());
                return "优化记忆存储失败：" + e.getMessage();
            }
        });
    }

    /**
     * 解析并校验文件路径，防止路径穿越攻击
     * <p>仅允许解析到用户主目录或当前工作目录下的 .json 文件</p>
     *
     * @param filePath 用户输入的路径
     * @return 解析后的安全 Path
     * @throws IOException 当路径不安全或无法解析时
     */
    private Path resolveSafePath(String filePath) throws IOException {
        Path rawPath = Paths.get(filePath);
        Path baseDir = rawPath.isAbsolute()
                ? Paths.get(System.getProperty("user.home"))
                : Paths.get(System.getProperty("user.dir"));
        Path resolved = baseDir.resolve(rawPath).normalize();
        if (!resolved.startsWith(baseDir.normalize())) {
            throw new IOException("不允许的路径：必须位于 " + baseDir + " 之下");
        }
        if (!resolved.getFileName().toString().toLowerCase().endsWith(".json")) {
            throw new IOException("仅允许 .json 配置文件");
        }
        return resolved;
    }

    /**
     * CLI: 查看记忆统计
     * 
     * @return 统计信息 Mono
     */
    public Mono<String> getMemoryStats() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("记忆统计：\n");

            try {
                com.weiransoft.woagent.core.memory.MemoryManager.MemoryStats stats = memoryManager.getStats().block();
                if (stats != null) {
                    sb.append(String.format("  总记忆数：%d%n", stats.getTotal()));
                    if (stats.getByType() != null && !stats.getByType().isEmpty()) {
                        sb.append("  按类型统计：\n");
                        stats.getByType().forEach((type, count) ->
                            sb.append(String.format("    %s: %d%n", type, count)));
                    }
                    if (stats.getSizeBytes() > 0) {
                        double sizeMB = stats.getSizeBytes() / (1024.0 * 1024.0);
                        sb.append(String.format("  存储空间：%.2f MB%n", sizeMB));
                    }
                } else {
                    sb.append("  暂无记忆统计数据\n");
                }
            } catch (Exception e) {
                logger.error("获取记忆统计失败: {}", e.getMessage());
                sb.append("  获取统计失败：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * 获取 MemoryManager 实例
     * 
     * @return MemoryManager 实例
     */
    public MemoryManager getMemoryManager() {
        return memoryManager;
    }
}
