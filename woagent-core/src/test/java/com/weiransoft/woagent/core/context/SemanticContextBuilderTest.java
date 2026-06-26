package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.memory.EmbeddingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SemanticContextBuilder 单元测试
 *
 * 测试语义感知上下文构建器的功能：
 * - 基于语义相似度的消息选择
 * - 位置权重计算
 * - Token 限制处理
 * - 空输入处理
 *
 * @author Test
 * @since 2026-03-29
 */
class SemanticContextBuilderTest {

    /**
     * 测试用 EmbeddingService 实现
     * 简单的基于关键词的相似度计算
     */
    private static class MockEmbeddingService implements EmbeddingService {
        private static final int DIMENSION = 384;

        @Override
        public float[] generateEmbedding(String text) {
            // 简单的基于文本长度的伪嵌入
            float[] embedding = new float[DIMENSION];
            int seed = text.hashCode();
            for (int i = 0; i < DIMENSION; i++) {
                embedding[i] = (float) Math.sin(seed * (i + 1)) * 0.1f;
            }
            return embedding;
        }

        @Override
        public List<float[]> generateEmbeddings(List<String> texts) {
            List<float[]> embeddings = new ArrayList<>();
            for (String text : texts) {
                embeddings.add(generateEmbedding(text));
            }
            return embeddings;
        }

        @Override
        public int getDimension() {
            return DIMENSION;
        }

        @Override
        public double similarity(float[] a, float[] b) {
            if (a == null || b == null || a.length != b.length) {
                return 0.0;
            }
            double dotProduct = 0;
            double normA = 0;
            double normB = 0;
            for (int i = 0; i < a.length; i++) {
                dotProduct += a[i] * b[i];
                normA += a[i] * a[i];
                normB += b[i] * b[i];
            }
            if (normA == 0 || normB == 0) {
                return 0.0;
            }
            return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        }
    }

    private SemanticContextBuilder builder;
    private MockEmbeddingService embeddingService;

    @BeforeEach
    void setUp() {
        embeddingService = new MockEmbeddingService();
        builder = new SemanticContextBuilder(embeddingService);
    }

    @Test
    @DisplayName("测试空历史返回空上下文")
    void testEmptyHistory() {
        List<Message> result = builder.buildContext("测试查询", null, 1000);
        assertNotNull(result, "结果不应为空");
        assertTrue(result.isEmpty(), "空历史应返回空上下文");
    }

    @Test
    @DisplayName("测试空查询回退到基于位置的选择")
    void testEmptyQuery() {
        List<Message> history = createHistory(5);
        List<Message> result = builder.buildContext(null, history, 1000);
        assertNotNull(result, "结果不应为空");
        assertFalse(result.isEmpty(), "应有消息被选中");
    }

    @Test
    @DisplayName("测试 Token 限制")
    void testTokenLimit() {
        List<Message> history = createHistory(10);
        List<Message> result = builder.buildContext("测试查询", history, 100);
        assertNotNull(result, "结果不应为空");
        // 应该不超过 Token 限制
        int totalTokens = estimateTokens(result);
        assertTrue(totalTokens <= 100, "总 Token 数应不超过限制");
    }

    @Test
    @DisplayName("测试构建器 Builder 模式")
    void testBuilder() {
        SemanticContextBuilder builderFromFactory = SemanticContextBuilder.builder()
            .embeddingService(embeddingService)
            .positionDecay(0.2)
            .timeDecay(0.1)
            .build();

        assertNotNull(builderFromFactory, "构建器应能创建实例");
        assertEquals(0.6, builderFromFactory.getSemanticWeight(), "语义权重应正确");
        assertEquals(0.25, builderFromFactory.getPositionWeight(), "位置权重应正确");
        assertEquals(0.15, builderFromFactory.getTimeWeight(), "时间权重应正确");
    }

    @Test
    @DisplayName("测试 Builder 缺少 EmbeddingService 抛出异常")
    void testBuilderWithoutEmbeddingService() {
        assertThrows(IllegalArgumentException.class, () -> {
            SemanticContextBuilder.builder()
                .build();
        }, "缺少 EmbeddingService 应抛出异常");
    }

    @Test
    @DisplayName("测试权重设置")
    void testWeightConfiguration() {
        builder.setPositionDecay(0.15);
        builder.setTimeDecay(0.08);

        // 权重总和应保持不变
        assertEquals(0.6, builder.getSemanticWeight());
        assertEquals(0.25, builder.getPositionWeight());
        assertEquals(0.15, builder.getTimeWeight());
    }

    @Test
    @DisplayName("测试单个消息的历史")
    void testSingleMessageHistory() {
        List<Message> history = new ArrayList<>();
        history.add(new UserMessage("测试消息"));

        List<Message> result = builder.buildContext("查询", history, 1000);
        assertNotNull(result, "结果不应为空");
        assertEquals(1, result.size(), "应返回单个消息");
    }

    @Test
    @DisplayName("测试所有消息都超过 Token 限制")
    void testAllMessagesExceedLimit() {
        // 创建超长消息
        List<Message> history = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append("这是一条非常长的消息内容");
        }
        history.add(new UserMessage(sb.toString()));

        List<Message> result = builder.buildContext("查询", history, 100);
        assertNotNull(result, "结果不应为空");
        // 单个消息超限时可能返回空或包含部分消息
    }

    @Test
    @DisplayName("测试消息顺序保持")
    void testMessageOrderPreservation() {
        List<Message> history = createHistory(5);
        List<Message> result = builder.buildContext("测试查询", history, 10000);

        assertNotNull(result, "结果不应为空");
        // 验证消息顺序保持（相对顺序）
        for (int i = 0; i < result.size() - 1; i++) {
            int indexA = history.indexOf(result.get(i));
            int indexB = history.indexOf(result.get(i + 1));
            assertTrue(indexA < indexB, "消息顺序应保持");
        }
    }

    /**
     * 创建测试用历史消息
     */
    private List<Message> createHistory(int count) {
        List<Message> history = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (i % 2 == 0) {
                history.add(new UserMessage("用户消息 " + i));
            } else {
                history.add(new AssistantMessage("助手消息 " + i));
            }
        }
        return history;
    }

    /**
     * 估算 Token 数量
     */
    private int estimateTokens(List<Message> messages) {
        int total = 0;
        for (Message msg : messages) {
            String content = msg.getContent();
            if (content != null) {
                int charCount = content.length();
                int chineseCount = (int) content.chars()
                        .filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)
                        .count();
                int englishCount = charCount - chineseCount;
                total += (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
            }
        }
        return total;
    }
}