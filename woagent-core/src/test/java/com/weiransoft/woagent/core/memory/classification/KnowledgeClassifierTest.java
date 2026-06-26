package com.weiransoft.woagent.core.memory.classification;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KnowledgeClassifierTest extends AbstractCoreIntegrationTest {

    @Autowired
    private KnowledgeClassifier classifier;

    @BeforeEach
    public void setUp() {
        super.setUp();
        classifier.clearCache();
    }

    @Test
    @DisplayName("分类 - 通用知识")
    void testClassify_GeneralKnowledge() {
        String content = "这是一个关于基础常识和基本概念的描述。";
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.GENERAL, result.getLevel());
                    assertTrue(result.getKeywords().contains("基础常识"));
                    assertTrue(result.getConfidence() > 0.5);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("分类 - 行业知识")
    void testClassify_IndustryKnowledge() {
        String content = "本报告分析了最新的行业动态和市场趋势。";
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.INDUSTRY, result.getLevel());
                    assertTrue(result.getKeywords().contains("行业动态"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("分类 - 企业知识")
    void testClassify_EnterpriseKnowledge() {
        String content = "公司的企业价值观和内部流程说明。";
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.ENTERPRISE, result.getLevel());
                    assertTrue(result.getKeywords().contains("企业文化") || result.getKeywords().contains("内部流程"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("分类 - 项目/任务知识")
    void testClassify_ProjectTaskKnowledge() {
        String content = "这是项目的需求文档和技术决策记录。";
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.PROJECT_TASK, result.getLevel());
                    assertTrue(result.getKeywords().contains("需求文档") || result.getKeywords().contains("技术决策"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("分类 - 智能体群组知识")
    void testClassify_AgentGroupKnowledge() {
        String content = "团队协作规则和角色职责分配。";
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.AGENT_GROUP, result.getLevel());
                    assertTrue(result.getKeywords().contains("团队协作") || result.getKeywords().contains("角色职责"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("分类 - 未匹配规则")
    void testClassify_Unclassified() {
        String content = "一段没有任何特定关键词的普通文本 123456。";
        // 默认行为可能是 GENERAL 或 confidence 较低
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    // 如果没有匹配，可能会归类为 GENERAL 或者其他，取决于具体实现
                    // 根据代码，bestLevel 初始为 GENERAL
                    assertEquals(KnowledgeClassifier.ClassificationLevel.GENERAL, result.getLevel());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("缓存机制测试")
    void testClassify_Cache() {
        String content = "重复分类的内容 - 行业标准";
        
        // 第一次分类
        StepVerifier.create(classifier.classify(content))
                .expectNextCount(1)
                .verifyComplete();
        
        assertEquals(1, classifier.getCacheSize());
        
        // 第二次分类
        StepVerifier.create(classifier.classify(content))
                .expectNextCount(1)
                .verifyComplete();
                
        // 缓存大小应该保持不变
        assertEquals(1, classifier.getCacheSize());
    }

    @Test
    @DisplayName("添加自定义规则")
    void testAddRule() {
        String content = "这是关于神秘代码的内容";
        
        // 默认情况下可能识别不出
        
        // 添加规则
        classifier.addRule(KnowledgeClassifier.ClassificationLevel.GENERAL, "神秘知识", "神秘代码", 1.0);
        
        StepVerifier.create(classifier.classify(content))
                .assertNext(result -> {
                    assertEquals(KnowledgeClassifier.ClassificationLevel.GENERAL, result.getLevel());
                    assertTrue(result.getKeywords().contains("神秘知识"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("批量分类")
    void testBatchClassify() {
        List<String> contents = Arrays.asList(
                "行业标准文档",
                "项目需求分析"
        );
        
        StepVerifier.create(classifier.classifyBatch(contents))
                .assertNext(results -> {
                    assertEquals(2, results.size());
                    assertEquals(KnowledgeClassifier.ClassificationLevel.INDUSTRY, results.get(0).getLevel());
                    assertEquals(KnowledgeClassifier.ClassificationLevel.PROJECT_TASK, results.get(1).getLevel());
                })
                .verifyComplete();
    }
}
