package com.weiransoft.woagent.core.memory.store;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.entity.Tag;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.classification.KnowledgeClassifier;
import com.weiransoft.woagent.core.memory.classification.KnowledgeClassifier.ClassificationResult;
import com.weiransoft.woagent.core.memory.source.SourceTracker;
import com.weiransoft.woagent.core.memory.tag.TagManager;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import com.weiransoft.woagent.common.exceptions.WoAgentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 记忆存储组件
 * 负责记忆的存储、分类和标签处理
 */
@Component
public class MemoryStore {

    private static final Logger log = LoggerFactory.getLogger(MemoryStore.class);

    private final MemoryRepository memoryRepository;
    private final EmbeddingService embeddingService;
    private final KnowledgeClassifier knowledgeClassifier;
    private final TagManager tagManager;
    private final SourceTracker sourceTracker;

    public MemoryStore(MemoryRepository memoryRepository, EmbeddingService embeddingService, 
                      KnowledgeClassifier knowledgeClassifier, TagManager tagManager, 
                      SourceTracker sourceTracker) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
        this.knowledgeClassifier = knowledgeClassifier;
        this.tagManager = tagManager;
        this.sourceTracker = sourceTracker;
    }

    /**
     * 存储记忆
     * 使用异步方式生成嵌入向量，避免阻塞调用线程
     *
     * @param memory 记忆对象
     * @return 存储后的记忆
     */
    @Transactional
    public Mono<Memory> store(Memory memory) {
        // 异步生成嵌入向量
        return generateEmbeddingAsync(memory.getContent())
                .flatMap(embedding -> {
                    // 设置嵌入向量
                    if (embedding != null) {
                        memory.setEmbedding(floatsToBytes(embedding));
                    }

                    // 保存记忆
                    return Mono.fromCallable(() -> {
                        Memory saved = memoryRepository.save(memory);

                        // 检查保存结果是否为 null
                        if (saved == null) {
                            log.error("保存记忆失败：memoryRepository.save() 返回 null");
                            throw new WoAgentException("MEMORY_SAVE_ERROR", "保存记忆失败：返回值为 null");
                        }

                        log.debug("存储记忆：id={}, type={}, agentId={}",
                                saved.getId(), saved.getMemoryType(), saved.getAgentId());
                        return saved;
                    }).subscribeOn(Schedulers.boundedElastic());
                })
                .flatMap(saved -> {
                    // 处理分类和标签（事务内执行）
                    return processClassificationAndTags(saved)
                            .thenReturn(saved);
                });
    }

    /**
     * 异步生成嵌入向量
     * 使用专门的计算线程池处理，避免阻塞 I/O 线程
     *
     * @param content 文本内容
     * @return 嵌入向量 Mono
     */
    private Mono<float[]> generateEmbeddingAsync(String content) {
        if (content == null || content.isEmpty()) {
            return Mono.just(null);
        }

        return Mono.fromCallable(() -> {
            try {
                return embeddingService.generateEmbedding(content);
            } catch (Exception e) {
                log.error("生成嵌入向量失败：{}", e.getMessage());
                return null; // 返回 null 而不是抛出异常，允许记忆保存继续
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 处理分类和标签
     * 在事务内执行，确保数据一致性
     *
     * @param saved 已保存的记忆
     * @return 处理后的 Mono
     */
    private Mono<Void> processClassificationAndTags(Memory saved) {
        if (saved.getContent() == null || saved.getContent().isEmpty()) {
            return Mono.empty();
        }

        // 自动添加标签（同步执行）
        try {
            autoTagMemory(saved);
        } catch (Exception e) {
            log.warn("自动标签失败：{}", e.getMessage());
        }

        // 知识分类（同步执行，避免事务问题）
        if (knowledgeClassifier != null) {
            try {
                ClassificationResult classificationResult = knowledgeClassifier.classify(saved.getContent()).block();
                if (classificationResult != null) {
                    // 保存分类结果到记忆实体
                    saved.setClassification(classificationResult.getLevel().name());
                    memoryRepository.save(saved);
                    log.debug("记忆分类结果：{}", classificationResult);
                }
            } catch (Exception e) {
                log.warn("记忆分类失败：{}", e.getMessage());
            }
        }

        return Mono.empty();
    }

    /**
     * 自动为记忆添加标签
     *
     * @param memory 记忆对象
     */
    private void autoTagMemory(Memory memory) {
        String content = memory.getContent();
        if (content == null) return;

        // 根据内容关键词添加标签
        if (content.contains("技术") || content.contains("Spring") || content.contains("框架")) {
            tagManager.createTag("技术", TagManager.TagDimension.DOMAIN, "技术相关知识")
                    .flatMap(tag -> tagManager.associateTag(memory.getId(), tag.getId()))
                    .block();
        }
        if (content.contains("产品")) {
            tagManager.createTag("产品", TagManager.TagDimension.DOMAIN, "产品相关知识")
                    .flatMap(tag -> tagManager.associateTag(memory.getId(), tag.getId()))
                    .block();
        }
    }

    /**
     * 存储情景记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param context 上下文
     * @return 存储后的记忆
     */
    public Mono<Memory> storeEpisodic(String agentId, String content, String context) {
        Memory memory = Memory.createEpisodic(agentId, content, context);
        return store(memory);
    }

    /**
     * 存储语义记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param keywords 关键词
     * @return 存储后的记忆
     */
    public Mono<Memory> storeSemantic(String agentId, String content, String keywords) {
        Memory memory = Memory.createSemantic(agentId, content, keywords);
        return store(memory);
    }

    /**
     * 存储程序记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param summary 摘要
     * @return 存储后的记忆
     */
    public Mono<Memory> storeProcedural(String agentId, String content, String summary) {
        Memory memory = Memory.createProcedural(agentId, content, summary);
        return store(memory);
    }

    /**
     * float 数组转字节数组
     */
    private byte[] floatsToBytes(float[] floats) {
        if (floats == null) return null;
        byte[] bytes = new byte[floats.length * 4];
        java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().put(floats);
        return bytes;
    }
}
