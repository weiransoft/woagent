package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.RerankerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 技能注册表
 * 管理技能的注册、发现和生命周期
 * 支持基于重排序的智能搜索
 * 
 * 根据技能模块 PRD，SkillRegistry 负责：
 * - 技能注册：注册技能到系统
 * - 技能发现：发现系统中的技能
 * - 技能查询：根据名称或类别查询技能
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证技能映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class SkillRegistry {

    private static final Logger logger = LoggerFactory.getLogger(SkillRegistry.class);

    /**
     * 技能存储（按 ID 索引）
     */
    private final Map<String, Skill> skillsById;

    /**
     * 技能存储（按名称索引）
     */
    private final Map<String, Skill> skillsByName;

    /**
     * 技能分类索引
     */
    private final Map<String, Set<String>> categoryIndex;

    /**
     * 技能标签索引
     */
    private final Map<String, Set<String>> tagIndex;

    /**
     * 重排序服务管理器
     */
    private final RerankerManager rerankerManager;

    /**
     * 是否启用重排序
     */
    private boolean rerankingEnabled = true;

    /**
     * 重排序返回top结果数量
     */
    private int defaultTopN = 10;

    /**
     * 构造方法，通过构造器注入依赖
     * @param rerankerManager 重排序服务管理器
     */
    public SkillRegistry(RerankerManager rerankerManager) {
        this.rerankerManager = rerankerManager;
        this.skillsById = new ConcurrentHashMap<>();
        this.skillsByName = new ConcurrentHashMap<>();
        this.categoryIndex = new ConcurrentHashMap<>();
        this.tagIndex = new ConcurrentHashMap<>();
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        this.rerankingEnabled = enabled;
        logger.info("技能注册表重排序功能: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        this.defaultTopN = Math.max(1, topN);
    }

    /**
     * 注册技能
     * 
     * @param skill 技能实例
     * @return 是否成功 Mono
     */
    public Mono<Boolean> register(Skill skill) {
        return Mono.fromCallable(() -> {
            if (skill == null) {
                throw new IllegalArgumentException("技能不能为空");
            }

            String skillId = skill.getSkillId();
            String name = skill.getName();

            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("技能名称不能为空");
            }

            // 检查名称是否已存在
            if (skillsByName.containsKey(name)) {
                logger.warn("技能名称已存在: {}", name);
                return false;
            }

            // 注册技能
            skillsById.put(skillId, skill);
            skillsByName.put(name, skill);

            // 更新分类索引
            String category = skill.getCategory();
            if (category != null && !category.isEmpty()) {
                categoryIndex.computeIfAbsent(category, k -> ConcurrentHashMap.newKeySet()).add(skillId);
            }

            // 更新标签索引
            for (String tag : skill.getTags()) {
                tagIndex.computeIfAbsent(tag, k -> ConcurrentHashMap.newKeySet()).add(skillId);
            }

            logger.info("注册技能: {} (ID: {}, 版本: {})", name, skillId, skill.getVersion());
            return true;
        });
    }

    /**
     * 注销技能
     * 
     * @param skillId 技能 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> unregister(String skillId) {
        return Mono.fromCallable(() -> {
            Skill skill = skillsById.remove(skillId);
            if (skill == null) {
                return false;
            }

            // 移除名称索引
            skillsByName.remove(skill.getName());

            // 更新分类索引
            String category = skill.getCategory();
            if (category != null) {
                Set<String> categorySkills = categoryIndex.get(category);
                if (categorySkills != null) {
                    categorySkills.remove(skillId);
                }
            }

            // 更新标签索引
            for (String tag : skill.getTags()) {
                Set<String> tagSkills = tagIndex.get(tag);
                if (tagSkills != null) {
                    tagSkills.remove(skillId);
                }
            }

            logger.info("注销技能: {} ({})", skill.getName(), skillId);
            return true;
        });
    }

    /**
     * 获取技能（按 ID）
     * 
     * @param skillId 技能 ID
     * @return 技能实例 Mono
     */
    public Mono<Skill> getSkill(String skillId) {
        return Mono.justOrEmpty(skillsById.get(skillId));
    }

    /**
     * 获取技能（按名称）
     * 
     * @param name 技能名称
     * @return 技能实例 Mono
     */
    public Mono<Skill> getSkillByName(String name) {
        return Mono.justOrEmpty(skillsByName.get(name));
    }

    /**
     * 检查技能是否存在
     * 
     * @param skillId 技能 ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String skillId) {
        return Mono.just(skillsById.containsKey(skillId));
    }

    /**
     * 检查技能名称是否存在
     * 
     * @param name 技能名称
     * @return 是否存在 Mono
     */
    public Mono<Boolean> existsByName(String name) {
        return Mono.just(skillsByName.containsKey(name));
    }

    /**
     * 获取所有技能
     * 
     * @return 技能列表 Flux
     */
    public Flux<Skill> getAllSkills() {
        return Flux.fromIterable(skillsById.values());
    }

    /**
     * 获取所有启用的技能
     * 
     * @return 技能列表 Flux
     */
    public Flux<Skill> getEnabledSkills() {
        return Flux.fromIterable(skillsById.values())
                .filter(Skill::isEnabled);
    }

    /**
     * 按类别获取技能
     * 
     * @param category 技能类别
     * @return 技能列表 Flux
     */
    public Flux<Skill> getSkillsByCategory(String category) {
        Set<String> skillIds = categoryIndex.get(category);
        if (skillIds == null || skillIds.isEmpty()) {
            return Flux.empty();
        }

        return Flux.fromIterable(skillIds)
                .map(skillsById::get)
                .filter(Objects::nonNull);
    }

    /**
     * 按标签获取技能
     * 
     * @param tag 技能标签
     * @return 技能列表 Flux
     */
    public Flux<Skill> getSkillsByTag(String tag) {
        Set<String> skillIds = tagIndex.get(tag);
        if (skillIds == null || skillIds.isEmpty()) {
            return Flux.empty();
        }

        return Flux.fromIterable(skillIds)
                .map(skillsById::get)
                .filter(Objects::nonNull);
    }

    /**
     * 搜索技能
     * 根据名称或描述中的关键词搜索
     * 
     * @param keyword 关键词
     * @return 技能列表 Flux
     */
    public Flux<Skill> searchSkills(String keyword) {
        return searchSkills(keyword, defaultTopN);
    }

    /**
     * 搜索技能（支持重排序）
     * 根据名称或描述中的关键词搜索，并使用重排序提升结果相关性
     * 
     * @param keyword 关键词
     * @param topN 返回结果数量
     * @return 技能列表 Flux
     */
    public Flux<Skill> searchSkills(String keyword, int topN) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllSkills();
        }

        // 第一阶段：基于关键词的初步召回
        String lowerKeyword = keyword.toLowerCase();
        List<Skill> initialResults = skillsById.values().stream()
                .filter(skill -> {
                    String name = skill.getName().toLowerCase();
                    String desc = skill.getDescription().toLowerCase();
                    return name.contains(lowerKeyword) || desc.contains(lowerKeyword);
                })
                .collect(Collectors.toList());

        if (initialResults.isEmpty()) {
            return Flux.empty();
        }

        // 第二阶段：重排序（如果启用）
        if (rerankingEnabled && rerankerManager.isServiceAvailable("qwen3")) {
            return performRerankedSearch(keyword, initialResults, topN);
        } else {
            // 不启用重排序时，直接返回初步结果
            return Flux.fromIterable(initialResults.stream().limit(topN).collect(Collectors.toList()));
        }
    }

    /**
     * 执行重排序搜索
     * @param query 查询关键词
     * @param initialResults 初步结果
     * @param topN 返回数量
     * @return 重排序后的技能列表
     */
    private Flux<Skill> performRerankedSearch(String query, List<Skill> initialResults, int topN) {
        try {
            // 将技能转换为文档列表
            List<String> documents = initialResults.stream()
                    .map(skill -> skill.getName() + "\n" + skill.getDescription())
                    .collect(Collectors.toList());

            // 调用重排序服务
            RerankerService.RerankOptions options = new RerankerService.RerankOptions(topN);
            List<RerankerService.RerankResult> rerankedResults = rerankerManager.rerank(query, documents, options);

            // 将重排序结果转换回技能列表
            List<Skill> finalResults = new ArrayList<>();
            for (RerankerService.RerankResult result : rerankedResults) {
                int originalIndex = result.getIndex();
                if (originalIndex >= 0 && originalIndex < initialResults.size()) {
                    Skill skill = initialResults.get(originalIndex);
                    finalResults.add(skill);
                }
            }

            logger.info("技能搜索: query='{}', 初步结果={}, 重排序后={}", 
                    query, initialResults.size(), finalResults.size());

            return Flux.fromIterable(finalResults);

        } catch (Exception e) {
            logger.error("技能重排序失败，使用原始结果: {}", e.getMessage());
            return Flux.fromIterable(initialResults.stream().limit(topN).collect(Collectors.toList()));
        }
    }

    /**
     * 推荐技能
     * 根据上下文推荐相关技能
     * 
     * @param context 上下文信息
     * @return 推荐技能列表 Flux
     */
    public Flux<Skill> recommendSkills(String context) {
        return recommendSkills(context, defaultTopN);
    }

    /**
     * 推荐技能（支持重排序）
     * 根据上下文推荐相关技能，使用重排序提升推荐质量
     * 
     * @param context 上下文信息
     * @param topN 返回结果数量
     * @return 推荐技能列表 Flux
     */
    public Flux<Skill> recommendSkills(String context, int topN) {
        if (context == null || context.trim().isEmpty()) {
            return getEnabledSkills().take(topN);
        }

        // 获取所有启用的技能作为候选
        List<Skill> candidateSkills = skillsById.values().stream()
                .filter(Skill::isEnabled)
                .collect(Collectors.toList());

        if (candidateSkills.isEmpty()) {
            return Flux.empty();
        }

        // 使用重排序进行智能推荐
        if (rerankingEnabled && rerankerManager.isServiceAvailable("qwen3")) {
            return performRerankedSearch(context, candidateSkills, topN);
        } else {
            // 不启用重排序时，基于关键词匹配度排序
            String lowerContext = context.toLowerCase();
            return Flux.fromIterable(candidateSkills.stream()
                    .sorted((a, b) -> {
                        int scoreA = calculateMatchScore(a, lowerContext);
                        int scoreB = calculateMatchScore(b, lowerContext);
                        return Integer.compare(scoreB, scoreA);
                    })
                    .limit(topN)
                    .collect(Collectors.toList()));
        }
    }

    /**
     * 计算技能与上下文的匹配分数
     * @param skill 技能
     * @param context 上下文
     * @return 匹配分数
     */
    private int calculateMatchScore(Skill skill, String context) {
        int score = 0;
        String name = skill.getName().toLowerCase();
        String desc = skill.getDescription().toLowerCase();
        
        if (name.contains(context)) {
            score += 10;
        }
        if (desc.contains(context)) {
            score += 5;
        }
        
        // 类别匹配
        String category = skill.getCategory();
        if (category != null && category.toLowerCase().contains(context)) {
            score += 3;
        }
        
        return score;
    }

    /**
     * 获取技能数量
     * 
     * @return 技能数量
     */
    public int getSkillCount() {
        return skillsById.size();
    }

    /**
     * 获取所有分类
     * 
     * @return 分类列表 Mono
     */
    public Mono<List<String>> getAllCategories() {
        return Mono.just(new ArrayList<>(categoryIndex.keySet()));
    }

    /**
     * 获取所有标签
     * 
     * @return 标签列表 Mono
     */
    public Mono<List<String>> getAllTags() {
        return Mono.just(new ArrayList<>(tagIndex.keySet()));
    }

    /**
     * 启用技能
     * 
     * @param skillId 技能 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> enableSkill(String skillId) {
        return getSkill(skillId)
                .map(skill -> {
                    skill.enable();
                    logger.info("启用技能: {}", skill.getName());
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 禁用技能
     * 
     * @param skillId 技能 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> disableSkill(String skillId) {
        return getSkill(skillId)
                .map(skill -> {
                    skill.disable();
                    logger.info("禁用技能: {}", skill.getName());
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 检查技能名称是否已注册（同步方法，用于安全白名单检查）
     * 安全检查：白名单验证，只有已注册的技能名称才能被执行
     *
     * @param name 技能名称或工具名称
     * @return 如果名称已注册返回 true，否则返回 false
     */
    public boolean isSkillRegistered(String name) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        return skillsByName.containsKey(name);
    }

    /**
     * 获取所有已注册的技能名称集合（同步方法，用于白名单获取）
     *
     * @return 已注册技能名称的不可变集合
     */
    public Set<String> getRegisteredSkillNames() {
        return Collections.unmodifiableSet(new HashSet<>(skillsByName.keySet()));
    }

    /**
     * 清空所有技能
     */
    public void clear() {
        skillsById.clear();
        skillsByName.clear();
        categoryIndex.clear();
        tagIndex.clear();
        logger.info("清空所有技能");
    }
}
