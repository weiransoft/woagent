package com.weiransoft.woagent.core.agent.tool;

import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ModelSelectionTool 单元测试")
class ModelSelectionToolTest {

    private StubModelProviderManager providerManager;
    private ModelSelectionTool modelSelectionTool;
    private Map<String, ModelInfo> mockModels;

    @BeforeEach
    void setUp() {
        providerManager = new StubModelProviderManager();
        modelSelectionTool = new ModelSelectionTool(providerManager);
        
        // 准备 Mock 数据
        mockModels = new HashMap<>();
        
        ModelInfo gpt4 = new ModelInfo("gpt-4", "1.0", "chat", "Powerful model", 
                8192, true, "text", "text", "chat", false);
        mockModels.put("gpt-4", gpt4);
        
        ModelInfo gpt35 = new ModelInfo("gpt-3.5-turbo", "1.0", "chat", "Fast model", 
                4096, true, "text", "text", "chat", true);
        mockModels.put("gpt-3.5-turbo", gpt35);
        
        ModelInfo embedding = new ModelInfo("text-embedding-3-small", "1.0", "embedding", "Embedding model", 
                8191, false, "text", "vector", "embedding", false);
        mockModels.put("text-embedding-3-small", embedding);
        
        providerManager.setModels(mockModels);
    }

    @Test
    @DisplayName("选择最佳模型 - 默认选择")
    void testSelectBestModel_Default() {
        Map<String, Object> requirements = new HashMap<>();
        
        StepVerifier.create(modelSelectionTool.selectBestModel("OpenAI", requirements))
                .assertNext(model -> {
                    assertEquals("gpt-3.5-turbo", model.getModelName());
                    assertTrue(model.getIsDefault());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("选择最佳模型 - 按分类")
    void testSelectBestModel_ByCategory() {
        Map<String, Object> requirements = new HashMap<>();
        requirements.put("category", "embedding");
        
        StepVerifier.create(modelSelectionTool.selectBestModel("OpenAI", requirements))
                .assertNext(model -> {
                    assertEquals("text-embedding-3-small", model.getModelName());
                    assertEquals("embedding", model.getCategory());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("选择最佳模型 - 按上下文长度")
    void testSelectBestModel_ByContextLength() {
        Map<String, Object> requirements = new HashMap<>();
        requirements.put("minContextLength", 5000);
        
        StepVerifier.create(modelSelectionTool.selectBestModel("OpenAI", requirements))
                .assertNext(model -> {
                    assertEquals("gpt-4", model.getModelName());
                    assertTrue(model.getMaxContextLength() >= 5000);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("选择候选模型列表")
    void testSelectCandidateModels() {
        Map<String, Object> requirements = new HashMap<>();
        requirements.put("category", "chat");
        
        StepVerifier.create(modelSelectionTool.selectCandidateModels("OpenAI", requirements, 10))
                .assertNext(models -> {
                    assertEquals(2, models.size());
                    boolean hasGpt4 = models.stream().anyMatch(m -> m.getModelName().equals("gpt-4"));
                    boolean hasGpt35 = models.stream().anyMatch(m -> m.getModelName().equals("gpt-3.5-turbo"));
                    assertTrue(hasGpt4 && hasGpt35);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据分类便捷选择")
    void testSelectModelByCategory() {
        StepVerifier.create(modelSelectionTool.selectModelByCategory("OpenAI", "embedding"))
                .assertNext(model -> {
                    assertEquals("text-embedding-3-small", model.getModelName());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("获取默认模型")
    void testGetDefaultModel() {
        StepVerifier.create(modelSelectionTool.getDefaultModel("OpenAI"))
                .assertNext(model -> {
                    assertEquals("gpt-3.5-turbo", model.getModelName());
                    assertTrue(model.getIsDefault());
                })
                .verifyComplete();
    }

    static class StubModelProviderManager extends ModelProviderManager {
        private Map<String, ModelInfo> models;

        public StubModelProviderManager() {
            super();
        }

        public void setModels(Map<String, ModelInfo> models) {
            this.models = models;
        }

        @Override
        public Mono<Map<String, ModelInfo>> getModels(String provider) {
            return Mono.just(models);
        }
    }
}
