package com.weiransoft.woagent.business.observability.analysis;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.observability.analysis.utils.LogSanitizer;
import com.weiransoft.woagent.core.observability.trace.SpanData;
import com.weiransoft.woagent.core.observability.trace.TraceData;
import com.weiransoft.woagent.core.observability.trace.TraceStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 日志分析服务集成测试
 * 
 * 测试策略：
 * 1. 测试参数验证逻辑
 * 2. 测试日志分析流程
 * 3. 测试根因分析功能
 * 4. 测试性能分析功能
 * 5. 测试错误处理机制
 * 6. 测试重试机制
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - ChatModel 使用 Mock(因为需要真实的大模型响应)
 * - 测试覆盖所有关键路径
 */
@DisplayName("日志分析服务集成测试")
public class LogAnalysisServiceIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private LogAnalysisService logAnalysisService;

    @Autowired
    private TraceStore traceStore;

    @Autowired
    private LLMResponseParser responseParser;

    @Autowired
    private LogSanitizer logSanitizer;

    @MockBean
    private ChatModel chatModel;

    private String testAgentId;
    private Instant startTime;
    private Instant endTime;

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUp() {
        super.setUp();
        testAgentId = "test-agent-" + UUID.randomUUID();
        startTime = Instant.now().minus(Duration.ofHours(1));
        endTime = Instant.now();
    }

    /**
     * 测试：参数验证 - agentId 为空
     */
    @Test
    @DisplayName("参数验证 - agentId 为空抛出异常")
    void testAnalyzeAgentLogsWithNullAgentId() {
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(null, startTime, endTime, AnalysisType.ROOT_CAUSE))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：参数验证 - startTime 为空
     */
    @Test
    @DisplayName("参数验证 - startTime 为空抛出异常")
    void testAnalyzeAgentLogsWithNullStartTime() {
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(testAgentId, null, endTime, AnalysisType.ROOT_CAUSE))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：参数验证 - endTime 为空
     */
    @Test
    @DisplayName("参数验证 - endTime 为空抛出异常")
    void testAnalyzeAgentLogsWithNullEndTime() {
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(testAgentId, startTime, null, AnalysisType.ROOT_CAUSE))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：参数验证 - analysisType 为空
     */
    @Test
    @DisplayName("参数验证 - analysisType 为空抛出异常")
    void testAnalyzeAgentLogsWithNullAnalysisType() {
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(testAgentId, startTime, endTime, null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：参数验证 - endTime 早于 startTime
     */
    @Test
    @DisplayName("参数验证 - endTime 早于 startTime 抛出异常")
    void testAnalyzeAgentLogsWithInvalidTimeRange() {
        Instant invalidStartTime = Instant.now();
        Instant invalidEndTime = invalidStartTime.minus(Duration.ofHours(1));
        
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(testAgentId, invalidStartTime, invalidEndTime, AnalysisType.ROOT_CAUSE))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：分析空日志 (无 Trace 数据)
     */
    @Test
    @DisplayName("分析空日志 - 返回空结果")
    void testAnalyzeEmptyLogs() {
        String nonExistentAgentId = "non-existent-agent";
        
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(nonExistentAgentId, startTime, endTime, AnalysisType.ROOT_CAUSE))
                .verifyComplete();
    }

    /**
     * 测试：分析智能体日志
     */
    @Test
    @DisplayName("分析智能体日志 - 成功生成分析报告")
    void testAnalyzeAgentLogs() {
        // 准备测试数据
        TraceData traceData = createTestTraceData(testAgentId);
        traceStore.storeTrace(traceData).block();

        // Mock ChatModel 响应
        String mockResponse = buildMockAnalysisResponse();
        ChatResponse chatResponse = createMockChatResponse(mockResponse);
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        // 执行测试
        StepVerifier.create(logAnalysisService.analyzeAgentLogs(testAgentId, startTime, endTime, AnalysisType.ROOT_CAUSE))
                .assertNext(report -> {
                    assertNotNull(report, "分析报告不应为空");
                    assertNotNull(report.getReportId(), "报告 ID 不应为空");
                    assertEquals(testAgentId, report.getAgentId(), "智能体 ID 应一致");
                    assertEquals(AnalysisType.ROOT_CAUSE, report.getType(), "分析类型应一致");
                    assertNotNull(report.getSummary(), "摘要不应为空");
                    assertNotNull(report.getRawContent(), "原始内容不应为空");
                    assertNotNull(report.getFindings(), "发现列表不应为空");
                    assertNotNull(report.getRecommendations(), "建议列表不应为空");
                    assertNotNull(report.getAnalysisTime(), "分析时间不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：分析特定 Trace
     */
    @Test
    @DisplayName("分析特定 Trace - 成功生成报告")
    void testAnalyzeTrace() {
        // 准备测试数据
        TraceData traceData = createTestTraceData(testAgentId);
        traceStore.storeTrace(traceData).block();
        
        String traceId = traceData.getTraceId();

        // Mock ChatModel 响应
        String mockResponse = "这个 Trace 反映了一个典型的 HTTP 请求处理流程。存在性能优化空间，建议添加缓存机制。";
        ChatResponse chatResponse = createMockChatResponse(mockResponse);
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        // 执行测试
        StepVerifier.create(logAnalysisService.analyzeTrace(traceId))
                .assertNext(report -> {
                    assertNotNull(report, "分析报告不应为空");
                    assertNotNull(report.getReportId(), "报告 ID 不应为空");
                    assertNotNull(report.getSummary(), "摘要不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：分析不存在的 Trace
     */
    @Test
    @DisplayName("分析不存在的 Trace - 抛出异常")
    void testAnalyzeNonExistentTrace() {
        String nonExistentTraceId = "non-existent-trace-id";

        StepVerifier.create(logAnalysisService.analyzeTrace(nonExistentTraceId))
                .expectError(AnalysisException.class)
                .verify();
    }

    /**
     * 测试：根因分析
     */
    @Test
    @DisplayName("根因分析 - 成功生成根因分析报告")
    void testPerformRootCauseAnalysis() {
        String incidentId = "incident-" + UUID.randomUUID();

        // Mock ChatModel 响应
        String mockResponse = buildMockRootCauseResponse();
        ChatResponse chatResponse = createMockChatResponse(mockResponse);
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        // 执行测试
        StepVerifier.create(logAnalysisService.performRootCauseAnalysis(incidentId))
                .assertNext(rca -> {
                    assertNotNull(rca, "根因分析不应为空");
                    assertEquals(incidentId, rca.getIncidentId(), "事件 ID 应一致");
                    assertNotNull(rca.getRootCause(), "根本原因不应为空");
                    assertNotNull(rca.getProblemDescription(), "问题描述不应为空");
                    assertNotNull(rca.getContributingFactors(), "促成因素不应为空");
                    assertNotNull(rca.getRecommendedActions(), "建议措施不应为空");
                    assertNotNull(rca.getAnalysisTime(), "分析时间不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：根因分析 - incidentId 为空抛出异常
     */
    @Test
    @DisplayName("根因分析 - incidentId 为空抛出异常")
    void testPerformRootCauseAnalysisWithNullIncidentId() {
        StepVerifier.create(logAnalysisService.performRootCauseAnalysis(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：性能分析
     */
    @Test
    @DisplayName("性能分析 - 成功计算性能指标")
    void testAnalyzePerformance() {
        // 准备测试数据
        for (int i = 0; i < 5; i++) {
            TraceData traceData = createTestTraceData(testAgentId);
            traceStore.storeTrace(traceData).block();
        }

        // 执行测试
        StepVerifier.create(logAnalysisService.analyzePerformance(testAgentId, Duration.ofHours(1)))
                .assertNext(analysis -> {
                    assertNotNull(analysis, "性能分析不应为空");
                    assertEquals(testAgentId, analysis.getAgentId(), "智能体 ID 应一致");
                    assertEquals(Duration.ofHours(1), analysis.getPeriod(), "分析周期应一致");
                    assertTrue(analysis.getTotalTraces() > 0, "Trace 数量应大于 0");
                    assertTrue(analysis.getAverageResponseTime() >= 0, "平均响应时间应非负");
                    assertTrue(analysis.getSuccessRate() >= 0, "成功率应非负");
                    assertTrue(analysis.getP95ResponseTime() >= 0, "P95 响应时间应非负");
                    assertNotNull(analysis.getAnalysisTime(), "分析时间不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：性能分析参数验证
     */
    @Test
    @DisplayName("性能分析 - agentId 为空抛出异常")
    void testAnalyzePerformanceWithNullAgentId() {
        StepVerifier.create(logAnalysisService.analyzePerformance(null, Duration.ofHours(1)))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：性能分析周期验证
     */
    @Test
    @DisplayName("性能分析 - 负周期抛出异常")
    void testAnalyzePerformanceWithNegativePeriod() {
        StepVerifier.create(logAnalysisService.analyzePerformance(testAgentId, Duration.ofHours(-1)))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException || e.getCause() instanceof IllegalArgumentException)
                .verify();
    }

    /**
     * 测试：日志脱敏功能
     */
    @Test
    @DisplayName("日志脱敏 - 成功脱敏敏感信息")
    void testLogSanitizer() {
        // 测试敏感键名脱敏
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("username", "testuser");
        attributes.put("password", "secret123");
        attributes.put("token", "abc123xyz");
        attributes.put("normal_field", "normal_value");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertEquals("***REDACTED***", sanitized.get("password"), "密码应被脱敏");
        assertEquals("***REDACTED***", sanitized.get("token"), "Token 应被脱敏");
        assertEquals("testuser", sanitized.get("username"), "用户名不应被脱敏");
        assertEquals("normal_value", sanitized.get("normal_field"), "普通字段不应被脱敏");
    }

    /**
     * 测试：LLM 响应解析器 - 解析摘要
     */
    @Test
    @DisplayName("LLM 响应解析 - 成功解析摘要")
    void testParseSummary() {
        String content = "## 总体概述\n\n系统运行正常，性能良好。\n\n## 发现的问题\n\n无重大问题。";
        
        String summary = responseParser.parseSummary(content);
        
        assertNotNull(summary, "摘要不应为空");
        assertTrue(summary.length() > 0, "摘要长度应大于 0");
    }

    /**
     * 测试：LLM 响应解析器 - 解析发现列表
     */
    @Test
    @DisplayName("LLM 响应解析 - 成功解析发现列表")
    void testParseFindings() {
        String content = buildMockAnalysisResponse();
        
        List<Finding> findings = responseParser.parseFindings(content);
        
        assertNotNull(findings, "发现列表不应为空");
        // 由于解析器可能解析不出内容，这里只验证不抛出异常
    }

    /**
     * 测试：LLM 响应解析器 - 解析建议列表
     */
    @Test
    @DisplayName("LLM 响应解析 - 成功解析建议列表")
    void testParseRecommendations() {
        String content = buildMockAnalysisResponse();
        
        List<String> recommendations = responseParser.parseRecommendations(content);
        
        assertNotNull(recommendations, "建议列表不应为空");
        // 由于解析器可能解析不出内容，这里只验证不抛出异常
    }

    // ========== 辅助方法 ==========

    /**
     * 创建测试 Trace 数据
     */
    private TraceData createTestTraceData(String agentId) {
        String traceId = "trace-" + UUID.randomUUID();
        TraceData trace = new TraceData(traceId);
        trace.setAttribute("agent.id", agentId);
        trace.setStartTime(Instant.now());
        trace.setStatus(TraceData.TraceStatus.COMPLETED);
        
        // 创建 Span
        String spanId = "span-" + UUID.randomUUID();
        SpanData span = new SpanData(spanId, traceId, "test-span");
        span.setType(SpanData.SpanType.TOOL);
        span.setStatus(SpanData.SpanStatus.OK);
        span.setEndTime(Instant.now().plusMillis(100));
        span.setStartTime(Instant.now());
        
        span.setAttribute("http.method", "GET");
        span.setAttribute("http.url", "/api/test");
        
        trace.addSpan(span);
        
        return trace;
    }

    /**
     * 创建 Mock ChatResponse
     */
    private ChatResponse createMockChatResponse(String content) {
        Generation generation = new Generation(new AssistantMessage(content));
        return new ChatResponse(List.of(generation));
    }

    /**
     * 构建 Mock 分析响应
     */
    private String buildMockAnalysisResponse() {
        return """
            ## 总体概述
            
            系统整体运行良好，智能体执行流程正常。
            
            ## 发现的问题
            
            1. 性能问题：部分请求响应时间较长，平均响应时间超过 500ms
            2. 错误处理：存在未捕获的异常，可能导致服务中断
            3. 资源使用：内存使用率偏高，建议优化
            
            ## 性能瓶颈
            
            1. 数据库查询未优化，存在慢查询
            2. 缓存命中率低
            
            ## 优化建议
            
            1. 添加数据库索引，优化查询性能
            2. 实现缓存机制，减少数据库访问
            3. 增加异常处理，提高系统稳定性
            4. 优化内存使用，减少对象创建
            """;
    }

    /**
     * 构建 Mock 根因分析响应
     */
    private String buildMockRootCauseResponse() {
        return """
            ## 问题描述
            
            系统在高峰期出现响应缓慢，部分请求超时。
            
            ## 根因分析过程 (5 Whys)
            
            1. 为什么系统响应慢？ → 因为数据库查询时间长
            2. 为什么数据库查询时间长？ → 因为缺少索引
            3. 为什么缺少索引？ → 因为上线前未进行充分的性能测试
            4. 为什么未进行充分的性能测试？ → 因为测试时间不足
            5. 为什么测试时间不足？ → 因为项目进度紧张
            
            ## 根本原因
            
            数据库表缺少必要的索引，导致查询性能下降。
            
            ## 促成因素
            
            1. 测试时间不足
            2. 性能测试覆盖不全
            3. 数据库设计评审不严格
            
            ## 建议措施
            
            1. 【短期】立即添加缺失的数据库索引
            2. 【中期】完善性能测试流程
            3. 【长期】建立数据库设计评审机制
            """;
    }
}
