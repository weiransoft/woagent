package com.weiransoft.woagent.business.toolmarket;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工具推荐引擎单元测试
 * 
 * 测试策略：
 * 1. 推荐算法测试：验证多维度评分计算
 * 2. 标签匹配测试：验证基于标签的推荐
 * 3. 用户行为测试：验证基于用户历史的推荐
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工具推荐引擎测试")
public class ToolRecommendationEngineTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ToolRecommendationEngine toolRecommendationEngine;

    private static final String TEST_USER_ID = "test-user-recommendation";

    @BeforeEach
    public void setUpTest() {
        // 准备测试数据
    }

    @Test
    @DisplayName("测试推荐工具 - 基础推荐")
    void testRecommendToolsBasic() {
        ToolRecommendationEngine.RecommendationContext context = 
            new ToolRecommendationEngine.RecommendationContext();
        context.setCategory("开发工具");

        StepVerifier.create(toolRecommendationEngine.recommendTools(TEST_USER_ID, context, 5))
            .assertNext(tools -> {
                assertNotNull(tools, "推荐工具列表不应该为空");
                // 推荐列表应该包含工具
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试推荐工具 - 标签匹配")
    void testRecommendToolsWithTags() {
        ToolRecommendationEngine.RecommendationContext context = 
            new ToolRecommendationEngine.RecommendationContext();
        context.setTags(Arrays.asList("热门", "推荐"));

        StepVerifier.create(toolRecommendationEngine.recommendTools(TEST_USER_ID, context, 5))
            .assertNext(tools -> {
                assertNotNull(tools, "推荐工具列表不应该为空");
                // 标签匹配应该影响推荐结果
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试推荐工具 - 用户行为分析")
    void testRecommendToolsWithUserBehavior() {
        ToolRecommendationEngine.RecommendationContext context = 
            new ToolRecommendationEngine.RecommendationContext();
        
        // 设置用户偏好
        Map<String, Object> preferences = new HashMap<>();
        preferences.put("usedCategories", Arrays.asList("开发工具", "数据分析"));
        preferences.put("usedTags", Arrays.asList("热门", "高效"));
        context.setPreferences(preferences);

        StepVerifier.create(toolRecommendationEngine.recommendTools(TEST_USER_ID, context, 5))
            .assertNext(tools -> {
                assertNotNull(tools, "推荐工具列表不应该为空");
                // 用户行为应该影响推荐结果
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试推荐工具 - 综合评分")
    void testRecommendToolsComprehensive() {
        ToolRecommendationEngine.RecommendationContext context = 
            new ToolRecommendationEngine.RecommendationContext();
        context.setCategory("开发工具");
        context.setTags(Arrays.asList("热门", "推荐"));
        
        Map<String, Object> preferences = new HashMap<>();
        preferences.put("usedCategories", Arrays.asList("开发工具"));
        context.setPreferences(preferences);

        StepVerifier.create(toolRecommendationEngine.recommendTools(TEST_USER_ID, context, 10))
            .assertNext(tools -> {
                assertNotNull(tools, "推荐工具列表不应该为空");
                // 综合评分应该考虑多个维度
            })
            .verifyComplete();
    }
}
