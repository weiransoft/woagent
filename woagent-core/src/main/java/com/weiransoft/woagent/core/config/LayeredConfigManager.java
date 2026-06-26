package com.weiransoft.woagent.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.yaml.snakeyaml.Yaml;

/**
 * 四层配置管理器
 * 实现系统层、应用层、用户层、任务层的分层配置管理
 * 
 * 配置层级：
 * - 系统层：YAML 文件存储（~/.WoAgent/config.yaml）
 * - 应用层：数据库存储（app_config 表）
 * - 用户层：数据库存储（user_config 表）
 * - 任务层：动态配置（内存/临时存储）
 */
@Component
public class LayeredConfigManager {

    private static final Logger log = LoggerFactory.getLogger(LayeredConfigManager.class);

    /**
     * 配置层级枚举
     */
    public enum ConfigLayer {
        SYSTEM("系统层", 1),
        APPLICATION("应用层", 2),
        USER("用户层", 3),
        TASK("任务层", 4);

        private final String displayName;
        private final int priority;

        ConfigLayer(String displayName, int priority) {
            this.displayName = displayName;
            this.priority = priority;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getPriority() {
            return priority;
        }
    }

    /**
     * 系统配置文件路径
     */
    @Value("${WoAgent.config.path:~/.WoAgent/config.yaml}")
    private String systemConfigPath;

    /**
     * 系统层配置缓存
     */
    private final Map<String, ConfigEntry> systemConfigs = new ConcurrentHashMap<>();

    /**
     * 应用层配置缓存
     */
    private final Map<String, ConfigEntry> applicationConfigs = new ConcurrentHashMap<>();

    /**
     * 用户层配置缓存
     */
    private final Map<String, Map<String, ConfigEntry>> userConfigs = new ConcurrentHashMap<>();

    /**
     * 任务层配置缓存
     */
    private final Map<String, Map<String, ConfigEntry>> taskConfigs = new ConcurrentHashMap<>();

    /**
     * 配置版本历史
     */
    private final Map<String, ConfigHistory> configHistory = new ConcurrentHashMap<>();

    /**
     * 初始化配置管理器
     */
    @PostConstruct
    public void init() {
        loadSystemConfig();
        log.info("四层配置管理器初始化完成");
    }

    /**
     * 加载系统配置
     */
    private void loadSystemConfig() {
        try {
            Path configPath = expandPath(systemConfigPath);
            if (Files.exists(configPath)) {
                String content = Files.readString(configPath);
                parseYamlConfig(content, systemConfigs, ConfigLayer.SYSTEM);
                log.info("系统配置加载完成: {}", configPath);
            } else {
                log.info("系统配置文件不存在，使用默认配置: {}", configPath);
                initDefaultSystemConfig();
            }
        } catch (IOException e) {
            log.warn("加载系统配置失败: {}", e.getMessage());
            initDefaultSystemConfig();
        }
    }

    /**
     * 初始化默认系统配置
     */
    private void initDefaultSystemConfig() {
        systemConfigs.put("system.name", new ConfigEntry("system.name", "WoAgent", ConfigLayer.SYSTEM));
        systemConfigs.put("system.version", new ConfigEntry("system.version", "1.0.0", ConfigLayer.SYSTEM));
        systemConfigs.put("system.environment", new ConfigEntry("system.environment", "development", ConfigLayer.SYSTEM));
        systemConfigs.put("system.debug", new ConfigEntry("system.debug", "false", ConfigLayer.SYSTEM));
    }

    /**
     * 解析 YAML 配置
     */
    private void parseYamlConfig(String content, Map<String, ConfigEntry> target, ConfigLayer layer) {
        try {
            Yaml yaml = new Yaml();
            Map<String, Object> yamlMap = yaml.loadAs(new StringReader(content), Map.class);
            if (yamlMap != null) {
                // 递归处理 YAML 映射，将嵌套结构转换为点分隔的键
                processYamlMap(yamlMap, "", target, layer);
            }
        } catch (Exception e) {
            log.error("解析 YAML 配置失败: {}", e.getMessage());
        }
    }
    
    /**
     * 递归处理 YAML 映射，将嵌套结构转换为点分隔的键
     */
    private void processYamlMap(Map<String, Object> yamlMap, String prefix, Map<String, ConfigEntry> target, ConfigLayer layer) {
        for (Map.Entry<String, Object> entry : yamlMap.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            
            if (value instanceof Map) {
                // 递归处理嵌套映射
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                processYamlMap(nestedMap, fullKey, target, layer);
            } else {
                // 处理叶子节点
                String stringValue = value != null ? value.toString() : "";
                target.put(fullKey, new ConfigEntry(fullKey, stringValue, layer));
            }
        }
    }

    /**
     * 获取配置值
     * 按照优先级从高到低查找：任务层 > 用户层 > 应用层 > 系统层
     */
    public Optional<String> getConfig(String key) {
        return getConfigWithContext(key, null, null);
    }

    /**
     * 获取配置值（带用户和任务上下文）
     */
    public Optional<String> getConfigWithContext(String key, String userId, String taskId) {
        // 1. 任务层
        if (taskId != null) {
            Map<String, ConfigEntry> taskConfig = taskConfigs.get(taskId);
            if (taskConfig != null && taskConfig.containsKey(key)) {
                return Optional.of(taskConfig.get(key).getValue());
            }
        }

        // 2. 用户层
        if (userId != null) {
            Map<String, ConfigEntry> userConfig = userConfigs.get(userId);
            if (userConfig != null && userConfig.containsKey(key)) {
                return Optional.of(userConfig.get(key).getValue());
            }
        }

        // 3. 应用层
        if (applicationConfigs.containsKey(key)) {
            return Optional.of(applicationConfigs.get(key).getValue());
        }

        // 4. 系统层
        if (systemConfigs.containsKey(key)) {
            return Optional.of(systemConfigs.get(key).getValue());
        }

        return Optional.empty();
    }

    /**
     * 获取配置值（带默认值）
     */
    public String getConfig(String key, String defaultValue) {
        return getConfig(key).orElse(defaultValue);
    }

    /**
     * 获取配置值（带类型转换）
     */
    public <T> T getConfig(String key, Class<T> type, T defaultValue) {
        Optional<String> value = getConfig(key);
        if (value.isEmpty()) {
            return defaultValue;
        }

        try {
            String strValue = value.get();
            if (type == String.class) {
                return type.cast(strValue);
            } else if (type == Integer.class || type == int.class) {
                return type.cast(Integer.parseInt(strValue));
            } else if (type == Long.class || type == long.class) {
                return type.cast(Long.parseLong(strValue));
            } else if (type == Double.class || type == double.class) {
                return type.cast(Double.parseDouble(strValue));
            } else if (type == Boolean.class || type == boolean.class) {
                return type.cast(Boolean.parseBoolean(strValue));
            } else {
                return defaultValue;
            }
        } catch (Exception e) {
            log.warn("配置值类型转换失败: key={}, error={}", key, e.getMessage());
            return defaultValue;
        }
    }

    /**
     * 设置系统配置
     */
    public void setSystemConfig(String key, String value) {
        ConfigEntry entry = new ConfigEntry(key, value, ConfigLayer.SYSTEM);
        systemConfigs.put(key, entry);
        recordHistory(key, value, ConfigLayer.SYSTEM);
        log.debug("设置系统配置: {} = {}", key, value);
    }

    /**
     * 设置应用配置
     */
    public void setApplicationConfig(String key, String value) {
        ConfigEntry entry = new ConfigEntry(key, value, ConfigLayer.APPLICATION);
        applicationConfigs.put(key, entry);
        recordHistory(key, value, ConfigLayer.APPLICATION);
        log.debug("设置应用配置: {} = {}", key, value);
    }

    /**
     * 设置用户配置
     */
    public void setUserConfig(String userId, String key, String value) {
        Map<String, ConfigEntry> userConfig = userConfigs.computeIfAbsent(userId, k -> new ConcurrentHashMap<>());
        ConfigEntry entry = new ConfigEntry(key, value, ConfigLayer.USER);
        entry.setOwnerId(userId);
        userConfig.put(key, entry);
        recordHistory(key, value, ConfigLayer.USER, userId);
        log.debug("设置用户配置: userId={}, {} = {}", userId, key, value);
    }

    /**
     * 设置任务配置
     */
    public void setTaskConfig(String taskId, String key, String value) {
        Map<String, ConfigEntry> taskConfig = taskConfigs.computeIfAbsent(taskId, k -> new ConcurrentHashMap<>());
        ConfigEntry entry = new ConfigEntry(key, value, ConfigLayer.TASK);
        entry.setOwnerId(taskId);
        taskConfig.put(key, entry);
        log.debug("设置任务配置: taskId={}, {} = {}", taskId, key, value);
    }

    /**
     * 删除配置
     */
    public boolean removeConfig(String key, ConfigLayer layer) {
        switch (layer) {
            case SYSTEM:
                return systemConfigs.remove(key) != null;
            case APPLICATION:
                return applicationConfigs.remove(key) != null;
            default:
                return false;
        }
    }

    /**
     * 删除用户配置
     */
    public boolean removeUserConfig(String userId, String key) {
        Map<String, ConfigEntry> userConfig = userConfigs.get(userId);
        if (userConfig != null) {
            return userConfig.remove(key) != null;
        }
        return false;
    }

    /**
     * 删除任务配置
     */
    public void removeTaskConfig(String taskId) {
        taskConfigs.remove(taskId);
        log.debug("删除任务配置: taskId={}", taskId);
    }

    /**
     * 获取所有配置（合并所有层级）
     */
    public Map<String, String> getAllConfigs() {
        Map<String, String> result = new HashMap<>();
        
        // 按优先级从低到高添加
        systemConfigs.forEach((k, v) -> result.put(k, v.getValue()));
        applicationConfigs.forEach((k, v) -> result.put(k, v.getValue()));
        
        return result;
    }

    /**
     * 获取指定层级的所有配置
     */
    public Map<String, String> getConfigsByLayer(ConfigLayer layer) {
        Map<String, String> result = new HashMap<>();
        
        switch (layer) {
            case SYSTEM:
                systemConfigs.forEach((k, v) -> result.put(k, v.getValue()));
                break;
            case APPLICATION:
                applicationConfigs.forEach((k, v) -> result.put(k, v.getValue()));
                break;
            default:
                break;
        }
        
        return result;
    }

    /**
     * 记录配置历史
     */
    private void recordHistory(String key, String value, ConfigLayer layer) {
        recordHistory(key, value, layer, null);
    }

    private void recordHistory(String key, String value, ConfigLayer layer, String ownerId) {
        ConfigHistory history = configHistory.computeIfAbsent(key, k -> new ConfigHistory(key));
        history.addRecord(value, layer, ownerId);
    }

    /**
     * 获取配置历史
     */
    public ConfigHistory getConfigHistory(String key) {
        return configHistory.get(key);
    }

    /**
     * 回滚配置到指定版本
     */
    public boolean rollbackConfig(String key, int versionIndex) {
        ConfigHistory history = configHistory.get(key);
        if (history == null || versionIndex < 0 || versionIndex >= history.getRecords().size()) {
            return false;
        }

        ConfigHistory.Record record = history.getRecords().get(versionIndex);
        switch (record.getLayer()) {
            case SYSTEM:
                setSystemConfig(key, record.getValue());
                break;
            case APPLICATION:
                setApplicationConfig(key, record.getValue());
                break;
            case USER:
                if (record.getOwnerId() != null) {
                    setUserConfig(record.getOwnerId(), key, record.getValue());
                }
                break;
            default:
                return false;
        }

        log.info("配置回滚: key={}, version={}", key, versionIndex);
        return true;
    }

    /**
     * 保存系统配置到文件
     */
    public void saveSystemConfig() throws IOException {
        Path configPath = expandPath(systemConfigPath);
        Files.createDirectories(configPath.getParent());
        
        StringBuilder yaml = new StringBuilder();
        yaml.append("# WoAgent 系统配置文件\n");
        yaml.append("# 自动生成于: " + java.time.Instant.now() + "\n\n");
        
        systemConfigs.forEach((k, v) -> {
            yaml.append(k).append(": ").append(v.getValue()).append("\n");
        });
        
        Files.writeString(configPath, yaml.toString());
        log.info("系统配置已保存: {}", configPath);
    }

    /**
     * 展开路径（处理 ~ 符号）
     */
    private Path expandPath(String path) {
        if (path == null || path.isEmpty()) {
            return Paths.get(System.getProperty("user.home"), ".WoAgent", "config.yaml");
        }
        if (path.startsWith("~")) {
            return Paths.get(System.getProperty("user.home"), path.substring(2));
        }
        return Paths.get(path);
    }

    /**
     * 配置条目
     */
    public static class ConfigEntry {
        private final String key;
        private final String value;
        private final ConfigLayer layer;
        private String ownerId;
        private final long createdAt;
        private long updatedAt;

        public ConfigEntry(String key, String value, ConfigLayer layer) {
            this.key = key;
            this.value = value;
            this.layer = layer;
            this.createdAt = System.currentTimeMillis();
            this.updatedAt = this.createdAt;
        }

        public String getKey() {
            return key;
        }

        public String getValue() {
            return value;
        }

        public ConfigLayer getLayer() {
            return layer;
        }

        public String getOwnerId() {
            return ownerId;
        }

        public void setOwnerId(String ownerId) {
            this.ownerId = ownerId;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public long getUpdatedAt() {
            return updatedAt;
        }
    }

    /**
     * 配置历史
     */
    public static class ConfigHistory {
        private final String key;
        private final java.util.List<Record> records = new java.util.ArrayList<>();

        public ConfigHistory(String key) {
            this.key = key;
        }

        public void addRecord(String value, ConfigLayer layer, String ownerId) {
            records.add(new Record(value, layer, ownerId));
        }

        public String getKey() {
            return key;
        }

        public java.util.List<Record> getRecords() {
            return java.util.Collections.unmodifiableList(records);
        }

        public static class Record {
            private final String value;
            private final ConfigLayer layer;
            private final String ownerId;
            private final long timestamp;

            public Record(String value, ConfigLayer layer, String ownerId) {
                this.value = value;
                this.layer = layer;
                this.ownerId = ownerId;
                this.timestamp = System.currentTimeMillis();
            }

            public String getValue() {
                return value;
            }

            public ConfigLayer getLayer() {
                return layer;
            }

            public String getOwnerId() {
                return ownerId;
            }

            public long getTimestamp() {
                return timestamp;
            }
        }
    }
}