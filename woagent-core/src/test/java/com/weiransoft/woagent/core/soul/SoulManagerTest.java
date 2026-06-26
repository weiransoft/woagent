package com.weiransoft.woagent.core.soul;

import com.weiransoft.woagent.core.TestApplication;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SoulManager 单元测试
 * 测试灵魂管理器的核心功能
 * 
 * 测试覆盖：
 * - SOUL-001: 创建灵魂
 * - SOUL-002: 从预设创建灵魂
 * - SOUL-003: 获取灵魂
 * - SOUL-004: 设置默认灵魂
 * - SOUL-005: 删除灵魂
 * - SOUL-006: 更新灵魂
 * - SOUL-007: 专注模式切换（待实现）
 * - SOUL-008: 记忆印记管理
 * - SOUL-009: 行为模式管理
 * - SOUL-010: 情感状态管理
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(classes = TestApplication.class)
@ActiveProfiles("test")
@DisplayName("SoulManager 单元测试")
public class SoulManagerTest {

    @Autowired
    private SoulManager soulManager;

    private static final String TEST_SOUL_ID = "test-soul-1";
    private static final String TEST_SOUL_NAME = "测试灵魂";
    private static final String TEST_NATURE = "这是一个测试灵魂";
    private static final String TEST_PURPOSE = "用于测试灵魂管理功能";

    @BeforeAll
    void setUp() {
        soulManager.removeSoul(TEST_SOUL_ID).block();
    }

    @AfterAll
    void tearDown() {
        soulManager.removeSoul(TEST_SOUL_ID).block();
    }

    @Test
    @Order(1)
    @DisplayName("SOUL-001: 创建灵魂 - 成功")
    void testCreateSoul_Success() {
        StepVerifier.create(soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE))
                .assertNext(soul -> {
                    assertNotNull(soul);
                    assertEquals(TEST_SOUL_NAME, soul.getEssence().getName().getPrimary());
                    assertEquals(TEST_NATURE, soul.getEssence().getNature());
                    assertEquals(TEST_PURPOSE, soul.getEssence().getPurpose());
                    assertNotNull(soul.getSoulId());
                })
                .verifyComplete();
    }

    @Test
    @Order(2)
    @DisplayName("SOUL-001: 创建灵魂 - 参数验证失败")
    void testCreateSoul_ValidationFailed() {
        StepVerifier.create(soulManager.createSoul(null, TEST_NATURE, TEST_PURPOSE))
                .verifyError(IllegalArgumentException.class);

        StepVerifier.create(soulManager.createSoul(TEST_SOUL_NAME, null, TEST_PURPOSE))
                .verifyError(IllegalArgumentException.class);

        StepVerifier.create(soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, null))
                .verifyError(IllegalArgumentException.class);
    }

    @Test
    @Order(3)
    @DisplayName("SOUL-002: 从预设创建灵魂 - 成功")
    void testCreateSoulFromPreset_Success() {
        StepVerifier.create(soulManager.createSoulFromPreset("CLARA"))
                .assertNext(soul -> {
                    assertNotNull(soul);
                    assertEquals(SoulPreset.CLARA, soul.getPreset());
                    assertNotNull(soul.getEssence());
                })
                .verifyComplete();
    }

    @Test
    @Order(4)
    @DisplayName("SOUL-002: 从预设创建灵魂 - 预设不存在")
    void testCreateSoulFromPreset_NotExists() {
        StepVerifier.create(soulManager.createSoulFromPreset("NON_EXISTENT"))
                .verifyError(IllegalArgumentException.class);
    }

    @Test
    @Order(5)
    @DisplayName("SOUL-003: 获取灵魂 - 存在")
    void testGetSoul_Exists() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.getSoul(soulId))
                .assertNext(soul -> assertEquals(soulId, soul.getSoulId()))
                .verifyComplete();
    }

    @Test
    @Order(6)
    @DisplayName("SOUL-003: 获取灵魂 - 不存在")
    void testGetSoul_NotExists() {
        StepVerifier.create(soulManager.getSoul("non-existent"))
                .verifyComplete();
    }

    @Test
    @Order(7)
    @DisplayName("SOUL-004: 设置默认灵魂 - 成功")
    void testSetDefaultSoul_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.setDefaultSoul(soulId))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();
    }

    @Test
    @Order(8)
    @DisplayName("SOUL-004: 设置默认灵魂 - 灵魂不存在")
    void testSetDefaultSoul_NotExists() {
        StepVerifier.create(soulManager.setDefaultSoul("non-existent"))
                .assertNext(success -> assertFalse(success))
                .verifyComplete();
    }

    @Test
    @Order(9)
    @DisplayName("SOUL-005: 删除灵魂 - 成功")
    void testRemoveSoul_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.removeSoul(soulId))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();

        StepVerifier.create(soulManager.getSoul(soulId))
                .verifyComplete();
    }

    @Test
    @Order(10)
    @DisplayName("SOUL-005: 删除灵魂 - 默认灵魂")
    void testRemoveSoul_DefaultSoul() {
        String defaultSoulId = soulManager.getDefaultSoul().block().getSoulId();
        
        StepVerifier.create(soulManager.removeSoul(defaultSoulId))
                .assertNext(success -> assertFalse(success))
                .verifyComplete();
    }

    @Test
    @Order(11)
    @DisplayName("SOUL-006: 更新灵魂 - 成功")
    void testUpdateSoul_Success() {
        Soul soul = Soul.fromPreset(SoulPreset.CLARA);
        Map<String, Soul> souls = soulManager.getAllSouls().block();
        souls.put(soul.getSoulId(), soul);
        
        soul.getEssence().getOrigin().setCurrentMission("Updated mission");
        
        StepVerifier.create(soulManager.updateSoul(soul))
                .assertNext(success -> assertTrue(success, "更新应成功"))
                .verifyComplete();
    }

    @Test
    @Order(12)
    @DisplayName("SOUL-006: 更新灵魂 - 灵魂不存在")
    void testUpdateSoul_NotExists() {
        Soul soul = Soul.fromPreset(SoulPreset.CLARA);
        soul.getEssence().getOrigin().setCurrentMission("Updated mission");
        
        StepVerifier.create(soulManager.updateSoul(soul))
                .assertNext(success -> assertFalse(success, "更新应失败"))
                .verifyComplete();
    }

    @Test
    @Order(13)
    @DisplayName("SOUL-008: 添加记忆印记 - 成功")
    void testAddMemory_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.addMemory(soulId, "测试记忆", "测试影响", 0.8))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();

        StepVerifier.create(soulManager.getSoul(soulId))
                .assertNext(soul -> {
                    assertEquals(1, soul.getMemoryImprints().size());
                    assertEquals("测试记忆", soul.getMemoryImprints().get(0).getContent());
                })
                .verifyComplete();
    }

    @Test
    @Order(14)
    @DisplayName("SOUL-009: 添加行为模式 - 成功")
    void testAddPattern_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.addPattern(soulId, "测试模式", "测试触发", "测试响应"))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();

        StepVerifier.create(soulManager.getSoul(soulId))
                .assertNext(soul -> {
                    assertEquals(1, soul.getBehavioralPatterns().size());
                    assertEquals("测试模式", soul.getBehavioralPatterns().get(0).getName());
                })
                .verifyComplete();
    }

    @Test
    @Order(15)
    @DisplayName("SOUL-010: 设置情感状态 - 成功")
    void testSetEmotion_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.setEmotion(soulId, EmotionalState.EmotionalTone.NEUTRAL, 0.8))
                .assertNext(success -> assertTrue(success, "设置应成功"))
                .verifyComplete();

        StepVerifier.create(soulManager.getSoul(soulId))
                .assertNext(soul -> {
                    assertNotNull(soul.getEmotionalState(), "情感状态不应为空");
                    assertEquals(EmotionalState.EmotionalTone.NEUTRAL, soul.getEmotionalState().getPrimary(), "情感基调应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(16)
    @DisplayName("SOUL-010: 情感自适应 - 成功")
    void testAdaptEmotion_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.adaptEmotion(soulId, "紧急情况"))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();
    }

    @Test
    @Order(17)
    @DisplayName("SOUL-010: 获取系统提示 - 成功")
    void testGetSystemPrompt_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.getSystemPrompt(soulId))
                .assertNext(prompt -> {
                    assertNotNull(prompt);
                    assertTrue(prompt.contains("核心身份"));
                })
                .verifyComplete();
    }

    @Test
    @Order(18)
    @DisplayName("SOUL-010: 获取人格摘要 - 成功")
    void testGetPersonalitySummary_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.getPersonalitySummary(soulId))
                .assertNext(summary -> {
                    assertNotNull(summary);
                    assertTrue(summary.contains(TEST_SOUL_NAME));
                })
                .verifyComplete();
    }

    @Test
    @Order(19)
    @DisplayName("SOUL-010: 获取所有灵魂 - 成功")
    void testGetAllSouls_Success() {
        soulManager.createSoul("Test1", "Nature1", "Purpose1").block();
        soulManager.createSoul("Test2", "Nature2", "Purpose2").block();
        
        StepVerifier.create(soulManager.getAllSouls())
                .assertNext(souls -> assertTrue(souls.size() >= 2))
                .verifyComplete();
    }

    @Test
    @Order(20)
    @DisplayName("SOUL-010: 获取所有灵魂列表 - 成功")
    void testGetAllSoulsAsList_Success() {
        StepVerifier.create(soulManager.getAllSoulsAsList())
                .expectNextCount(soulManager.getAllSouls().block().size())
                .verifyComplete();
    }

    @Test
    @Order(21)
    @DisplayName("SOUL-010: 检查灵魂是否存在 - 存在")
    void testExists_Exists() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.exists(soulId))
                .assertNext(exists -> assertTrue(exists))
                .verifyComplete();
    }

    @Test
    @Order(22)
    @DisplayName("SOUL-010: 检查灵魂是否存在 - 不存在")
    void testExists_NotExists() {
        StepVerifier.create(soulManager.exists("non-existent"))
                .assertNext(exists -> assertFalse(exists))
                .verifyComplete();
    }

    @Test
    @Order(23)
    @DisplayName("SOUL-010: 获取默认灵魂 - 成功")
    void testGetDefaultSoul_Success() {
        StepVerifier.create(soulManager.getDefaultSoul())
                .assertNext(soul -> assertNotNull(soul))
                .verifyComplete();
    }

    @Test
    @Order(24)
    @DisplayName("SOUL-010: 获取可用预设列表 - 成功")
    void testGetAvailablePresets_Success() {
        StepVerifier.create(Mono.fromCallable(() -> soulManager.getAvailablePresets()))
                .assertNext(presets -> assertTrue(presets.size() > 0))
                .verifyComplete();
    }

    @Test
    @Order(25)
    @DisplayName("SOUL-010: 激活/停用灵魂 - 成功")
    void testActivateDeactivateSoul_Success() {
        String soulId = soulManager.createSoul(TEST_SOUL_NAME, TEST_NATURE, TEST_PURPOSE).block().getSoulId();
        
        StepVerifier.create(soulManager.activateSoul(soulId))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();

        StepVerifier.create(soulManager.deactivateSoul(soulId))
                .assertNext(success -> assertTrue(success))
                .verifyComplete();
    }

    @Test
    @Order(26)
    @DisplayName("SOUL-010: 获取活跃灵魂 - 成功")
    void testGetActiveSouls_Success() {
        StepVerifier.create(soulManager.getActiveSouls())
                .expectNextCount(soulManager.getActiveSoulCount())
                .verifyComplete();
    }

    @Test
    @Order(27)
    @DisplayName("SOUL-010: 获取灵魂数量 - 成功")
    void testGetSoulCount_Success() {
        StepVerifier.create(Mono.fromCallable(() -> soulManager.getSoulCount()))
                .assertNext(count -> assertTrue(count > 0))
                .verifyComplete();
    }

    @Test
    @Order(28)
    @DisplayName("SOUL-010: 获取活跃灵魂数量 - 成功")
    void testGetActiveSoulCount_Success() {
        StepVerifier.create(Mono.fromCallable(() -> soulManager.getActiveSoulCount()))
                .assertNext(count -> assertTrue(count >= 0))
                .verifyComplete();
    }
}
