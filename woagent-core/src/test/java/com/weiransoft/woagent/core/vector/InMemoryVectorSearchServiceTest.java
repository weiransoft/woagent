package com.weiransoft.woagent.core.vector;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 内存向量搜索服务单元测试
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
public class InMemoryVectorSearchServiceTest {

    private static final Logger log = LoggerFactory.getLogger(InMemoryVectorSearchServiceTest.class);

    private InMemoryVectorSearchService vectorSearchService;

    @BeforeEach
    public void setUp() {
        vectorSearchService = new InMemoryVectorSearchService();
    }

    @Test
    public void testEmbed_SingleText() {
        // 测试单个文本的向量生成
        String text = "这是一个测试文本";
        float[] vector = vectorSearchService.embed(text);

        assertNotNull(vector, "向量不应为空");
        assertEquals(384, vector.length, "向量维度应为 384");

        // 验证向量已归一化（模长接近 1）
        double norm = 0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        assertEquals(1.0, norm, 0.001, "向量应已归一化");
    }

    @Test
    public void testEmbed_MultipleTexts() {
        // 测试批量向量生成
        List<String> texts = List.of("文本 1", "文本 2", "文本 3");
        List<float[]> vectors = vectorSearchService.embed(texts);

        assertNotNull(vectors, "向量列表不应为空");
        assertEquals(3, vectors.size(), "应生成 3 个向量");

        for (float[] vector : vectors) {
            assertNotNull(vector, "单个向量不应为空");
            assertEquals(384, vector.length, "向量维度应为 384");
        }
    }

    @Test
    public void testAddVector() {
        // 测试添加向量
        String id = "test-1";
        float[] vector = new float[]{0.1f, 0.2f, 0.3f};
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("type", "test");

        vectorSearchService.addVector(id, vector, metadata);

        assertEquals(1, vectorSearchService.size(), "向量数量应为 1");

        float[] retrievedVector = vectorSearchService.getVector(id);
        assertNotNull(retrievedVector, "检索到的向量不应为空");
        assertArrayEquals(vector, retrievedVector, "检索到的向量应与添加的一致");
    }

    @Test
    public void testDeleteVector() {
        // 测试删除向量
        String id = "test-1";
        float[] vector = new float[]{0.1f, 0.2f, 0.3f};

        vectorSearchService.addVector(id, vector, null);
        assertEquals(1, vectorSearchService.size(), "向量数量应为 1");

        vectorSearchService.deleteVector(id);
        assertEquals(0, vectorSearchService.size(), "向量数量应为 0");
        assertNull(vectorSearchService.getVector(id), "检索到的向量应为空");
    }

    @Test
    public void testClear() {
        // 测试清空所有向量
        vectorSearchService.addVector("test-1", new float[]{0.1f, 0.2f}, null);
        vectorSearchService.addVector("test-2", new float[]{0.3f, 0.4f}, null);
        vectorSearchService.addVector("test-3", new float[]{0.5f, 0.6f}, null);

        assertEquals(3, vectorSearchService.size(), "向量数量应为 3");

        vectorSearchService.clear();
        assertEquals(0, vectorSearchService.size(), "清空后向量数量应为 0");
    }

    @Test
    public void testSearch_ByVector() {
        // 测试向量搜索
        // 添加测试向量
        vectorSearchService.addVector("vec-1", new float[]{1.0f, 0.0f, 0.0f}, createMetadata("文档 1"));
        vectorSearchService.addVector("vec-2", new float[]{0.8f, 0.6f, 0.0f}, createMetadata("文档 2"));
        vectorSearchService.addVector("vec-3", new float[]{0.0f, 1.0f, 0.0f}, createMetadata("文档 3"));

        // 查询向量（与 vec-1 最相似）
        float[] queryVector = new float[]{0.9f, 0.1f, 0.0f};

        List<VectorSearchResult> results = vectorSearchService.search(queryVector, 2, 0.5);

        assertNotNull(results, "搜索结果不应为空");
        assertTrue(results.size() <= 2, "结果数量不应超过 topK");

        if (!results.isEmpty()) {
            // 验证结果按相似度排序
            for (int i = 1; i < results.size(); i++) {
                assertTrue(
                    results.get(i - 1).getScore() >= results.get(i).getScore(),
                    "结果应按相似度降序排列"
                );
            }

            // vec-1 应该排在第一位
            assertEquals("vec-1", results.get(0).getId(), "最相似的结果应该是 vec-1");
        }
    }

    @Test
    public void testSearch_ByText() {
        // 测试文本搜索
        vectorSearchService.addVector("doc-1", vectorSearchService.embed("机器学习"), createMetadata("机器学习文档"));
        vectorSearchService.addVector("doc-2", vectorSearchService.embed("深度学习"), createMetadata("深度学习文档"));
        vectorSearchService.addVector("doc-3", vectorSearchService.embed("烹饪技巧"), createMetadata("烹饪文档"));

        List<VectorSearchResult> results = vectorSearchService.search("机器学习", 2, 0.5);

        assertNotNull(results, "搜索结果不应为空");

        if (!results.isEmpty()) {
            log.info("搜索结果：{}", results);
            // 验证结果包含元数据
            assertNotNull(results.get(0).getMetadata(), "结果应包含元数据");
        }
    }

    @Test
    public void testSearch_WithThreshold() {
        // 测试阈值过滤
        vectorSearchService.addVector("vec-1", new float[]{1.0f, 0.0f, 0.0f}, null);
        vectorSearchService.addVector("vec-2", new float[]{0.0f, 1.0f, 0.0f}, null);

        // 查询向量与 vec-1 完全相同
        float[] queryVector = new float[]{1.0f, 0.0f, 0.0f};

        // 高阈值，只返回 vec-1
        List<VectorSearchResult> highThresholdResults = vectorSearchService.search(queryVector, 10, 0.99);
        assertEquals(1, highThresholdResults.size(), "高阈值应只返回 1 个结果");
        assertEquals("vec-1", highThresholdResults.get(0).getId(), "应返回 vec-1");
        assertEquals(1.0, highThresholdResults.get(0).getScore(), 0.001, "相似度应为 1.0");

        // 低阈值，返回所有结果
        List<VectorSearchResult> lowThresholdResults = vectorSearchService.search(queryVector, 10, 0.0);
        assertTrue(lowThresholdResults.size() >= 1, "低阈值应返回所有结果");
    }

    @Test
    public void testSearch_EmptyIndex() {
        // 测试空索引搜索
        float[] queryVector = new float[]{0.1f, 0.2f, 0.3f};
        List<VectorSearchResult> results = vectorSearchService.search(queryVector, 10, 0.5);

        assertNotNull(results, "搜索结果不应为空");
        assertTrue(results.isEmpty(), "空索引应返回空结果");
    }

    @Test
    public void testIsAvailable() {
        // 测试服务可用性
        assertTrue(vectorSearchService.isAvailable(), "服务应该可用");
    }

    @Test
    public void testGetAllVectorIds() {
        // 测试获取所有向量 ID
        vectorSearchService.addVector("id-1", new float[]{0.1f, 0.2f}, null);
        vectorSearchService.addVector("id-2", new float[]{0.3f, 0.4f}, null);
        vectorSearchService.addVector("id-3", new float[]{0.5f, 0.6f}, null);

        var ids = vectorSearchService.getAllVectorIds();

        assertNotNull(ids, "ID 集合不应为空");
        assertEquals(3, ids.size(), "ID 数量应为 3");
        assertTrue(ids.contains("id-1"), "应包含 id-1");
        assertTrue(ids.contains("id-2"), "应包含 id-2");
        assertTrue(ids.contains("id-3"), "应包含 id-3");
    }

    /**
     * 创建测试元数据
     */
    private Map<String, Object> createMetadata(String title) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("title", title);
        metadata.put("type", "document");
        return metadata;
    }
}
