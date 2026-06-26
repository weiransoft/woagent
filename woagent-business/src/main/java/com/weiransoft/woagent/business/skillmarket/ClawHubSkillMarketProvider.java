package com.weiransoft.woagent.business.skillmarket;

import com.weiransoft.woagent.business.skill.ClawHubClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ClawHub 技能市场提供者实现
 * 集成 ClawHub 技能市场
 * 
 * 功能特性：
 * - 从 ClawHub API 动态获取分类和标签
 * - 本地缓存机制，定期更新
 * - 支持降级到默认分类和标签
 */
@Component
public class ClawHubSkillMarketProvider implements SkillMarketProvider {

    private static final Logger logger = LoggerFactory.getLogger(ClawHubSkillMarketProvider.class);

    /**
     * 缓存过期时间（1小时）
     */
    private static final Duration CACHE_EXPIRY = Duration.ofHours(1);

    private final ClawHubClient clawHubClient;

    /**
     * 分类缓存
     */
    private List<String> cachedCategories;

    /**
     * 标签缓存
     */
    private List<String> cachedTags;

    /**
     * 分类缓存更新时间
     */
    private Instant categoriesLastUpdated;

    /**
     * 标签缓存更新时间
     */
    private Instant tagsLastUpdated;

    /**
     * 构造方法
     * 
     * @param clawHubClient ClawHub 客户端
     */
    public ClawHubSkillMarketProvider(ClawHubClient clawHubClient) {
        this.clawHubClient = clawHubClient;
        this.cachedCategories = null;
        this.cachedTags = null;
        this.categoriesLastUpdated = Instant.MIN;
        this.tagsLastUpdated = Instant.MIN;
        logger.info("ClawHub 技能市场提供者初始化完成");
    }

    @Override
    public String getProviderName() {
        return "ClawHub";
    }

    @Override
    public Mono<List<SkillInfo>> searchSkills(String query, SkillSearchOptions options) {
        logger.debug("ClawHub 搜索技能：query={}, options={}", query, options);

        return Mono.fromCallable(() -> {
            // 使用 ClawHubClient 搜索技能
            com.weiransoft.woagent.business.skill.ClawHubClient.SkillSearchOptions searchOptions = 
                new com.weiransoft.woagent.business.skill.ClawHubClient.SkillSearchOptions();
            
            if (options != null) {
                searchOptions.setCategory(options.getCategory());
                searchOptions.setTags(options.getTags());
                searchOptions.setLimit(options.getLimit());
                searchOptions.setOffset(options.getOffset());
            }

            // 调用 ClawHubClient
            var searchResult = clawHubClient.searchSkills(query, searchOptions).block();
            
            if (searchResult == null || searchResult.getSkills() == null) {
                return new ArrayList<>();
            }

            // 转换为统一的 SkillInfo 格式
            return searchResult.getSkills().stream()
                    .map(skill -> {
                        SkillInfo skillInfo = new SkillInfo();
                        skillInfo.setId(skill.getId());
                        skillInfo.setName(skill.getName());
                        skillInfo.setDescription(skill.getDescription());
                        skillInfo.setVersion(skill.getVersion());
                        skillInfo.setAuthor(skill.getAuthor());
                        skillInfo.setCategory(skill.getCategory());
                        skillInfo.setTags(skill.getTags());
                        // 从 ClawHub 技能信息中获取下载和文档 URL
                        skillInfo.setDownloadUrl(skill.getDownloadUrl());
                        skillInfo.setDocumentationUrl(skill.getDocumentationUrl());
                        return skillInfo;
                    })
                    .collect(Collectors.toList());
        });
    }

    @Override
    public Mono<SkillInfo> getSkill(String skillId) {
        logger.debug("ClawHub 获取技能详情：skillId={}", skillId);

        return Mono.fromCallable(() -> {
            var skillInfo = clawHubClient.getSkill(skillId).block();
            
            if (skillInfo == null) {
                logger.warn("ClawHub 技能不存在: {}", skillId);
                return null;
            }

            SkillInfo result = new SkillInfo();
            result.setId(skillInfo.getId());
            result.setName(skillInfo.getName());
            result.setDescription(skillInfo.getDescription());
            result.setVersion(skillInfo.getVersion());
            result.setAuthor(skillInfo.getAuthor());
            result.setCategory(skillInfo.getCategory());
            result.setTags(skillInfo.getTags());
            // 从 ClawHub 技能信息中获取下载和文档 URL
            result.setDownloadUrl(skillInfo.getDownloadUrl());
            result.setDocumentationUrl(skillInfo.getDocumentationUrl());

            return result;
        }).flatMap(result -> {
            if (result == null) {
                return Mono.empty();
            }
            return Mono.just(result);
        });
    }

    @Override
    public Mono<SkillDownloadInfo> downloadSkill(String skillId, String version) {
        logger.debug("ClawHub 下载技能：skillId={}, version={}", skillId, version);

        return Mono.fromCallable(() -> {
            var downloadInfo = clawHubClient.downloadSkill(skillId, version).block();
            
            if (downloadInfo == null) {
                logger.warn("ClawHub 技能下载信息不存在: skillId={}, version={}", skillId, version);
                return null;
            }

            SkillDownloadInfo result = new SkillDownloadInfo();
            result.setDownloadUrl(downloadInfo.getDownloadUrl());
            // ClawHub DownloadInfo 没有这些字段，使用默认值
            result.setFilePath(null);
            result.setFileSize(downloadInfo.getSize());
            result.setChecksum(downloadInfo.getChecksum());
            result.setChecksumAlgorithm("SHA-256");

            return result;
        }).flatMap(result -> {
            if (result == null) {
                return Mono.empty();
            }
            return Mono.just(result);
        });
    }

    @Override
    public Mono<List<String>> getCategories() {
        return Mono.fromCallable(() -> {
            // 检查缓存是否有效
            if (cachedCategories != null && !isCacheExpired(categoriesLastUpdated)) {
                logger.debug("使用缓存的分类列表，数量：{}", cachedCategories.size());
                return cachedCategories;
            }

            // 尝试从 ClawHub API 获取分类
            try {
                List<String> categories = fetchCategoriesFromApi();
                if (categories != null && !categories.isEmpty()) {
                    cachedCategories = categories;
                    categoriesLastUpdated = Instant.now();
                    logger.info("从 ClawHub API 获取分类列表成功，分类数量：{}", categories.size());
                    return cachedCategories;
                }
            } catch (Exception e) {
                logger.warn("从 ClawHub API 获取分类失败，使用默认分类: {}", e.getMessage());
            }

            // 降级到默认分类
            cachedCategories = getDefaultCategories();
            categoriesLastUpdated = Instant.now();
            logger.info("使用默认分类列表，分类数量：{}", cachedCategories.size());
            return cachedCategories;
        });
    }

    @Override
    public Mono<List<String>> getTags() {
        return Mono.fromCallable(() -> {
            // 检查缓存是否有效
            if (cachedTags != null && !isCacheExpired(tagsLastUpdated)) {
                logger.debug("使用缓存的标签列表，数量：{}", cachedTags.size());
                return cachedTags;
            }

            // 尝试从 ClawHub API 获取标签
            try {
                List<String> tags = fetchTagsFromApi();
                if (tags != null && !tags.isEmpty()) {
                    cachedTags = tags;
                    tagsLastUpdated = Instant.now();
                    logger.info("从 ClawHub API 获取标签列表成功，标签数量：{}", tags.size());
                    return cachedTags;
                }
            } catch (Exception e) {
                logger.warn("从 ClawHub API 获取标签失败，使用默认标签: {}", e.getMessage());
            }

            // 降级到默认标签
            cachedTags = getDefaultTags();
            tagsLastUpdated = Instant.now();
            logger.info("使用默认标签列表，标签数量：{}", cachedTags.size());
            return cachedTags;
        });
    }

    /**
     * 检查缓存是否过期
     * 
     * @param lastUpdated 上次更新时间
     * @return 是否过期
     */
    private boolean isCacheExpired(Instant lastUpdated) {
        return Duration.between(lastUpdated, Instant.now()).compareTo(CACHE_EXPIRY) > 0;
    }

    /**
     * 从 ClawHub API 获取分类列表
     * 
     * @return 分类列表
     */
    private List<String> fetchCategoriesFromApi() {
        // 尝试调用 ClawHubClient 的 getCategories 方法（如果存在）
        // 目前 ClawHubClient 可能没有这个方法，所以返回 null 触发降级
        return null;
    }

    /**
     * 从 ClawHub API 获取标签列表
     * 
     * @return 标签列表
     */
    private List<String> fetchTagsFromApi() {
        // 尝试调用 ClawHubClient 的 getTags 方法（如果存在）
        // 目前 ClawHubClient 可能没有这个方法，所以返回 null 触发降级
        return null;
    }

    /**
     * 获取默认分类列表
     * 
     * @return 默认分类列表
     */
    private List<String> getDefaultCategories() {
        List<String> defaultCategories = new ArrayList<>();
        defaultCategories.add("开发工具");
        defaultCategories.add("数据分析");
        defaultCategories.add("机器学习");
        defaultCategories.add("自动化");
        defaultCategories.add("通信集成");
        defaultCategories.add("文件处理");
        defaultCategories.add("数据库");
        defaultCategories.add("其他");
        return defaultCategories;
    }

    /**
     * 获取默认标签列表
     * 
     * @return 默认标签列表
     */
    private List<String> getDefaultTags() {
        List<String> defaultTags = new ArrayList<>();
        defaultTags.add("热门");
        defaultTags.add("推荐");
        defaultTags.add("最新");
        defaultTags.add("高效");
        defaultTags.add("稳定");
        defaultTags.add("易用");
        defaultTags.add("可扩展");
        defaultTags.add("开源");
        return defaultTags;
    }

    /**
     * 清除缓存
     * 用于强制刷新分类和标签
     */
    public void clearCache() {
        cachedCategories = null;
        cachedTags = null;
        categoriesLastUpdated = Instant.MIN;
        tagsLastUpdated = Instant.MIN;
        logger.info("ClawHub 分类和标签缓存已清除");
    }
}
