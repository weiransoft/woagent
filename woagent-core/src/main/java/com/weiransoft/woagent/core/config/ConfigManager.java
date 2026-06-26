package com.weiransoft.woagent.core.config;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 配置管理器
 */
@Component
public class ConfigManager {

    private final Map<String, Object> configs = new ConcurrentHashMap<>();
    private final Map<String, Long> lastModifiedTimes = new ConcurrentHashMap<>();

    /**
     * 获取配置
     * @param key 配置键
     * @param <T> 配置类型
     * @return 配置值
     */
    @SuppressWarnings("unchecked")
    public <T> Mono<T> getConfig(String key) {
        return Mono.justOrEmpty((T) configs.get(key));
    }

    /**
     * 获取配置，带默认值
     * @param key 配置键
     * @param defaultValue 默认值
     * @param <T> 配置类型
     * @return 配置值
     */
    @SuppressWarnings("unchecked")
    public <T> Mono<T> getConfig(String key, T defaultValue) {
        return Mono.justOrEmpty((T) configs.get(key)).defaultIfEmpty(defaultValue);
    }

    /**
     * 设置配置
     *
     * @param key 配置键
     * @param value 配置值
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONFIG_CHANGE,
            message = "设置配置: #key",
            recordParameters = true,
            recordReturnValue = false,
            recordDuration = true,
            source = "config-manager"
    )
    public Mono<Boolean> setConfig(String key, Object value) {
        configs.put(key, value);
        lastModifiedTimes.put(key, System.currentTimeMillis());
        return Mono.just(true);
    }

    /**
     * 删除配置
     *
     * @param key 配置键
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONFIG_CHANGE,
            message = "删除配置: #key",
            recordParameters = true,
            recordReturnValue = false,
            recordDuration = true,
            source = "config-manager"
    )
    public Mono<Boolean> removeConfig(String key) {
        configs.remove(key);
        lastModifiedTimes.remove(key);
        return Mono.just(true);
    }

    /**
     * 批量设置配置
     * @param configMap 配置映射
     * @return 是否成功
     */
    public Mono<Boolean> setConfigs(Map<String, Object> configMap) {
        configMap.forEach((key, value) -> {
            configs.put(key, value);
            lastModifiedTimes.put(key, System.currentTimeMillis());
        });
        return Mono.just(true);
    }

    /**
     * 获取所有配置
     * @return 配置映射
     */
    public Mono<Map<String, Object>> getAllConfigs() {
        return Mono.just(configs);
    }

    /**
     * 获取配置最后修改时间
     * @param key 配置键
     * @return 最后修改时间
     */
    public Mono<Long> getLastModifiedTime(String key) {
        return Mono.justOrEmpty(lastModifiedTimes.get(key));
    }

    /**
     * 检查配置是否存在
     * @param key 配置键
     * @return 是否存在
     */
    public Mono<Boolean> exists(String key) {
        return Mono.just(configs.containsKey(key));
    }
}