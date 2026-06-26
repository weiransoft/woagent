package com.weiransoft.woagent.core.memory.associator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;

/**
 * 记忆关联组件
 * 负责记忆的关联管理和自动关联
 */
@Component
public class MemoryAssociator {

    private static final Logger log = LoggerFactory.getLogger(MemoryAssociator.class);

    private final MemoryRepository memoryRepository;
    private final EmbeddingService embeddingService;

    public MemoryAssociator(MemoryRepository memoryRepository, EmbeddingService embeddingService) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
    }

    /**
     * 关联记忆
     * @param memoryId1 记忆ID 1
     * @param memoryId2 记忆ID 2
     */
    public Mono<Void> associate(String memoryId1, String memoryId2) {
        return Mono.fromRunnable(() -> {
            Optional<Memory> opt1 = memoryRepository.findById(memoryId1);
            Optional<Memory> opt2 = memoryRepository.findById(memoryId2);

            if (opt1.isPresent() && opt2.isPresent()) {
                Memory m1 = opt1.get();
                Memory m2 = opt2.get();

                // 添加双向关联
                addRelatedMemory(m1, memoryId2);
                addRelatedMemory(m2, memoryId1);

                memoryRepository.save(m1);
                memoryRepository.save(m2);
            }
        });
    }

    /**
     * 添加关联记忆（简单版本）
     */
    private void addRelatedMemory(Memory memory, String relatedId) {
        String related = memory.getRelatedMemories();
        if (related == null || related.isEmpty()) {
            memory.setRelatedMemories("[\"" + relatedId + "\"]");
        } else {
            // 简单的 JSON 数组操作
            memory.setRelatedMemories(related.replace("]", ", \"" + relatedId + "\"]"));
        }
    }

    /**
     * 添加关联记忆（带强度）
     * @param memoryId 记忆ID
     * @param relatedMemoryId 关联记忆ID
     * @param strength 关联强度（0-1）
     * @return 更新后的记忆
     */
    public Mono<Memory> addRelatedMemory(String memoryId, String relatedMemoryId, double strength) {
        return Mono.fromCallable(() -> {
            Optional<Memory> optionalMemory = memoryRepository.findById(memoryId);
            if (!optionalMemory.isPresent()) {
                return null;
            }

            Memory memory = optionalMemory.get();
            List<Map<String, Object>> relatedMemories = parseRelatedMemories(memory.getRelatedMemories());

            // 检查是否已存在关联
            boolean exists = relatedMemories.stream()
                    .anyMatch(rm -> rm.get("id").equals(relatedMemoryId));

            if (!exists) {
                Map<String, Object> related = new HashMap<>();
                related.put("id", relatedMemoryId);
                related.put("strength", strength);
                related.put("createdAt", Instant.now().toString());
                relatedMemories.add(related);

                // 限制关联数量
                if (relatedMemories.size() > 20) {
                    relatedMemories.sort((a, b) -> {
                        double strengthA = (Double) a.get("strength");
                        double strengthB = (Double) b.get("strength");
                        return Double.compare(strengthA, strengthB);
                    });
                    relatedMemories = relatedMemories.subList(relatedMemories.size() - 20, relatedMemories.size());
                }

                memory.setRelatedMemories(toJson(relatedMemories));
                memory.setUpdatedAt(Instant.now());
                memory = memoryRepository.save(memory);
            }

            log.info("添加关联记忆: {} -> {}", memoryId, relatedMemoryId);
            return memory;
        });
    }

    /**
     * 移除关联记忆
     * @param memoryId 记忆ID
     * @param relatedMemoryId 关联记忆ID
     * @return 更新后的记忆
     */
    public Mono<Memory> removeRelatedMemory(String memoryId, String relatedMemoryId) {
        return Mono.fromCallable(() -> {
            Optional<Memory> optionalMemory = memoryRepository.findById(memoryId);
            if (!optionalMemory.isPresent()) {
                return null;
            }

            Memory memory = optionalMemory.get();
            List<Map<String, Object>> relatedMemories = parseRelatedMemories(memory.getRelatedMemories());

            // 移除关联
            relatedMemories.removeIf(rm -> rm.get("id").equals(relatedMemoryId));

            memory.setRelatedMemories(toJson(relatedMemories));
            memory.setUpdatedAt(Instant.now());
            memory = memoryRepository.save(memory);

            log.info("移除关联记忆: {} -> {}", memoryId, relatedMemoryId);
            return memory;
        });
    }

    /**
     * 获取关联记忆
     * @param memoryId 记忆ID
     * @param limit 限制数量
     * @return 关联记忆列表
     */
    public Mono<List<Memory>> getRelatedMemories(String memoryId, int limit) {
        return Mono.fromCallable(() -> {
            Optional<Memory> optionalMemory = memoryRepository.findById(memoryId);
            if (!optionalMemory.isPresent()) {
                return Collections.emptyList();
            }

            Memory memory = optionalMemory.get();
            List<Map<String, Object>> relatedMemories = parseRelatedMemories(memory.getRelatedMemories());

            // 按关联强度排序
            relatedMemories.sort((a, b) -> {
                double strengthA = (Double) a.get("strength");
                double strengthB = (Double) b.get("strength");
                return Double.compare(strengthB, strengthA);
            });

            // 获取前N个关联记忆
            List<Memory> result = new ArrayList<>();
            for (Map<String, Object> related : relatedMemories.subList(0, Math.min(limit, relatedMemories.size()))) {
                String relatedId = (String) related.get("id");
                Optional<Memory> relatedOptional = memoryRepository.findById(relatedId);
                relatedOptional.ifPresent(result::add);
            }

            return result;
        });
    }

    /**
     * 自动建立记忆关联
     * @param memoryId 记忆ID
     * @param threshold 相似度阈值
     * @return 建立的关联数量
     */
    public Mono<Integer> autoRelateMemories(String memoryId, double threshold) {
        return Mono.fromCallable(() -> {
            Optional<Memory> optionalMemory = memoryRepository.findById(memoryId);
            if (!optionalMemory.isPresent()) {
                return 0;
            }

            Memory targetMemory = optionalMemory.get();
            if (targetMemory.getContent() == null || targetMemory.getContent().isEmpty()) {
                return 0;
            }

            // 生成目标记忆的嵌入向量
            float[] targetEmbedding = embeddingService.generateEmbedding(targetMemory.getContent());

            // 获取智能体的其他记忆
            List<Memory> otherMemories = memoryRepository.findByAgentIdAndIdNot(targetMemory.getAgentId(), memoryId);

            List<Mono<Void>> relatedTasks = new ArrayList<>();

            for (Memory memory : otherMemories) {
                if (memory.getContent() == null || memory.getContent().isEmpty() || memory.getEmbedding() == null) {
                    continue;
                }

                // 计算相似度
                float[] memoryEmbedding = bytesToFloats(memory.getEmbedding());
                double similarity = cosineSimilarity(targetEmbedding, memoryEmbedding);

                if (similarity >= threshold) {
                    // 添加双向关联
                    Mono<Void> task1 = addRelatedMemory(memoryId, memory.getId(), similarity).then();
                    Mono<Void> task2 = addRelatedMemory(memory.getId(), memoryId, similarity).then();
                    relatedTasks.add(task1);
                    relatedTasks.add(task2);
                }
            }

            return relatedTasks.size() / 2;
        }).flatMap(relatedCount -> {
            log.info("自动建立记忆关联: {} 个关联", relatedCount);
            return Mono.just(relatedCount);
        });
    }

    /**
     * 解析关联记忆JSON
     */
    private List<Map<String, Object>> parseRelatedMemories(String relatedMemoriesJson) {
        if (relatedMemoriesJson == null || relatedMemoriesJson.isEmpty()) {
            return new ArrayList<>();
        }

        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(relatedMemoriesJson, new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.error("解析关联记忆失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 转换为JSON字符串
     */
    private String toJson(Object obj) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("转换为JSON失败: {}", e.getMessage());
            return "";
        }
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
     * 字节数组转float数组
     */
    private float[] bytesToFloats(byte[] bytes) {
        if (bytes == null) return null;
        float[] floats = new float[bytes.length / 4];
        java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().get(floats);
        return floats;
    }
}
