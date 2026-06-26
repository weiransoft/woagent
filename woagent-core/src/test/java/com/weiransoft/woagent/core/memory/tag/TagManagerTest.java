package com.weiransoft.woagent.core.memory.tag;

import com.weiransoft.woagent.core.entity.Tag;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TagManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private TagManager tagManager;

    @BeforeEach
    public void setUp() {
        super.setUp();
        tagManager.reset();
    }

    @Test
    @DisplayName("初始化默认标签")
    void testInitialization() {
        // 验证默认标签是否已加载
        assertTrue(tagManager.getTagCount() > 0);
        
        // 验证每个维度都有默认标签
        for (TagManager.TagDimension dimension : TagManager.TagDimension.values()) {
            StepVerifier.create(tagManager.getTagsByDimension(dimension))
                    .assertNext(tags -> {
                        assertFalse(tags.isEmpty());
                        assertEquals(dimension.getDefaultTags().size(), tags.size());
                    })
                    .verifyComplete();
        }
    }

    @Test
    @DisplayName("创建新标签")
    void testCreateTag() {
        StepVerifier.create(tagManager.createTag("NewTag", TagManager.TagDimension.DOMAIN, "Description"))
                .assertNext(tag -> {
                    assertNotNull(tag.getId());
                    assertEquals("NewTag", tag.getName());
                    assertEquals(Tag.TagDimension.DOMAIN.name(), tag.getDimension());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("创建重复标签")
    void testCreateDuplicateTag() {
        Tag tag1 = tagManager.createTag("DuplicateTag", TagManager.TagDimension.TYPE, "Desc").block();
        assertNotNull(tag1);

        StepVerifier.create(tagManager.createTag("DuplicateTag", TagManager.TagDimension.TYPE, "Desc2"))
                .assertNext(tag2 -> {
                    assertEquals(tag1.getId(), tag2.getId()); // 应该返回同一个对象
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("关联标签到记忆")
    void testAssociateTag() {
        Tag tag = tagManager.createTag("AssocTag", TagManager.TagDimension.SCOPE, "Desc").block();
        String memoryId = "mem_1";

        StepVerifier.create(tagManager.associateTag(memoryId, tag.getId()))
                .expectNext(true)
                .verifyComplete();

        // 验证关联是否存在
        StepVerifier.create(tagManager.getMemoryTags(memoryId))
                .assertNext(tags -> {
                    assertEquals(1, tags.size());
                    assertEquals(tag.getId(), tags.get(0).getId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("关联不存在的标签")
    void testAssociateNonExistentTag() {
        StepVerifier.create(tagManager.associateTag("mem_1", "non_existent_id"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("根据标签查询记忆")
    void testGetMemoriesByTag() {
        Tag tag = tagManager.createTag("QueryTag", TagManager.TagDimension.STATUS, "Desc").block();
        String memoryId1 = "mem_1";
        String memoryId2 = "mem_2";

        tagManager.associateTag(memoryId1, tag.getId()).block();
        tagManager.associateTag(memoryId2, tag.getId()).block();

        StepVerifier.create(tagManager.getMemoriesByTag(tag.getId()))
                .assertNext(memories -> {
                    assertEquals(2, memories.size());
                    assertTrue(memories.contains(memoryId1));
                    assertTrue(memories.contains(memoryId2));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据多个标签查询记忆 (交集)")
    void testGetMemoriesByTags() {
        Tag tag1 = tagManager.createTag("Tag1", TagManager.TagDimension.DOMAIN, "Desc").block();
        Tag tag2 = tagManager.createTag("Tag2", TagManager.TagDimension.TYPE, "Desc").block();
        String memoryId = "mem_intersect";

        tagManager.associateTag(memoryId, tag1.getId()).block();
        tagManager.associateTag(memoryId, tag2.getId()).block();

        StepVerifier.create(tagManager.getMemoriesByTags(Arrays.asList(tag1.getId(), tag2.getId())))
                .assertNext(memories -> {
                    assertEquals(1, memories.size());
                    assertEquals(memoryId, memories.get(0));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("移除标签关联")
    void testRemoveTagAssociation() {
        Tag tag = tagManager.createTag("RemoveTag", TagManager.TagDimension.IMPORTANCE, "Desc").block();
        String memoryId = "mem_remove";

        tagManager.associateTag(memoryId, tag.getId()).block();

        StepVerifier.create(tagManager.removeTagAssociation(memoryId, tag.getId()))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(tagManager.getMemoryTags(memoryId))
                .assertNext(tags -> assertTrue(tags.isEmpty()))
                .verifyComplete();
    }

    @Test
    @DisplayName("删除标签")
    void testDeleteTag() {
        Tag tag = tagManager.createTag("DeleteTag", TagManager.TagDimension.TIMELINESS, "Desc").block();
        String memoryId = "mem_delete";
        tagManager.associateTag(memoryId, tag.getId()).block();

        StepVerifier.create(tagManager.deleteTag(tag.getId()))
                .expectNext(true)
                .verifyComplete();
        
        // 验证关联已移除
        StepVerifier.create(tagManager.getMemoryTags(memoryId))
                .assertNext(tags -> assertTrue(tags.isEmpty()))
                .verifyComplete();
    }

    @Test
    @DisplayName("清理未使用的标签")
    void testCleanupUnusedTags() {
        // 创建一个未使用的标签
        Tag unusedTag = tagManager.createTag("Unused", TagManager.TagDimension.SCOPE, "Desc").block();
        
        // 创建一个使用的标签
        Tag usedTag = tagManager.createTag("Used", TagManager.TagDimension.SCOPE, "Desc").block();
        tagManager.associateTag("mem_used", usedTag.getId()).block();
        
        // 执行清理
        // 应该只清理 unusedTag，保留 usedTag 和默认标签
        StepVerifier.create(tagManager.cleanupUnusedTags())
                .assertNext(count -> {
                    assertEquals(1, count); // Only unusedTag should be deleted
                })
                .verifyComplete();
        
        // 验证 usedTag 还在
        StepVerifier.create(tagManager.getTag(usedTag.getId()))
                .assertNext(tag -> {
                    assertEquals(usedTag.getId(), tag.getId());
                    assertEquals("Used", tag.getName());
                    assertEquals(1, tag.getUsageCount()); // 因为关联了记忆，usageCount 应该是 1
                })
                .verifyComplete();
                
        // 验证 unusedTag 不在
        StepVerifier.create(tagManager.getTag(unusedTag.getId()))
                .verifyComplete();
                
        // 验证默认标签还在 (Pick one random default tag)
        TagManager.TagDimension dim = TagManager.TagDimension.DOMAIN;
        String defaultTagName = dim.getDefaultTags().get(0);
        StepVerifier.create(tagManager.getTagByName(defaultTagName, dim))
                .expectNextCount(1)
                .verifyComplete();
    }
}
