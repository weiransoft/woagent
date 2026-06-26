package com.weiransoft.woagent.interfaces.controller;

import com.weiransoft.woagent.business.toolmarket.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 工具市场 REST API 控制器
 *
 * @author WoAgent Team
 * @version 1.0
 */
@RestController
@RequestMapping("/api/tool-market")
public class ToolMarketController {

    private static final Logger logger = LoggerFactory.getLogger(ToolMarketController.class);

    private final ToolMarketManager toolMarketManager;
    private final ToolRatingService ratingService;
    private final ToolRecommendationEngine recommendationEngine;

    @Autowired
    public ToolMarketController(
            ToolMarketManager toolMarketManager,
            ToolRatingService ratingService,
            ToolRecommendationEngine recommendationEngine) {
        this.toolMarketManager = toolMarketManager;
        this.ratingService = ratingService;
        this.recommendationEngine = recommendationEngine;
    }

    /**
     * 搜索工具
     * GET /api/tool-market/search
     */
    @GetMapping("/search")
    public Mono<ResponseEntity<List<ToolInfo>>> searchTools(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) ToolSource source,
            @RequestParam(defaultValue = "20") int limit) {

        logger.info("API: 搜索工具 - query={}, category={}", query, category);

        ToolSearchOptions options = new ToolSearchOptions();
        options.setQuery(query);
        options.setCategory(category);
        options.setSource(source);
        options.setLimit(limit);

        return toolMarketManager.searchTools(options)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("搜索工具失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取已安装工具
     * GET /api/tool-market/installed
     */
    @GetMapping("/installed")
    public Mono<ResponseEntity<List<ToolInfo>>> getInstalledTools() {
        logger.info("API: 获取已安装工具");

        return toolMarketManager.getInstalledTools()
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取已安装工具失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 安装工具
     * POST /api/tool-market/install/{toolId}
     */
    @PostMapping("/install/{toolId}")
    public Mono<ResponseEntity<ToolInfo>> installTool(@PathVariable String toolId) {
        logger.info("API: 安装工具 - toolId={}", toolId);

        return toolMarketManager.installTool(toolId)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("安装工具失败: toolId={}", toolId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 卸载工具
     * DELETE /api/tool-market/uninstall/{toolId}
     */
    @DeleteMapping("/uninstall/{toolId}")
    public Mono<ResponseEntity<Void>> uninstallTool(@PathVariable String toolId) {
        logger.info("API: 卸载工具 - toolId={}", toolId);

        return toolMarketManager.uninstallTool(toolId)
                .then(Mono.just(ResponseEntity.ok().<Void>build()))
                .onErrorResume(e -> {
                    logger.error("卸载工具失败: toolId={}", toolId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 提交工具评分
     * POST /api/tool-market/{toolId}/rating
     */
    @PostMapping("/{toolId}/rating")
    public Mono<ResponseEntity<ToolRatingService.UserReview>> submitRating(
            @PathVariable String toolId,
            @RequestBody RatingRequest request) {

        logger.info("API: 提交评分 - toolId={}, rating={}", toolId, request.getRating());

        return ratingService.submitRating(
                        toolId,
                        request.getUserId(),
                        request.getRating(),
                        request.getReview())
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("提交评分失败: toolId={}", toolId, e);
                    return Mono.just(ResponseEntity.badRequest().build());
                });
    }

    /**
     * 获取工具评分
     * GET /api/tool-market/{toolId}/rating
     */
    @GetMapping("/{toolId}/rating")
    public Mono<ResponseEntity<ToolRatingService.ToolRating>> getToolRating(
            @PathVariable String toolId) {

        logger.info("API: 获取工具评分 - toolId={}", toolId);

        return ratingService.getToolRating(toolId)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取评分失败: toolId={}", toolId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取工具评价列表
     * GET /api/tool-market/{toolId}/reviews
     */
    @GetMapping("/{toolId}/reviews")
    public Mono<ResponseEntity<List<ToolRatingService.UserReview>>> getToolReviews(
            @PathVariable String toolId,
            @RequestParam(defaultValue = "10") int limit) {

        logger.info("API: 获取工具评价 - toolId={}, limit={}", toolId, limit);

        return ratingService.getToolReviews(toolId, limit)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取评价失败: toolId={}", toolId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 推荐工具
     * POST /api/tool-market/recommend
     */
    @PostMapping("/recommend")
    public Mono<ResponseEntity<List<ToolInfo>>> recommendTools(
            @RequestParam String userId,
            @RequestBody(required = false) ToolRecommendationEngine.RecommendationContext context,
            @RequestParam(defaultValue = "10") int limit) {

        logger.info("API: 推荐工具 - userId={}, limit={}", userId, limit);

        if (context == null) {
            context = new ToolRecommendationEngine.RecommendationContext();
        }

        return recommendationEngine.recommendTools(userId, context, limit)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("推荐工具失败: userId={}", userId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取统计信息
     * GET /api/tool-market/stats
     */
    @GetMapping("/stats")
    public Mono<ResponseEntity<ToolStats>> getStats() {
        logger.info("API: 获取统计信息");

        return toolMarketManager.getStats()
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取统计失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 评分请求
     */
    public static class RatingRequest {
        private String userId;
        private int rating;
        private String review;

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public int getRating() {
            return rating;
        }

        public void setRating(int rating) {
            this.rating = rating;
        }

        public String getReview() {
            return review;
        }

        public void setReview(String review) {
            this.review = review;
        }
    }
}
