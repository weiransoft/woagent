package com.weiransoft.woagent.business.support.reranker;

import com.weiransoft.woagent.core.reranker.Qwen3RerankerService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 测试用的 Qwen3RerankerService 桩实现
 */
public class StubQwen3RerankerService extends Qwen3RerankerService {

    public StubQwen3RerankerService() {
        super(null); // 不需要 ModelProviderManager
    }

    @Override
    public boolean initialize(Map<String, Object> config) {
        return true;
    }

    @Override
    public List<RerankResult> rerank(String query, List<String> documents) {
        return rerank(query, documents, new RerankOptions());
    }

    @Override
    public List<RerankResult> rerank(String query, List<String> documents, RerankOptions options) {
        if (documents == null || documents.isEmpty()) {
            return Collections.emptyList();
        }
        List<RerankResult> results = new ArrayList<>();
        for (int i = 0; i < documents.size(); i++) {
            results.add(new RerankResult(i, documents.get(i), 1.0 - (i * 0.1)));
        }
        return results;
    }

    @Override
    public boolean healthCheck() {
        return true;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}
