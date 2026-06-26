package com.weiransoft.woagent.core.soul;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.config.SystemConfigKeys;
import com.weiransoft.woagent.core.config.SystemConfigService;
import com.weiransoft.woagent.core.entity.BossProfileEntity;
import com.weiransoft.woagent.core.repository.BossProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * BOSS 画像服务
 * 提供 BOSS 画像的创建、读取、更新和管理功能
 */
@Service
public class BossProfileService {

    private static final Logger logger = LoggerFactory.getLogger(BossProfileService.class);

    private final BossProfileRepository bossProfileRepository;
    private final SystemConfigService systemConfigService;
    private final ObjectMapper objectMapper;

    /**
     * 构造函数
     *
     * @param bossProfileRepository BOSS 画像仓储
     * @param systemConfigService 系统配置服务
     * @param objectMapper JSON 对象映射器
     */
    public BossProfileService(
            BossProfileRepository bossProfileRepository,
            SystemConfigService systemConfigService,
            ObjectMapper objectMapper) {
        this.bossProfileRepository = bossProfileRepository;
        this.systemConfigService = systemConfigService;
        this.objectMapper = objectMapper;
    }

    /**
     * 获取用户的 BOSS 画像
     *
     * @param userId 用户ID
     * @return BOSS 画像DTO，如果不存在返回默认画像
     */
    public BossProfile getBossProfile(String userId) {
        Optional<BossProfileEntity> entityOpt = bossProfileRepository.findByUserIdAndActive(userId, true);
        if (entityOpt.isPresent()) {
            return toBossProfileDTO(entityOpt.get());
        }

        // 返回默认画像
        return createDefaultBossProfile(userId);
    }

    /**
     * 获取用户的 BOSS 画像（仅返回已存储的，不返回默认）
     *
     * @param userId 用户ID
     * @return BOSS 画像DTO
     */
    public Optional<BossProfile> getBossProfileIfExists(String userId) {
        return bossProfileRepository.findByUserIdAndActive(userId, true)
                .map(this::toBossProfileDTO);
    }

    /**
     * 检查用户是否有 BOSS 画像
     *
     * @param userId 用户ID
     * @return 是否有画像
     */
    public boolean hasBossProfile(String userId) {
        return bossProfileRepository.existsByUserId(userId);
    }

    /**
     * 创建或更新 BOSS 画像
     *
     * @param userId 用户ID
     * @param profile BOSS 画像DTO
     * @return 更新后的 BOSS 画像DTO
     */
    @Transactional
    public BossProfile saveBossProfile(String userId, BossProfile profile) {
        BossProfileEntity entity = bossProfileRepository.findByUserId(userId)
                .orElse(new BossProfileEntity(userId));

        updateEntityFromDTO(entity, profile);
        BossProfileEntity savedEntity = bossProfileRepository.save(entity);

        logger.info("保存 BOSS 画像: userId={}", userId);
        return toBossProfileDTO(savedEntity);
    }

    /**
     * 更新 BOSS 画像
     *
     * @param userId 用户ID
     * @param profile BOSS 画像DTO
     * @return 更新后的 BOSS 画像DTO
     */
    @Transactional
    public BossProfile updateBossProfile(String userId, BossProfile profile) {
        Optional<BossProfileEntity> entityOpt = bossProfileRepository.findByUserId(userId);
        if (entityOpt.isEmpty()) {
            throw new IllegalArgumentException("BOSS 画像不存在: " + userId);
        }

        BossProfileEntity entity = entityOpt.get();
        updateEntityFromDTO(entity, profile);
        BossProfileEntity savedEntity = bossProfileRepository.save(entity);

        logger.info("更新 BOSS 画像: userId={}", userId);
        return toBossProfileDTO(savedEntity);
    }

    /**
     * 删除 BOSS 画像（软删除）
     *
     * @param userId 用户ID
     * @return 是否删除成功
     */
    @Transactional
    public boolean deleteBossProfile(String userId) {
        Optional<BossProfileEntity> entityOpt = bossProfileRepository.findByUserId(userId);
        if (entityOpt.isPresent()) {
            BossProfileEntity entity = entityOpt.get();
            entity.setActive(false);
            bossProfileRepository.save(entity);
            logger.info("软删除 BOSS 画像: userId={}", userId);
            return true;
        }
        return false;
    }

    /**
     * 硬删除 BOSS 画像
     *
     * @param userId 用户ID
     */
    @Transactional
    public void hardDeleteBossProfile(String userId) {
        bossProfileRepository.deleteByUserId(userId);
        logger.info("硬删除 BOSS 画像: userId={}", userId);
    }

    /**
     * 生成系统提示词
     *
     * @param userId 用户ID
     * @return 系统提示词
     */
    public String generateSystemPrompt(String userId) {
        BossProfile profile = getBossProfile(userId);
        StringBuilder prompt = new StringBuilder();

        prompt.append("你正在与 BOSS 用户 ").append(profile.getName()).append(" 沟通。\n\n");

        prompt.append("## BOSS 用户特征\n\n");

        // 决策风格
        if (profile.getDecisionStyle() != null) {
            prompt.append("- 决策风格: ").append(profile.getDecisionStyle().getDisplayName()).append("\n");
            prompt.append("  描述: ").append(profile.getDecisionStyle().getDescription()).append("\n");
        }

        // 沟通偏好
        if (profile.getCommunicationPreferences() != null && !profile.getCommunicationPreferences().isEmpty()) {
            prompt.append("- 沟通偏好: ").append(String.join(", ", profile.getCommunicationPreferences())).append("\n");
        }

        // 工作习惯
        if (profile.getWorkHabits() != null && !profile.getWorkHabits().isEmpty()) {
            prompt.append("- 工作习惯: ").append(String.join(", ", profile.getWorkHabits())).append("\n");
        }

        // 语言风格
        if (profile.getPreferredLanguageStyle() != null) {
            prompt.append("- 语言风格: ").append(profile.getPreferredLanguageStyle()).append("\n");
        }

        // 禁忌话题
        if (profile.getForbiddenTopics() != null && !profile.getForbiddenTopics().isEmpty()) {
            prompt.append("\n## 禁忌话题\n");
            prompt.append("请避免讨论以下话题: ").append(String.join(", ", profile.getForbiddenTopics())).append("\n");
        }

        // 响应时间期望
        if (profile.getResponseTimeExpectations() != null && !profile.getResponseTimeExpectations().isEmpty()) {
            prompt.append("\n## 响应时间期望\n");
            for (Map.Entry<String, Long> entry : profile.getResponseTimeExpectations().entrySet()) {
                prompt.append("- ").append(entry.getKey()).append(": ").append(entry.getValue()).append("ms\n");
            }
        }

        // 任务优先级
        if (profile.getTaskPriorities() != null && !profile.getTaskPriorities().isEmpty()) {
            prompt.append("\n## 任务优先级\n");
            for (Map.Entry<String, Integer> entry : profile.getTaskPriorities().entrySet()) {
                prompt.append("- ").append(entry.getKey()).append(": ").append(getPriorityLabel(entry.getValue())).append("\n");
            }
        }

        prompt.append("\n请根据以上特征调整你的沟通方式和回复风格。\n");

        return prompt.toString();
    }

    /**
     * 创建默认 BOSS 画像
     *
     * @param userId 用户ID
     * @return 默认 BOSS 画像
     */
    private BossProfile createDefaultBossProfile(String userId) {
        BossProfile profile = new BossProfile();
        profile.setName("默认 BOSS");

        String decisionStyleCode = systemConfigService.getConfig(SystemConfigKeys.Boss.DEFAULT_DECISION_STYLE, "DATA_DRIVEN");
        BossProfile.DecisionStyle decisionStyle = BossProfile.DecisionStyle.fromCode(decisionStyleCode);
        if (decisionStyle != null) {
            profile.setDecisionStyle(decisionStyle);
        }

        List<String> commPrefs = parseJsonArray(
                systemConfigService.getConfig(SystemConfigKeys.Boss.DEFAULT_COMMUNICATION_PREFERENCES, "[\"简洁\", \"直接\"]"));
        profile.setCommunicationPreferences(commPrefs);

        String langStyle = systemConfigService.getConfig(SystemConfigKeys.Boss.DEFAULT_LANGUAGE_STYLE, "正式");
        profile.setPreferredLanguageStyle(langStyle);

        profile.setActive(true);
        return profile;
    }

    /**
     * 将实体转换为 DTO
     *
     * @param entity BOSS 画像实体
     * @return BOSS 画像DTO
     */
    private BossProfile toBossProfileDTO(BossProfileEntity entity) {
        BossProfile profile = new BossProfile();

        // bossId 在 BossProfile 构造函数中已生成，需要通过其他方式处理
        // 暂时忽略 bossId 的设置，因为 BossProfile 的 bossId 是 final

        profile.setName(entity.getName());

        BossProfile.DecisionStyle decisionStyle = BossProfile.DecisionStyle.fromCode(entity.getDecisionStyle());
        if (decisionStyle != null) {
            profile.setDecisionStyle(decisionStyle);
        }

        profile.setCommunicationPreferences(parseJsonArray(entity.getCommunicationPreferences()));
        profile.setWorkHabits(parseJsonArray(entity.getWorkHabits()));
        profile.setTaskPriorities(parseJsonMapToInt(entity.getTaskPriorities()));
        profile.setResponseTimeExpectations(parseJsonMapToLong(entity.getResponseTimeExpectations()));
        profile.setForbiddenTopics(parseJsonArray(entity.getForbiddenTopics()));
        profile.setPreferredLanguageStyle(entity.getPreferredLanguageStyle());
        profile.setActive(entity.isActive());
        return profile;
    }

    /**
     * 将 DTO 更新到实体
     *
     * @param entity BOSS 画像实体
     * @param profile BOSS 画像DTO
     */
    private void updateEntityFromDTO(BossProfileEntity entity, BossProfile profile) {
        if (profile.getName() != null) {
            entity.setName(profile.getName());
        }
        if (profile.getDecisionStyle() != null) {
            entity.setDecisionStyle(profile.getDecisionStyle().name());
        }
        if (profile.getCommunicationPreferences() != null) {
            entity.setCommunicationPreferences(toJsonArray(profile.getCommunicationPreferences()));
        }
        if (profile.getWorkHabits() != null) {
            entity.setWorkHabits(toJsonArray(profile.getWorkHabits()));
        }
        if (profile.getTaskPriorities() != null) {
            entity.setTaskPriorities(toJsonMapInt(profile.getTaskPriorities()));
        }
        if (profile.getResponseTimeExpectations() != null) {
            entity.setResponseTimeExpectations(toJsonMapLong(profile.getResponseTimeExpectations()));
        }
        if (profile.getForbiddenTopics() != null) {
            entity.setForbiddenTopics(toJsonArray(profile.getForbiddenTopics()));
        }
        if (profile.getPreferredLanguageStyle() != null) {
            entity.setPreferredLanguageStyle(profile.getPreferredLanguageStyle());
        }
        entity.setActive(profile.isActive());
    }

    /**
     * 解析 JSON 数组
     *
     * @param json JSON 字符串
     * @return 列表
     */
    private List<String> parseJsonArray(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            logger.warn("解析 JSON 数组失败: {}", json, e);
            return new ArrayList<>();
        }
    }

    /**
     * 解析 JSON Map (Integer 值)
     *
     * @param json JSON 字符串
     * @return Map
     */
    private Map<String, Integer> parseJsonMapToInt(String json) {
        if (json == null || json.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Integer>>() {});
        } catch (JsonProcessingException e) {
            logger.warn("解析 JSON Map 失败: {}", json, e);
            return new HashMap<>();
        }
    }

    /**
     * 解析 JSON Map (Long 值)
     *
     * @param json JSON 字符串
     * @return Map
     */
    private Map<String, Long> parseJsonMapToLong(String json) {
        if (json == null || json.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Long>>() {});
        } catch (JsonProcessingException e) {
            logger.warn("解析 JSON Map 失败: {}", json, e);
            return new HashMap<>();
        }
    }

    /**
     * 将列表转换为 JSON 数组
     *
     * @param list 列表
     * @return JSON 字符串
     */
    private String toJsonArray(List<String> list) {
        if (list == null || list.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            logger.warn("序列化 JSON 数组失败", e);
            return "[]";
        }
    }

    /**
     * 将 Map (Integer 值) 转换为 JSON
     *
     * @param map Map
     * @return JSON 字符串
     */
    private String toJsonMapInt(Map<String, Integer> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException e) {
            logger.warn("序列化 JSON Map 失败", e);
            return "{}";
        }
    }

    /**
     * 将 Map (Long 值) 转换为 JSON
     *
     * @param map Map
     * @return JSON 字符串
     */
    private String toJsonMapLong(Map<String, Long> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException e) {
            logger.warn("序列化 JSON Map 失败", e);
            return "{}";
        }
    }

    /**
     * 获取优先级标签
     *
     * @param priority 优先级数值
     * @return 优先级标签
     */
    private String getPriorityLabel(int priority) {
        if (priority <= 2) {
            return "最高优先级";
        } else if (priority <= 4) {
            return "高优先级";
        } else if (priority <= 6) {
            return "中优先级";
        } else {
            return "低优先级";
        }
    }

    // ==================== 响应式方法 (Mono) (2026-06-10 新增) ====================
    // 用于 WebFlux 控制器, 阻塞 JPA 调用在 boundedElastic 线程池中执行, 避免阻塞事件循环

    /**
     * 响应式: 获取用户的 BOSS 画像
     * 在弹性线程池中执行, 不存在时返回默认画像
     *
     * @param userId 用户ID
     * @return BOSS 画像的 Mono 包装
     */
    public Mono<BossProfile> getBossProfileReactive(String userId) {
        return Mono.fromCallable(() -> getBossProfile(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取 BOSS 画像失败: userId={}, error={}", userId, e.getMessage(), e));
    }

    /**
     * 响应式: 检查用户是否有 BOSS 画像
     *
     * @param userId 用户ID
     * @return Mono 包装的布尔结果
     */
    public Mono<Boolean> hasBossProfileReactive(String userId) {
        return Mono.fromCallable(() -> bossProfileRepository.existsByUserId(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式检查 BOSS 画像失败: userId={}, error={}", userId, e.getMessage(), e));
    }

    /**
     * 响应式: 保存 BOSS 画像 (创建或更新)
     *
     * @param userId 用户ID
     * @param profile BOSS 画像 DTO
     * @return 保存后的 BOSS 画像的 Mono 包装
     */
    public Mono<BossProfile> saveBossProfileReactive(String userId, BossProfile profile) {
        return Mono.fromCallable(() -> saveBossProfile(userId, profile))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式保存 BOSS 画像失败: userId={}, error={}", userId, e.getMessage(), e));
    }

    /**
     * 响应式: 更新 BOSS 画像
     *
     * @param userId 用户ID
     * @param profile BOSS 画像 DTO
     * @return 更新后的 BOSS 画像的 Mono 包装
     */
    public Mono<BossProfile> updateBossProfileReactive(String userId, BossProfile profile) {
        return Mono.fromCallable(() -> updateBossProfile(userId, profile))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式更新 BOSS 画像失败: userId={}, error={}", userId, e.getMessage(), e));
    }

    /**
     * 响应式: 软删除 BOSS 画像
     *
     * @param userId 用户ID
     * @return 是否删除成功的 Mono 包装
     */
    public Mono<Boolean> deleteBossProfileReactive(String userId) {
        return Mono.fromCallable(() -> deleteBossProfile(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式删除 BOSS 画像失败: userId={}, error={}", userId, e.getMessage(), e));
    }

    /**
     * 响应式: 生成系统提示词
     *
     * @param userId 用户ID
     * @return 系统提示词的 Mono 包装
     */
    public Mono<String> generateSystemPromptReactive(String userId) {
        return Mono.fromCallable(() -> generateSystemPrompt(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式生成 BOSS 系统提示词失败: userId={}, error={}", userId, e.getMessage(), e));
    }
}