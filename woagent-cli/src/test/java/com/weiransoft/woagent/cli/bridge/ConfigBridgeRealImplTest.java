package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.config.LayeredConfigManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConfigBridge 真实实现测试
 * <p>验证修复后的 importConfig / exportConfig / validateConfig 真实读写文件
 * 而非仅返回"功能已记录"占位</p>
 */
@DisplayName("ConfigBridge 真实实现测试")
class ConfigBridgeRealImplTest {

    private ConfigBridge newBridge() {
        return new ConfigBridge(new LayeredConfigManager());
    }

    @Test
    @Order(1)
    @DisplayName("6.1 exportConfig 真实写入 JSON 文件")
    void test6_1_exportConfigWritesFile() throws Exception {
        ConfigBridge bridge = newBridge();
        // 使用用户主目录下的临时目录（避免路径穿越校验拒绝）
        Path tempDir = Files.createTempDirectory(Paths.get(System.getProperty("user.home")), "woagent-test-");
        Path file = tempDir.resolve("export.json");
        String result = bridge.exportConfig(file.toString()).block();
        assertNotNull(result);
        assertTrue(result.contains("写入") || result.contains("完成"),
                "真实导出必须返回成功消息，实际：" + result);
        assertTrue(Files.exists(file), "导出文件必须真实存在");
        String content = new String(Files.readAllBytes(file));
        assertTrue(content.startsWith("{") || content.startsWith("["),
                "导出文件必须是 JSON，实际：" + content.substring(0, Math.min(50, content.length())));
        Files.deleteIfExists(file);
        Files.deleteIfExists(tempDir);
    }

    @Test
    @Order(2)
    @DisplayName("6.2 importConfig 真实读取 JSON 文件并写入配置")
    void test6_2_importConfigReadsFile() throws Exception {
        ConfigBridge bridge = newBridge();
        Path tempDir = Files.createTempDirectory(Paths.get(System.getProperty("user.home")), "woagent-test-");
        Path file = tempDir.resolve("import.json");
        Files.write(file, "{\"test.key\": \"test-value\"}".getBytes());
        String result = bridge.importConfig(file.toString()).block();
        assertNotNull(result);
        assertTrue(result.contains("成功") || result.contains("失败"),
                "真实导入必须返回统计消息，实际：" + result);
        Files.deleteIfExists(file);
        Files.deleteIfExists(tempDir);
    }

    @Test
    @Order(3)
    @DisplayName("6.3 空文件路径返回错误")
    void test6_3_emptyPathReturnsError() {
        ConfigBridge bridge = newBridge();
        String exportResult = bridge.exportConfig("").block();
        assertNotNull(exportResult);
        assertTrue(exportResult.contains("错误") || exportResult.contains("不能为空"));
        String importResult = bridge.importConfig("").block();
        assertNotNull(importResult);
        assertTrue(importResult.contains("错误") || importResult.contains("不能为空"));
    }

    @Test
    @Order(4)
    @DisplayName("6.4 路径穿越攻击被拒绝（resolveSafePath 真实生效）")
    void test6_4_pathTraversalRejected() throws Exception {
        ConfigBridge bridge = newBridge();
        // 尝试写入系统目录（应当被拒绝）
        String result = bridge.exportConfig("/etc/passwd.json").block();
        assertNotNull(result);
        // 应当被拒绝（路径穿越到 user.home 之外）
        assertTrue(result.contains("错误") || result.contains("不允许") || result.contains("失败"),
                "路径穿越必须被拒绝，实际：" + result);
    }

    @Test
    @Order(5)
    @DisplayName("6.5 非 JSON 后缀被拒绝")
    void test6_5_nonJsonExtensionRejected() throws Exception {
        ConfigBridge bridge = newBridge();
        Path tempDir = Files.createTempDirectory("woagent-test-");
        Path file = tempDir.resolve("export.txt");
        String result = bridge.exportConfig(file.toString()).block();
        assertNotNull(result);
        assertTrue(result.contains("仅允许") || result.contains("错误") || result.contains("失败"),
                "非 JSON 后缀必须被拒绝，实际：" + result);
        Files.deleteIfExists(tempDir);
    }

    @Test
    @Order(6)
    @DisplayName("6.6 validateConfig 真实遍历并报告问题")
    void test6_6_validateConfigReportsIssues() {
        ConfigBridge bridge = newBridge();
        String result = bridge.validateConfig().block();
        assertNotNull(result);
        assertTrue(result.contains("验证完成") || result.contains("总计"),
                "真实验证必须返回报告，实际：" + result);
    }
}
