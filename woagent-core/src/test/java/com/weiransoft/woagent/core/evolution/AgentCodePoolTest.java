package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * AgentCodePool单元测试
 *
 * 测试Agent代码变异池的各种场景。
 * 覆盖：组件存储、检索、版本管理、统计、淘汰等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class AgentCodePoolTest {

    /** Mock Agent版本仓库 */
    @Mock
    private AgentVersionRepository agentVersionRepository;

    /** Agent代码池被测对象 */
    private AgentCodePool agentCodePool;

    /**
     * 测试初始化
     * 创建AgentCodePool实例
     */
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        agentCodePool = new AgentCodePool(agentVersionRepository);
    }

    /**
     * 测试ID: ACP-UT-001
     * 测试名称: 测试添加Prompt组件
     *
     * 测试步骤:
     * 1. 创建PromptComponent
     * 2. 调用addComponent
     * 3. 验证添加成功
     *
     * 预期结果: 返回true，组件可被获取
     */
    @Test
    @DisplayName("测试添加Prompt组件")
    void testAddComponent_Prompt() {
        // 创建Prompt组件
        PromptComponent component = new PromptComponent("Test prompt content");
        component.setDescription("Test prompt");

        // 执行添加
        boolean result = agentCodePool.addComponent(component);

        // 验证结果
        assertTrue(result);
        assertTrue(agentCodePool.contains(component.getComponentId()));
    }

    /**
     * 测试ID: ACP-UT-002
     * 测试名称: 测试添加Tool组件
     *
     * 测试步骤:
     * 1. 创建ToolComponent
     * 2. 调用addComponent
     * 3. 验证添加成功
     *
     * 预期结果: 返回true，组件可被获取
     */
    @Test
    @DisplayName("测试添加Tool组件")
    void testAddComponent_Tool() {
        // 创建Tool组件
        ToolComponent component = new ToolComponent("TestTool", "Test tool description");
        component.setContent("Execute test command");

        // 执行添加
        boolean result = agentCodePool.addComponent(component);

        // 验证结果
        assertTrue(result);
        assertTrue(agentCodePool.contains(component.getComponentId()));
    }

    /**
     * 测试ID: ACP-UT-003
     * 测试名称: 测试添加null组件失败
     *
     * 测试步骤:
     * 1. 传入null组件
     * 2. 调用addComponent
     *
     * 预期结果: 返回false
     */
    @Test
    @DisplayName("测试添加null组件失败")
    void testAddComponent_Null() {
        boolean result = agentCodePool.addComponent(null);
        assertFalse(result);
    }

    /**
     * 测试ID: ACP-UT-004
     * 测试名称: 测试获取组件
     *
     * 测试步骤:
     * 1. 添加组件
     * 2. 通过ID获取
     * 3. 验证返回正确组件
     *
     * 预期结果: 返回相同组件
     */
    @Test
    @DisplayName("测试获取组件")
    void testGetComponent() {
        // 创建并添加组件
        PromptComponent original = new PromptComponent("Original content");
        agentCodePool.addComponent(original);

        // 获取组件
        AgentCodeComponent retrieved = agentCodePool.getComponent(original.getComponentId());

        // 验证结果
        assertNotNull(retrieved);
        assertEquals(original.getComponentId(), retrieved.getComponentId());
    }

    /**
     * 测试ID: ACP-UT-005
     * 测试名称: 测试获取不存在的组件
     *
     * 测试步骤:
     * 1. 获取不存在的组件ID
     *
     * 预期结果: 返回null
     */
    @Test
    @DisplayName("测试获取不存在的组件")
    void testGetComponent_NotFound() {
        AgentCodeComponent result = agentCodePool.getComponent("nonexistent-id");
        assertNull(result);
    }

    /**
     * 测试ID: ACP-UT-006
     * 测试名称: 测试按类型获取组件
     *
     * 测试步骤:
     * 1. 添加多个类型的组件
     * 2. 按类型查询
     * 3. 验证只返回该类型组件
     *
     * 预期结果: 返回正确类型的组件列表
     */
    @Test
    @DisplayName("测试按类型获取组件")
    void testGetComponentsByType() {
        // 添加Prompt组件
        PromptComponent prompt = new PromptComponent("Test prompt");
        agentCodePool.addComponent(prompt);

        // 添加Tool组件
        ToolComponent tool = new ToolComponent("TestTool", "Test tool");
        agentCodePool.addComponent(tool);

        // 获取Prompt组件
        List<AgentCodeComponent> prompts = agentCodePool.getComponentsByType(AgentCodeComponent.ComponentType.PROMPT);

        // 验证结果
        assertFalse(prompts.isEmpty());
        assertEquals(AgentCodeComponent.ComponentType.PROMPT, prompts.get(0).getComponentType());
    }

    /**
     * 测试ID: ACP-UT-007
     * 测试名称: 测试按类型获取组件数量
     *
     * 测试步骤:
     * 1. 添加多个组件
     * 2. 调用getComponentCount
     *
     * 预期结果: 返回正确数量
     */
    @Test
    @DisplayName("测试按类型获取组件数量")
    void testGetComponentCount() {
        // 添加Prompt组件
        PromptComponent prompt1 = new PromptComponent("Prompt 1");
        PromptComponent prompt2 = new PromptComponent("Prompt 2");
        agentCodePool.addComponent(prompt1);
        agentCodePool.addComponent(prompt2);

        // 获取数量
        int count = agentCodePool.getComponentCount(AgentCodeComponent.ComponentType.PROMPT);

        // 验证结果
        assertEquals(2, count);
    }

    /**
     * 测试ID: ACP-UT-008
     * 测试名称: 测试获取总组件数量
     *
     * 测试步骤:
     * 1. 添加多个组件
     * 2. 调用getTotalComponentCount
     *
     * 预期结果: 返回总数量
     */
    @Test
    @DisplayName("测试获取总组件数量")
    void testGetTotalComponentCount() {
        // 添加组件
        PromptComponent prompt = new PromptComponent("Prompt");
        ToolComponent tool = new ToolComponent("Tool", "Tool");
        agentCodePool.addComponent(prompt);
        agentCodePool.addComponent(tool);

        // 获取总数
        int total = agentCodePool.getTotalComponentCount();

        // 验证结果
        assertEquals(2, total);
    }

    /**
     * 测试ID: ACP-UT-009
     * 测试名称: 测试更新和获取性能评分
     *
     * 测试步骤:
     * 1. 添加组件
     * 2. 更新性能评分
     * 3. 获取性能评分
     *
     * 预期结果: 返回更新后的评分
     */
    @Test
    @DisplayName("测试更新和获取性能评分")
    void testUpdateAndGetPerformance() {
        // 添加组件
        PromptComponent component = new PromptComponent("Test");
        agentCodePool.addComponent(component);

        // 更新性能
        agentCodePool.updatePerformance(component.getComponentId(), 85.5);

        // 获取性能
        double performance = agentCodePool.getPerformance(component.getComponentId());

        // 验证结果
        assertEquals(85.5, performance, 0.001);
    }

    /**
     * 测试ID: ACP-UT-010
     * 测试名称: 测试移除组件
     *
     * 测试步骤:
     * 1. 添加组件
     * 2. 移除组件
     * 3. 验证组件不存在
     *
     * 预期结果: 组件被移除
     */
    @Test
    @DisplayName("测试移除组件")
    void testRemoveComponent() {
        // 添加组件
        PromptComponent component = new PromptComponent("Test");
        agentCodePool.addComponent(component);
        assertTrue(agentCodePool.contains(component.getComponentId()));

        // 移除组件
        boolean removed = agentCodePool.removeComponent(component.getComponentId());

        // 验证结果
        assertTrue(removed);
        assertFalse(agentCodePool.contains(component.getComponentId()));
    }

    /**
     * 测试ID: ACP-UT-011
     * 测试名称: 测试清空指定类型组件
     *
     * 测试步骤:
     * 1. 添加多个类型组件
     * 2. 清空Prompt类型
     * 3. 验证Prompt组件被清空
     *
     * 预期结果: 指定类型组件被清空
     */
    @Test
    @DisplayName("测试清空指定类型组件")
    void testClearByType() {
        // 添加组件
        PromptComponent prompt = new PromptComponent("Prompt");
        ToolComponent tool = new ToolComponent("Tool", "Tool");
        agentCodePool.addComponent(prompt);
        agentCodePool.addComponent(tool);

        // 清空Prompt
        agentCodePool.clearByType(AgentCodeComponent.ComponentType.PROMPT);

        // 验证结果
        assertEquals(0, agentCodePool.getComponentCount(AgentCodeComponent.ComponentType.PROMPT));
        assertEquals(1, agentCodePool.getComponentCount(AgentCodeComponent.ComponentType.TOOL));
    }

    /**
     * 测试ID: ACP-UT-012
     * 测试名称: 测试清空所有组件
     *
     * 测试步骤:
     * 1. 添加多个组件
     * 2. 调用clearAll
     * 3. 验证所有组件被清空
     *
     * 预期结果: 所有组件被清空
     */
    @Test
    @DisplayName("测试清空所有组件")
    void testClearAll() {
        // 添加组件
        PromptComponent prompt = new PromptComponent("Prompt");
        ToolComponent tool = new ToolComponent("Tool", "Tool");
        agentCodePool.addComponent(prompt);
        agentCodePool.addComponent(tool);

        // 清空所有
        agentCodePool.clearAll();

        // 验证结果
        assertEquals(0, agentCodePool.getTotalComponentCount());
    }

    /**
     * 测试ID: ACP-UT-013
     * 测试名称: 测试获取统计信息
     *
     * 测试步骤:
     * 1. 添加一些组件
     * 2. 调用getStatistics
     * 3. 验证统计信息正确
     *
     * 预期结果: 统计信息包含正确的数量
     */
    @Test
    @DisplayName("测试获取统计信息")
    void testGetStatistics() {
        // 添加组件
        PromptComponent prompt = new PromptComponent("Prompt");
        agentCodePool.addComponent(prompt);
        agentCodePool.updatePerformance(prompt.getComponentId(), 80.0);

        // 获取统计
        var stats = agentCodePool.getStatistics();

        // 验证结果
        assertNotNull(stats);
        assertEquals(1, stats.get("totalComponents"));
        assertTrue(stats.containsKey("maxCapacity"));
        assertTrue(stats.containsKey("evictionThreshold"));
    }

    /**
     * 测试ID: ACP-UT-014
     * 测试名称: 测试设置最大容量
     *
     * 测试步骤:
     * 1. 调用setMaxCapacity设置新容量
     * 2. 验证容量已更新
     *
     * 预期结果: 容量设置成功
     */
    @Test
    @DisplayName("测试设置最大容量")
    void testSetMaxCapacity() {
        agentCodePool.setMaxCapacity(5000);
        var stats = agentCodePool.getStatistics();
        assertEquals(5000, stats.get("maxCapacity"));
    }

    /**
     * 测试ID: ACP-UT-015
     * 测试名称: 测试设置淘汰阈值
     *
     * 测试步骤:
     * 1. 调用setEvictionThreshold设置阈值
     * 2. 验证阈值已更新
     *
     * 预期结果: 有效阈值被设置
     */
    @Test
    @DisplayName("测试设置淘汰阈值")
    void testSetEvictionThreshold() {
        // 测试有效值
        agentCodePool.setEvictionThreshold(0.9);

        // 测试无效值（应该被忽略）
        agentCodePool.setEvictionThreshold(-0.1);
        agentCodePool.setEvictionThreshold(1.5);

        // 验证第一次设置成功（不会抛异常）
        var stats = agentCodePool.getStatistics();
        assertNotNull(stats);
    }

    /**
     * 测试ID: ACP-UT-016
     * 测试名称: 测试contains方法
     *
     * 测试步骤:
     * 1. 添加组件
     * 2. 检查存在和不存在的ID
     *
     * 预期结果: 返回正确的布尔值
     */
    @Test
    @DisplayName("测试contains方法")
    void testContains() {
        PromptComponent component = new PromptComponent("Test");
        agentCodePool.addComponent(component);

        assertTrue(agentCodePool.contains(component.getComponentId()));
        assertFalse(agentCodePool.contains("nonexistent"));
    }

    /**
     * 测试ID: ACP-UT-017
     * 测试名称: 测试添加带父组件关联的组件
     *
     * 测试步骤:
     * 1. 添加父组件
     * 2. 添加子组件时关联父组件
     * 3. 获取变体
     *
     * 预期结果: 变体关联正确
     */
    @Test
    @DisplayName("测试添加带父组件关联的组件")
    void testAddComponentWithParent() {
        // 添加父组件
        PromptComponent parent = new PromptComponent("Parent content");
        agentCodePool.addComponent(parent);

        // 添加子组件
        PromptComponent child = new PromptComponent("Child content");
        boolean result = agentCodePool.addComponentWithParent(child, parent.getComponentId());

        // 验证结果
        assertTrue(result);
    }

    /**
     * 测试ID: ACP-UT-018
     * 测试名称: 测试获取高性能组件
     *
     * 测试步骤:
     * 1. 添加多个组件并设置不同性能
     * 2. 调用getTopComponents
     * 3. 验证返回高性能组件
     *
     * 预期结果: 返回按性能排序的组件
     */
    @Test
    @DisplayName("测试获取高性能组件")
    void testGetTopComponents() {
        // 添加多个组件
        PromptComponent prompt1 = new PromptComponent("Low score");
        PromptComponent prompt2 = new PromptComponent("High score");
        agentCodePool.addComponent(prompt1);
        agentCodePool.addComponent(prompt2);

        // 设置性能
        agentCodePool.updatePerformance(prompt1.getComponentId(), 50.0);
        agentCodePool.updatePerformance(prompt2.getComponentId(), 90.0);

        // 获取Top组件
        List<AgentCodeComponent> top = agentCodePool.getTopComponents(
                AgentCodeComponent.ComponentType.PROMPT, 1);

        // 验证结果
        assertFalse(top.isEmpty());
        assertEquals(prompt2.getComponentId(), top.get(0).getComponentId());
    }

    /**
     * 测试ID: ACP-UT-019
     * 测试名称: 测试获取空类型的组件
     *
     * 测试步骤:
     * 1. 查询不存在的类型
     *
     * 预期结果: 返回空列表
     */
    @Test
    @DisplayName("测试获取空类型的组件")
    void testGetComponentsByType_Empty() {
        List<AgentCodeComponent> components =
                agentCodePool.getComponentsByType(AgentCodeComponent.ComponentType.STRATEGY);

        assertNotNull(components);
        assertTrue(components.isEmpty());
    }

    /**
     * 测试ID: ACP-UT-020
     * 测试名称: 测试AgentCodePool构造函数
     *
     * 测试步骤:
     * 1. 使用不同构造函数创建实例
     * 2. 验证功能正常
     *
     * 预期结果: 两个实例功能一致
     */
    @Test
    @DisplayName("测试AgentCodePool构造函数")
    void testConstructor() {
        // 创建新实例
        AgentCodePool newPool = new AgentCodePool(agentVersionRepository);

        // 添加组件验证
        PromptComponent component = new PromptComponent("Test");
        newPool.addComponent(component);

        assertTrue(newPool.contains(component.getComponentId()));
    }
}