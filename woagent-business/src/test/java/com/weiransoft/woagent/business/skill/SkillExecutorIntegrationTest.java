package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 技能执行器集成测试
 * 
 * 测试策略：
 * 1. 正常场景：测试技能执行的基本流程
 * 2. 异常场景：测试错误处理和异常情况
 * 3. 步骤场景：测试多步骤执行
 * 4. 上下文场景：测试执行上下文管理
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock，使用 @TestConfiguration 提供的 Stub
 * - 测试覆盖所有关键路径
 */
@DisplayName("技能执行器集成测试")
public class SkillExecutorIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SkillRegistry skillRegistry;

    @Autowired
    private SkillExecutor skillExecutor;

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUpSkillExecutor() {
        // 注册测试技能
        registerTestSkills();
    }

    /**
     * 注册测试技能
     */
    private void registerTestSkills() {
        // 清理旧数据
        skillRegistry.clear();

        // 注册简单技能
        skillRegistry.register(createSimpleSkill("简单技能", "测试用简单技能")).block();
        
        // 注册多步骤技能
        skillRegistry.register(createMultiStepSkill("多步骤技能", "测试用多步骤技能")).block();
        
        // 注册带验证的技能
        skillRegistry.register(createValidatedSkill("验证技能", "测试用带验证的技能")).block();
    }

    @Nested
    @DisplayName("正常场景测试")
    class NormalScenarioTests {

        /**
         * 测试：执行简单技能
         * 验证技能执行的基本流程
         */
        @Test
        @DisplayName("执行简单技能 - 成功返回结果")
        void testExecuteSimpleSkill() {
            Map<String, Object> input = new HashMap<>();
            input.put("param1", "value1");

            Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能", input);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertNotNull(result, "执行结果不应为空");
                        assertTrue(result.isSuccess(), "执行应该成功");
                        assertNotNull(result.getExecutionId(), "执行 ID 不应为空");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：按名称执行技能
         */
        @Test
        @DisplayName("按名称执行技能 - 成功返回结果")
        void testExecuteByName() {
            Map<String, Object> input = new HashMap<>();

            Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能", input);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertNotNull(result, "执行结果不应为空");
                        assertTrue(result.isSuccess(), "执行应该成功");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：执行多步骤技能
         */
        @Test
        @DisplayName("执行多步骤技能 - 按顺序执行")
        void testExecuteMultiStepSkill() {
            Map<String, Object> input = new HashMap<>();
            input.put("step", "start");

            Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("多步骤技能", input);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertNotNull(result, "执行结果不应为空");
                        assertTrue(result.isSuccess(), "执行应该成功");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("异常场景测试")
    class ExceptionScenarioTests {

        /**
         * 测试：执行不存在的技能
         */
        @Test
        @DisplayName("执行不存在的技能 - 返回错误")
        void testExecuteNonExistentSkill() {
            Map<String, Object> input = new HashMap<>();

            Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("不存在的技能", input);

            StepVerifier.create(resultMono)
                    .expectErrorSatisfies(error -> {
                        assertTrue(error instanceof IllegalArgumentException, "应该是 IllegalArgumentException");
                        assertTrue(error.getMessage().contains("不存在"), "错误信息应包含'不存在'");
                    })
                    .verify();
        }

        /**
         * 测试：输入参数验证失败
         */
        @Test
        @DisplayName("输入参数验证失败 - 返回错误")
        void testInputValidationFailed() {
            Map<String, Object> input = new HashMap<>();
            // 缺少必需的参数

            Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能", input);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertFalse(result.isSuccess(), "执行应该失败");
                        assertNotNull(result.getError(), "错误信息不应为空");
                    })
                    .verifyComplete();
        }
    }

    // ========== 测试技能创建方法 ==========

    /**
     * 创建简单技能
     */
    private Skill createSimpleSkill(String name, String description) {
        Skill skill = new Skill(name, description);
        SkillParameter param = new SkillParameter("param1", "参数1", "string", false);
        skill.addInputParameter(param);
        return skill;
    }

    /**
     * 创建多步骤技能
     */
    private Skill createMultiStepSkill(String name, String description) {
        Skill skill = new Skill(name, description);
        
        SkillParameter param = new SkillParameter("step", "步骤", "string", true);
        skill.addInputParameter(param);
        
        // 添加步骤
        SkillStep step1 = SkillStep.toolCall("步骤1", "echo");
        skill.addStep(step1);
        
        SkillStep step2 = SkillStep.toolCall("步骤2", "echo");
        skill.addStep(step2);
        
        SkillStep step3 = SkillStep.toolCall("步骤3", "echo");
        skill.addStep(step3);
        
        return skill;
    }

    /**
     * 创建带验证的技能
     */
    private Skill createValidatedSkill(String name, String description) {
        Skill skill = new Skill(name, description);
        
        SkillParameter param = new SkillParameter("required_param", "必需参数", "string", true);
        skill.addInputParameter(param);
        
        return skill;
    }
}
