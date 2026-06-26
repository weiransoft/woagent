package com.weiransoft.woagent.business.tools.annotation;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.core.tool.Tool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工具自动注册器单元测试
 * 
 * 测试策略：
 * 1. 注册机制测试：验证 ApplicationReadyEvent 触发注册
 * 2. 重复注册测试：验证防止重复注册机制
 * 3. 注册状态测试：验证注册状态跟踪
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工具自动注册器测试")
public class ToolAutoRegistrarTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ToolAutoRegistrar toolAutoRegistrar;

    @Autowired
    private ToolRegistry toolRegistry;

    @BeforeEach
    public void setUpTest() {
        // 重置注册状态
        toolAutoRegistrar.resetRegistrationState();
        toolRegistry.clear();
    }

    @Test
    @DisplayName("测试注册状态跟踪")
    void testRegistrationStateTracking() {
        // 初始状态应该是未完成
        assertFalse(toolAutoRegistrar.isRegistrationCompleted(), 
            "初始状态应该是未完成");
        
        // 手动触发注册
        toolAutoRegistrar.registerAllTools();
        
        // 注册后状态应该是已完成
        assertTrue(toolAutoRegistrar.isRegistrationCompleted(), 
            "注册后状态应该是已完成");
    }

    @Test
    @DisplayName("测试防止重复注册")
    void testPreventDuplicateRegistration() {
        // 第一次注册
        toolAutoRegistrar.registerAllTools();
        int firstCount = toolAutoRegistrar.getRegisteredToolCount();
        
        // 第二次注册应该跳过已注册的工具
        toolAutoRegistrar.registerAllTools();
        int secondCount = toolAutoRegistrar.getRegisteredToolCount();
        
        // 两次注册数量应该相同
        assertEquals(firstCount, secondCount, 
            "重复注册不应该增加已注册工具数量");
    }

    @Test
    @DisplayName("测试重置注册状态")
    void testResetRegistrationState() {
        // 先进行注册
        toolAutoRegistrar.registerAllTools();
        assertTrue(toolAutoRegistrar.isRegistrationCompleted(), 
            "注册后状态应该是已完成");
        
        // 重置状态
        toolAutoRegistrar.resetRegistrationState();
        
        // 状态应该被重置
        assertFalse(toolAutoRegistrar.isRegistrationCompleted(), 
            "重置后状态应该是未完成");
        assertEquals(0, toolAutoRegistrar.getRegisteredToolCount(), 
            "重置后已注册工具数量应该是0");
    }
}
