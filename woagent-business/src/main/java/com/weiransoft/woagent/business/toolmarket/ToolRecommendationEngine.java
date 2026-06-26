package com.weiransoft.woagent.business.toolmarket;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 工具推荐引擎
 *
 * 基于用户行为和工具特征提供智能推荐
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Service
public class ToolRecommendationEngine {

    private static final Logger logger = LoggerFactory.getLogger(ToolRecommendationEngine.class);

    private final ToolMarketManager toolMarketManager;
    private final ToolRatingService ratingService;

    @Autowired
    public ToolRecommendationEngine(
            ToolMarketManager toolMarketManager,
            ToolRatingService ratingService) {
        this.toolMarketManager = toolMarketManager;
        this.ratingService = ratingService;
        logger.info("ToolRecommendationEngine 初始化完成");
    }

    /**
     * 推荐工具
     *
     * @param userId 用户ID
     * @param context 推荐上下文
     * @param limit 推荐数量
     * @return 推荐工具列表
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "推荐工具: userId=#userId, limit=#limit",
            recordParameters = true,
            recordDuration = true,
            source = "tool-recommendation-engine"
    )
    public Mono<List<ToolInfo>> recommendTools(String userId, RecommendationContext context, int limit) {
        return Mono.fromCallable(() -> {
            logger.debug("推荐工具: userId={}, context={}", userId, context);

            // 1. 获取候选工具
            ToolSearchOptions searchOptions = new ToolSearchOptions();
            searchOptions.setCategory(context.getCategory());
            searchOptions.setLimit(100);

            List<ToolInfo> candidates = toolMarketManager.searchTools(searchOptions).block();
            if (candidates == null || candidates.isEmpty()) {
                return Collections.emptyList();
            }

            // 2. 计算推荐分数
            List<ScoredTool> scoredTools = candidates.stream()
                    .map(tool -> {
                        double score = calculateRecommendationScore(tool, context);
                        return new ScoredTool(tool, score);
                    })
                    .sorted(Comparator.comparingDouble(ScoredTool::getScore).reversed())
                    .limit(limit)
                    .toList();

            // 3. 返回推荐结果
            return scoredTools.stream()
                    .map(ScoredTool::getTool)
                    .collect(Collectors.toList());
        });
    }

    /**
     * 计算推荐分数
     * 综合考虑评分、分类匹配、标签匹配、流行度和用户行为
     */
    private double calculateRecommendationScore(ToolInfo tool, RecommendationContext context) {
        double score = 0.0;

        // 1. 评分权重 (30%)
        ToolRatingService.ToolRating rating = ratingService.getToolRating(tool.getId()).block();
        if (rating != null && rating.getTotalRatings() > 0) {
            score += (rating.getAverageRating() / 5.0) * 0.3;
        }

        // 2. 分类匹配 (25%)
        if (context.getCategory() != null && context.getCategory().equals(tool.getCategory())) {
            score += 0.25;
        }

        // 3. 标签匹配 (20%) - 实际检查标签交集
        if (context.getTags() != null && !context.getTags().isEmpty() && tool.getTags() != null) {
            long matchingTags = tool.getTags().stream()
                .filter(tag -> context.getTags().contains(tag))
                .count();
            if (!tool.getTags().isEmpty()) {
                double tagMatchRatio = (double) matchingTags / tool.getTags().size();
                score += tagMatchRatio * 0.2;
            }
        }

        // 4. 流行度 (15%) - 基于评分数量
        if (rating != null) {
            double popularity = Math.min(rating.getTotalRatings() / 100.0, 1.0);
            score += popularity * 0.15;
        }

        // 5. 用户行为分析 (10%) - 基于使用频率和成功率
        if (context.getPreferences() != null) {
            score += calculateUserBehaviorScore(tool, context.getPreferences()) * 0.1;
        }

        return score;
    }

    /**
     * 计算用户行为得分
     * 基于用户的历史使用偏好
     */
    private double calculateUserBehaviorScore(ToolInfo tool, Map<String, Object> preferences) {
        double behaviorScore = 0.0;

        // 检查用户是否使用过该分类的工具
        if (preferences.containsKey("usedCategories") && tool.getCategory() != null) {
            @SuppressWarnings("unchecked")
            List<String> usedCategories = (List<String>) preferences.get("usedCategories");
            if (usedCategories.contains(tool.getCategory())) {
                behaviorScore += 0.5;
            }
        }

        // 检查用户是否使用过该标签的工具
        if (preferences.containsKey("usedTags") && tool.getTags() != null) {
            @SuppressWarnings("unchecked")
            List<String> usedTags = (List<String>) preferences.get("usedTags");
            long matchingTags = tool.getTags().stream()
                .filter(usedTags::contains)
                .count();
            if (matchingTags > 0) {
                behaviorScore += 0.3;
            }
        }

        // 检查工具安装状态
        if (preferences.containsKey("installedTools")) {
            @SuppressWarnings("unchecked")
            List<String> installedTools = (List<String>) preferences.get("installedTools");
            if (installedTools.contains(tool.getId())) {
                behaviorScore += 0.2;
            }
        }

        return behaviorScore;
    }

    /**
     * 推荐上下文
     */
    public static class RecommendationContext {
        private String category;
        private List<String> tags;
        private Map<String, Object> preferences;

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }

        public Map<String, Object> getPreferences() {
            return preferences;
        }

        public void setPreferences(Map<String, Object> preferences) {
            this.preferences = preferences;
        }
    }

    /**
     * 评分工具
     */
    private static class ScoredTool {
        private final ToolInfo tool;
        private final double score;

        public ScoredTool(ToolInfo tool, double score) {
            this.tool = tool;
            this.score = score;
        }

        public ToolInfo getTool() {
            return tool;
        }

        public double getScore() {
            return score;
        }
    }
}
