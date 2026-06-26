package com.weiransoft.woagent.core.soul;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 灵魂管理器
 * 管理灵魂的创建、存储、检索和生命周期
 * 
 * SoulManager 是 Soul 模块的管理组件，职责包括：
 * - 灵魂的创建和初始化
 * - 灵魂的存储和检索（生命周期管理）
 * - 预设灵魂的管理
 * - 团队成员绑定的管理
 * 
 * 注意：SoulManager 不负责核心逻辑处理（如情感自适应、行为模式触发），
 * 这些逻辑由 SoulEngine 处理
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证 souls 映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class SoulManager {

    private static final Logger logger = LoggerFactory.getLogger(SoulManager.class);

    /**
     * 灵魂存储
     * 使用 ConcurrentHashMap 保证线程安全
     */
    private final Map<String, Soul> souls;

    /**
     * 团队成员绑定存储
     * 键为 teamId:memberId
     */
    private final Map<String, TeamMemberBinding> teamBindings;

    /**
     * 默认灵魂ID
     */
    private String defaultSoulId;

    /**
     * 构造方法
     */
    public SoulManager() {
        this.souls = new ConcurrentHashMap<>();
        this.teamBindings = new ConcurrentHashMap<>();
        initDefaultSoul();
    }

    /**
     * 初始化默认灵魂
     */
    private void initDefaultSoul() {
        Soul defaultSoul = Soul.fromPreset(SoulPreset.CLARA);
        souls.put(defaultSoul.getSoulId(), defaultSoul);
        defaultSoulId = defaultSoul.getSoulId();
        logger.info("初始化默认灵魂: {} ({})", defaultSoul.getEssence().getName().getPrimary(), defaultSoulId);
    }

    /**
     * 创建灵魂
     * 
     * @param name 灵魂名称
     * @param nature 本质描述
     * @param purpose 存在目的
     * @return 灵魂 Mono
     */
    public Mono<Soul> createSoul(String name, String nature, String purpose) {
        return Mono.fromCallable(() -> {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("灵魂名称不能为空");
            }
            if (nature == null || nature.trim().isEmpty()) {
                throw new IllegalArgumentException("本质描述不能为空");
            }
            if (purpose == null || purpose.trim().isEmpty()) {
                throw new IllegalArgumentException("存在目的不能为空");
            }
            
            Soul soul = Soul.create(name, nature, purpose);
            souls.put(soul.getSoulId(), soul);
            logger.info("创建灵魂: {} ({})", name, soul.getSoulId());
            return soul;
        });
    }

    /**
     * 从预设创建灵魂
     * 
     * @param presetName 预设名称
     * @return 灵魂 Mono
     */
    public Mono<Soul> createSoulFromPreset(String presetName) {
        return Mono.fromCallable(() -> {
            SoulPreset preset = SoulPreset.fromName(presetName);
            if (preset == null) {
                throw new IllegalArgumentException("未找到预设: " + presetName);
            }

            Soul soul = Soul.fromPreset(preset);
            souls.put(soul.getSoulId(), soul);
            logger.info("从预设创建灵魂: {} ({})", preset.getName(), soul.getSoulId());
            return soul;
        });
    }

    /**
     * 创建自定义灵魂
     * 
     * @param essence 核心本质
     * @param personality 人格矩阵
     * @param expression 表达风格
     * @return 灵魂 Mono
     */
    public Mono<Soul> createSoul(CoreEssence essence, PersonalityMatrix personality, ExpressionStyle expression) {
        return Mono.fromCallable(() -> {
            Soul soul = Soul.create(essence, personality, expression);
            souls.put(soul.getSoulId(), soul);
            logger.info("创建自定义灵魂: {} ({})", essence.getName().getPrimary(), soul.getSoulId());
            return soul;
        });
    }

    /**
     * 获取灵魂
     * 
     * @param soulId 灵魂ID
     * @return 灵魂 Mono
     */
    public Mono<Soul> getSoul(String soulId) {
        return Mono.justOrEmpty(souls.get(soulId))
                .doOnNext(soul -> logger.debug("获取灵魂: {}", soulId));
    }

    /**
     * 获取默认灵魂
     * 
     * @return 默认灵魂 Mono
     */
    public Mono<Soul> getDefaultSoul() {
        return getSoul(defaultSoulId);
    }

    /**
     * 设置默认灵魂
     * 
     * @param soulId 灵魂ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> setDefaultSoul(String soulId) {
        return Mono.fromCallable(() -> {
            if (!souls.containsKey(soulId)) {
                logger.warn("设置默认灵魂失败，灵魂不存在: {}", soulId);
                return false;
            }
            defaultSoulId = soulId;
            logger.info("设置默认灵魂: {}", soulId);
            return true;
        });
    }

    /**
     * 删除灵魂
     * 
     * @param soulId 灵魂ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> removeSoul(String soulId) {
        return Mono.fromCallable(() -> {
            if (soulId.equals(defaultSoulId)) {
                logger.warn("无法删除默认灵魂: {}", soulId);
                return false;
            }

            Soul removed = souls.remove(soulId);
            if (removed != null) {
                logger.info("删除灵魂: {} ({})", removed.getEssence().getName().getPrimary(), soulId);
                return true;
            }
            return false;
        });
    }

    /**
     * 获取所有灵魂
     * 
     * @return 灵魂映射 Mono
     */
    public Mono<Map<String, Soul>> getAllSouls() {
        return Mono.just(souls);
    }

    /**
     * 获取所有灵魂列表
     * 
     * @return 灵魂列表 Flux
     */
    public Flux<Soul> getAllSoulsAsList() {
        return Flux.fromIterable(souls.values());
    }

    /**
     * 检查灵魂是否存在
     * 
     * @param soulId 灵魂ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String soulId) {
        return Mono.just(souls.containsKey(soulId));
    }

    /**
     * 更新灵魂
     * 
     * @param soul 灵魂
     * @return 是否成功 Mono
     */
    public Mono<Boolean> updateSoul(Soul soul) {
        return Mono.fromCallable(() -> {
            if (soul == null || soul.getSoulId() == null) {
                return false;
            }

            if (!souls.containsKey(soul.getSoulId())) {
                logger.warn("更新灵魂失败，灵魂不存在: {}", soul.getSoulId());
                return false;
            }

            soul.touch();
            souls.put(soul.getSoulId(), soul);
            logger.debug("更新灵魂: {}", soul.getSoulId());
            return true;
        });
    }

    /**
     * 添加记忆印记到灵魂
     * 
     * @param soulId 灵魂ID
     * @param content 记忆内容
     * @param influence 影响描述
     * @param strength 影响强度
     * @return 是否成功 Mono
     */
    public Mono<Boolean> addMemory(String soulId, String content, String influence, double strength) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.addMemory(content, influence, strength);
                    logger.info("添加记忆到灵魂 {}: {}", soul.getEssence().getName().getPrimary(), content);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 添加行为模式到灵魂
     * 
     * @param soulId 灵魂ID
     * @param name 模式名称
     * @param trigger 触发条件
     * @param response 响应内容
     * @return 是否成功 Mono
     */
    public Mono<Boolean> addPattern(String soulId, String name, String trigger, String response) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.addPattern(name, trigger, response);
                    logger.info("添加行为模式到灵魂 {}: {}", soul.getEssence().getName().getPrimary(), name);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 设置灵魂情感状态
     * 
     * @param soulId 灵魂ID
     * @param tone 情感基调
     * @param intensity 情感强度
     * @return 是否成功 Mono
     */
    public Mono<Boolean> setEmotion(String soulId, EmotionalState.EmotionalTone tone, double intensity) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.withEmotion(tone, intensity);
                    logger.debug("设置灵魂情感: {} -> {} ({})",
                            soul.getEssence().getName().getPrimary(),
                            tone.getDisplayName(),
                            intensity);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 根据上下文调整灵魂情感
     * 
     * @param soulId 灵魂ID
     * @param context 上下文
     * @return 是否成功 Mono
     */
    public Mono<Boolean> adaptEmotion(String soulId, String context) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.adaptToContext(context);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 获取灵魂的系统提示
     * 
     * @param soulId 灵魂ID
     * @return 系统提示 Mono
     */
    public Mono<String> getSystemPrompt(String soulId) {
        return getSoul(soulId)
                .map(Soul::toSystemPrompt)
                .defaultIfEmpty("");
    }

    /**
     * 获取灵魂的人格摘要
     * 
     * @param soulId 灵魂ID
     * @return 人格摘要 Mono
     */
    public Mono<String> getPersonalitySummary(String soulId) {
        return getSoul(soulId)
                .map(Soul::personalitySummary)
                .defaultIfEmpty("未找到指定的灵魂");
    }

    /**
     * 获取所有可用的预设名称
     * 
     * @return 预设名称列表
     */
    public List<String> getAvailablePresets() {
        return SoulPreset.getAllPresetNames();
    }

    /**
     * 获取预设详情
     * 
     * @param presetName 预设名称
     * @return 预设摘要
     */
    public Optional<String> getPresetSummary(String presetName) {
        SoulPreset preset = SoulPreset.fromName(presetName);
        return Optional.ofNullable(preset).map(SoulPreset::toSummary);
    }

    /**
     * 激活灵魂
     * 
     * @param soulId 灵魂ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> activateSoul(String soulId) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.activate();
                    logger.info("激活灵魂: {}", soulId);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 停用灵魂
     * 
     * @param soulId 灵魂ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> deactivateSoul(String soulId) {
        return getSoul(soulId)
                .map(soul -> {
                    soul.deactivate();
                    logger.info("停用灵魂: {}", soulId);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 获取活跃灵魂列表
     * 
     * @return 活跃灵魂列表 Flux
     */
    public Flux<Soul> getActiveSouls() {
        return Flux.fromIterable(souls.values())
                .filter(Soul::isActive);
    }

    /**
     * 获取灵魂数量
     * 
     * @return 灵魂数量
     */
    public int getSoulCount() {
        return souls.size();
    }

    /**
     * 获取活跃灵魂数量
     * 
     * @return 活跃灵魂数量
     */
    public long getActiveSoulCount() {
        return souls.values().stream()
                .filter(Soul::isActive)
                .count();
    }

    /**
     * 绑定 Soul 到团队角色
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @param role 团队角色
     * @return 绑定 Mono
     */
    public Mono<TeamMemberBinding> bindSoulToRole(String teamId, String memberId, TeamMemberBinding.TeamRole role) {
        return Mono.fromCallable(() -> {
            // 输入验证
            if (teamId == null || teamId.trim().isEmpty()) {
                throw new IllegalArgumentException("团队 ID 不能为空");
            }
            if (memberId == null || memberId.trim().isEmpty()) {
                throw new IllegalArgumentException("成员 ID 不能为空");
            }
            if (role == null) {
                throw new IllegalArgumentException("团队角色不能为空");
            }
            
            TeamMemberBinding binding = TeamMemberBinding.create(teamId, memberId, role);
            String bindingKey = teamId + ":" + memberId;
            teamBindings.put(bindingKey, binding);
            logger.info("绑定 Soul 到团队角色: teamId={}, memberId={}, role={}", teamId, memberId, role.getDisplayName());
            return binding;
        });
    }

    /**
     * 从预设绑定 Soul 到团队角色
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @param role 团队角色
     * @param preset 人格预设
     * @return 绑定 Mono
     */
    public Mono<TeamMemberBinding> bindSoulFromPreset(String teamId, String memberId, TeamMemberBinding.TeamRole role, SoulPreset preset) {
        return Mono.fromCallable(() -> {
            // 输入验证
            if (teamId == null || teamId.trim().isEmpty()) {
                throw new IllegalArgumentException("团队 ID 不能为空");
            }
            if (memberId == null || memberId.trim().isEmpty()) {
                throw new IllegalArgumentException("成员 ID 不能为空");
            }
            if (role == null) {
                throw new IllegalArgumentException("团队角色不能为空");
            }
            if (preset == null) {
                throw new IllegalArgumentException("人格预设不能为空");
            }
            
            TeamMemberBinding binding = TeamMemberBinding.createFromPreset(teamId, memberId, role, preset);
            String bindingKey = teamId + ":" + memberId;
            teamBindings.put(bindingKey, binding);
            logger.info("从预设绑定 Soul 到团队角色: teamId={}, memberId={}, role={}, preset={}", 
                    teamId, memberId, role.getDisplayName(), preset.getName());
            return binding;
        });
    }

    /**
     * 获取团队绑定
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @return 绑定 Mono
     */
    public Mono<TeamMemberBinding> getTeamBinding(String teamId, String memberId) {
        String bindingKey = teamId + ":" + memberId;
        return Mono.justOrEmpty(teamBindings.get(bindingKey));
    }

    /**
     * 获取团队所有绑定
     * 
     * @param teamId 团队 ID
     * @return 绑定列表 Flux
     */
    public Flux<TeamMemberBinding> getTeamBindings(String teamId) {
        return Flux.fromIterable(teamBindings.values())
                .filter(binding -> binding.getTeamId().equals(teamId));
    }

    /**
     * 解除团队绑定
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> unbindSoulFromRole(String teamId, String memberId) {
        return Mono.fromCallable(() -> {
            String bindingKey = teamId + ":" + memberId;
            TeamMemberBinding removed = teamBindings.remove(bindingKey);
            if (removed != null) {
                logger.info("解除团队绑定: teamId={}, memberId={}, role={}", 
                        teamId, memberId, removed.getRole().getDisplayName());
                return true;
            }
            return false;
        });
    }

    /**
     * 清理非活跃灵魂
     * 删除超过指定时间未更新的非活跃灵魂
     * 
     * @param maxInactiveMs 最大非活跃时间（毫秒）
     * @return 清理数量 Mono
     */
    public Mono<Long> cleanupInactiveSouls(long maxInactiveMs) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minusMillis(maxInactiveMs);
            long removed = souls.entrySet().stream()
                    .filter(e -> !e.getKey().equals(defaultSoulId))
                    .filter(e -> !e.getValue().isActive())
                    .filter(e -> e.getValue().getUpdatedAt().isBefore(threshold))
                    .peek(e -> logger.info("清理非活跃灵魂: {}", e.getKey()))
                    .count();

            souls.entrySet().removeIf(e ->
                    !e.getKey().equals(defaultSoulId) &&
                            !e.getValue().isActive() &&
                            e.getValue().getUpdatedAt().isBefore(threshold));

            return removed;
        });
    }

    public String getDefaultSoulId() {
        return defaultSoulId;
    }
}
