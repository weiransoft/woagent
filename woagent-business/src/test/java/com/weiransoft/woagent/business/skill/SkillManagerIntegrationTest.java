package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 技能管理核心测试
 * 
 * 测试策略：
 * 1. 技能注册测试
 * 2. 技能发现测试
 * 3. 技能执行测试
 * 4. 技能参数验证测试
 * 5. 技能生命周期测试
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("技能管理核心测试")
public class SkillManagerIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SkillRegistry skillRegistry;

    @Autowired
    private SkillExecutor skillExecutor;

    private static final String TEST_SKILL_NAME = "测试技能";
    private static final String TEST_SKILL_DESCRIPTION = "用于测试的技能";

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUp() {
        super.setUp();
        // 清理现有技能
        skillRegistry.clear();
    }

    /**
     * 测试：技能注册
     */
    @Test
    @DisplayName("技能注册 - 成功注册技能")
    void testRegisterSkill() {
        // 创建测试技能
        Skill skill = createTestSkill(TEST_SKILL_NAME, TEST_SKILL_DESCRIPTION);

        // 注册技能
        StepVerifier.create(skillRegistry.register(skill))
                .expectNext(true)
                .verifyComplete();

        // 验证技能已注册
        StepVerifier.create(skillRegistry.getSkillByName(TEST_SKILL_NAME))
                .assertNext(found -> {
                    assertEquals(TEST_SKILL_NAME, found.getName(), "技能应能通过名称找到");
                })
                .verifyComplete();
    }

    /**
     * 测试：技能发现
     */
    @Test
    @DisplayName("技能发现 - 成功获取技能列表")
    void testDiscoverSkills() {
        // 注册多个技能
        skillRegistry.register(createTestSkill("技能1", "测试技能1")).block();
        skillRegistry.register(createTestSkill("技能2", "测试技能2")).block();
        skillRegistry.register(createTestSkill("技能3", "测试技能3")).block();

        // 获取技能列表
        StepVerifier.create(skillRegistry.getAllSkills())
                .recordWith(ArrayList::new)
                .thenConsumeWhile(skill -> true)
                .consumeRecordedWith(skills -> {
                    assertTrue(skills.size() >= 3, "应返回至少 3 个技能");
                })
                .verifyComplete();
    }

    /**
     * 测试：技能执行
     */
    @Test
    @DisplayName("技能执行 - 成功执行技能")
    void testExecuteSkill() {
        // 注册测试技能
        Skill skill = createTestSkill(TEST_SKILL_NAME, TEST_SKILL_DESCRIPTION);
        skillRegistry.register(skill).block();

        // 执行技能
        StepVerifier.create(skillExecutor.executeByName(TEST_SKILL_NAME, null))
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "执行应该成功");
                })
                .verifyComplete();
    }

    /**
     * 测试：技能参数验证
     */
    @Test
    @DisplayName("技能参数验证 - 验证必需参数")
    void testSkillParameterValidation() {
        // 创建带必需参数的技能
        Skill skill = new Skill("验证技能", "带参数验证的技能");
        SkillParameter param = new SkillParameter("required_param", "必需参数", "string", true);
        skill.addInputParameter(param);
        skillRegistry.register(skill).block();

        // 不提供必需参数执行技能
        StepVerifier.create(skillExecutor.executeByName("验证技能", null))
                .assertNext(result -> {
                    assertFalse(result.isSuccess(), "执行应该失败");
                    assertNotNull(result.getError(), "错误信息不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：技能删除
     */
    @Test
    @DisplayName("技能删除 - 成功删除技能")
    void testRemoveSkill() {
        // 注册测试技能
        Skill skill = createTestSkill(TEST_SKILL_NAME, TEST_SKILL_DESCRIPTION);
        skillRegistry.register(skill).block();

        // 验证技能已注册
        Skill registeredSkill = skillRegistry.getSkillByName(TEST_SKILL_NAME).block();
        assertNotNull(registeredSkill, "技能应存在");

        // 删除技能
        StepVerifier.create(skillRegistry.unregister(registeredSkill.getSkillId()))
                .expectNext(true)
                .verifyComplete();

        // 验证技能已删除
        StepVerifier.create(skillRegistry.getSkillByName(TEST_SKILL_NAME))
                .verifyComplete();
    }

    /**
     * 测试：技能更新
     */
    @Test
    @DisplayName("技能更新 - 成功更新技能信息")
    void testUpdateSkill() {
        // 注册测试技能
        Skill skill = createTestSkill(TEST_SKILL_NAME, TEST_SKILL_DESCRIPTION);
        skillRegistry.register(skill).block();

        // 先获取技能ID
        Skill registeredSkill = skillRegistry.getSkillByName(TEST_SKILL_NAME).block();
        assertNotNull(registeredSkill, "技能应存在");

        // 先删除旧技能
        skillRegistry.unregister(registeredSkill.getSkillId()).block();

        // 注册更新后的技能
        Skill updatedSkill = new Skill(TEST_SKILL_NAME, "更新后的技能描述");
        StepVerifier.create(skillRegistry.register(updatedSkill))
                .expectNext(true)
                .verifyComplete();

        // 验证技能已更新
        StepVerifier.create(skillRegistry.getSkillByName(TEST_SKILL_NAME))
                .assertNext(found -> {
                    assertEquals("更新后的技能描述", found.getDescription(), "技能描述应已更新");
                })
                .verifyComplete();
    }

    /**
     * 测试：技能清理
     */
    @Test
    @DisplayName("技能清理 - 成功清空所有技能")
    void testClearSkills() {
        // 注册多个技能
        skillRegistry.register(createTestSkill("技能1", "测试技能1")).block();
        skillRegistry.register(createTestSkill("技能2", "测试技能2")).block();

        // 验证技能存在
        StepVerifier.create(skillRegistry.getAllSkills())
                .recordWith(ArrayList::new)
                .thenConsumeWhile(skill -> true)
                .consumeRecordedWith(skills -> {
                    assertTrue(skills.size() >= 2, "应返回至少 2 个技能");
                })
                .verifyComplete();

        // 清空技能
        skillRegistry.clear();

        // 验证技能已清空
        StepVerifier.create(skillRegistry.getAllSkills())
                .recordWith(ArrayList::new)
                .thenConsumeWhile(skill -> true)
                .consumeRecordedWith(skills -> {
                    assertEquals(0, skills.size(), "技能列表应为空");
                })
                .verifyComplete();
    }

    // ========== 辅助方法 ==========

    /**
     * 创建测试技能
     * 
     * @param name 技能名称
     * @param description 技能描述
     * @return 技能实例
     */
    private Skill createTestSkill(String name, String description) {
        Skill skill = new Skill(name, description);
        
        // 添加可选参数
        SkillParameter param = new SkillParameter("test_param", "测试参数", "string", false);
        skill.addInputParameter(param);
        
        // 添加简单步骤
        SkillStep step = SkillStep.toolCall("测试步骤", "echo");
        skill.addStep(step);
        
        return skill;
    }
}
