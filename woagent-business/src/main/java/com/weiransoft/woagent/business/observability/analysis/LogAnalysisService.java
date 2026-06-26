package com.weiransoft.woagent.business.observability.analysis;

import com.weiransoft.woagent.business.observability.analysis.utils.LogSanitizer;
import com.weiransoft.woagent.core.observability.trace.TraceData;
import com.weiransoft.woagent.core.observability.trace.TraceQuery;
import com.weiransoft.woagent.core.observability.trace.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 日志分析服务
 * 负责调用大模型分析智能体执行日志，生成分析报告
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Service
public class LogAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(LogAnalysisService.class);

    private final TraceStore traceStore;
    private final ChatModel chatModel;
    private final LLMResponseParser responseParser;
    private final LogSanitizer logSanitizer;

    /**
     * 构造方法
     * 
     * @param traceStore 跟踪数据存储
     * @param chatModel 聊天模型
     * @param responseParser LLM 响应解析器
     * @param logSanitizer 日志脱敏工具
     */
    public LogAnalysisService(
            TraceStore traceStore, 
            ChatModel chatModel,
            LLMResponseParser responseParser,
            LogSanitizer logSanitizer) {
        this.traceStore = traceStore;
        this.chatModel = chatModel;
        this.responseParser = responseParser;
        this.logSanitizer = logSanitizer;
        log.info("日志分析服务初始化完成");
    }

    /**
     * 分析智能体执行日志
     * 
     * @param agentId 智能体 ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param analysisType 分析类型
     * @return 分析报告 Mono
     * @throws IllegalArgumentException 如果参数无效
     * @throws AnalysisException 如果分析失败
     */
    @Retryable(
        retryFor = {AnalysisException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public Mono<AnalysisReport> analyzeAgentLogs(
            String agentId, 
            Instant startTime, 
            Instant endTime,
            AnalysisType analysisType) {
        
        // 参数验证
        Assert.hasText(agentId, "agentId 不能为空");
        Assert.notNull(startTime, "startTime 不能为空");
        Assert.notNull(endTime, "endTime 不能为空");
        Assert.notNull(analysisType, "analysisType 不能为空");
        Assert.isTrue(!endTime.isBefore(startTime), "endTime 不能早于 startTime");
        
        log.info("开始分析智能体 {} 的日志，时间范围：{} - {}, 分析类型：{}", 
                agentId, startTime, endTime, analysisType);
        
        return collectTraces(agentId, startTime, endTime)
                .collectList()
                .flatMap(traces -> {
                    if (traces.isEmpty()) {
                        log.warn("未找到智能体 {} 的跟踪数据", agentId);
                        return Mono.empty();
                    }
                    
                    log.info("收集到 {} 条 Trace 数据", traces.size());
                    String analysisPrompt = buildAnalysisPrompt(traces, analysisType);
                    return callLLMForAnalysis(analysisPrompt, agentId, analysisType);
                })
                .doOnNext(report -> 
                    log.info("日志分析完成，报告 ID: {}, 发现数量：{}", 
                            report.getReportId(), 
                            report.getFindings() != null ? report.getFindings().size() : 0))
                .doOnError(error -> 
                    log.error("日志分析失败：{}", error.getMessage(), error));
    }

    /**
     * 分析特定 Trace
     * 
     * @param traceId 跟踪 ID
     * @return 分析报告 Mono
     */
    @Retryable(
        retryFor = {AnalysisException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public Mono<AnalysisReport> analyzeTrace(String traceId) {
        Assert.hasText(traceId, "traceId 不能为空");
        
        log.info("开始分析 Trace: {}", traceId);
        
        return traceStore.getTrace(traceId)
                .switchIfEmpty(Mono.error(new AnalysisException("未找到 Trace: " + traceId)))
                .flatMap(trace -> {
                    String analysisPrompt = buildTraceAnalysisPrompt(trace);
                    return callLLMForAnalysis(analysisPrompt, null, AnalysisType.ROOT_CAUSE);
                });
    }

    /**
     * 根因分析
     * 
     * @param incidentId 事件 ID
     * @return 根因分析 Mono
     */
    @Retryable(
        retryFor = {AnalysisException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public Mono<RootCauseAnalysis> performRootCauseAnalysis(String incidentId) {
        Assert.hasText(incidentId, "incidentId 不能为空");
        
        log.info("开始根因分析，事件 ID: {}", incidentId);
        
        String rcaPrompt = buildRootCauseAnalysisPrompt(incidentId);
        
        return callLLMForAnalysis(rcaPrompt, null, AnalysisType.ROOT_CAUSE)
                .map(report -> {
                    RootCauseAnalysis rca = new RootCauseAnalysis();
                    rca.setIncidentId(incidentId);
                    rca.setAnalysisTime(Instant.now());
                    rca.setAnalysisReport(report);
                    
                    // 使用解析器从响应中提取根因
                    rca.setProblemDescription(responseParser.parseSummary(report.getRawContent()));
                    rca.setRootCause(responseParser.parseRootCause(report.getRawContent()));
                    rca.setContributingFactors(responseParser.parseContributingFactors(report.getRawContent()));
                    rca.setRecommendedActions(responseParser.parseRecommendedActions(report.getRawContent()));
                    
                    log.info("根因分析完成，根本原因：{}", rca.getRootCause());
                    return rca;
                });
    }

    /**
     * 性能分析
     * 
     * @param agentId 智能体 ID
     * @param period 分析周期
     * @return 性能分析 Mono
     */
    public Mono<PerformanceAnalysis> analyzePerformance(String agentId, Duration period) {
        Assert.hasText(agentId, "agentId 不能为空");
        Assert.notNull(period, "period 不能为空");
        Assert.isTrue(!period.isNegative(), "period 不能为负数");
        
        log.info("开始性能分析，智能体：{}, 周期：{}", agentId, period);
        
        Instant endTime = Instant.now();
        Instant startTime = endTime.minus(period);
        
        return collectTraces(agentId, startTime, endTime)
                .collectList()
                .map(traces -> {
                    PerformanceAnalysis analysis = new PerformanceAnalysis();
                    analysis.setAgentId(agentId);
                    analysis.setPeriod(period);
                    analysis.setAnalysisTime(Instant.now());
                    
                    // 计算性能指标
                    calculatePerformanceMetrics(analysis, traces);
                    
                    log.info("性能分析完成，总 Trace 数：{}, 平均响应时间：{}ms", 
                            analysis.getTotalTraces(), analysis.getAverageResponseTime());
                    
                    return analysis;
                });
    }

    /**
     * 收集跟踪数据
     * 
     * @param agentId 智能体 ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 跟踪数据列表 Flux
     */
    private Flux<TraceData> collectTraces(String agentId, Instant startTime, Instant endTime) {
        TraceQuery query = new TraceQuery();
        query.setAgentId(agentId);
        query.setStartTimeFrom(startTime);
        query.setStartTimeTo(endTime);
        query.setLimit(100);
        
        log.debug("查询 Trace 数据，agentId: {}, 时间范围：{} - {}", agentId, startTime, endTime);
        return traceStore.queryTraces(query)
                .doOnError(error -> 
                    log.error("查询 Trace 数据失败：{}", error.getMessage(), error));
    }

    /**
     * 构建分析 Prompt
     * 
     * @param traces 跟踪数据列表
     * @param analysisType 分析类型
     * @return 分析 Prompt
     */
    private String buildAnalysisPrompt(List<TraceData> traces, AnalysisType analysisType) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("你是一位专业的系统性能分析专家。请分析以下智能体执行日志，");
        prompt.append("并根据指定的分析类型提供详细的分析报告。\n\n");
        
        prompt.append("分析类型：").append(analysisType.getDisplayName()).append("\n\n");
        
        prompt.append("日志数据:\n");
        for (int i = 0; i < traces.size(); i++) {
            TraceData trace = traces.get(i);
            prompt.append("【Trace ").append(i + 1).append("】\n");
            prompt.append("Trace ID: ").append(trace.getTraceId()).append("\n");
            prompt.append("状态：").append(trace.getStatus()).append("\n");
            prompt.append("开始时间：").append(trace.getStartTime()).append("\n");
            
            // 脱敏处理
            Map<String, Object> sanitizedAttributes = logSanitizer.sanitizeAttributes(trace.getAttributes());
            prompt.append("属性：").append(sanitizedAttributes).append("\n\n");
        }
        
        prompt.append("\n请提供以下内容的分析:\n");
        prompt.append("1. 总体情况概述\n");
        prompt.append("2. 发现的问题和异常 (请详细列出每个问题)\n");
        prompt.append("3. 性能瓶颈识别\n");
        prompt.append("4. 优化建议和改进方案 (请具体说明)\n");
        prompt.append("5. 预期效果评估\n");
        
        return prompt.toString();
    }

    /**
     * 构建 Trace 分析 Prompt
     * 
     * @param trace 跟踪数据
     * @return 分析 Prompt
     */
    private String buildTraceAnalysisPrompt(TraceData trace) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("请分析以下单个 Trace 的详细情况:\n\n");
        prompt.append("Trace ID: ").append(trace.getTraceId()).append("\n");
        prompt.append("状态：").append(trace.getStatus()).append("\n");
        prompt.append("Span 数量：").append(trace.getSpans().size()).append("\n");
        
        trace.getSpans().forEach(span -> {
            prompt.append("\nSpan: ").append(span.getName()).append("\n");
            prompt.append("  类型：").append(span.getType()).append("\n");
            prompt.append("  状态：").append(span.getStatus()).append("\n");
            prompt.append("  持续时间：").append(span.getDurationMs()).append("ms\n");
            
            // 脱敏处理
            Map<String, Object> sanitizedAttributes = logSanitizer.sanitizeAttributes(span.getAttributes());
            prompt.append("  属性：").append(sanitizedAttributes).append("\n");
        });
        
        prompt.append("\n请分析:\n");
        prompt.append("1. 这个 Trace 反映了什么业务场景？\n");
        prompt.append("2. 是否存在性能问题或异常？\n");
        prompt.append("3. 有哪些优化空间？\n");
        
        return prompt.toString();
    }

    /**
     * 构建根因分析 Prompt
     * 
     * @param incidentId 事件 ID
     * @return 根因分析 Prompt
     */
    private String buildRootCauseAnalysisPrompt(String incidentId) {
        return String.format(
            "请对事件 %s 进行根因分析 (Root Cause Analysis)。\n\n" +
            "请使用 5 Whys 分析方法:\n" +
            "1. 描述问题现象\n" +
            "2. 连续问 5 次'为什么'找到根本原因\n" +
            "3. 列出所有促成因素\n" +
            "4. 提供短期和长期的解决方案\n" +
            "5. 制定预防措施\n\n" +
            "输出格式要求:\n" +
            "- 问题描述\n" +
            "- 根因分析过程\n" +
            "- 根本原因\n" +
            "- 促成因素列表\n" +
            "- 建议措施 (按优先级排序)",
            incidentId
        );
    }

    /**
     * 调用 LLM 进行分析
     * 
     * @param prompt 分析 Prompt
     * @param agentId 智能体 ID
     * @param analysisType 分析类型
     * @return 分析报告 Mono
     */
    @Retryable(
        retryFor = {Exception.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 2000, multiplier = 2)
    )
    private Mono<AnalysisReport> callLLMForAnalysis(String prompt, String agentId, AnalysisType analysisType) {
        log.debug("调用 LLM 进行分析，prompt 长度：{} 字符", prompt.length());
        
        return Mono.fromCallable(() -> {
            Message userMessage = new UserMessage(prompt);
            Prompt chatPrompt = new Prompt(userMessage);
            
            log.info("正在调用大模型进行分析...");
            ChatResponse response = chatModel.call(chatPrompt);
            String content = response.getResult().getOutput().getContent();
            
            // 使用解析器解析 LLM 响应
            AnalysisReport report = new AnalysisReport();
            report.setReportId(java.util.UUID.randomUUID().toString());
            report.setAnalysisTime(Instant.now());
            report.setAgentId(agentId);
            report.setType(analysisType);
            report.setSummary(responseParser.parseSummary(content));
            report.setRawContent(logSanitizer.sanitizeLogContent(content));
            report.setFindings(responseParser.parseFindings(content));
            report.setRecommendations(responseParser.parseRecommendations(content));
            
            log.info("LLM 分析完成，解析出 {} 个发现，{} 个建议", 
                    report.getFindings().size(), report.getRecommendations().size());
            
            return report;
        })
        .onErrorResume(error -> {
            log.error("LLM 分析调用失败：{}", error.getMessage(), error);
            return Mono.error(new AnalysisException("AI 分析服务暂时不可用，请稍后重试", error));
        });
    }

    /**
     * 计算性能指标
     * 
     * @param analysis 性能分析对象
     * @param traces 跟踪数据列表
     */
    private void calculatePerformanceMetrics(PerformanceAnalysis analysis, List<TraceData> traces) {
        if (traces.isEmpty()) {
            analysis.setTotalTraces(0);
            analysis.setAverageResponseTime(0.0);
            analysis.setSuccessRate(0.0);
            analysis.setP95ResponseTime(0L);
            return;
        }

        // 计算平均响应时间
        double avgResponseTime = traces.stream()
                .mapToLong(trace -> trace.getSpans().stream()
                        .mapToLong(span -> span.getDurationMs() != null ? span.getDurationMs() : 0)
                        .sum())
                .average()
                .orElse(0.0);
        
        // 计算成功率
        long successCount = traces.stream()
                .filter(trace -> trace.getStatus() != null && "OK".equals(trace.getStatus().name()))
                .count();
        double successRate = (double) successCount / traces.size() * 100;
        
        // 计算 P95 响应时间
        List<Long> durations = traces.stream()
                .map(trace -> trace.getSpans().stream()
                        .mapToLong(span -> span.getDurationMs() != null ? span.getDurationMs() : 0)
                        .boxed()
                        .collect(Collectors.toList()))
                .flatMap(List::stream)
                .sorted()
                .collect(Collectors.toList());
        
        long p95ResponseTime = calculatePercentile(durations, 0.95);
        long p99ResponseTime = calculatePercentile(durations, 0.99);
        
        analysis.setAverageResponseTime(avgResponseTime);
        analysis.setSuccessRate(successRate);
        analysis.setP95ResponseTime(p95ResponseTime);
        analysis.setP99ResponseTime(p99ResponseTime);
        analysis.setTotalTraces(traces.size());
        
        log.debug("性能指标计算完成：平均响应时间={}ms, P95={}ms, 成功率={}%", 
                avgResponseTime, p95ResponseTime, successRate);
    }

    /**
     * 计算百分位数
     * 
     * @param sortedDurations 已排序的持续时间列表
     * @param percentile 百分位 (0-1)
     * @return 百分位数值
     */
    private long calculatePercentile(List<Long> sortedDurations, double percentile) {
        if (sortedDurations.isEmpty()) {
            return 0;
        }
        if (sortedDurations.size() == 1) {
            return sortedDurations.get(0);
        }
        
        int index = (int) Math.ceil(percentile * sortedDurations.size()) - 1;
        index = Math.max(0, Math.min(index, sortedDurations.size() - 1));
        return sortedDurations.get(index);
    }
}
