package com.weiransoft.woagent.core.memory.tag;

import com.weiransoft.woagent.core.entity.MemoryTag;
import com.weiransoft.woagent.core.entity.Tag;
import com.weiransoft.woagent.core.repository.MemoryTagRepository;
import com.weiransoft.woagent.core.repository.TagRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 标签管理器
 * 负责标签的创建、关联、查询和管理
 *
 * 支持的标签维度：
 * - 领域：知识所属领域（技术、产品、设计、运营）
 * - 类型：知识内容类型（概念、方法、案例、规范）
 * - 时效：知识时效性（长期有效、短期有效、历史归档）
 * - 重要性：知识重要程度（关键、重要、一般、参考）
 * - 适用范围：知识适用范围（全局、团队、个人）
 * - 状态：知识状态（待验证、已验证、已过期）
 */
@Component
public class TagManager {

    private static final Logger log = LoggerFactory.getLogger(TagManager.class);

    /**
     * 标签维度
     */
    public enum TagDimension {
        /**
         * 领域
         */
        DOMAIN("领域", "知识所属领域", Arrays.asList("技术", "产品", "设计", "运营")),

        /**
         * 类型
         */
        TYPE("类型", "知识内容类型", Arrays.asList("概念", "方法", "案例", "规范")),

        /**
         * 时效
         */
        TIMELINESS("时效", "知识时效性", Arrays.asList("长期有效", "短期有效", "历史归档")),

        /**
         * 重要性
         */
        IMPORTANCE("重要性", "知识重要程度", Arrays.asList("关键", "重要", "一般", "参考")),

        /**
         * 适用范围
         */
        SCOPE("适用范围", "知识适用范围", Arrays.asList("全局", "团队", "个人")),

        /**
         * 状态
         */
        STATUS("状态", "知识状态", Arrays.asList("待验证", "已验证", "已过期"));

        private final String name;
        private final String description;
        private final List<String> defaultTags;

        TagDimension(String name, String description, List<String> defaultTags) {
            this.name = name;
            this.description = description;
            this.defaultTags = defaultTags;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public List<String> getDefaultTags() {
            return defaultTags;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private final TagRepository tagRepository;
    private final MemoryTagRepository memoryTagRepository;

    public TagManager(TagRepository tagRepository, MemoryTagRepository memoryTagRepository) {
        this.tagRepository = tagRepository;
        this.memoryTagRepository = memoryTagRepository;
        initializeDefaultTags();
    }

    /**
     * 初始化默认标签
     */
    private void initializeDefaultTags() {
        for (TagDimension dimension : TagDimension.values()) {
            for (String tagName : dimension.getDefaultTags()) {
                // 检查标签是否已存在
                if (!tagRepository.existsByNameAndDimension(tagName, dimension.name())) {
                    Tag tag = new Tag(tagName, dimension.name(), "");
                    tagRepository.save(tag);
                    log.debug("创建默认标签：{} - {}", dimension.getName(), tagName);
                }
            }
        }
        log.info("默认标签初始化完成");
    }

    /**
     * 创建标签
     * @param name 标签名称
     * @param dimension 标签维度
     * @param description 标签描述
     * @return 创建的标签
     */
    public Mono<Tag> createTag(String name, TagDimension dimension, String description) {
        return Mono.fromCallable(() -> {
            // 检查标签是否已存在
            Optional<Tag> existingTag = tagRepository.findByNameAndDimension(name, dimension.name());
            if (existingTag.isPresent()) {
                log.debug("标签已存在：{}", existingTag.get());
                return existingTag.get();
            }

            // 创建新标签
            Tag tag = new Tag(name, dimension.name(), description);
            tag.setCreatedAt(Instant.now());
            tag.setUpdatedAt(Instant.now());
            Tag savedTag = tagRepository.save(tag);
            log.info("创建新标签：{}", savedTag);
            return savedTag;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取标签
     * @param tagId 标签 ID
     * @return 标签
     */
    public Mono<Tag> getTag(String tagId) {
        return Mono.fromCallable(() -> {
            Optional<Tag> tag = tagRepository.findById(tagId);
            if (tag.isEmpty()) {
                log.warn("标签不存在：{}", tagId);
            }
            return tag.orElse(null);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据名称和维度获取标签
     * @param name 标签名称
     * @param dimension 标签维度
     * @return 标签
     */
    public Mono<Tag> getTagByName(String name, TagDimension dimension) {
        return Mono.fromCallable(() -> {
            Optional<Tag> tag = tagRepository.findByNameAndDimension(name, dimension.name());
            return tag.orElse(null);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取所有标签
     * @return 标签列表
     */
    public Mono<List<Tag>> getAllTags() {
        return Mono.fromCallable(() -> {
            List<Tag> tags = tagRepository.findAll();
            log.debug("获取所有标签，共 {} 个", tags.size());
            return tags;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据维度获取标签
     * @param dimension 标签维度
     * @return 标签列表
     */
    public Mono<List<Tag>> getTagsByDimension(TagDimension dimension) {
        return Mono.fromCallable(() -> {
            List<Tag> tags = tagRepository.findByDimension(dimension.name());
            log.debug("获取维度 {} 的标签，共 {} 个", dimension.getName(), tags.size());
            return tags;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 关联标签到记忆
     * @param memoryId 记忆 ID
     * @param tagId 标签 ID
     * @return 是否成功
     */
    public Mono<Boolean> associateTag(String memoryId, String tagId) {
        return Mono.fromCallable(() -> {
            // 检查标签是否存在
            if (!tagRepository.existsById(tagId)) {
                log.warn("标签不存在，无法关联：{}", tagId);
                return false;
            }

            // 检查是否已关联
            if (memoryTagRepository.existsByMemoryIdAndTagId(memoryId, tagId)) {
                log.debug("标签已关联到记忆：memoryId={}, tagId={}", memoryId, tagId);
                return true;
            }

            // 关联标签
            MemoryTag memoryTag = new MemoryTag(memoryId, tagId);
            memoryTagRepository.save(memoryTag);
            
            // 增加标签使用次数
            tagRepository.findById(tagId).ifPresent(tag -> {
                tag.incrementUsage();
                tagRepository.save(tag);
            });
            
            log.info("关联标签到记忆：memoryId={}, tagId={}", memoryId, tagId);
            return true;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 批量关联标签到记忆
     * @param memoryId 记忆 ID
     * @param tagIds 标签 ID 列表
     * @return 成功关联的数量
     */
    public Mono<Integer> associateTags(String memoryId, List<String> tagIds) {
        return Mono.fromCallable(() -> {
            int successCount = 0;
            for (String tagId : tagIds) {
                Boolean result = associateTag(memoryId, tagId).block();
                if (result != null && result) {
                    successCount++;
                }
            }
            return successCount;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 移除记忆的标签关联
     * @param memoryId 记忆 ID
     * @param tagId 标签 ID
     * @return 是否成功
     */
    public Mono<Boolean> removeTagAssociation(String memoryId, String tagId) {
        return Mono.fromCallable(() -> {
            MemoryTag memoryTag = memoryTagRepository.findByMemoryIdAndTagId(memoryId, tagId);
            if (memoryTag == null) {
                log.debug("记忆无标签关联：{}", memoryId);
                return false;
            }

            memoryTagRepository.delete(memoryTag);
            log.info("移除标签关联：memoryId={}, tagId={}", memoryId, tagId);
            
            // 减少标签使用次数
            tagRepository.findById(tagId).ifPresent(tag -> {
                tag.decrementUsage();
                tagRepository.save(tag);
            });
            
            return true;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取记忆的所有标签
     * @param memoryId 记忆 ID
     * @return 标签列表
     */
    public Mono<List<Tag>> getMemoryTags(String memoryId) {
        return Mono.fromCallable(() -> {
            List<MemoryTag> memoryTags = memoryTagRepository.findByMemoryId(memoryId);
            if (memoryTags.isEmpty()) {
                return new ArrayList<>();
            }

            List<String> tagIds = memoryTags.stream()
                    .map(MemoryTag::getTagId)
                    .collect(Collectors.toList());
            
            List<Tag> tags = tagRepository.findAllById(tagIds);
            log.debug("获取记忆 {} 的标签，共 {} 个", memoryId, tags.size());
            return tags;
        });
    }

    /**
     * 根据标签查询记忆
     * @param tagId 标签 ID
     * @return 记忆 ID 列表
     */
    public Mono<List<String>> getMemoriesByTag(String tagId) {
        return Mono.fromCallable(() -> {
            List<String> memoryIds = memoryTagRepository.findMemoryIdsByTagId(tagId);
            log.debug("根据标签 {} 查询记忆，共 {} 个", tagId, memoryIds.size());
            return memoryIds;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据多个标签查询记忆（交集）
     * @param tagIds 标签 ID 列表
     * @return 记忆 ID 列表
     */
    public Mono<List<String>> getMemoriesByTags(List<String> tagIds) {
        return Mono.fromCallable(() -> {
            if (tagIds.isEmpty()) {
                return new ArrayList<>();
            }

            List<String> memoryIds = memoryTagRepository.findMemoryIdsByTagIds(tagIds, tagIds.size());
            log.debug("根据多个标签查询记忆，共 {} 个", memoryIds.size());
            return memoryIds;
        });
    }

    /**
     * 根据标签维度查询记忆
     * @param dimension 标签维度
     * @param tagName 标签名称
     * @return 记忆 ID 列表
     */
    public Mono<List<String>> getMemoriesByDimensionTag(TagDimension dimension, String tagName) {
        return Mono.fromCallable(() -> {
            List<String> memoryIds = memoryTagRepository.findMemoryIdsByDimensionAndTagName(
                    dimension.name(), tagName);
            log.debug("根据维度标签查询记忆 {}.{}, 共 {} 个", dimension.getName(), tagName, memoryIds.size());
            return memoryIds;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 删除标签
     * @param tagId 标签 ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteTag(String tagId) {
        return Mono.fromCallable(() -> {
            if (!tagRepository.existsById(tagId)) {
                log.warn("标签不存在，无法删除：{}", tagId);
                return false;
            }

            // 删除所有关联
            memoryTagRepository.deleteByTagId(tagId);
            
            // 删除标签
            tagRepository.deleteById(tagId);
            log.info("删除标签：{}", tagId);
            return true;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 清理未使用的标签
     * @return 清理的标签数量
     */
    public Mono<Integer> cleanupUnusedTags() {
        return Mono.fromCallable(() -> {
            List<Tag> unusedTags = tagRepository.findByUsageCount(0);
            if (unusedTags.isEmpty()) {
                return 0;
            }

            int count = 0;
            for (Tag tag : unusedTags) {
                // 不删除默认标签
                boolean isDefaultTag = false;
                for (TagDimension dimension : TagDimension.values()) {
                    if (dimension.getDefaultTags().contains(tag.getName())) {
                        isDefaultTag = true;
                        break;
                    }
                }
                
                if (!isDefaultTag) {
                    memoryTagRepository.deleteByTagId(tag.getId());
                    tagRepository.delete(tag);
                    count++;
                }
            }
            
            log.info("清理未使用的标签，共 {} 个", count);
            return count;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 重置标签管理器 (用于测试)
     */
    public void reset() {
        // 清除所有记忆标签关联
        memoryTagRepository.deleteAll();
        // 清除所有标签
        tagRepository.deleteAll();
        // 重新初始化默认标签
        initializeDefaultTags();
        log.info("重置标签管理器完成");
    }

    /**
     * 获取标签总数 (用于测试)
     * @return 标签总数
     */
    public int getTagCount() {
        return (int) tagRepository.count();
    }
}
