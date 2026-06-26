package com.weiransoft.woagent.core.memory.working;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.core.cache.CacheService;
import com.weiransoft.woagent.core.entity.Memory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 工作记忆管理组件
 * 负责工作记忆的存储、获取和清空
 */
@Component
public class WorkingMemoryManager {

    private static final Logger log = LoggerFactory.getLogger(WorkingMemoryManager.class);

    /**
     * 缓存服务
     */
    private final CacheService redisCacheService;

    /**
     * 工作记忆过期时间：1小时
     */
    private static final Duration WORKING_MEMORY_EXPIRATION = Duration.ofHours(1);

    /**
     * ObjectMapper 用于序列化/反序列化工作记忆
     */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 最大工作记忆容量
     */
    private static final int MAX_WORKING_MEMORY = 100;

    public WorkingMemoryManager(CacheService redisCacheService) {
        this.redisCacheService = redisCacheService;
    }

    /**
     * 获取工作记忆
     * @param agentId 智能体ID
     * @return 工作记忆列表
     */
    public Mono<List<Memory>> getWorkingMemory(String agentId) {
        String key = "working_memory:" + agentId;
        return redisCacheService.get(key)
                .flatMap(json -> {
                    try {
                        List<Memory> memories = objectMapper.readValue(json, new TypeReference<List<Memory>>() {});
                        return Mono.just(memories);
                    } catch (Exception e) {
                        log.error("解析工作记忆失败: {}", e.getMessage());
                        return Mono.just(new ArrayList<Memory>());
                    }
                })
                .defaultIfEmpty(new ArrayList<Memory>());
    }

    /**
     * 添加到工作记忆
     * @param agentId 智能体ID
     * @param memory 记忆
     * @return 操作结果
     */
    public Mono<Boolean> addToWorkingMemory(String agentId, Memory memory) {
        String key = "working_memory:" + agentId;
        return getWorkingMemory(agentId)
                .flatMap(working -> {
                    // 检查容量
                    if (working.size() >= MAX_WORKING_MEMORY) {
                        // 移除最旧的记忆
                        working.remove(0);
                    }

                    working.add(memory);

                    // 存储到 Redis
                    try {
                        String json = objectMapper.writeValueAsString(working);
                        return redisCacheService.set(key, json, WORKING_MEMORY_EXPIRATION);
                    } catch (Exception e) {
                        log.error("添加到工作记忆失败: {}", e.getMessage());
                        return Mono.just(false);
                    }
                });
    }

    /**
     * 清空工作记忆
     * @param agentId 智能体ID
     * @return 操作结果
     */
    public Mono<Boolean> clearWorkingMemory(String agentId) {
        String key = "working_memory:" + agentId;
        return redisCacheService.delete(key)
                .doOnError(e -> log.error("清空工作记忆失败: {}", e.getMessage()));
    }
}
