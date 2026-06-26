package com.weiransoft.woagent.business.toolmarket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.toolmarket.entity.ToolRatingEntity;
import com.weiransoft.woagent.business.toolmarket.entity.ToolReviewEntity;
import com.weiransoft.woagent.business.toolmarket.repository.ToolRatingRepository;
import com.weiransoft.woagent.business.toolmarket.repository.ToolReviewRepository;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 工具评分服务
 *
 * 提供工具评分、评价管理功能
 * 支持数据持久化到数据库，并使用内存缓存提高性能
 *
 * @author WoAgent Team
 * @version 2.0
 */
@Service
public class ToolRatingService {

    private static final Logger logger = LoggerFactory.getLogger(ToolRatingService.class);

    /**
     * 工具评分缓存: toolId -> ToolRating
     */
    private final Map<String, ToolRating> ratingsCache;

    /**
     * 用户评价缓存: toolId -> List<UserReview>
     */
    private final Map<String, List<UserReview>> reviewsCache;

    /**
     * 评分数据访问层
     */
    private final ToolRatingRepository ratingRepository;

    /**
     * 评价数据访问层
     */
    private final ToolReviewRepository reviewRepository;

    /**
     * JSON 序列化工具
     */
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * 
     * @param ratingRepository 评分数据访问层
     * @param reviewRepository 评价数据访问层
     */
    public ToolRatingService(ToolRatingRepository ratingRepository, ToolReviewRepository reviewRepository) {
        this.ratingsCache = new ConcurrentHashMap<>();
        this.reviewsCache = new ConcurrentHashMap<>();
        this.ratingRepository = ratingRepository;
        this.reviewRepository = reviewRepository;
        this.objectMapper = new ObjectMapper();
        
        // 从数据库加载评分数据到缓存
        loadRatingsFromDatabase();
        
        logger.info("ToolRatingService 初始化完成，已加载 {} 个工具评分", ratingsCache.size());
    }

    /**
     * 从数据库加载所有评分数据到缓存
     */
    private void loadRatingsFromDatabase() {
        try {
            // 加载所有评分
            List<ToolRatingEntity> ratingEntities = ratingRepository.findAll();
            for (ToolRatingEntity entity : ratingEntities) {
                ToolRating rating = convertToToolRating(entity);
                ratingsCache.put(entity.getToolId(), rating);
            }
            logger.info("从数据库加载了 {} 个工具评分", ratingEntities.size());

            // 加载所有评价
            List<ToolReviewEntity> reviewEntities = reviewRepository.findAll();
            Map<String, List<UserReview>> reviewsByTool = reviewEntities.stream()
                .collect(Collectors.groupingBy(
                    ToolReviewEntity::getToolId,
                    Collectors.mapping(this::convertToUserReview, Collectors.toList())
                ));
            reviewsCache.putAll(reviewsByTool);
            logger.info("从数据库加载了 {} 条用户评价", reviewEntities.size());
        } catch (Exception e) {
            logger.error("从数据库加载评分数据失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 提交工具评分
     *
     * @param toolId 工具ID
     * @param userId 用户ID
     * @param rating 评分 (1-5)
     * @param review 评价内容
     * @return 评分结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "提交工具评分: toolId=#toolId, rating=#rating",
            recordParameters = true,
            recordDuration = true,
            source = "tool-rating-service"
    )
    @Transactional
    public Mono<UserReview> submitRating(String toolId, String userId, int rating, String review) {
        return Mono.fromCallable(() -> {
            logger.debug("提交评分: toolId={}, userId={}, rating={}", toolId, userId, rating);

            if (rating < 1 || rating > 5) {
                throw new IllegalArgumentException("评分必须在 1-5 之间");
            }

            // 创建用户评价
            UserReview userReview = new UserReview();
            userReview.setReviewId(UUID.randomUUID().toString());
            userReview.setToolId(toolId);
            userReview.setUserId(userId);
            userReview.setRating(rating);
            userReview.setReview(review);
            userReview.setCreatedAt(Instant.now());

            // 保存到数据库
            ToolReviewEntity reviewEntity = convertToToolReviewEntity(userReview);
            reviewRepository.save(reviewEntity);

            // 更新缓存
            reviewsCache.computeIfAbsent(toolId, k -> new ArrayList<>()).add(userReview);

            // 更新工具评分
            updateToolRating(toolId);

            return userReview;
        });
    }

    /**
     * 获取工具评分
     *
     * @param toolId 工具ID
     * @return 工具评分
     */
    public Mono<ToolRating> getToolRating(String toolId) {
        return Mono.fromCallable(() -> {
            ToolRating rating = ratingsCache.get(toolId);
            if (rating == null) {
                rating = new ToolRating();
                rating.setToolId(toolId);
                rating.setAverageRating(0.0);
                rating.setTotalRatings(0);
            }
            return rating;
        });
    }

    /**
     * 获取工具评价列表
     *
     * @param toolId 工具ID
     * @param limit 限制数量
     * @return 评价列表
     */
    public Mono<List<UserReview>> getToolReviews(String toolId, int limit) {
        return Mono.fromCallable(() -> {
            List<UserReview> reviews = reviewsCache.getOrDefault(toolId, Collections.emptyList());
            return reviews.stream()
                    .sorted(Comparator.comparing(UserReview::getCreatedAt).reversed())
                    .limit(limit)
                    .toList();
        });
    }

    /**
     * 更新工具评分
     * 计算平均分并持久化到数据库
     */
    @Transactional
    private void updateToolRating(String toolId) {
        List<UserReview> reviews = reviewsCache.get(toolId);
        if (reviews == null || reviews.isEmpty()) {
            return;
        }

        // 计算平均评分
        double avgRating = reviews.stream()
                .mapToInt(UserReview::getRating)
                .average()
                .orElse(0.0);

        // 计算评分分布
        Map<Integer, Long> distribution = new HashMap<>();
        for (int i = 1; i <= 5; i++) {
            final int rating = i;
            long count = reviews.stream()
                    .filter(r -> r.getRating() == rating)
                    .count();
            distribution.put(rating, count);
        }

        // 更新缓存
        ToolRating toolRating = ratingsCache.computeIfAbsent(toolId, k -> new ToolRating());
        toolRating.setToolId(toolId);
        toolRating.setAverageRating(avgRating);
        toolRating.setTotalRatings(reviews.size());
        toolRating.setRatingDistribution(distribution);
        toolRating.setLastUpdated(Instant.now());

        // 保存到数据库
        try {
            ToolRatingEntity entity = ratingRepository.findByToolId(toolId)
                .orElseGet(() -> {
                    ToolRatingEntity newEntity = new ToolRatingEntity();
                    newEntity.setToolId(toolId);
                    newEntity.setCreatedAt(Instant.now());
                    return newEntity;
                });
            
            entity.setAverageRating(avgRating);
            entity.setTotalRatings(reviews.size());
            entity.setRatingDistribution(serializeDistribution(distribution));
            entity.setLastUpdated(Instant.now());
            
            ratingRepository.save(entity);
            
            logger.debug("工具评分已更新并持久化: toolId={}, avgRating={}, total={}",
                    toolId, avgRating, reviews.size());
        } catch (Exception e) {
            logger.error("保存工具评分到数据库失败: toolId={}, error={}", toolId, e.getMessage(), e);
        }
    }

    /**
     * 序列化评分分布为 JSON 字符串
     */
    private String serializeDistribution(Map<Integer, Long> distribution) {
        try {
            return objectMapper.writeValueAsString(distribution);
        } catch (JsonProcessingException e) {
            logger.error("序列化评分分布失败: {}", e.getMessage());
            return "{}";
        }
    }

    /**
     * 反序列化 JSON 字符串为评分分布
     */
    private Map<Integer, Long> deserializeDistribution(String json) {
        if (json == null || json.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<Integer, Long>>() {});
        } catch (JsonProcessingException e) {
            logger.error("反序列化评分分布失败: {}", e.getMessage());
            return new HashMap<>();
        }
    }

    /**
     * 将数据库实体转换为 ToolRating 对象
     */
    private ToolRating convertToToolRating(ToolRatingEntity entity) {
        ToolRating rating = new ToolRating();
        rating.setToolId(entity.getToolId());
        rating.setAverageRating(entity.getAverageRating());
        rating.setTotalRatings(entity.getTotalRatings());
        rating.setRatingDistribution(deserializeDistribution(entity.getRatingDistribution()));
        rating.setLastUpdated(entity.getLastUpdated());
        return rating;
    }

    /**
     * 将数据库实体转换为 UserReview 对象
     */
    private UserReview convertToUserReview(ToolReviewEntity entity) {
        UserReview review = new UserReview();
        review.setReviewId(entity.getReviewId());
        review.setToolId(entity.getToolId());
        review.setUserId(entity.getUserId());
        review.setRating(entity.getRating());
        review.setReview(entity.getReview());
        review.setCreatedAt(entity.getCreatedAt());
        return review;
    }

    /**
     * 将 UserReview 对象转换为数据库实体
     */
    private ToolReviewEntity convertToToolReviewEntity(UserReview userReview) {
        ToolReviewEntity entity = new ToolReviewEntity();
        entity.setReviewId(userReview.getReviewId());
        entity.setToolId(userReview.getToolId());
        entity.setUserId(userReview.getUserId());
        entity.setRating(userReview.getRating());
        entity.setReview(userReview.getReview());
        entity.setCreatedAt(userReview.getCreatedAt());
        return entity;
    }

    /**
     * 工具评分
     */
    public static class ToolRating {
        private String toolId;
        private double averageRating;
        private int totalRatings;
        private Map<Integer, Long> ratingDistribution;
        private Instant lastUpdated;

        public String getToolId() {
            return toolId;
        }

        public void setToolId(String toolId) {
            this.toolId = toolId;
        }

        public double getAverageRating() {
            return averageRating;
        }

        public void setAverageRating(double averageRating) {
            this.averageRating = averageRating;
        }

        public int getTotalRatings() {
            return totalRatings;
        }

        public void setTotalRatings(int totalRatings) {
            this.totalRatings = totalRatings;
        }

        public Map<Integer, Long> getRatingDistribution() {
            return ratingDistribution;
        }

        public void setRatingDistribution(Map<Integer, Long> ratingDistribution) {
            this.ratingDistribution = ratingDistribution;
        }

        public Instant getLastUpdated() {
            return lastUpdated;
        }

        public void setLastUpdated(Instant lastUpdated) {
            this.lastUpdated = lastUpdated;
        }
    }

    /**
     * 用户评价
     */
    public static class UserReview {
        private String reviewId;
        private String toolId;
        private String userId;
        private int rating;
        private String review;
        private Instant createdAt;

        public String getReviewId() {
            return reviewId;
        }

        public void setReviewId(String reviewId) {
            this.reviewId = reviewId;
        }

        public String getToolId() {
            return toolId;
        }

        public void setToolId(String toolId) {
            this.toolId = toolId;
        }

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

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }
}
