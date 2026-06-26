package com.weiransoft.woagent.core.config;

import com.weiransoft.woagent.core.entity.Config;
import com.weiransoft.woagent.core.repository.ConfigRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 系统配置服务
 * 提供系统配置的读取、写入和管理功能
 *
 * 配置层级：
 * - SYSTEM: 系统级配置
 * - APPLICATION: 应用级配置
 * - USER: 用户级配置
 */
@Service
public class SystemConfigService {

    private static final Logger logger = LoggerFactory.getLogger(SystemConfigService.class);

    private final ConfigRepository configRepository;

    /**
     * 默认配置值映射
     */
    private static final Map<String, String> DEFAULT_CONFIG_VALUES = new HashMap<>();

    static {
        // 认证相关默认值
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.REGISTRATION_ENABLED, "true");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.DEFAULT_USERNAME, "admin");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.DEFAULT_PASSWORD, "Admin@123");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.DEFAULT_ROLE, "USER");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.DEFAULT_DISPLAY_NAME, "系统用户");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.PASSWORD_MIN_LENGTH, "8");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.PASSWORD_REQUIRE_NUMBER, "true");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Auth.PASSWORD_REQUIRE_SPECIAL, "true");

        // 用户相关默认值
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.User.DEFAULT_TIMEZONE, "Asia/Shanghai");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.User.DEFAULT_LANGUAGE, "zh-CN");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.User.DEFAULT_THEME, "dark");

        // BOSS 画像默认值
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Boss.DEFAULT_DECISION_STYLE, "DATA_DRIVEN");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Boss.DEFAULT_COMMUNICATION_PREFERENCES, "[\"简洁\", \"直接\"]");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.Boss.DEFAULT_LANGUAGE_STYLE, "正式");

        // 系统默认值
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.System.SYSTEM_NAME, "WoAgent");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.System.SYSTEM_VERSION, "1.0.0");
        DEFAULT_CONFIG_VALUES.put(SystemConfigKeys.System.SYSTEM_TIMEZONE, "Asia/Shanghai");
    }

    /**
     * 构造函数
     *
     * @param configRepository 配置仓储
     */
    public SystemConfigService(ConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    /**
     * 获取配置值
     *
     * @param key 配置键
     * @return 配置值，如果不存在返回 null
     */
    public String getConfig(String key) {
        return getConfig(key, null);
    }

    /**
     * 获取配置值，带默认值
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public String getConfig(String key, String defaultValue) {
        Optional<Config> configOpt = configRepository.findByKeyAndLayer(key, "SYSTEM");
        if (configOpt.isPresent()) {
            return configOpt.get().getValue();
        }

        // 如果数据库中没有，返回内存中的默认值
        String memoryDefault = DEFAULT_CONFIG_VALUES.get(key);
        return memoryDefault != null ? memoryDefault : defaultValue;
    }

    /**
     * 获取配置值，转换为布尔类型
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public boolean getConfigAsBoolean(String key, boolean defaultValue) {
        String value = getConfig(key);
        if (value == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value);
    }

    /**
     * 获取配置值，转换为整数类型
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public int getConfigAsInt(String key, int defaultValue) {
        String value = getConfig(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            logger.warn("配置值转换失败: key={}, value={}", key, value);
            return defaultValue;
        }
    }

    /**
     * 获取用户配置值
     *
     * @param key 配置键
     * @param userId 用户ID
     * @return 配置值
     */
    public String getUserConfig(String key, String userId) {
        Optional<Config> configOpt = configRepository.findByKeyAndOwnerId(key, userId);
        if (configOpt.isPresent()) {
            return configOpt.get().getValue();
        }

        // 如果用户配置不存在，返回系统默认配置
        return getConfig(key);
    }

    /**
     * 设置系统级配置
     *
     * @param key 配置键
     * @param value 配置值
     * @return 是否设置成功
     */
    @Transactional
    public boolean setConfig(String key, String value) {
        return setConfig(key, value, "SYSTEM", null);
    }

    /**
     * 设置用户级配置
     *
     * @param key 配置键
     * @param value 配置值
     * @param userId 用户ID
     * @return 是否设置成功
     */
    @Transactional
    public boolean setUserConfig(String key, String value, String userId) {
        return setConfig(key, value, "USER", userId);
    }

    /**
     * 设置配置
     *
     * @param key 配置键
     * @param value 配置值
     * @param layer 配置层级
     * @param ownerId 所有者ID
     * @return 是否设置成功
     */
    @Transactional
    public boolean setConfig(String key, String value, String layer, String ownerId) {
        try {
            Optional<Config> configOpt;
            if ("USER".equals(layer) && ownerId != null) {
                configOpt = configRepository.findByKeyAndOwnerId(key, ownerId);
            } else {
                configOpt = configRepository.findByKeyAndLayer(key, layer);
            }

            if (configOpt.isPresent()) {
                Config config = configOpt.get();
                config.setValue(value);
                configRepository.save(config);
                logger.info("配置更新成功: key={}, layer={}, ownerId={}", key, layer, ownerId);
            } else {
                Config config = new Config();
                config.setKey(key);
                config.setValue(value);
                config.setLayer(layer);
                config.setOwnerId(ownerId);
                config.setDataType(SystemConfigKeys.getDataType(key));
                config.setSecurityLevel(SystemConfigKeys.getSecurityLevel(key));
                configRepository.save(config);
                logger.info("配置创建成功: key={}, layer={}, ownerId={}", key, layer, ownerId);
            }
            return true;
        } catch (Exception e) {
            logger.error("配置设置失败: key={}, error={}", key, e.getMessage());
            return false;
        }
    }

    /**
     * 删除配置
     *
     * @param key 配置键
     * @param layer 配置层级
     * @param ownerId 所有者ID
     * @return 是否删除成功
     */
    @Transactional
    public boolean deleteConfig(String key, String layer, String ownerId) {
        try {
            if ("USER".equals(layer) && ownerId != null) {
                Optional<Config> configOpt = configRepository.findByKeyAndOwnerId(key, ownerId);
                if (configOpt.isPresent()) {
                    configRepository.delete(configOpt.get());
                }
            } else {
                Optional<Config> configOpt = configRepository.findByKeyAndLayer(key, layer);
                if (configOpt.isPresent()) {
                    configRepository.delete(configOpt.get());
                }
            }
            logger.info("配置删除成功: key={}, layer={}, ownerId={}", key, layer, ownerId);
            return true;
        } catch (Exception e) {
            logger.error("配置删除失败: key={}, error={}", key, e.getMessage());
            return false;
        }
    }

    /**
     * 获取所有系统级配置
     *
     * @return 所有系统配置
     */
    public Map<String, String> getAllSystemConfigs() {
        List<Config> configs = configRepository.findByLayer("SYSTEM");
        Map<String, String> result = new HashMap<>();
        for (Config config : configs) {
            result.put(config.getKey(), config.getValue());
        }
        // 添加默认配置（如果不存在于数据库）
        for (Map.Entry<String, String> entry : DEFAULT_CONFIG_VALUES.entrySet()) {
            if (!result.containsKey(entry.getKey())) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    /**
     * 获取所有用户配置
     *
     * @param userId 用户ID
     * @return 用户配置
     */
    public Map<String, String> getAllUserConfigs(String userId) {
        List<Config> configs = configRepository.findByOwnerId(userId);
        Map<String, String> result = new HashMap<>();
        for (Config config : configs) {
            result.put(config.getKey(), config.getValue());
        }
        return result;
    }

    /**
     * 批量设置配置
     *
     * @param configs 配置映射
     * @param layer 配置层级
     * @param ownerId 所有者ID
     * @return 是否设置成功
     */
    @Transactional
    public boolean setConfigs(Map<String, String> configs, String layer, String ownerId) {
        for (Map.Entry<String, String> entry : configs.entrySet()) {
            if (!setConfig(entry.getKey(), entry.getValue(), layer, ownerId)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 检查是否开启用户注册
     *
     * @return 是否开启注册
     */
    public boolean isRegistrationEnabled() {
        return getConfigAsBoolean(SystemConfigKeys.Auth.REGISTRATION_ENABLED, true);
    }

    /**
     * 获取默认用户名
     *
     * @return 默认用户名
     */
    public String getDefaultUsername() {
        return getConfig(SystemConfigKeys.Auth.DEFAULT_USERNAME, "admin");
    }

    /**
     * 获取默认密码
     *
     * @return 默认密码
     */
    public String getDefaultPassword() {
        return getConfig(SystemConfigKeys.Auth.DEFAULT_PASSWORD, "Admin@123");
    }

    /**
     * 获取默认用户角色
     *
     * @return 默认用户角色
     */
    public String getDefaultRole() {
        return getConfig(SystemConfigKeys.Auth.DEFAULT_ROLE, "USER");
    }

    /**
     * 获取默认显示名称
     *
     * @return 默认显示名称
     */
    public String getDefaultDisplayName() {
        return getConfig(SystemConfigKeys.Auth.DEFAULT_DISPLAY_NAME, "系统用户");
    }

    /**
     * 初始化默认配置
     * 在系统首次启动时调用，确保所有默认配置都存在
     */
    @Transactional
    public void initializeDefaultConfigs() {
        logger.info("开始初始化默认配置...");
        for (Map.Entry<String, String> entry : DEFAULT_CONFIG_VALUES.entrySet()) {
            String key = entry.getKey();
            String defaultValue = entry.getValue();

            Optional<Config> configOpt = configRepository.findByKeyAndLayer(key, "SYSTEM");
            if (configOpt.isEmpty()) {
                Config config = new Config();
                config.setKey(key);
                config.setValue(defaultValue);
                config.setLayer("SYSTEM");
                config.setDataType(SystemConfigKeys.getDataType(key));
                config.setSecurityLevel(SystemConfigKeys.getSecurityLevel(key));
                configRepository.save(config);
                logger.info("创建默认配置: key={}, value={}", key, defaultValue);
            }
        }
        logger.info("默认配置初始化完成");
    }
}