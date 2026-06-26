package com.weiransoft.woagent.core.repository.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.repository.SoulRepository;
import com.weiransoft.woagent.core.soul.Soul;
import com.weiransoft.woagent.core.soul.SoulPreset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Soul Repository 内存实现
 * 基于内存的简单实现，适用于开发和测试
 * 
 * 功能特性：
 * - 基于内存的存储，性能优异
 * - 线程安全的操作
 * - 支持响应式编程
 * 
 * 使用场景：
 * - 开发和测试环境
 * - 演示和原型开发
 * - 不需要持久化的场景
 * 
 * 注意：生产环境应使用数据库实现
 */
@Repository
public class SoulRepositoryImpl implements SoulRepository {

    private static final Logger logger = LoggerFactory.getLogger(SoulRepositoryImpl.class);

    /**
     * 内存存储
     */
    private final Map<String, Soul> storage = new ConcurrentHashMap<>();

    @Override
    public Mono<Soul> save(Soul soul) {
        if (soul == null) {
            return Mono.error(new IllegalArgumentException("Soul 不能为 null"));
        }

        storage.put(soul.getSoulId(), soul);
        logger.debug("保存 Soul: soulId={}", soul.getSoulId());
        return Mono.just(soul);
    }

    @Override
    public Mono<Soul> findById(String soulId) {
        if (soulId == null || soulId.isEmpty()) {
            return Mono.empty();
        }

        Soul soul = storage.get(soulId);
        return soul != null ? Mono.just(soul) : Mono.empty();
    }

    @Override
    public Flux<Soul> findAll() {
        return Flux.fromIterable(storage.values());
    }

    @Override
    public Flux<Soul> findByPreset(SoulPreset preset) {
        if (preset == null) {
            return Flux.empty();
        }

        return Flux.fromIterable(storage.values())
                .filter(soul -> preset.equals(soul.getPreset()));
    }

    @Override
    public Flux<Soul> findActive() {
        return Flux.fromIterable(storage.values())
                .filter(Soul::isActive);
    }

    @Override
    public Mono<Boolean> deleteById(String soulId) {
        if (soulId == null || soulId.isEmpty()) {
            return Mono.just(false);
        }

        Soul removed = storage.remove(soulId);
        if (removed != null) {
            logger.debug("删除 Soul: soulId={}", soulId);
        }
        return Mono.just(removed != null);
    }

    @Override
    public Mono<Void> deleteAll() {
        storage.clear();
        logger.debug("删除所有 Soul");
        return Mono.empty();
    }

    @Override
    public Mono<Boolean> existsById(String soulId) {
        if (soulId == null || soulId.isEmpty()) {
            return Mono.just(false);
        }

        return Mono.just(storage.containsKey(soulId));
    }

    @Override
    public Mono<Long> count() {
        return Mono.just((long) storage.size());
    }
}
