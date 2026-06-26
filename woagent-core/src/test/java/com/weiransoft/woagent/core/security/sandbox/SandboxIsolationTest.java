package com.weiransoft.woagent.core.security.sandbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 沙箱隔离测试
 * 验证各沙箱实现的隔离效果和安全性
 * 
 * 测试覆盖：
 * - NoopSandbox: 无隔离（开发环境默认）
 * - SandboxFactory: 沙箱创建和选择逻辑
 * - SandboxConfig: 配置管理
 * - SandboxResult: 结果构造
 * 
 * @author woagent
 */
@DisplayName("沙箱隔离测试")
class SandboxIsolationTest {

    private SandboxFactory sandboxFactory;

    @BeforeEach
    void setUp() {
        sandboxFactory = new SandboxFactory();
    }

    /**
     * 测试 NoopSandbox 命令执行
     * 验证基本命令执行并返回正确结果
     */
    @Test
    @DisplayName("NoopSandbox - 命令执行成功")
    void noopSandbox_executeCommand_shouldSucceed() {
        // 获取 NoopSandbox（开发环境默认）
        Sandbox sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);

        assertNotNull(sandbox, "NoopSandbox 不应为空");
        assertEquals(Sandbox.SandboxType.NOOP, sandbox.getType(), "沙箱类型应为 NOOP");

        // 执行简单命令（使用 List<String> 参数，Path 工作目录，Map 环境变量）
        Sandbox.SandboxResult result = sandbox.execute(
                List.of("echo", "hello"),
                Path.of("."),
                Map.of());

        assertNotNull(result, "执行结果不应为空");
        assertEquals(0, result.exitCode(), "退出码应为0");
        assertTrue(result.stdout().contains("hello"), "输出应包含 'hello'");
        assertTrue(result.success(), "执行应成功");
    }

    /**
     * 测试 NoopSandbox 临时目录创建
     * 验证 createTempDirectory 创建有效目录
     */
    @Test
    @DisplayName("NoopSandbox - 临时目录创建")
    void noopSandbox_createTempDirectory_shouldSucceed() {
        Sandbox sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);

        // 创建临时目录
        Path tempDir = sandbox.createTempDirectory();
        assertNotNull(tempDir, "临时目录不应为空");
        assertTrue(java.nio.file.Files.exists(tempDir), "临时目录应存在");

        // 清理临时目录
        sandbox.cleanupTempDirectory(tempDir);
        assertFalse(java.nio.file.Files.exists(tempDir), "临时目录应已被清理");
    }

    /**
     * 测试 SandboxFactory 创建指定类型沙箱
     * 验证 getSandbox(type) 方法返回正确的沙箱类型
     */
    @Test
    @DisplayName("SandboxFactory - 获取指定类型沙箱")
    void sandboxFactory_getSandbox_shouldReturnCorrectType() {
        // 测试 NOOP 类型
        Sandbox noopSandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);
        assertNotNull(noopSandbox, "NOOP 沙箱不应为空");
        assertEquals(Sandbox.SandboxType.NOOP, noopSandbox.getType(), "沙箱类型应匹配");

        // 测试默认沙箱（无参数）
        Sandbox defaultSandbox = sandboxFactory.getSandbox();
        assertNotNull(defaultSandbox, "默认沙箱不应为空");
        assertEquals(Sandbox.SandboxType.NOOP, defaultSandbox.getType(), "默认沙箱类型应为 NOOP");
    }

    /**
     * 测试 SandboxFactory 检测最佳沙箱类型
     * 验证 detectBestSandboxType 不抛出异常
     */
    @Test
    @DisplayName("SandboxFactory - 检测最佳沙箱类型")
    void sandboxFactory_detectBestType_shouldNotThrow() {
        // detectBestSandboxType 不应抛出异常
        assertDoesNotThrow(() -> {
            Sandbox.SandboxType bestType = sandboxFactory.detectBestSandboxType();
            // 在 macOS 环境中，通常会回退到 NOOP
            assertNotNull(bestType, "检测到的最佳沙箱类型不应为空");
        }, "检测最佳沙箱类型时不应抛出异常");
    }

    /**
     * 测试 SandboxFactory 默认类型设置
     */
    @Test
    @DisplayName("SandboxFactory - 设置和获取默认类型")
    void sandboxFactory_setAndGetDefaultType_shouldWork() {
        // 初始默认类型为 NOOP
        assertEquals(Sandbox.SandboxType.NOOP, sandboxFactory.getDefaultType(),
                "初始默认类型应为 NOOP");

        // 设置新的默认类型
        sandboxFactory.setDefaultType(Sandbox.SandboxType.DOCKER);
        assertEquals(Sandbox.SandboxType.DOCKER, sandboxFactory.getDefaultType(),
                "设置后的默认类型应为 DOCKER");

        // 恢复默认类型
        sandboxFactory.setDefaultType(Sandbox.SandboxType.NOOP);
    }

    /**
     * 测试 DockerSandbox 可用性检测
     * 在 macOS 上 Docker 可能不可用，但检测不应抛出异常
     */
    @Test
    @DisplayName("DockerSandbox - 可用性检测不抛异常")
    @DisabledOnOs(OS.WINDOWS)
    void dockerSandbox_isAvailable_shouldNotThrow() {
        Sandbox sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.DOCKER);

        // DockerSandbox.isAvailable() 不应抛出异常
        assertDoesNotThrow(() -> {
            boolean available = sandbox.isAvailable();
            // 在 macOS 上 Docker 可能不可用，但结果不应为空
            assertNotNull(available, "可用性结果不应为空");
        }, "检查 Docker 可用性时不应抛出异常");
    }

    /**
     * 测试 SandboxConfig 配置管理
     */
    @Test
    @DisplayName("Sandbox - 配置管理")
    void sandbox_configuration_shouldWork() {
        Sandbox sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);

        // 获取默认配置
        SandboxConfig config = sandbox.getConfig();
        assertNotNull(config, "默认配置不应为空");

        // 设置新配置
        SandboxConfig newConfig = SandboxConfig.strictConfig();
        assertDoesNotThrow(() -> sandbox.setConfig(newConfig), "设置配置时不应抛出异常");

        // 验证配置已更新
        SandboxConfig retrievedConfig = sandbox.getConfig();
        assertNotNull(retrievedConfig, "获取的配置不应为空");
        assertFalse(retrievedConfig.isNetworkAllowed(), "严格配置应禁止网络访问");
    }

    /**
     * 测试 SandboxResult 工厂方法
     */
    @Test
    @DisplayName("SandboxResult - 工厂方法创建正确")
    void sandboxResult_factoryMethods_shouldWork() {
        // 成功结果
        Sandbox.SandboxResult successResult = Sandbox.SandboxResult.success(
                "stdout", "stderr", 100L);
        assertEquals(0, successResult.exitCode(), "成功结果退出码应为0");
        assertTrue(successResult.success(), "成功结果 success 应为 true");
        assertEquals("stdout", successResult.stdout(), "stdout 应匹配");
        assertEquals("stderr", successResult.stderr(), "stderr 应匹配");
        assertEquals(100L, successResult.executionTimeMs(), "执行时间应匹配");

        // 失败结果
        Sandbox.SandboxResult failureResult = Sandbox.SandboxResult.failure(
                1, "stdout", "stderr", 200L);
        assertEquals(1, failureResult.exitCode(), "失败结果退出码应为1");
        assertFalse(failureResult.success(), "失败结果 success 应为 false");

        // 超时结果
        Sandbox.SandboxResult timeoutResult = Sandbox.SandboxResult.timeout(
                "stdout", "stderr", 300L);
        assertEquals(-1, timeoutResult.exitCode(), "超时结果退出码应为-1");
        assertTrue(timeoutResult.timedOut(), "超时结果 timedOut 应为 true");
        assertFalse(timeoutResult.success(), "超时结果 success 应为 false");
    }

    /**
     * 测试 NoopSandbox 多次执行命令
     * 验证连续执行多个命令的稳定性
     */
    @Test
    @DisplayName("Sandbox - 多次执行命令")
    void sandbox_multipleExecutions_shouldWork() {
        Sandbox sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);

        // 连续执行多个命令
        for (int i = 0; i < 5; i++) {
            Sandbox.SandboxResult result = sandbox.execute(
                    List.of("echo", "test-" + i),
                    Path.of("."),
                    Map.of());

            assertNotNull(result, "第 " + i + " 次执行结果不应为空");
            assertEquals(0, result.exitCode(), "第 " + i + " 次执行退出码应为0");
            assertTrue(result.stdout().contains("test-" + i),
                    "第 " + i + " 次执行输出应包含 test-" + i);
        }
    }
}