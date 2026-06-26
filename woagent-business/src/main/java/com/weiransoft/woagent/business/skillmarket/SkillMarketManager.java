package com.weiransoft.woagent.business.skillmarket;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 统一技能市场管理器
 * 聚合多个技能市场提供者，提供统一的访问接口
 */
@Component
public class SkillMarketManager {

    private static final Logger logger = LoggerFactory.getLogger(SkillMarketManager.class);

    private final List<SkillMarketProvider> providers;

    /**
     * 构造方法
     * 
     * @param providers 技能市场提供者列表
     */
    public SkillMarketManager(List<SkillMarketProvider> providers) {
        this.providers = providers;
        logger.info("技能市场管理器初始化完成，已加载 {} 个提供者", providers.size());
        
        for (SkillMarketProvider provider : providers) {
            logger.info("  - 提供者：{}", provider.getProviderName());
        }
    }

    /**
     * 搜索所有技能市场
     *
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 技能列表
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "搜索所有技能市场: query=#query",
            recordParameters = true,
            recordDuration = true,
            source = "skill-market-manager"
    )
    public Mono<List<SkillMarketProvider.SkillInfo>> searchAll(String query,
                                                               SkillMarketProvider.SkillSearchOptions options) {
        logger.debug("搜索所有技能市场：query={}", query);

        return Flux.fromIterable(providers)
                .flatMap(provider -> {
                    logger.debug("在 {} 中搜索技能", provider.getProviderName());
                    return provider.searchSkills(query, options);
                })
                .flatMapIterable(skills -> skills)
                .collect(Collectors.toList());
    }

    /**
     * 从指定提供者搜索技能
     * 
     * @param providerName 提供者名称
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 技能列表
     */
    public Mono<List<SkillMarketProvider.SkillInfo>> searchFromProvider(String providerName, 
                                                                         String query,
                                                                         SkillMarketProvider.SkillSearchOptions options) {
        logger.debug("从 {} 搜索技能：query={}", providerName, query);

        return Flux.fromIterable(providers)
                .filter(provider -> provider.getProviderName().equals(providerName))
                .next()
                .flatMap(provider -> provider.searchSkills(query, options));
    }

    /**
     * 获取技能详情
     * 
     * @param skillId 技能 ID（格式：provider:skill:id）
     * @return 技能信息
     */
    public Mono<SkillMarketProvider.SkillInfo> getSkill(String skillId) {
        logger.debug("获取技能详情：skillId={}", skillId);

        // 解析技能 ID 获取提供者
        String providerName = extractProviderName(skillId);
        
        if (providerName == null) {
            return Mono.error(new IllegalArgumentException("无效的技能 ID 格式：" + skillId));
        }

        return Flux.fromIterable(providers)
                .filter(provider -> provider.getProviderName().equals(providerName))
                .next()
                .flatMap(provider -> provider.getSkill(skillId))
                .switchIfEmpty(Mono.error(new IllegalArgumentException("未找到技能：" + skillId)));
    }

    /**
     * 下载技能
     *
     * @param skillId 技能 ID
     * @param version 版本号
     * @return 下载信息
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "下载技能: skillId=#skillId, version=#version",
            recordParameters = true,
            recordDuration = true,
            source = "skill-market-manager"
    )
    public Mono<SkillMarketProvider.SkillDownloadInfo> downloadSkill(String skillId, String version) {
        logger.debug("下载技能：skillId={}, version={}", skillId, version);

        String providerName = extractProviderName(skillId);
        
        if (providerName == null) {
            return Mono.error(new IllegalArgumentException("无效的技能 ID 格式：" + skillId));
        }

        return Flux.fromIterable(providers)
                .filter(provider -> provider.getProviderName().equals(providerName))
                .next()
                .flatMap(provider -> provider.downloadSkill(skillId, version))
                .switchIfEmpty(Mono.error(new IllegalArgumentException("无法下载技能：" + skillId)));
    }

    /**
     * 获取所有提供者
     * 
     * @return 提供者名称列表
     */
    public Mono<List<String>> getAllProviders() {
        return Mono.fromCallable(() -> 
            providers.stream()
                    .map(SkillMarketProvider::getProviderName)
                    .collect(Collectors.toList())
        );
    }

    /**
     * 获取所有分类（聚合所有提供者）
     * 
     * @return 分类列表
     */
    public Mono<List<String>> getAllCategories() {
        return Flux.fromIterable(providers)
                .flatMap(SkillMarketProvider::getCategories)
                .flatMapIterable(c -> c)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 获取所有标签（聚合所有提供者）
     * 
     * @return 标签列表
     */
    public Mono<List<String>> getAllTags() {
        return Flux.fromIterable(providers)
                .flatMap(SkillMarketProvider::getTags)
                .flatMapIterable(t -> t)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 从技能 ID 中提取提供者名称
     * 
     * @param skillId 技能 ID（格式：provider:skill:id）
     * @return 提供者名称，如果格式无效则返回 null
     */
    private String extractProviderName(String skillId) {
        if (skillId == null || skillId.isEmpty()) {
            logger.warn("技能 ID 为空，无法提取提供者名称");
            return null;
        }
        
        int firstColon = skillId.indexOf(':');
        if (firstColon == -1) {
            logger.warn("技能 ID 格式不正确 (缺少冒号): {}", skillId);
            return null;
        }
        
        String providerName = skillId.substring(0, firstColon);
        logger.debug("从技能 ID {} 提取提供者名称：{}", skillId, providerName);
        return providerName;
    }
}
