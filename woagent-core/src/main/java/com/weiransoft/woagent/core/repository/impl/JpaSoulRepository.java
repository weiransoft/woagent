package com.weiransoft.woagent.core.repository.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.SoulEntity;
import com.weiransoft.woagent.core.repository.SoulJpaRepository;
import com.weiransoft.woagent.core.repository.SoulRepository;
import com.weiransoft.woagent.core.soul.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Optional;

/**
 * SoulRepository 的 JPA 实现
 * 将 Soul 对象转换为 SoulEntity 进行数据库存储
 * 
 * 功能特性：
 * - 使用 Jackson 进行 JSON 序列化/反序列化
 * - 支持复杂对象的持久化
 * - 响应式编程支持
 */
@Repository
@ReactiveJpaOperation
public class JpaSoulRepository implements SoulRepository {

    private static final Logger logger = LoggerFactory.getLogger(JpaSoulRepository.class);

    /**
     * JPA Repository
     */
    private final SoulJpaRepository jpaRepository;

    /**
     * JSON 序列化器
     */
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * 
     * @param jpaRepository JPA Repository
     */
    public JpaSoulRepository(SoulJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.findAndRegisterModules();
    }

    @Override
    public Mono<Soul> save(Soul soul) {
        return Mono.fromCallable(() -> {
            SoulEntity entity = toEntity(soul);
            SoulEntity saved = jpaRepository.save(entity);
            logger.debug("保存灵魂: soulId={}", saved.getSoulId());
            return toSoul(saved);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Soul> findById(String soulId) {
        return Mono.fromCallable(() -> {
            Optional<SoulEntity> entity = jpaRepository.findById(soulId);
            return entity.map(this::toSoul).orElse(null);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Flux<Soul> findAll() {
        return Mono.fromCallable(() -> jpaRepository.findAll())
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .map(this::toSoul);
    }

    @Override
    public Flux<Soul> findByPreset(SoulPreset preset) {
        return Mono.fromCallable(() -> jpaRepository.findByPresetName(preset.getName()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .map(this::toSoul);
    }

    @Override
    public Flux<Soul> findActive() {
        return Mono.fromCallable(() -> jpaRepository.findByActiveTrue())
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .map(this::toSoul);
    }

    @Override
    public Mono<Boolean> deleteById(String soulId) {
        return Mono.fromCallable(() -> {
            if (jpaRepository.existsById(soulId)) {
                jpaRepository.deleteById(soulId);
                logger.debug("删除灵魂: soulId={}", soulId);
                return true;
            }
            return false;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> deleteAll() {
        return Mono.fromRunnable(() -> {
            jpaRepository.deleteAll();
            logger.info("删除所有灵魂");
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Boolean> existsById(String soulId) {
        return Mono.fromCallable(() -> jpaRepository.existsById(soulId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Long> count() {
        return Mono.fromCallable(() -> jpaRepository.count())
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 将 Soul 对象转换为 SoulEntity
     * 
     * @param soul Soul 对象
     * @return SoulEntity 实体
     */
    private SoulEntity toEntity(Soul soul) {
        SoulEntity entity = SoulEntity.create(soul.getSoulId());

        // 设置预设信息
        if (soul.getPreset() != null) {
            entity.setPresetName(soul.getPreset().getName());
            entity.setPresetRole(soul.getPreset().getRole());
        }

        // 序列化复杂对象
        entity.setEssence(serializeObject(soul.getEssence()));
        entity.setPersonality(serializeObject(soul.getPersonality()));
        entity.setEmotionalState(serializeObject(soul.getEmotionalState()));
        entity.setExpressionStyle(serializeObject(soul.getExpression()));
        entity.setBossProfile(serializeObject(soul.getBossProfile()));
        entity.setMemoryImprints(serializeList(soul.getMemoryImprints()));
        entity.setBehavioralPatterns(serializeList(soul.getBehavioralPatterns()));

        // 设置基本属性
        entity.setActive(soul.isActive());
        entity.setCreatedAt(soul.getCreatedAt());
        entity.setUpdatedAt(soul.getUpdatedAt());

        return entity;
    }

    /**
     * 将 SoulEntity 转换为 Soul 对象
     * 
     * @param entity SoulEntity 实体
     * @return Soul 对象
     */
    private Soul toSoul(SoulEntity entity) {
        Soul soul = new Soul();

        // 反序列化复杂对象
        CoreEssence essence = deserializeObject(entity.getEssence(), CoreEssence.class);
        if (essence != null) {
            soul.setEssence(essence);
        }

        PersonalityMatrix personality = deserializeObject(entity.getPersonality(), PersonalityMatrix.class);
        if (personality != null) {
            soul.setPersonality(personality);
        }

        EmotionalState emotionalState = deserializeObject(entity.getEmotionalState(), EmotionalState.class);
        if (emotionalState != null) {
            soul.setEmotionalState(emotionalState);
        }

        ExpressionStyle expression = deserializeObject(entity.getExpressionStyle(), ExpressionStyle.class);
        if (expression != null) {
            soul.setExpression(expression);
        }

        BossProfile bossProfile = deserializeObject(entity.getBossProfile(), BossProfile.class);
        if (bossProfile != null) {
            soul.setBossProfile(bossProfile);
        }

        // 反序列化列表
        List<MemoryImprint> memoryImprints = deserializeList(entity.getMemoryImprints(), 
                new TypeReference<List<MemoryImprint>>() {});
        if (memoryImprints != null) {
            memoryImprints.forEach(soul::withMemory);
        }

        List<BehavioralPattern> behavioralPatterns = deserializeList(entity.getBehavioralPatterns(),
                new TypeReference<List<BehavioralPattern>>() {});
        if (behavioralPatterns != null) {
            behavioralPatterns.forEach(soul::withPattern);
        }

        // 设置基本属性
        soul.setCreatedAt(entity.getCreatedAt());
        soul.setUpdatedAt(entity.getUpdatedAt());
        if (!entity.isActive()) {
            soul.deactivate();
        }

        return soul;
    }

    /**
     * 序列化对象为 JSON 字符串
     * 
     * @param obj 对象
     * @return JSON 字符串
     */
    private String serializeObject(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            logger.error("序列化对象失败: {}", obj.getClass().getSimpleName(), e);
            return null;
        }
    }

    /**
     * 序列化列表为 JSON 字符串
     * 
     * @param list 列表
     * @return JSON 字符串
     */
    private <T> String serializeList(List<T> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            logger.error("序列化列表失败", e);
            return null;
        }
    }

    /**
     * 从 JSON 字符串反序列化对象
     * 
     * @param json JSON 字符串
     * @param clazz 目标类型
     * @return 对象
     */
    private <T> T deserializeObject(String json, Class<T> clazz) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            logger.error("反序列化对象失败: {}", clazz.getSimpleName(), e);
            return null;
        }
    }

    /**
     * 从 JSON 字符串反序列化列表
     * 
     * @param json JSON 字符串
     * @param typeReference 类型引用
     * @return 列表
     */
    private <T> List<T> deserializeList(String json, TypeReference<List<T>> typeReference) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, typeReference);
        } catch (JsonProcessingException e) {
            logger.error("反序列化列表失败", e);
            return null;
        }
    }
}
