package com.weiransoft.woagent.business.toolmarket;

import com.weiransoft.woagent.business.skill.ClawHubClient;
import com.weiransoft.woagent.business.skill.SkillManager;
import com.weiransoft.woagent.business.mcp.McpManager;
import com.weiransoft.woagent.business.skillmarket.SkillMarketManager;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 工具市场管理器
 * 负责协调和管理各类工具
 * 是工具市场模块的核心组件
 * 
 * 功能特性：
 * - 集成 ClawHub 技能市场
 * - 支持 MCP 工具
 * - 统一的工具搜索和安装
 * 
 * 初始化说明：
 * - 使用异步初始化避免阻塞应用启动
 * - 通过 ApplicationReadyEvent 触发工具加载
 * - 提供加载状态指示
 */
@Component
public class ToolMarketManager {

    private static final Logger logger = LoggerFactory.getLogger(ToolMarketManager.class);

    /**
     * 技能管理器
     */
    private final SkillManager skillManager;

    /**
     * ClawHub 客户端
     */
    private final ClawHubClient clawHubClient;

    /**
     * MCP 管理器
     */
    private final McpManager mcpManager;

    /**
     * 技能市场管理器（统一市场）
     */
    private final SkillMarketManager skillMarketManager;

    /**
     * 已安装工具缓存
     */
    private final Map<String, ToolInfo> installedTools;

    /**
     * 工具加载状态标志
     */
    private final AtomicBoolean toolsLoaded = new AtomicBoolean(false);

    /**
     * 构造方法
     * @param skillManager 技能管理器
     * @param clawHubClient ClawHub 客户端
     * @param mcpManager MCP 管理器
     * @param skillMarketManager 技能市场管理器
     */
    public ToolMarketManager(SkillManager skillManager, 
                             ClawHubClient clawHubClient, 
                             McpManager mcpManager,
                             SkillMarketManager skillMarketManager) {
        this.skillManager = skillManager;
        this.clawHubClient = clawHubClient;
        this.mcpManager = mcpManager;
        this.skillMarketManager = skillMarketManager;
        this.installedTools = new ConcurrentHashMap<>();
        
        logger.info("工具市场管理器初始化完成，支持 ClawHub 和 MCP");
    }

    /**
     * 应用启动完成后异步初始化已安装工具
     * 使用 ApplicationReadyEvent 确保所有组件都已就绪
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (toolsLoaded.compareAndSet(false, true)) {
            logger.info("开始异步初始化已安装工具...");
            initInstalledToolsAsync()
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(
                    unused -> logger.info("已安装工具初始化完成"),
                    error -> logger.error("已安装工具初始化失败: {}", error.getMessage(), error)
                );
        }
    }

    /**
     * 异步初始化已安装工具
     * 从技能管理器和 MCP 管理器加载已安装的工具
     * 
     * @return 完成信号
     */
    private Mono<Void> initInstalledToolsAsync() {
        // 从技能管理器加载已安装的技能
        Mono<Void> loadSkills = skillManager.getInstalledSkills()
            .doOnNext(skills -> {
                for (var skill : skills) {
                    ToolInfo toolInfo = new ToolInfo();
                    toolInfo.setId(skill.getId());
                    toolInfo.setName(skill.getName());
                    toolInfo.setDescription(skill.getDescription());
                    toolInfo.setSource(ToolSource.CLAWHUB);
                    toolInfo.setCategory(skill.getCategory());
                    toolInfo.setVersion(skill.getVersion());
                    toolInfo.setAuthor(skill.getAuthor());
                    toolInfo.setInstalled(true);
                    toolInfo.setEnabled(skill.isEnabled());
                    toolInfo.setInstalledAt(Instant.now());
                    installedTools.put(skill.getId(), toolInfo);
                }
                logger.debug("从技能管理器加载了 {} 个工具", skills.size());
            })
            .then();

        // 从 MCP 服务器管理器加载 MCP 工具
        Mono<Void> loadMcpTools = mcpManager.getAllServers()
            .doOnNext(serversMap -> {
                serversMap.values().forEach(server -> {
                    server.getToolRegistry().getAllTools()
                        .subscribe(tool -> {
                            String toolId = "mcp:default:" + tool.getName();
                            ToolInfo toolInfo = new ToolInfo();
                            toolInfo.setId(toolId);
                            toolInfo.setName(tool.getName());
                            toolInfo.setDescription(tool.getDescription());
                            toolInfo.setSource(ToolSource.MCP);
                            toolInfo.setCategory(tool.getCategory());
                            toolInfo.setVersion(tool.getVersion());
                            toolInfo.setAuthor("system");
                            toolInfo.setInstalled(true);
                            toolInfo.setEnabled(true);
                            toolInfo.setInstalledAt(Instant.now());
                            installedTools.put(toolId, toolInfo);
                        });
                });
            })
            .then();

        return Mono.when(loadSkills, loadMcpTools)
            .doOnSuccess(unused -> 
                logger.info("工具初始化完成，共加载 {} 个工具", installedTools.size())
            );
    }

    /**
     * 搜索工具
     *
     * @param options 搜索选项
     * @return 工具信息列表
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "搜索工具",
            recordParameters = true,
            recordDuration = true,
            source = "tool-market-manager"
    )
    public Mono<List<ToolInfo>> searchTools(ToolSearchOptions options) {
        return Mono.fromCallable(() -> {
            logger.debug("搜索工具: {}", options);

            List<ToolInfo> result = new ArrayList<>();

            // 搜索 ClawHub 技能
            if (options.getSource() == null || options.getSource() == ToolSource.CLAWHUB) {
                var searchOptions = new ClawHubClient.SkillSearchOptions();
                searchOptions.setCategory(options.getCategory());
                searchOptions.setTags(options.getTags());
                searchOptions.setLimit(options.getLimit());
                searchOptions.setOffset(options.getOffset());

                var searchResult = clawHubClient.searchSkills(options.getQuery(), searchOptions).block();
                if (searchResult != null && searchResult.getSkills() != null) {
                    for (var skill : searchResult.getSkills()) {
                        ToolInfo toolInfo = new ToolInfo();
                        toolInfo.setId(skill.getId());
                        toolInfo.setName(skill.getName());
                        toolInfo.setDescription(skill.getDescription());
                        toolInfo.setSource(ToolSource.CLAWHUB);
                        toolInfo.setCategory(skill.getCategory());
                        toolInfo.setVersion(skill.getVersion());
                        toolInfo.setAuthor(skill.getAuthor());
                        toolInfo.setInstalled(installedTools.containsKey(skill.getId()));
                        toolInfo.setEnabled(installedTools.containsKey(skill.getId()) && installedTools.get(skill.getId()).isEnabled());
                        result.add(toolInfo);
                    }
                }
            }

            // 搜索 MCP 工具
            if (options.getSource() == null || options.getSource() == ToolSource.MCP) {
                mcpManager.getAllServers().block().values().forEach(server -> {
                    server.getToolRegistry().getAllTools().toIterable().forEach(tool -> {
                        if (matchesSearch(tool, options.getQuery(), options.getCategory(), options.getTags())) {
                            String toolId = "mcp:default:" + tool.getName();
                            ToolInfo toolInfo = new ToolInfo();
                            toolInfo.setId(toolId);
                            toolInfo.setName(tool.getName());
                            toolInfo.setDescription(tool.getDescription());
                            toolInfo.setSource(ToolSource.MCP);
                            toolInfo.setCategory(tool.getCategory());
                            toolInfo.setVersion(tool.getVersion());
                    toolInfo.setAuthor("system");
                            toolInfo.setInstalled(true);
                            toolInfo.setEnabled(true);
                            result.add(toolInfo);
                        }
                    });
                });
            }

            // 应用分页
            int start = options.getOffset();
            int end = start + options.getLimit();
            if (start >= result.size()) {
                return Collections.emptyList();
            }
            if (end > result.size()) {
                end = result.size();
            }

            return result.subList(start, end);
        });
    }

    /**
     * 检查工具是否匹配搜索条件
     * 支持模糊搜索（Levenshtein 距离）和标签匹配
     * 
     * @param tool 工具对象
     * @param query 搜索关键词
     * @param category 分类
     * @param tags 标签列表
     * @return 是否匹配
     */
    private boolean matchesSearch(Object tool, String query, String category, List<String> tags) {
        if (tool instanceof com.weiransoft.woagent.core.tool.Tool) {
            // MCP 工具匹配
            var mcpTool = (com.weiransoft.woagent.core.tool.Tool) tool;
            
            // 关键词匹配（名称、描述，支持模糊匹配）
            boolean queryMatch = query == null || query.isEmpty() ||
                matchesFuzzy(mcpTool.getName(), query) ||
                matchesFuzzy(mcpTool.getDescription(), query);
            
            // 分类过滤
            boolean categoryMatch = category == null || category.equals(mcpTool.getCategory());
            
            // 标签过滤（MCP 工具暂不支持标签）
            boolean tagsMatch = tags == null || tags.isEmpty();
            
            return queryMatch && categoryMatch && tagsMatch;
        } else if (tool instanceof ToolInfo) {
            // ToolInfo 匹配
            ToolInfo info = (ToolInfo) tool;
            
            // 关键词匹配（名称、描述，支持模糊匹配）
            boolean queryMatch = query == null || query.isEmpty() ||
                matchesFuzzy(info.getName(), query) ||
                matchesFuzzy(info.getDescription(), query);
            
            // 分类过滤
            boolean categoryMatch = category == null || category.equals(info.getCategory());
            
            // 标签过滤（检查工具标签与搜索标签的交集）
            boolean tagsMatch = tags == null || tags.isEmpty() || 
                (info.getTags() != null && info.getTags().stream().anyMatch(tags::contains));
            
            return queryMatch && categoryMatch && tagsMatch;
        }
        
        return false;
    }

    /**
     * 模糊匹配
     * 支持精确包含匹配和 Levenshtein 距离模糊匹配
     * 
     * @param text 目标文本
     * @param query 查询关键词
     * @return 是否匹配
     */
    private boolean matchesFuzzy(String text, String query) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        
        String lowerText = text.toLowerCase();
        String lowerQuery = query.toLowerCase();
        
        // 1. 精确包含匹配
        if (lowerText.contains(lowerQuery)) {
            return true;
        }
        
        // 2. 分词匹配（将查询按空格分词，任一词匹配即可）
        String[] queryWords = lowerQuery.split("\\s+");
        for (String word : queryWords) {
            if (word.length() >= 2 && lowerText.contains(word)) {
                return true;
            }
        }
        
        // 3. Levenshtein 距离模糊匹配（仅对较短文本）
        if (lowerQuery.length() >= 3 && lowerQuery.length() <= 20) {
            // 对文本中的每个单词进行模糊匹配
            String[] textWords = lowerText.split("\\s+");
            for (String word : textWords) {
                if (word.length() >= 2 && levenshteinDistance(word, lowerQuery) <= 2) {
                    return true;
                }
            }
        }
        
        return false;
    }

    /**
     * 计算 Levenshtein 编辑距离
     * 用于模糊匹配，衡量两个字符串的差异
     * 
     * @param s1 字符串1
     * @param s2 字符串2
     * @return 编辑距离
     */
    private int levenshteinDistance(String s1, String s2) {
        int len1 = s1.length();
        int len2 = s2.length();
        
        int[][] dp = new int[len1 + 1][len2 + 1];
        
        for (int i = 0; i <= len1; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= len2; j++) {
            dp[0][j] = j;
        }
        
        for (int i = 1; i <= len1; i++) {
            for (int j = 1; j <= len2; j++) {
                int cost = (s1.charAt(i - 1) == s2.charAt(j - 1)) ? 0 : 1;
                dp[i][j] = Math.min(
                    Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                );
            }
        }
        
        return dp[len1][len2];
    }

    /**
     * 获取已安装工具
     * @return 已安装工具列表
     */
    public Mono<List<ToolInfo>> getInstalledTools() {
        return Mono.just(new ArrayList<>(installedTools.values()));
    }

    /**
     * 安装工具
     *
     * @param toolId 工具ID
     * @return 工具信息
     */
    @Observe(
            eventType = ObserverEvent.EventType.SKILL_INSTALL,
            message = "安装工具: #toolId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "tool-market-manager"
    )
    public Mono<ToolInfo> installTool(String toolId) {
        return Mono.fromCallable(() -> {
            logger.debug("安装工具: {}", toolId);

            // 检查工具是否已安装
            if (installedTools.containsKey(toolId)) {
                logger.info("工具已安装，返回现有工具信息: {}", toolId);
                return installedTools.get(toolId);
            }

            // 安装 ClawHub 技能
            if (!toolId.startsWith("mcp:")) {
                // 获取技能信息
                var skillInfo = clawHubClient.getSkill(toolId).block();
                if (skillInfo == null) {
                    throw new RuntimeException("获取技能信息失败: " + toolId);
                }

                // 调用 SkillManager 的完整安装流程
                // SkillManager.installSkill 已经实现了：
                // 1. 风险评估
                // 2. 下载技能包
                // 3. 解压到指定目录
                // 4. 解析技能配置
                // 5. 注册到技能注册表
                // 6. 保存到数据库
                var installedSkill = skillManager.installSkill(skillInfo.getId(), skillInfo.getVersion(), "system").block();
                
                if (installedSkill != null) {
                    // 构建 ToolInfo 对象
                    ToolInfo toolInfo = new ToolInfo();
                    toolInfo.setId(installedSkill.getId());
                    toolInfo.setName(installedSkill.getName());
                    toolInfo.setDescription(installedSkill.getDescription());
                    toolInfo.setSource(ToolSource.CLAWHUB);
                    toolInfo.setCategory(installedSkill.getCategory());
                    toolInfo.setVersion(installedSkill.getVersion());
                    toolInfo.setAuthor(installedSkill.getAuthor());
                    toolInfo.setInstalled(true);
                    toolInfo.setEnabled(true);
                    toolInfo.setInstalledAt(Instant.now());
                    
                    // 缓存到已安装工具列表
                    installedTools.put(toolId, toolInfo);
                    logger.info("工具安装成功: {} (版本: {})", toolId, installedSkill.getVersion());
                    return toolInfo;
                } else {
                    throw new RuntimeException("技能安装失败: " + toolId);
                }
            }

            throw new RuntimeException("不支持的工具类型或安装失败: " + toolId);
        });
    }

    /**
     * 卸载工具
     *
     * @param toolId 工具ID
     * @return 完成信号
     */
    @Observe(
            eventType = ObserverEvent.EventType.SKILL_UNINSTALL,
            message = "卸载工具: #toolId",
            recordParameters = true,
            recordDuration = true,
            source = "tool-market-manager"
    )
    public Mono<Void> uninstallTool(String toolId) {
        return Mono.fromRunnable(() -> {
            logger.debug("卸载工具: {}", toolId);

            // 卸载 ClawHub 技能
            if (!toolId.startsWith("mcp:")) {
                skillManager.uninstallSkill(toolId).block();
            }

            // 从缓存中移除
            installedTools.remove(toolId);
        });
    }

    /**
     * 启用工具
     * @param toolId 工具ID
     * @return 完成信号
     */
    public Mono<Void> enableTool(String toolId) {
        return Mono.fromRunnable(() -> {
            logger.debug("启用工具: {}", toolId);

            ToolInfo toolInfo = installedTools.get(toolId);
            if (toolInfo != null) {
                toolInfo.setEnabled(true);

                // 启用 ClawHub 技能
                if (!toolId.startsWith("mcp:")) {
                    skillManager.enableSkill(toolId).block();
                }
            }
        });
    }

    /**
     * 禁用工具
     * @param toolId 工具ID
     * @return 完成信号
     */
    public Mono<Void> disableTool(String toolId) {
        return Mono.fromRunnable(() -> {
            logger.debug("禁用工具: {}", toolId);

            ToolInfo toolInfo = installedTools.get(toolId);
            if (toolInfo != null) {
                toolInfo.setEnabled(false);

                // 禁用 ClawHub 技能
                if (!toolId.startsWith("mcp:")) {
                    skillManager.disableSkill(toolId).block();
                }
            }
        });
    }

    /**
     * 获取工具信息
     * @param toolId 工具ID
     * @return 工具信息
     */
    public Mono<ToolInfo> getToolInfo(String toolId) {
        return Mono.justOrEmpty(installedTools.get(toolId));
    }

    /**
     * 获取统计信息
     * @return 统计信息
     */
    public Mono<ToolStats> getStats() {
        return Mono.fromCallable(() -> {
            ToolStats stats = new ToolStats();
            stats.setTotalTools(installedTools.size());
            stats.setInstalledTools(installedTools.size());

            // 按来源统计
            Map<ToolSource, Integer> bySource = new HashMap<>();
            for (ToolInfo tool : installedTools.values()) {
                bySource.put(tool.getSource(), bySource.getOrDefault(tool.getSource(), 0) + 1);
            }
            stats.setBySource(bySource);

            // 按分类统计
            Map<String, Integer> byCategory = new HashMap<>();
            for (ToolInfo tool : installedTools.values()) {
                if (tool.getCategory() != null) {
                    byCategory.put(tool.getCategory(), byCategory.getOrDefault(tool.getCategory(), 0) + 1);
                }
            }
            stats.setByCategory(byCategory);

            stats.setLastSync(Instant.now());
            return stats;
        });
    }
}
