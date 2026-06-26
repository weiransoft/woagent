package com.weiransoft.woagent.core.security.policy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PolicyEngine.Policy Setter 真实性测试
 * <p>验证修复后的 setResourcePattern / setSubjectPattern / setPriority / setEnabled
 * 会真实修改字段并刷新 updatedAt，addCondition 同样生效</p>
 */
@DisplayName("PolicyEngine.Policy Setter 真实性测试")
class PolicySetterTest {

    @Test
    @Order(1)
    @DisplayName("3.1 setResourcePattern 真实修改字段")
    void test3_1_setResourcePatternModifiesField() {
        PolicyEngine.Policy policy = newPolicy();
        Instant beforeUpdatedAt = policy.getUpdatedAt();
        // 加 1ms 防止时序问题
        sleep(2);
        policy.setResourcePattern(".*\\.secret$");
        assertEquals(".*\\.secret$", policy.getResourcePattern(),
                "setResourcePattern 必须真实修改字段");
        assertTrue(policy.getUpdatedAt().isAfter(beforeUpdatedAt),
                "updatedAt 必须刷新");
    }

    @Test
    @Order(2)
    @DisplayName("3.2 setSubjectPattern 真实修改字段")
    void test3_2_setSubjectPatternModifiesField() {
        PolicyEngine.Policy policy = newPolicy();
        policy.setSubjectPattern("^admin$");
        assertEquals("^admin$", policy.getSubjectPattern());
    }

    @Test
    @Order(3)
    @DisplayName("3.3 setPriority 真实修改字段")
    void test3_3_setPriorityModifiesField() {
        PolicyEngine.Policy policy = newPolicy();
        assertEquals(100, policy.getPriority(), "默认优先级应为 100");
        policy.setPriority(999);
        assertEquals(999, policy.getPriority());
    }

    @Test
    @Order(4)
    @DisplayName("3.4 setEnabled 真实修改字段")
    void test3_4_setEnabledModifiesField() {
        PolicyEngine.Policy policy = newPolicy();
        assertTrue(policy.isEnabled(), "默认应启用");
        policy.setEnabled(false);
        assertFalse(policy.isEnabled(), "setEnabled(false) 必须生效");
    }

    @Test
    @Order(5)
    @DisplayName("3.5 addCondition 真实写入条件")
    void test3_5_addConditionModifiesMap() {
        PolicyEngine.Policy policy = newPolicy();
        policy.addCondition("ip", "10.0.0.1");
        assertEquals("10.0.0.1", policy.getConditions().get("ip"));
    }

    @Test
    @Order(6)
    @DisplayName("3.6 setResourcePattern(null) 回退到默认 '.*'")
    void test3_6_nullResourcePatternFallsBack() {
        PolicyEngine.Policy policy = newPolicy();
        policy.setResourcePattern(null);
        assertEquals(".*", policy.getResourcePattern());
    }

    @Test
    @Order(7)
    @DisplayName("3.7 Setter 链式调用（Builder 模式）")
    void test3_7_fluentChaining() {
        PolicyEngine.Policy policy = newPolicy()
                .setResourcePattern(".*\\.txt$")
                .setSubjectPattern("^alice$")
                .setPriority(50)
                .setEnabled(false)
                .addCondition("env", "prod");
        assertEquals(".*\\.txt$", policy.getResourcePattern());
        assertEquals("^alice$", policy.getSubjectPattern());
        assertEquals(50, policy.getPriority());
        assertFalse(policy.isEnabled());
        assertEquals("prod", policy.getConditions().get("env"));
    }

    @Test
    @Order(8)
    @DisplayName("3.8 policyId 创建后不变（不可变字段）")
    void test3_8_policyIdImmutable() {
        PolicyEngine.Policy policy = newPolicy();
        String id = policy.getPolicyId();
        policy.setPriority(1);
        assertEquals(id, policy.getPolicyId(), "policyId 不可变");
    }

    private PolicyEngine.Policy newPolicy() {
        return new PolicyEngine.Policy("test", "desc",
                PolicyEngine.PolicyType.ACCESS_CONTROL, PolicyEngine.PolicyAction.DENY);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
