package com.weiransoft.woagent.core.memory.hygiene;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.chunking.MemoryChunker;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 记忆卫生管理组件
 * 负责记忆的清理、优化和合并
 */
@Component
public class MemoryHygieneManager {

    private static final Logger log = LoggerFactory.getLogger(MemoryHygieneManager.class);

    private final MemoryRepository memoryRepository;
    private final EmbeddingService embeddingService;
    private final MemoryChunker memoryChunker;

    /**
     * 默认衰减率
     */
    private static final double DEFAULT_DECAY_RATE = 0.01;

    public MemoryHygieneManager(MemoryRepository memoryRepository, EmbeddingService embeddingService, MemoryChunker memoryChunker) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
        this.memoryChunker = memoryChunker;
    }

    /**
     * 应用记忆衰减
     * @param agentId 智能体ID
     */
    public Mono<Void> applyDecay(String agentId) {
        return Mono.fromRunnable(() -> {
            List<Memory> memories = memoryRepository.findByAgentId(agentId);
            for (Memory memory : memories) {
                memory.applyDecay(DEFAULT_DECAY_RATE);

                // 如果衰减因子过低，删除记忆
                if (memory.getDecayFactor() < 0.1) {
                    memoryRepository.delete(memory);
                    log.debug("删除衰减记忆: id={}", memory.getId());
                } else {
                    memoryRepository.save(memory);
                }
            }
        });
    }

    /**
     * 巩固记忆（增加重要性）
     * @param memoryId 记忆ID
     * @param importance 增加的重要性值
     */
    public Mono<Void> consolidate(String memoryId, int importance) {
        return Mono.fromRunnable(() -> {
            Optional<Memory> optionalMemory = memoryRepository.findById(memoryId);
            optionalMemory.ifPresent(memory -> {
                int newImportance = Math.min(10, memory.getImportance() + importance);
                memory.setImportance(newImportance);
                memory.setDecayFactor(1.0); // 重置衰减
                memoryRepository.save(memory);
                log.debug("巩固记忆: id={}, importance={}", memoryId, newImportance);
            });
        });
    }

    /**
     * 执行记忆卫生清理
     * @param agentId 智能体ID
     * @param config 清理配置
     * @return 清理结果
     */
    public Mono<Map<String, Object>> performMemoryHygiene(String agentId, MemoryHygieneConfig config) {
        Map<String, Object> result = new HashMap<>();
        int cleanedCount = 0;
        int optimizedCount = 0;

        // 1. 清理低重要性记忆
        if (config.isCleanLowImportance()) {
            cleanedCount = cleanLowImportanceMemories(agentId, config.getMinImportance());
        }

        // 2. 清理长时间未访问的记忆
        if (config.isCleanUnaccessed()) {
            cleanedCount += cleanUnaccessedMemories(agentId, config.getMaxUnaccessedDays());
        }

        // 3. 优化嵌入向量
        if (config.isOptimizeEmbeddings()) {
            optimizedCount = optimizeEmbeddings(agentId);
        }

        final int finalCleanedCount = cleanedCount;
        final int finalOptimizedCount = optimizedCount;

        result.put("cleanedCount", finalCleanedCount);
        result.put("optimizedCount", finalOptimizedCount);
        result.put("timestamp", Instant.now().toString());

        // 4. 合并相似记忆
        if (config.isMergeSimilar()) {
            return mergeSimilarMemories(agentId, config.getSimilarityThreshold())
                    .flatMap(mergedCount -> {
                        result.put("mergedCount", mergedCount);
                        log.info("记忆卫生清理完成: 清理 {} 个, 合并 {} 个, 优化 {} 个",
                                finalCleanedCount, mergedCount, finalOptimizedCount);
                        return Mono.just(result);
                    });
        } else {
            result.put("mergedCount", 0);
            log.info("记忆卫生清理完成: 清理 {} 个, 合并 0 个, 优化 {} 个",
                    finalCleanedCount, finalOptimizedCount);
            return Mono.just(result);
        }
    }

    /**
     * 清理低重要性记忆
     */
    private int cleanLowImportanceMemories(String agentId, int minImportance) {
        List<Memory> memories = memoryRepository.findByAgentId(agentId);
        List<Memory> toDelete = memories.stream()
                .filter(m -> m.getImportance() != null && m.getImportance() < minImportance)
                .collect(Collectors.toList());

        memoryRepository.deleteAll(toDelete);
        return toDelete.size();
    }

    /**
     * 清理长时间未访问的记忆
     */
    private int cleanUnaccessedMemories(String agentId, int maxUnaccessedDays) {
        Instant cutoffDate = Instant.now().minusSeconds(maxUnaccessedDays * 24 * 60 * 60);
        List<Memory> memories = memoryRepository.findByAgentId(agentId);
        List<Memory> toDelete = memories.stream()
                .filter(m -> m.getLastAccessedAt() != null && m.getLastAccessedAt().isBefore(cutoffDate))
                .collect(Collectors.toList());

        memoryRepository.deleteAll(toDelete);
        return toDelete.size();
    }

    /**
     * 合并相似记忆
     */
    private Mono<Integer> mergeSimilarMemories(String agentId, double similarityThreshold) {
        List<Memory> memories = memoryRepository.findByAgentId(agentId);
        Set<String> processedIds = new HashSet<>();
        List<Mono<Memory>> mergeTasks = new ArrayList<>();

        for (Memory memory : memories) {
            if (processedIds.contains(memory.getId()) ||
                    memory.getContent() == null || memory.getContent().isEmpty() ||
                    memory.getEmbedding() == null) {
                continue;
            }

            // 查找相似记忆
            List<Memory> similarMemories = new ArrayList<>();
            similarMemories.add(memory);
            processedIds.add(memory.getId());

            float[] targetEmbedding = bytesToFloats(memory.getEmbedding());

            for (Memory other : memories) {
                if (processedIds.contains(other.getId()) ||
                        other.getContent() == null || other.getContent().isEmpty() ||
                        other.getEmbedding() == null) {
                    continue;
                }

                float[] otherEmbedding = bytesToFloats(other.getEmbedding());
                double similarity = cosineSimilarity(targetEmbedding, otherEmbedding);

                if (similarity >= similarityThreshold) {
                    similarMemories.add(other);
                    processedIds.add(other.getId());
                }
            }

            // 合并相似记忆
            if (similarMemories.size() > 1) {
                mergeTasks.add(mergeRelatedMemories(agentId, similarityThreshold));
            }
        }

        return Flux.fromIterable(mergeTasks)
                .flatMap(task -> task)
                .count()
                .map(count -> count.intValue());
    }

    /**
     * 优化嵌入向量
     */
    private int optimizeEmbeddings(String agentId) {
        List<Memory> memories = memoryRepository.findByAgentId(agentId);
        int optimizedCount = 0;

        for (Memory memory : memories) {
            if (memory.getContent() != null && !memory.getContent().isEmpty()) {
                // 重新生成嵌入向量（利用缓存）
                float[] embedding = embeddingService.generateEmbedding(memory.getContent());
                memory.setEmbedding(floatsToBytes(embedding));
                memory.setUpdatedAt(Instant.now());
                memoryRepository.save(memory);
                optimizedCount++;
            }
        }

        return optimizedCount;
    }

    /**
     * 合并相关记忆
     * @param agentId 智能体ID
     * @param similarityThreshold 相似度阈值
     * @return 合并后的记忆
     */
    public Mono<Memory> mergeRelatedMemories(String agentId, double similarityThreshold) {
        return Mono.fromCallable(() -> {
            // 获取智能体的所有记忆
            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            if (memories.isEmpty()) {
                return null;
            }

            // 转换为文本块
            List<MemoryChunker.TextChunk> chunks = new ArrayList<>();
            for (Memory memory : memories) {
                if (memory.getContent() != null && !memory.getContent().isEmpty()) {
                    MemoryChunker.TextChunk chunk = new MemoryChunker.TextChunk(
                            memory.getContent(),
                            0, // 这里使用相对位置
                            memory.getContent().length(),
                            chunks.size(),
                            memories.size()
                    );
                    chunks.add(chunk);
                }
            }

            // 合并相关块
            List<MemoryChunker.TextChunk> mergedChunks = memoryChunker.mergeRelatedChunks(chunks, similarityThreshold);

            if (mergedChunks.isEmpty()) {
                return null;
            }

            // 智能合并文本
            String mergedContent = memoryChunker.mergeChunksSmart(mergedChunks);

            // 创建合并后的记忆
            Memory mergedMemory = new Memory();
            mergedMemory.setAgentId(agentId);
            mergedMemory.setMemoryType("SEMANTIC");
            mergedMemory.setContent(mergedContent);
            mergedMemory.setSource("MERGED");
            mergedMemory.setCreatedAt(Instant.now());
            mergedMemory.setUpdatedAt(Instant.now());

            // 生成嵌入向量
            if (mergedMemory.getContent() != null && !mergedMemory.getContent().isEmpty()) {
                float[] embedding = embeddingService.generateEmbedding(mergedMemory.getContent());
                mergedMemory.setEmbedding(floatsToBytes(embedding));
            }

            // 存储合并后的记忆
            Memory saved = memoryRepository.save(mergedMemory);
            log.info("记忆合并完成: 合并了 {} 个记忆", mergedChunks.size());
            return saved;
        });
    }

    /**
     * 计算余弦相似度
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0;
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
            return 0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * float数组转字节数组
     */
    private byte[] floatsToBytes(float[] floats) {
        if (floats == null) return null;
        byte[] bytes = new byte[floats.length * 4];
        java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().put(floats);
        return bytes;
    }

    /**
     * 字节数组转float数组
     */
    private float[] bytesToFloats(byte[] bytes) {
        if (bytes == null) return null;
        float[] floats = new float[bytes.length / 4];
        java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().get(floats);
        return floats;
    }

    /**
     * 记忆卫生清理配置
     */
    public static class MemoryHygieneConfig {
        private boolean cleanLowImportance = true;
        private boolean cleanUnaccessed = true;
        private boolean mergeSimilar = true;
        private boolean optimizeEmbeddings = true;
        private int minImportance = 3;
        private int maxUnaccessedDays = 30;
        private double similarityThreshold = 0.8;

        public boolean isCleanLowImportance() {
            return cleanLowImportance;
        }

        public MemoryHygieneConfig setCleanLowImportance(boolean cleanLowImportance) {
            this.cleanLowImportance = cleanLowImportance;
            return this;
        }

        public boolean isCleanUnaccessed() {
            return cleanUnaccessed;
        }

        public MemoryHygieneConfig setCleanUnaccessed(boolean cleanUnaccessed) {
            this.cleanUnaccessed = cleanUnaccessed;
            return this;
        }

        public boolean isMergeSimilar() {
            return mergeSimilar;
        }

        public MemoryHygieneConfig setMergeSimilar(boolean mergeSimilar) {
            this.mergeSimilar = mergeSimilar;
            return this;
        }

        public boolean isOptimizeEmbeddings() {
            return optimizeEmbeddings;
        }

        public MemoryHygieneConfig setOptimizeEmbeddings(boolean optimizeEmbeddings) {
            this.optimizeEmbeddings = optimizeEmbeddings;
            return this;
        }

        public int getMinImportance() {
            return minImportance;
        }

        public MemoryHygieneConfig setMinImportance(int minImportance) {
            this.minImportance = minImportance;
            return this;
        }

        public int getMaxUnaccessedDays() {
            return maxUnaccessedDays;
        }

        public MemoryHygieneConfig setMaxUnaccessedDays(int maxUnaccessedDays) {
            this.maxUnaccessedDays = maxUnaccessedDays;
            return this;
        }

        public double getSimilarityThreshold() {
            return similarityThreshold;
        }

        public MemoryHygieneConfig setSimilarityThreshold(double similarityThreshold) {
            this.similarityThreshold = similarityThreshold;
            return this;
        }
    }
}
