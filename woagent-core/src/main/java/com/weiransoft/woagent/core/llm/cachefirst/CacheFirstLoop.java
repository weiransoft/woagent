package com.weiransoft.woagent.core.llm.cachefirst;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;

/**
 * 缓存优先循环 — Reasonix Pillar 1 的 Java 实现
 *
 * 核心设计理念：
 * DeepSeek 的前缀缓存是基于字节精确匹配的。如果新请求的字节前缀与上一次请求完全相同，
 * 则该匹配部分的 Token 不收费（仅收约 10% 费用）。
 *
 * 本类将 CacheFirstContextManager 的三区域上下文（不可变前缀 + 仅追加日志 + 易失草稿）
 * 与 LLMService 的调用流程集成，确保：
 *
 * 1. 每轮调用前清空易失草稿（scratch），避免 R1 推理链污染缓存前缀
 * 2. 调用后将 assistant 响应追加到仅追加日志，保持前缀字节一致性
 * 3. 支持缓存命中统计（prompt_cache_hit_tokens / prompt_cache_miss_tokens）
 * 4. 支持工具调用结果追加到日志
 *
 * 典型使用流程：
 * <pre>
 * CacheFirstLoop loop = new CacheFirstLoop(contextManager, llmService);
 * loop.initialize(systemPrompt, toolSpecs, fewShots);  // 构建并冻结不可变前缀
 * loop.turn("用户消息");                                 // 执行一轮对话
 * loop.appendToolResult("tool_name", "工具结果");        // 追加工具调用结果
 * loop.turn("继续消息");                                 // 下一轮对话
 * </pre>
 *
 * 线程安全说明：
 * - 依赖 CacheFirstContextManager 的 ReadWriteLock 保证并发安全
 * - turn() 方法本身不是线程安全的，调用方需保证串行调用
 *
 * @author woagent
 */
public class CacheFirstLoop {

    private static final Logger logger = LoggerFactory.getLogger(CacheFirstLoop.class);

    /** 缓存优先上下文管理器 */
    private final CacheFirstContextManager contextManager;

    /** LLM 服务实例 */
    private final LLMService llmService;

    /** 当前轮次编号（从 0 开始） */
    private int turnNumber;

    /** 累计缓存命中 Token 数 */
    private long totalCacheHitTokens;

    /** 累计缓存未命中 Token 数 */
    private long totalCacheMissTokens;

    /** 累计成本（美元） */
    private double totalCostUsd;

    /**
     * 构造缓存优先循环
     *
     * @param contextManager 缓存优先上下文管理器
     * @param llmService     LLM 服务实例（通常为 DeepSeekLLMService）
     */
    public CacheFirstLoop(CacheFirstContextManager contextManager, LLMService llmService) {
        this.contextManager = contextManager;
        this.llmService = llmService;
        this.turnNumber = 0;
        this.totalCacheHitTokens = 0;
        this.totalCacheMissTokens = 0;
        this.totalCostUsd = 0.0;
        logger.info("CacheFirstLoop 初始化完成, sessionId={}", contextManager.getSessionId());
    }

    /**
     * 初始化不可变前缀
     * 将系统提示词、工具定义、few-shot 示例添加到不可变前缀并冻结
     *
     * 注意：此方法只能在会话开始时调用一次，冻结后不可再修改前缀
     *
     * @param systemPrompt 系统提示词（不可为空）
     * @param toolSpecs    工具定义 JSON 字符串（可为空）
     * @param fewShots     few-shot 示例列表（可为空）
     */
    public void initialize(String systemPrompt, String toolSpecs, List<String> fewShots) {
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            contextManager.addToPrefix("system", systemPrompt);
        }
        if (toolSpecs != null && !toolSpecs.isEmpty()) {
            contextManager.addToPrefix("system", toolSpecs);
        }
        if (fewShots != null) {
            for (String shot : fewShots) {
                if (shot != null && !shot.isEmpty()) {
                    contextManager.addToPrefix("user", shot);
                }
            }
        }
        contextManager.freezePrefix();
        logger.info("不可变前缀已初始化并冻结, prefixSize={}, hash={}",
                contextManager.getPrefixSize(), contextManager.getPrefixHash());
    }

    /**
     * 执行一轮对话
     *
     * 流程：
     * 1. 清空易失草稿（确保不污染缓存前缀）
     * 2. 将用户消息追加到仅追加日志
     * 3. 构建完整的消息列表（不可变前缀 + 仅追加日志）
     * 4. 调用 LLM 服务
     * 5. 将 assistant 响应追加到仅追加日志
     * 6. 记录缓存命中统计和成本
     *
     * @param userMessage 用户消息内容
     * @return LLM 响应
     */
    public Mono<LLMResponse> turn(String userMessage) {
        return turn(userMessage, Map.of());
    }

    /**
     * 执行一轮对话（带额外参数）
     *
     * @param userMessage 用户消息内容
     * @param parameters  额外参数（支持 "model" 键覆盖模型）
     * @return LLM 响应
     */
    public Mono<LLMResponse> turn(String userMessage, Map<String, Object> parameters) {
        // 步骤1：清空易失草稿，确保 R1 推理链和临时状态不会污染缓存前缀
        contextManager.clearScratch();

        // 步骤2：将用户消息追加到仅追加日志
        contextManager.appendToLog("user", userMessage);

        // 步骤3：构建完整的消息列表（不可变前缀 + 仅追加日志，不含易失草稿）
        List<Map<String, String>> messages = contextManager.buildMessages();

        turnNumber++;
        logger.debug("开始第 {} 轮对话, totalMessages={}, prefixSize={}, logSize={}",
                turnNumber, messages.size(), contextManager.getPrefixSize(), contextManager.getLogSize());

        // 步骤4：调用 LLM 服务（使用缓存优先格式化消息）
        return llmService.chatWithCacheFirstMessages(messages, parameters)
                .map(response -> {
                    // 步骤5：将 assistant 响应追加到仅追加日志
                    if (response.success() && response.content() != null) {
                        contextManager.appendToLog("assistant", response.content());
                    }

                    // 步骤6：记录缓存命中统计和成本
                    recordTurnStats(response);

                    logger.debug("第 {} 轮对话完成, promptTokens={}, completionTokens={}, cost=${:.4f}",
                            turnNumber, response.promptTokens(), response.completionTokens(), response.cost());

                    return response;
                });
    }

    /**
     * 追加工具调用结果到仅追加日志
     * 工具调用结果以 assistant + tool 角色对的形式追加
     *
     * @param toolCallContent assistant 的工具调用内容
     * @param toolResult      工具返回的结果
     */
    public void appendToolResult(String toolCallContent, String toolResult) {
        contextManager.appendToLog("assistant", toolCallContent);
        contextManager.appendToLog("tool", toolResult);
        logger.debug("追加工具调用结果, toolCallLen={}, toolResultLen={}",
                toolCallContent != null ? toolCallContent.length() : 0,
                toolResult != null ? toolResult.length() : 0);
    }

    /**
     * 追加用户消息到日志（不触发 LLM 调用）
     * 用于在多轮对话中手动追加消息
     *
     * @param role    消息角色
     * @param content 消息内容
     */
    public void appendMessage(String role, String content) {
        contextManager.appendToLog(role, content);
    }

    /**
     * 记录本轮统计信息
     * 从 LLMResponse 的 metadata 中提取缓存命中数据
     *
     * @param response LLM 响应
     */
    private void recordTurnStats(LLMResponse response) {
        if (response.metadata() != null) {
            Object cacheHit = response.metadata().get("prompt_cache_hit_tokens");
            Object cacheMiss = response.metadata().get("prompt_cache_miss_tokens");
            if (cacheHit instanceof Number) {
                totalCacheHitTokens += ((Number) cacheHit).longValue();
            }
            if (cacheMiss instanceof Number) {
                totalCacheMissTokens += ((Number) cacheMiss).longValue();
            }
        }
        totalCostUsd += response.cost();
    }

    /**
     * 获取缓存命中率
     * 计算公式：cacheHitTokens / (cacheHitTokens + cacheMissTokens)
     *
     * @return 缓存命中率（0.0 ~ 1.0），无数据时返回 0.0
     */
    public double getCacheHitRate() {
        long total = totalCacheHitTokens + totalCacheMissTokens;
        if (total == 0) {
            return 0.0;
        }
        return (double) totalCacheHitTokens / total;
    }

    /**
     * 获取缓存统计摘要
     *
     * @return 包含所有统计指标的 Map
     */
    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("sessionId", contextManager.getSessionId());
        stats.put("turnNumber", turnNumber);
        stats.put("cacheHitTokens", totalCacheHitTokens);
        stats.put("cacheMissTokens", totalCacheMissTokens);
        stats.put("cacheHitRate", getCacheHitRate());
        stats.put("totalCostUsd", totalCostUsd);
        stats.put("prefixSize", contextManager.getPrefixSize());
        stats.put("logSize", contextManager.getLogSize());
        stats.put("prefixFrozen", contextManager.isPrefixFrozen());
        stats.put("prefixHash", contextManager.getPrefixHash());
        return stats;
    }

    /**
     * 验证不可变前缀的完整性
     * 检测前缀是否被意外修改，确保缓存命中的一致性
     *
     * @return true 表示前缀完整
     */
    public boolean verifyIntegrity() {
        return contextManager.verifyPrefixIntegrity();
    }

    /**
     * 获取缓存优先上下文管理器
     *
     * @return 上下文管理器实例
     */
    public CacheFirstContextManager getContextManager() {
        return contextManager;
    }

    /**
     * 获取当前轮次编号
     *
     * @return 轮次编号（从 0 开始）
     */
    public int getTurnNumber() {
        return turnNumber;
    }

    /**
     * 获取累计缓存命中 Token 数
     *
     * @return 缓存命中 Token 数
     */
    public long getTotalCacheHitTokens() {
        return totalCacheHitTokens;
    }

    /**
     * 获取累计缓存未命中 Token 数
     *
     * @return 缓存未命中 Token 数
     */
    public long getTotalCacheMissTokens() {
        return totalCacheMissTokens;
    }

    /**
     * 获取累计成本
     *
     * @return 成本（美元）
     */
    public double getTotalCostUsd() {
        return totalCostUsd;
    }

    @Override
    public String toString() {
        return "CacheFirstLoop{" +
                "sessionId='" + contextManager.getSessionId() + '\'' +
                ", turn=" + turnNumber +
                ", cacheHitRate=" + String.format("%.2f%%", getCacheHitRate() * 100) +
                ", cost=$" + String.format("%.4f", totalCostUsd) +
                '}';
    }
}
