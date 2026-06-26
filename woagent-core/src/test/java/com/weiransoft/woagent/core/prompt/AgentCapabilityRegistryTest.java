package com.weiransoft.woagent.core.prompt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentCapabilityRegistry 单元测试
 *
 * 测试能力注册中心的功能：
 * - 默认能力初始化
 * - 能力注册和注销
 * - 按任务类型查找能力
 * - 角色与能力的映射
 *
 * @author Test
 * @since 2026-03-29
 */
class AgentCapabilityRegistryTest {

    private AgentCapabilityRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new AgentCapabilityRegistry();
    }

    @Test
    @DisplayName("测试默认能力初始化")
    void testDefaultCapabilitiesInitialization() {
        // 验证默认能力已注册
        assertEquals(4, registry.getCapabilityCount(), "应有4个默认能力");

        // 验证 coder 能力存在
        AgentCapability coder = registry.getCapability("coder");
        assertNotNull(coder, "coder 能力应存在");
        assertEquals("软件开发工程师", coder.getName());
        assertTrue(coder.getApplicableTaskTypes().contains(TaskType.TECHNICAL));
        assertTrue(coder.getApplicableTaskTypes().contains(TaskType.COMPLEX));
    }

    @Test
    @DisplayName("测试注册新能力")
    void testRegisterCapability() {
        // 创建新能力
        AgentCapability customCapability = new TestCapability(
            "custom",
            "自定义能力",
            "测试用自定义能力",
            Set.of(TaskType.QUICK),
            List.of("自定义技能1"),
            8
        );

        // 注册
        boolean result = registry.registerCapability(customCapability);
        assertTrue(result, "注册应成功");

        // 验证
        assertEquals(5, registry.getCapabilityCount(), "应有5个能力");
        AgentCapability found = registry.getCapability("custom");
        assertNotNull(found, "自定义能力应可查询");
        assertEquals("自定义能力", found.getName());
    }

    @Test
    @DisplayName("测试注册空能力失败")
    void testRegisterNullCapability() {
        boolean result = registry.registerCapability(null);
        assertFalse(result, "注册空能力应失败");
        assertEquals(4, registry.getCapabilityCount(), "能力数量不应变化");
    }

    @Test
    @DisplayName("测试注销能力")
    void testUnregisterCapability() {
        // 注销现有能力
        boolean result = registry.unregisterCapability("coder");
        assertTrue(result, "注销应成功");

        // 验证
        assertEquals(3, registry.getCapabilityCount(), "应有3个能力");
        assertNull(registry.getCapability("coder"), "coder 能力应不存在");
    }

    @Test
    @DisplayName("测试按任务类型查找能力")
    void testFindCapabilitiesForTaskType() {
        // 查找适合 TECHNICAL 任务的能力
        List<AgentCapability> capabilities = registry.findCapabilitiesForTaskType(TaskType.TECHNICAL);

        assertNotNull(capabilities, "结果不应为空");
        assertFalse(capabilities.isEmpty(), "应找到至少一个能力");

        // coder 应该适合 TECHNICAL
        boolean found = capabilities.stream()
            .anyMatch(c -> c.getCapabilityId().equals("coder"));
        assertTrue(found, "coder 能力应适合 TECHNICAL 任务");
    }

    @Test
    @DisplayName("测试角色到能力的映射")
    void testRoleCapabilityMapping() {
        // 设置映射
        registry.mapRoleToCapability("developer", "coder");

        // 验证
        assertTrue(registry.isRoleMapped("developer"));
        AgentCapability capability = registry.getCapabilityByRole("developer");
        assertNotNull(capability, "应能找到映射的能力");
        assertEquals("coder", capability.getCapabilityId());
    }

    @Test
    @DisplayName("测试获取所有能力")
    void testGetAllCapabilities() {
        var all = registry.getAllCapabilities();
        assertNotNull(all, "结果不应为空");
        assertEquals(4, all.size(), "应返回所有4个默认能力");
    }

    @Test
    @DisplayName("测试能力优先级排序")
    void testCapabilityPriorityOrdering() {
        // 添加不同优先级的相同任务类型能力
        registry.registerCapability(new TestCapability(
            "highPriority",
            "高优先级",
            "测试",
            Set.of(TaskType.STANDARD),
            List.of("技能"),
            20
        ));

        List<AgentCapability> capabilities = registry.findCapabilitiesForTaskType(TaskType.STANDARD);
        assertFalse(capabilities.isEmpty(), "应找到能力");

        // 验证按优先级降序排列
        for (int i = 0; i < capabilities.size() - 1; i++) {
            assertTrue(
                capabilities.get(i).getPriority() >= capabilities.get(i + 1).getPriority(),
                "能力应按优先级降序排列"
            );
        }
    }

    /**
     * 测试用能力实现
     */
    private static class TestCapability implements AgentCapability {
        private final String capabilityId;
        private final String name;
        private final String description;
        private final Set<TaskType> applicableTaskTypes;
        private final List<String> coreSkills;
        private final int priority;

        TestCapability(String capabilityId, String name, String description,
                      Set<TaskType> applicableTaskTypes, List<String> coreSkills,
                      int priority) {
            this.capabilityId = capabilityId;
            this.name = name;
            this.description = description;
            this.applicableTaskTypes = applicableTaskTypes;
            this.coreSkills = coreSkills;
            this.priority = priority;
        }

        @Override
        public String getCapabilityId() { return capabilityId; }

        @Override
        public String getName() { return name; }

        @Override
        public String getDescription() { return description; }

        @Override
        public Set<TaskType> getApplicableTaskTypes() { return applicableTaskTypes; }

        @Override
        public List<String> getCoreSkills() { return coreSkills; }

        @Override
        public int getPriority() { return priority; }
    }
}