package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP 服务器存储
 * 持久化存储 MCP 服务器的配置和状态
 * 
 * 功能：
 * - 持久化服务器配置
 * - 加载服务器配置
 * - 存储服务器状态
 * - 提供配置管理接口
 * 
 * 修复点（P1-7）：
 * - 使用 ${user.home}/.woagent/mcp_servers.json 作为默认路径
 * - 支持通过 McpServerProperties 配置自定义路径
 * - 自动创建目录（如果不存在）
 */
@Component
public class McpServerStore {

    private static final Logger logger = LoggerFactory.getLogger(McpServerStore.class);
    
    /**
     * 默认存储路径：${user.home}/.woagent/mcp_servers.json
     * 修复点（P1-7）：使用用户主目录下的固定路径，避免依赖运行时工作目录
     */
    private static final String DEFAULT_STORE_PATH = 
            System.getProperty("user.home") + File.separator + ".woagent" + File.separator + "mcp_servers.json";

    private final ObjectMapper objectMapper;
    private final String storePath;
    private final Map<String, McpServerConfig> serverConfigs;

    /**
     * 默认构造方法
     * 使用默认路径：${user.home}/.woagent/mcp_servers.json
     */
    public McpServerStore() {
        this(DEFAULT_STORE_PATH);
    }

    /**
     * 构造方法（支持自定义路径）
     * 
     * @param storePath 自定义存储路径
     */
    public McpServerStore(String storePath) {
        this.objectMapper = new ObjectMapper();
        this.storePath = storePath;
        this.serverConfigs = new ConcurrentHashMap<>();
        
        // 确保目录存在
        ensureDirectoryExists();
        
        // 加载配置文件
        loadFromFile();
    }

    /**
     * 确保存储目录存在
     * 如果目录不存在，则自动创建
     */
    private void ensureDirectoryExists() {
        try {
            Path path = Path.of(storePath);
            Path parentDir = path.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
                logger.info("创建 MCP 服务器配置目录: {}", parentDir);
            }
        } catch (IOException e) {
            logger.error("创建 MCP 服务器配置目录失败: {}", e.getMessage());
        }
    }

    /**
     * 保存服务器配置
     * 
     * @param serverName 服务器名称
     * @param config 服务器配置
     * @return 保存结果
     */
    public Mono<Boolean> saveServerConfig(String serverName, McpServerConfig config) {
        return Mono.fromCallable(() -> {
            serverConfigs.put(serverName, config);
            saveToFile();
            logger.info("保存 MCP 服务器配置: {}", serverName);
            return true;
        });
    }

    /**
     * 获取服务器配置
     * 
     * @param serverName 服务器名称
     * @return 服务器配置
     */
    public Mono<McpServerConfig> getServerConfig(String serverName) {
        return Mono.justOrEmpty(serverConfigs.get(serverName));
    }

    /**
     * 获取所有服务器配置
     * 
     * @return 服务器配置映射
     */
    public Mono<Map<String, McpServerConfig>> getAllServerConfigs() {
        return Mono.just(serverConfigs);
    }

    /**
     * 删除服务器配置
     * 
     * @param serverName 服务器名称
     * @return 删除结果
     */
    public Mono<Boolean> deleteServerConfig(String serverName) {
        return Mono.fromCallable(() -> {
            boolean removed = serverConfigs.remove(serverName) != null;
            if (removed) {
                saveToFile();
                logger.info("删除 MCP 服务器配置: {}", serverName);
            }
            return removed;
        });
    }

    /**
     * 从文件加载配置
     */
    private void loadFromFile() {
        try {
            File file = new File(storePath);
            if (file.exists() && file.length() > 0) {
                Map<String, McpServerConfig> configs = objectMapper.readValue(file, 
                        objectMapper.getTypeFactory().constructMapType(Map.class, String.class, McpServerConfig.class));
                serverConfigs.putAll(configs);
                logger.info("从文件加载 MCP 服务器配置: {} 个", configs.size());
            }
        } catch (IOException e) {
            logger.error("从文件加载 MCP 服务器配置失败: {}", e.getMessage());
        }
    }

    /**
     * 保存配置到文件
     */
    private void saveToFile() {
        try {
            File file = new File(storePath);
            objectMapper.writeValue(file, serverConfigs);
            logger.debug("保存 MCP 服务器配置到文件: {}", storePath);
        } catch (IOException e) {
            logger.error("保存 MCP 服务器配置到文件失败: {}", e.getMessage());
        }
    }

    /**
     * MCP 服务器配置类
     */
    public static class McpServerConfig {
        private String name;
        private String description;
        private Map<String, Object> capabilities;
        private Map<String, Object> settings;
        private Map<String, Object> resources;
        private Map<String, Object> prompts;
        private String state;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public Map<String, Object> getCapabilities() { return capabilities; }
        public void setCapabilities(Map<String, Object> capabilities) { this.capabilities = capabilities; }

        public Map<String, Object> getSettings() { return settings; }
        public void setSettings(Map<String, Object> settings) { this.settings = settings; }

        public Map<String, Object> getResources() { return resources; }
        public void setResources(Map<String, Object> resources) { this.resources = resources; }

        public Map<String, Object> getPrompts() { return prompts; }
        public void setPrompts(Map<String, Object> prompts) { this.prompts = prompts; }

        public String getState() { return state; }
        public void setState(String state) { this.state = state; }
    }
}
