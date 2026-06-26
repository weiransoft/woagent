package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.config.SystemConfigKeys;
import com.weiransoft.woagent.core.config.SystemConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.HashMap;
import java.util.Map;

/**
 * 系统配置控制器（响应式）
 * 提供系统配置的查询和管理接口
 * 所有方法返回 Mono<Response<T>>，阻塞操作运行在 boundedElastic 调度器上
 */
@RestController
@RequestMapping("/api/config")
public class SystemConfigApiController {

    private static final Logger logger = LoggerFactory.getLogger(SystemConfigApiController.class);

    private final SystemConfigService systemConfigService;

    /**
     * 构造函数
     *
     * @param systemConfigService 系统配置服务
     */
    public SystemConfigApiController(SystemConfigService systemConfigService) {
        this.systemConfigService = systemConfigService;
    }

    /**
     * 获取注册状态（公开接口）
     * 此接口无需认证，用于判断是否显示注册界面
     *
     * @return 注册是否开启
     */
    @GetMapping("/registration/status")
    public Mono<Response<Map<String, Object>>> getRegistrationStatus() {
        return Mono.fromCallable(() -> {
            logger.info("获取注册状态");
            boolean enabled = systemConfigService.isRegistrationEnabled();
            Map<String, Object> result = new HashMap<>();
            result.put("registrationEnabled", enabled);
            return Response.success(result);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取系统配置（需要管理员权限）
     *
     * @return 系统配置
     */
    @GetMapping("/system")
    public Mono<Response<Map<String, String>>> getSystemConfigs() {
        return Mono.fromCallable(() -> {
            logger.info("获取系统配置");
            Map<String, String> configs = systemConfigService.getAllSystemConfigs();
            return Response.success(configs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取单个系统配置
     *
     * @param key 配置键
     * @return 配置值
     */
    @GetMapping("/system/{key}")
    public Mono<Response<Map<String, String>>> getSystemConfig(@PathVariable String key) {
        return Mono.fromCallable(() -> {
            logger.info("获取系统配置: key={}", key);
            String value = systemConfigService.getConfig(key);
            Map<String, String> result = new HashMap<>();
            result.put("key", key);
            result.put("value", value);
            return Response.success(result);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新系统配置（需要管理员权限）
     *
     * @param request 更新请求
     * @return 更新结果
     */
    @PutMapping("/system")
    public Mono<Response<Map<String, Object>>> updateSystemConfig(@RequestBody UpdateConfigRequest request) {
        return Mono.fromCallable(() -> {
            logger.info("更新系统配置: key={}, value={}", request.getKey(), maskSensitiveValue(request.getKey(), request.getValue()));

            // 检查安全级别
            String securityLevel = SystemConfigKeys.getSecurityLevel(request.getKey());
            if ("CRITICAL".equals(securityLevel)) {
                logger.warn("尝试更新安全级别为 CRITICAL 的配置: key={}", request.getKey());
            }

            boolean success = systemConfigService.setConfig(request.getKey(), request.getValue());
            Map<String, Object> result = new HashMap<>();
            result.put("key", request.getKey());
            result.put("success", success);

            if (success) {
                return Response.<Map<String, Object>>success(result, "配置更新成功");
            } else {
                return Response.<Map<String, Object>>error("配置更新失败");
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 批量更新系统配置（需要管理员权限）
     *
     * @param configs 配置映射
     * @return 更新结果
     */
    @PutMapping("/system/batch")
    public Mono<Response<Map<String, Object>>> batchUpdateSystemConfigs(@RequestBody Map<String, String> configs) {
        return Mono.fromCallable(() -> {
            logger.info("批量更新系统配置: {} 项", configs.size());

            boolean success = systemConfigService.setConfigs(configs, "SYSTEM", null);
            Map<String, Object> result = new HashMap<>();
            result.put("count", configs.size());
            result.put("success", success);

            if (success) {
                return Response.<Map<String, Object>>success(result, "批量更新成功");
            } else {
                return Response.<Map<String, Object>>error("批量更新失败");
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取默认配置（需要管理员权限）
     *
     * @return 默认配置
     */
    @GetMapping("/defaults")
    public Mono<Response<Map<String, String>>> getDefaultConfigs() {
        return Mono.fromCallable(() -> {
            logger.info("获取默认配置");
            Map<String, String> defaults = new HashMap<>();
            defaults.put(SystemConfigKeys.Auth.DEFAULT_USERNAME, systemConfigService.getDefaultUsername());
            defaults.put(SystemConfigKeys.Auth.DEFAULT_ROLE, systemConfigService.getDefaultRole());
            defaults.put(SystemConfigKeys.Auth.DEFAULT_DISPLAY_NAME, systemConfigService.getDefaultDisplayName());
            defaults.put(SystemConfigKeys.User.DEFAULT_TIMEZONE, systemConfigService.getConfig(SystemConfigKeys.User.DEFAULT_TIMEZONE, "Asia/Shanghai"));
            defaults.put(SystemConfigKeys.User.DEFAULT_LANGUAGE, systemConfigService.getConfig(SystemConfigKeys.User.DEFAULT_LANGUAGE, "zh-CN"));
            defaults.put(SystemConfigKeys.User.DEFAULT_THEME, systemConfigService.getConfig(SystemConfigKeys.User.DEFAULT_THEME, "dark"));
            return Response.success(defaults);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取用户配置
     *
     * @param userId 用户ID
     * @return 用户配置
     */
    @GetMapping("/user/{userId}")
    public Mono<Response<Map<String, String>>> getUserConfigs(@PathVariable String userId) {
        return Mono.fromCallable(() -> {
            logger.info("获取用户配置: userId={}", userId);
            Map<String, String> configs = systemConfigService.getAllUserConfigs(userId);
            return Response.success(configs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新用户配置
     *
     * @param userId 用户ID
     * @param request 更新请求
     * @return 更新结果
     */
    @PutMapping("/user/{userId}")
    public Mono<Response<Map<String, Object>>> updateUserConfig(
            @PathVariable String userId,
            @RequestBody UpdateConfigRequest request) {
        return Mono.fromCallable(() -> {
            logger.info("更新用户配置: userId={}, key={}", userId, request.getKey());

            boolean success = systemConfigService.setUserConfig(request.getKey(), request.getValue(), userId);
            Map<String, Object> result = new HashMap<>();
            result.put("key", request.getKey());
            result.put("userId", userId);
            result.put("success", success);

            if (success) {
                return Response.<Map<String, Object>>success(result, "用户配置更新成功");
            } else {
                return Response.<Map<String, Object>>error("用户配置更新失败");
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取单个用户配置
     *
     * @param userId 用户ID
     * @param key 配置键
     * @return 配置值
     */
    @GetMapping("/user/{userId}/{key}")
    public Mono<Response<Map<String, String>>> getUserConfig(
            @PathVariable String userId,
            @PathVariable String key) {
        return Mono.fromCallable(() -> {
            logger.info("获取用户配置: userId={}, key={}", userId, key);
            String value = systemConfigService.getUserConfig(key, userId);
            Map<String, String> result = new HashMap<>();
            result.put("key", key);
            result.put("userId", userId);
            result.put("value", value);
            return Response.success(result);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 初始化默认配置（需要管理员权限）
     * 通常在系统首次启动时调用
     *
     * @return 初始化结果
     */
    @PostMapping("/initialize")
    public Mono<Response<Map<String, Object>>> initializeDefaultConfigs() {
        return Mono.fromCallable(() -> {
            logger.info("初始化默认配置");
            systemConfigService.initializeDefaultConfigs();
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            return Response.success(result, "默认配置初始化成功");
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新配置请求
     */
    public static class UpdateConfigRequest {
        private String key;
        private String value;

        public String getKey() {
            return key;
        }

        public void setKey(String key) {
            this.key = key;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }
    }

    /**
     * 遮盖敏感配置值
     *
     * @param key 配置键
     * @param value 配置值
     * @return 遮盖后的值
     */
    private String maskSensitiveValue(String key, String value) {
        if (key.contains("password") || key.contains("secret") || key.contains("key")) {
            if (value != null && value.length() > 4) {
                return "****" + value.substring(value.length() - 4);
            }
            return "****";
        }
        return value;
    }
}