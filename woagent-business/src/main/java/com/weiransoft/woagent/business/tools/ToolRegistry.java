package com.weiransoft.woagent.business.tools;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolManager;
import com.weiransoft.woagent.core.tool.ToolParameter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具注册表
 * 管理工具的注册、发现和生命周期
 * 实现 ToolManager 接口，供 woagent-plugins 等模块通过接口依赖
 *
 * 根据工具系统模块 PRD，ToolRegistry 负责：
 * - 工具注册：注册工具到系统
 * - 工具发现：发现系统中的工具
 * - 工具查询：根据名称或类别查询工具
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证工具映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class ToolRegistry implements ToolManager {

    private static final Logger logger = LoggerFactory.getLogger(ToolRegistry.class);

    /**
     * 工具存储（按名称索引）
     */
    private final Map<String, Tool> tools;

    /**
     * 工具分类索引
     */
    private final Map<String, Set<String>> categoryIndex;

    /**
     * 构造方法
     */
    public ToolRegistry() {
        this.tools = new ConcurrentHashMap<>();
        this.categoryIndex = new ConcurrentHashMap<>();
    }

    /**
     * 注册工具
     *
     * @param tool 工具实例
     * @return 是否成功 Mono
     */
    public Mono<Boolean> register(Tool tool) {
        return registerTool(tool);
    }

    /**
     * 实现 ToolManager 接口的注册方法
     *
     * @param tool 待注册的工具实例
     * @return 注册结果
     */
    @Override
    public Mono<Boolean> registerTool(Tool tool) {
        return Mono.fromCallable(() -> {
            if (tool == null) {
                throw new IllegalArgumentException("工具不能为空");
            }

            String name = tool.getName();
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("工具名称不能为空");
            }

            // 检查是否已存在
            if (tools.containsKey(name)) {
                logger.debug("工具已存在，跳过注册: {}", name);
                return false; // 已存在，返回 false
            }

            // 注册工具
            tools.put(name, tool);

            // 更新分类索引
            String category = tool.getCategory();
            categoryIndex.computeIfAbsent(category, k -> ConcurrentHashMap.newKeySet()).add(name);

            logger.info("注册工具: {} (类别: {}, 版本: {})", name, category, tool.getVersion());
            return true;
        });
    }

    /**
     * 注销工具
     *
     * @param toolName 工具名称
     * @return 是否成功 Mono
     */
    public Mono<Boolean> unregister(String toolName) {
        return unregisterTool(toolName);
    }

    /**
     * 实现 ToolManager 接口的注销方法
     *
     * @param toolName 待注销的工具名称
     * @return 注销结果
     */
    @Override
    public Mono<Boolean> unregisterTool(String toolName) {
        return Mono.fromCallable(() -> {
            Tool tool = tools.remove(toolName);
            if (tool == null) {
                return false;
            }

            // 更新分类索引
            String category = tool.getCategory();
            Set<String> categoryTools = categoryIndex.get(category);
            if (categoryTools != null) {
                categoryTools.remove(toolName);
            }

            logger.info("注销工具: {}", toolName);
            return true;
        });
    }

    /**
     * 获取工具
     * 
     * @param toolName 工具名称
     * @return 工具实例 Mono
     */
    public Mono<Tool> getTool(String toolName) {
        return Mono.justOrEmpty(tools.get(toolName));
    }

    /**
     * 检查工具是否存在
     * 
     * @param toolName 工具名称
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String toolName) {
        return Mono.just(tools.containsKey(toolName));
    }

    /**
     * 获取所有工具
     * 
     * @return 工具列表 Flux
     */
    public Flux<Tool> getAllTools() {
        return Flux.fromIterable(tools.values());
    }

    /**
     * 获取所有工具名称
     * 
     * @return 工具名称列表 Mono
     */
    public Mono<List<String>> getAllToolNames() {
        return Mono.just(new ArrayList<>(tools.keySet()));
    }

    /**
     * 按类别获取工具
     * 
     * @param category 工具类别
     * @return 工具列表 Flux
     */
    public Flux<Tool> getToolsByCategory(String category) {
        Set<String> toolNames = categoryIndex.get(category);
        if (toolNames == null || toolNames.isEmpty()) {
            return Flux.empty();
        }

        return Flux.fromIterable(toolNames)
                .map(tools::get)
                .filter(Objects::nonNull);
    }

    /**
     * 搜索工具
     * 根据名称或描述中的关键词搜索
     * 
     * @param keyword 关键词
     * @return 工具列表 Flux
     */
    public Flux<Tool> searchTools(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllTools();
        }

        String lowerKeyword = keyword.toLowerCase();
        return Flux.fromIterable(tools.values())
                .filter(tool -> {
                    String name = tool.getName().toLowerCase();
                    String desc = tool.getDescription().toLowerCase();
                    return name.contains(lowerKeyword) || desc.contains(lowerKeyword);
                });
    }

    /**
     * 获取危险工具列表
     * 
     * @return 危险工具列表 Flux
     */
    public Flux<Tool> getDangerousTools() {
        return Flux.fromIterable(tools.values())
                .filter(Tool::isDangerous);
    }

    /**
     * 获取工具数量
     * 
     * @return 工具数量
     */
    public int getToolCount() {
        return tools.size();
    }

    /**
     * 获取所有分类
     * 
     * @return 分类列表 Mono
     */
    public Mono<List<String>> getAllCategories() {
        return Mono.just(new ArrayList<>(categoryIndex.keySet()));
    }

    /**
     * 获取工具信息摘要
     * 
     * @param toolName 工具名称
     * @return 工具信息 Mono
     */
    public Mono<ToolInfo> getToolInfo(String toolName) {
        return getTool(toolName)
                .map(tool -> {
                    ToolInfo info = new ToolInfo();
                    info.setName(tool.getName());
                    info.setDescription(tool.getDescription());
                    info.setVersion(tool.getVersion());
                    info.setCategory(tool.getCategory());
                    info.setDangerous(tool.isDangerous());
                    info.setTimeoutMs(tool.getTimeoutMs());
                    info.setExample(tool.getExample());
                    info.setParameters(tool.getParameters());
                    return info;
                });
    }

    /**
     * 获取所有工具信息
     * 
     * @return 工具信息列表 Flux
     */
    public Flux<ToolInfo> getAllToolInfos() {
        return Flux.fromIterable(tools.keySet())
                .flatMap(this::getToolInfo);
    }

    /**
     * 清空所有工具
     */
    public void clear() {
        tools.clear();
        categoryIndex.clear();
        logger.info("清空所有工具");
    }

    /**
     * 工具信息类
     */
    public static class ToolInfo {
        private String name;
        private String description;
        private String version;
        private String category;
        private boolean dangerous;
        private long timeoutMs;
        private String example;
        private List<ToolParameter> parameters;

        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public boolean isDangerous() { return dangerous; }
        public void setDangerous(boolean dangerous) { this.dangerous = dangerous; }
        public long getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(long timeoutMs) { this.timeoutMs = timeoutMs; }
        public String getExample() { return example; }
        public void setExample(String example) { this.example = example; }
        public List<ToolParameter> getParameters() { return parameters; }
        public void setParameters(List<ToolParameter> parameters) { this.parameters = parameters; }
    }
}
