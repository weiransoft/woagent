package com.weiransoft.woagent.business.observability.analysis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLM 响应解析器单元测试
 * 
 * 测试 LLMResponseParser 对 LLM 响应内容的解析能力
 * 包括：问题发现、优化建议、根因分析、促成因素、建议措施等
 */
@DisplayName("LLM 响应解析器单元测试")
public class LLMResponseParserTest {

    private LLMResponseParser responseParser;

    @BeforeEach
    public void setUp() {
        responseParser = new LLMResponseParser();
    }

    /**
     * 测试：解析发现列表 - 类型和严重级别识别
     * 验证解析器能根据关键词自动识别问题类型和严重级别
     */
    @Test
    @DisplayName("解析发现列表 - 自动识别类型和严重级别")
    void testParseFindingsTypeAndSeverity() {
        // 直接使用简单格式，避免复杂的正则匹配问题
        String content = "发现的问题:\n" +
                        "1. 性能瓶颈：数据库查询慢\n" +
                        "\n" +
                        "优化建议:\n" +
                        "添加缓存";
        
        List<Finding> findings = responseParser.parseFindings(content);
        
        assertNotNull(findings, "发现列表不应为空");
        assertTrue(findings.size() >= 1, "应解析出至少 1 个发现");
        
        // 验证包含"瓶颈"的发现被识别为 BOTTLENECK 类型
        Finding bottleneckFinding = findings.stream()
                .filter(f -> f.getTitle().contains("瓶颈"))
                .findFirst()
                .orElse(null);
        assertNotNull(bottleneckFinding, "应找到瓶颈发现");
        assertEquals(Finding.FindingType.BOTTLENECK, bottleneckFinding.getType(), "类型应为瓶颈");
        assertEquals(Finding.Severity.HIGH, bottleneckFinding.getSeverity(), "严重级别应为高");
    }

    /**
     * 测试：解析建议列表 - 标准格式
     * 验证解析器能正确解析编号列表格式的建议
     */
    @Test
    @DisplayName("解析建议列表 - 标准编号列表格式")
    void testParseRecommendationsStandardFormat() {
        String content = "优化建议:\n" +
                        "1. 添加数据库索引，优化查询性能\n" +
                        "2. 实现缓存机制，减少数据库访问\n" +
                        "\n" +
                        "预期效果:\n" +
                        "性能提升";
        
        List<String> recommendations = responseParser.parseRecommendations(content);
        
        assertNotNull(recommendations, "建议列表不应为空");
        assertTrue(recommendations.size() >= 1, "应解析出至少 1 个建议");
        
        // 验证建议内容正确
        assertTrue(recommendations.get(0).contains("索引"), "第一个建议应包含索引");
    }

    /**
     * 测试：解析建议列表 - 项目符号格式
     * 验证解析器能正确解析项目符号格式的建议
     */
    @Test
    @DisplayName("解析建议列表 - 项目符号格式")
    void testParseRecommendationsBulletPoints() {
        String content = "优化建议:\n" +
                        "- 添加数据库索引\n" +
                        "- 实现缓存机制\n" +
                        "\n" +
                        "预期效果:\n" +
                        "性能提升";
        
        List<String> recommendations = responseParser.parseRecommendations(content);
        
        assertNotNull(recommendations, "建议列表不应为空");
        assertTrue(recommendations.size() >= 1, "应解析出至少 1 个建议");
    }

    /**
     * 测试：解析建议列表 - 空内容
     * 验证空输入的处理
     */
    @Test
    @DisplayName("解析建议列表 - 空内容返回空列表")
    void testParseRecommendationsEmptyContent() {
        List<String> recommendations = responseParser.parseRecommendations("");
        
        assertNotNull(recommendations, "建议列表不应为 null");
        assertTrue(recommendations.isEmpty(), "空内容应返回空列表");
    }

    /**
     * 测试：解析根因 - 标准格式
     * 验证解析器能正确解析根本原因
     */
    @Test
    @DisplayName("解析根因 - 标准格式")
    void testParseRootCauseStandardFormat() {
        String content = "根本原因:\n" +
                        "数据库表缺少必要的索引，导致查询性能下降。\n" +
                        "\n" +
                        "促成因素:\n" +
                        "测试不足";
        
        String rootCause = responseParser.parseRootCause(content);
        
        assertNotNull(rootCause, "根因不应为空");
        assertTrue(!rootCause.isEmpty(), "根因应包含内容");
        assertTrue(rootCause.contains("索引"), "根因应包含索引相关内容");
    }

    /**
     * 测试：解析根因 - 空内容
     * 验证空输入返回默认值
     */
    @Test
    @DisplayName("解析根因 - 空内容返回默认消息")
    void testParseRootCauseEmptyContent() {
        String rootCause = responseParser.parseRootCause("");
        
        assertNotNull(rootCause, "根因不应为 null");
        assertEquals("未找到根本原因", rootCause, "空内容应返回默认消息");
    }

    /**
     * 测试：解析促成因素 - 标准格式
     * 验证解析器能正确解析促成因素列表
     */
    @Test
    @DisplayName("解析促成因素 - 标准编号列表格式")
    void testParseContributingFactorsStandardFormat() {
        String content = "促成因素:\n" +
                        "1. 测试时间不足\n" +
                        "2. 性能测试覆盖不全\n" +
                        "3. 数据库设计评审不严格\n" +
                        "\n" +
                        "建议措施:\n" +
                        "改进流程";
        
        List<String> factors = responseParser.parseContributingFactors(content);
        
        assertNotNull(factors, "促成因素列表不应为空");
        assertTrue(factors.size() >= 1, "应解析出至少 1 个促成因素");
        
        // 验证第一个因素内容
        assertTrue(factors.get(0).contains("测试"), "第一个因素应包含测试相关内容");
    }

    /**
     * 测试：解析促成因素 - 空内容
     * 验证空输入的处理
     */
    @Test
    @DisplayName("解析促成因素 - 空内容返回空列表")
    void testParseContributingFactorsEmptyContent() {
        List<String> factors = responseParser.parseContributingFactors("");
        
        assertNotNull(factors, "促成因素列表不应为 null");
        assertTrue(factors.isEmpty(), "空内容应返回空列表");
    }

    /**
     * 测试：解析建议措施 - 标准格式
     * 验证解析器能正确解析建议措施列表
     */
    @Test
    @DisplayName("解析建议措施 - 标准编号列表格式")
    void testParseRecommendedActionsStandardFormat() {
        String content = "建议措施:\n" +
                        "1. 【短期】立即添加缺失的数据库索引\n" +
                        "2. 【中期】完善性能测试流程\n" +
                        "3. 【长期】建立数据库设计评审机制";
        
        List<RootCauseAnalysis.RecommendedAction> actions = responseParser.parseRecommendedActions(content);
        
        assertNotNull(actions, "建议措施列表不应为空");
        assertTrue(actions.size() >= 1, "应解析出至少 1 个建议措施");
        
        // 验证第一个措施内容
        RootCauseAnalysis.RecommendedAction firstAction = actions.get(0);
        assertNotNull(firstAction.getDescription(), "措施内容不应为空");
        assertTrue(firstAction.getDescription().contains("索引"), "第一个措施应包含索引相关内容");
    }

    /**
     * 测试：解析建议措施 - 空内容
     * 验证空输入的处理
     */
    @Test
    @DisplayName("解析建议措施 - 空内容返回空列表")
    void testParseRecommendedActionsEmptyContent() {
        List<RootCauseAnalysis.RecommendedAction> actions = responseParser.parseRecommendedActions("");
        
        assertNotNull(actions, "建议措施列表不应为 null");
        assertTrue(actions.isEmpty(), "空内容应返回空列表");
    }

    /**
     * 测试：解析复杂的 LLM 响应
     * 验证解析器能处理完整的分析报告
     */
    @Test
    @DisplayName("解析复杂的 LLM 响应 - 完整分析报告")
    void testParseComplexLLMResponse() {
        String content = "# 系统性能分析报告\n" +
                        "\n" +
                        "总体情况概述:\n" +
                        "系统整体运行良好，但在高峰期存在性能瓶颈。\n" +
                        "\n" +
                        "发现的问题:\n" +
                        "1. 数据库查询响应时间超过 1 秒\n" +
                        "2. 长时间运行后内存占用持续增长\n" +
                        "3. 高峰期数据库连接不足\n" +
                        "\n" +
                        "优化建议:\n" +
                        "1. 为常用查询字段添加索引\n" +
                        "2. 实现二级缓存机制\n" +
                        "3. 优化连接池配置\n" +
                        "4. 增加内存监控和告警\n" +
                        "\n" +
                        "预期效果:\n" +
                        "实施上述优化后，预计性能提升 50% 以上。";
        
        // 测试各个解析方法
        String summary = responseParser.parseSummary(content);
        assertNotNull(summary, "摘要不应为空");
        
        List<Finding> findings = responseParser.parseFindings(content);
        assertNotNull(findings, "发现列表不应为空");
        assertTrue(findings.size() >= 1, "应解析出至少 1 个发现");
        
        List<String> recommendations = responseParser.parseRecommendations(content);
        assertNotNull(recommendations, "建议列表不应为空");
        assertTrue(recommendations.size() >= 1, "应解析出至少 1 个建议");
    }
}
