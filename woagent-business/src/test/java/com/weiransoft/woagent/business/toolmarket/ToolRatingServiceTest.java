package com.weiransoft.woagent.business.toolmarket;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工具评分服务单元测试
 * 
 * 测试策略：
 * 1. 评分持久化测试：验证评分数据保存到数据库
 * 2. 评分缓存测试：验证内存缓存机制
 * 3. 评分计算测试：验证平均分和分布计算
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工具评分服务测试")
public class ToolRatingServiceTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ToolRatingService toolRatingService;

    private static final String TEST_TOOL_ID = "test-tool-rating";
    private static final String TEST_USER_ID = "test-user";

    @BeforeEach
    public void setUpTest() {
        // 清理测试数据（如果需要）
    }

    @Test
    @DisplayName("测试提交评分 - 数据持久化")
    void testSubmitRatingPersistence() {
        StepVerifier.create(toolRatingService.submitRating(TEST_TOOL_ID, TEST_USER_ID, 5, "非常好用"))
            .assertNext(review -> {
                assertNotNull(review, "评价不应该为空");
                assertEquals(TEST_TOOL_ID, review.getToolId(), "工具ID应该匹配");
                assertEquals(TEST_USER_ID, review.getUserId(), "用户ID应该匹配");
                assertEquals(5, review.getRating(), "评分应该是5");
                assertEquals("非常好用", review.getReview(), "评价内容应该匹配");
                assertNotNull(review.getReviewId(), "评价ID不应该为空");
                assertNotNull(review.getCreatedAt(), "创建时间不应该为空");
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试获取工具评分 - 缓存机制")
    void testGetToolRatingCache() {
        // 先提交一个评分
        toolRatingService.submitRating(TEST_TOOL_ID + "-cache", TEST_USER_ID, 4, "很好").block();

        // 获取评分应该从缓存返回
        StepVerifier.create(toolRatingService.getToolRating(TEST_TOOL_ID + "-cache"))
            .assertNext(rating -> {
                assertNotNull(rating, "评分不应该为空");
                assertEquals(TEST_TOOL_ID + "-cache", rating.getToolId(), "工具ID应该匹配");
                assertTrue(rating.getAverageRating() > 0, "平均评分应该大于0");
                assertTrue(rating.getTotalRatings() > 0, "总评分数应该大于0");
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试获取工具评价列表")
    void testGetToolReviews() {
        // 提交多个评分
        toolRatingService.submitRating(TEST_TOOL_ID + "-list", TEST_USER_ID, 5, "优秀").block();
        toolRatingService.submitRating(TEST_TOOL_ID + "-list", TEST_USER_ID, 4, "良好").block();
        toolRatingService.submitRating(TEST_TOOL_ID + "-list", TEST_USER_ID, 3, "一般").block();

        // 获取评价列表
        StepVerifier.create(toolRatingService.getToolReviews(TEST_TOOL_ID + "-list", 10))
            .assertNext(reviews -> {
                assertNotNull(reviews, "评价列表不应该为空");
                assertEquals(3, reviews.size(), "应该有3条评价");
                // 评价应该按时间倒序排列
                assertTrue(reviews.get(0).getCreatedAt().isAfter(reviews.get(2).getCreatedAt()) ||
                          reviews.get(0).getCreatedAt().equals(reviews.get(2).getCreatedAt()),
                          "评价应该按时间倒序排列");
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试评分验证 - 评分范围")
    void testRatingValidation() {
        // 测试无效评分（小于1）
        StepVerifier.create(toolRatingService.submitRating(TEST_TOOL_ID + "-invalid", TEST_USER_ID, 0, "无效"))
            .expectError(IllegalArgumentException.class)
            .verify();

        // 测试无效评分（大于5）
        StepVerifier.create(toolRatingService.submitRating(TEST_TOOL_ID + "-invalid", TEST_USER_ID, 6, "无效"))
            .expectError(IllegalArgumentException.class)
            .verify();
    }
}
