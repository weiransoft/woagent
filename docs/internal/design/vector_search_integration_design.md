# WoAgent 向量搜索集成方案

## 1. 需求分析

### 1.1 当前问题
- 上下文检索基于关键词匹配，缺乏语义理解
- 无法根据上下文相似度进行智能排序
- 难以处理同义词和相关概念

### 1.2 目标
- 实现基于向量相似度的上下文检索
- 支持语义级别的上下文匹配
- 提供可插拔的向量后端支持

## 2. 架构设计

### 2.1 核心组件

```
VectorSearchService (接口)
├── EmbeddingModel (嵌入模型抽象)
│   ├── LocalEmbeddingModel (本地模型)
│   └── RemoteEmbeddingModel (远程 API)
├── VectorStore (向量存储抽象)
│   ├── InMemoryVectorStore (内存存储)
│   ├── SQLiteVectorStore (SQLite 扩展)
│   └── ExternalVectorStore (外部服务)
└── VectorSearchEngine (搜索引擎)
```

### 2.2 数据流

```
上下文内容 → Embedding → 向量表示 → 存储到 VectorStore
     ↓
查询内容 → Embedding → 向量表示 → 相似度搜索 → 排序结果
```

## 3. 实现方案

### 3.1 向量搜索服务接口

```java
public interface VectorSearchService {
    /**
     * 生成文本的向量表示
     */
    float[] embed(String text);
    
    /**
     * 添加向量到索引
     */
    void addVector(String id, float[] vector, Map<String, Object> metadata);
    
    /**
     * 相似度搜索
     */
    List<SearchResult> search(float[] queryVector, int topK, double threshold);
    
    /**
     * 删除向量
     */
    void deleteVector(String id);
}
```

### 3.2 嵌入模型实现

**本地模型** (使用 ONNX Runtime):
- 轻量级，无需外部依赖
- 支持离线运行
- 适合资源充足环境

**远程 API** (调用外部 Embedding 服务):
- 高性能，专业模型
- 需要网络连接
- 适合生产环境

### 3.3 向量存储实现

**In-Memory**:
- 快速原型和测试
- 使用余弦相似度计算

**SQLite + 向量扩展**:
- 使用 sqlite-vec 扩展
- 支持持久化存储
- 适合中小规模数据

**外部服务**:
- Pinecone, Weaviate, Milvus 等
- 大规模数据支持
- 分布式搜索能力

## 4. 集成到上下文过滤器

### 4.1 增强 ContextFilter

```java
public class ContextFilter {
    @Autowired
    private VectorSearchService vectorSearchService;
    
    /**
     * 基于语义相似度检索上下文
     */
    public List<ContextSnippet> retrieveBySemanticSimilarity(
        String query, 
        GlobalContext context,
        int topK
    ) {
        // 1. 生成查询向量
        float[] queryVector = vectorSearchService.embed(query);
        
        // 2. 搜索相似内容
        List<SearchResult> results = vectorSearchService.search(
            queryVector, 
            topK, 
            0.7 // 相似度阈值
        );
        
        // 3. 转换为上下文片段
        return convertToContextSnippets(results, context);
    }
}
```

### 4.2 混合检索策略

```java
public class HybridContextRetriever {
    /**
     * 混合检索：关键词 + 语义相似度
     */
    public List<ContextSnippet> retrieve(
        String query,
        GlobalContext context,
        RetrievalStrategy strategy
    ) {
        switch (strategy) {
            case KEYWORD_ONLY:
                return keywordSearch(query, context);
            case SEMANTIC_ONLY:
                return semanticSearch(query, context);
            case HYBRID:
                return hybridSearch(query, context);
        }
    }
}
```

## 5. 性能优化

### 5.1 缓存策略
- 缓存常用文本的向量表示
- 使用 LRU 缓存避免重复计算
- 支持向量预计算

### 5.2 索引优化
- 使用 HNSW 索引加速搜索
- 支持增量更新
- 定期重建索引优化性能

### 5.3 批处理
- 批量生成向量
- 批量插入存储
- 异步处理请求

## 6. 配置管理

```yaml
woagent:
  vector-search:
    enabled: true
    embedding:
      type: local  # local | remote
      model: all-MiniLM-L6-v2
      cache-size: 10000
    store:
      type: sqlite  # in-memory | sqlite | external
      path: ./data/vectors.db
    search:
      default-top-k: 10
      similarity-threshold: 0.7
      index-type: hnsw  # flat | hnsw
```

## 7. 测试策略

### 7.1 单元测试
- 测试向量生成准确性
- 测试相似度计算正确性
- 测试存储 CRUD 操作

### 7.2 集成测试
- 测试端到端检索流程
- 测试性能指标
- 测试并发访问

### 7.3 质量评估
- 检索准确率 (Precision)
- 检索召回率 (Recall)
- 平均响应时间 (Latency)

## 8. 实施计划

### Phase 1: 基础框架 (1-2 天)
- [ ] 定义 VectorSearchService 接口
- [ ] 实现 InMemoryVectorStore
- [ ] 实现本地 Embedding 模型
- [ ] 编写单元测试

### Phase 2: 持久化支持 (2-3 天)
- [ ] 集成 SQLite 向量扩展
- [ ] 实现 SQLiteVectorStore
- [ ] 实现向量缓存
- [ ] 性能优化

### Phase 3: 上下文集成 (1-2 天)
- [ ] 增强 ContextFilter
- [ ] 实现混合检索
- [ ] 配置管理
- [ ] 集成测试

### Phase 4: 高级功能 (可选)
- [ ] 外部向量服务集成
- [ ] 分布式搜索
- [ ] 高级索引优化

## 9. 依赖管理

```xml
<dependencies>
    <!-- ONNX Runtime (本地 Embedding) -->
    <dependency>
        <groupId>com.microsoft.onnxruntime</groupId>
        <artifactId>onnxruntime</artifactId>
        <version>1.16.0</version>
    </dependency>
    
    <!-- SQLite 向量扩展 -->
    <dependency>
        <groupId>org.xerial</groupId>
        <artifactId>sqlite-jdbc</artifactId>
        <version>3.44.1.0</version>
    </dependency>
    
    <!-- 向量相似度计算 -->
    <dependency>
        <groupId>org.apache.commons</groupId>
        <artifactId>commons-math3</artifactId>
        <version>3.6.1</version>
    </dependency>
</dependencies>
```

## 10. 风险评估

### 技术风险
- ⚠️ 本地模型精度可能不如大型模型
  - 缓解：提供远程 API 选项
- ⚠️ 向量搜索性能可能成为瓶颈
  - 缓解：实现缓存和索引优化

### 实施风险
- ⚠️ 需要额外的存储空间
  - 缓解：支持向量压缩和清理策略
- ⚠️ 集成复杂度高
  - 缓解：分阶段实施，充分测试

## 11. 成功标准

### 功能指标
- ✅ 支持语义级别检索
- ✅ 检索准确率 > 80%
- ✅ 响应时间 < 100ms (P95)

### 性能指标
- ✅ 支持 1000+ 并发查询
- ✅ 支持 100 万 + 向量索引
- ✅ 内存占用 < 1GB

### 质量指标
- ✅ 单元测试覆盖率 > 85%
- ✅ 集成测试通过率 100%
- ✅ 代码审查通过

---
**文档版本**: v1.0  
**创建时间**: 2026-03-17  
**作者**: WoAgent 团队