package com.weiransoft.woagent.interfaces.controller;

import com.weiransoft.woagent.business.skillmarket.SkillMarketManager;
import com.weiransoft.woagent.business.skillmarket.SkillMarketProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 技能市场 REST API 控制器
 *
 * @author WoAgent Team
 * @version 1.0
 */
@RestController
@RequestMapping("/api/skill-market")
public class SkillMarketController {

    private static final Logger logger = LoggerFactory.getLogger(SkillMarketController.class);

    private final SkillMarketManager skillMarketManager;

    @Autowired
    public SkillMarketController(SkillMarketManager skillMarketManager) {
        this.skillMarketManager = skillMarketManager;
    }

    /**
     * 搜索所有技能市场
     * GET /api/skill-market/search
     */
    @GetMapping("/search")
    public Mono<ResponseEntity<List<SkillMarketProvider.SkillInfo>>> searchSkills(
            @RequestParam String query,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "20") int limit) {

        logger.info("API: 搜索技能 - query={}, category={}", query, category);

        SkillMarketProvider.SkillSearchOptions options = new SkillMarketProvider.SkillSearchOptions();
        options.setCategory(category);
        options.setLimit(limit);

        return skillMarketManager.searchAll(query, options)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("搜索技能失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 从指定提供者搜索技能
     * GET /api/skill-market/{provider}/search
     */
    @GetMapping("/{provider}/search")
    public Mono<ResponseEntity<List<SkillMarketProvider.SkillInfo>>> searchFromProvider(
            @PathVariable String provider,
            @RequestParam String query,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "20") int limit) {

        logger.info("API: 从 {} 搜索技能 - query={}", provider, query);

        SkillMarketProvider.SkillSearchOptions options = new SkillMarketProvider.SkillSearchOptions();
        options.setCategory(category);
        options.setLimit(limit);

        return skillMarketManager.searchFromProvider(provider, query, options)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("搜索技能失败: provider={}", provider, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取技能详情
     * GET /api/skill-market/skills/{skillId}
     */
    @GetMapping("/skills/{skillId}")
    public Mono<ResponseEntity<SkillMarketProvider.SkillInfo>> getSkill(
            @PathVariable String skillId) {

        logger.info("API: 获取技能详情 - skillId={}", skillId);

        return skillMarketManager.getSkill(skillId)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取技能详情失败: skillId={}", skillId, e);
                    return Mono.just(ResponseEntity.notFound().build());
                });
    }

    /**
     * 下载技能
     * POST /api/skill-market/skills/{skillId}/download
     */
    @PostMapping("/skills/{skillId}/download")
    public Mono<ResponseEntity<SkillMarketProvider.SkillDownloadInfo>> downloadSkill(
            @PathVariable String skillId,
            @RequestParam(required = false) String version) {

        logger.info("API: 下载技能 - skillId={}, version={}", skillId, version);

        return skillMarketManager.downloadSkill(skillId, version)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("下载技能失败: skillId={}", skillId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取所有提供者
     * GET /api/skill-market/providers
     */
    @GetMapping("/providers")
    public Mono<ResponseEntity<List<String>>> getAllProviders() {
        logger.info("API: 获取所有提供者");

        return skillMarketManager.getAllProviders()
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取提供者失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取所有分类
     * GET /api/skill-market/categories
     */
    @GetMapping("/categories")
    public Mono<ResponseEntity<List<String>>> getAllCategories() {
        logger.info("API: 获取所有分类");

        return skillMarketManager.getAllCategories()
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取分类失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取所有标签
     * GET /api/skill-market/tags
     */
    @GetMapping("/tags")
    public Mono<ResponseEntity<List<String>>> getAllTags() {
        logger.info("API: 获取所有标签");

        return skillMarketManager.getAllTags()
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取标签失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }
}
