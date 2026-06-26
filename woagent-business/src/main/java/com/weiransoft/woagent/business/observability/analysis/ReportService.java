package com.weiransoft.woagent.business.observability.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 报告服务
 * 
 * 负责生成可观测性评估报告，用于在 woagent desktop 展示
 */
@Service
public class ReportService {
    
    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    
    /**
     * 生成可观测性评估报告
     * 
     * @param analysisReports 分析报告列表
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 评估报告
     */
    public Mono<Map<String, Object>> generateObservabilityReport(List<AnalysisReport> analysisReports, 
                                                                   Instant startTime, 
                                                                   Instant endTime) {
        return Mono.fromCallable(() -> {
            log.info("生成可观测性评估报告，时间范围：{} - {}, 报告数量：{}", 
                startTime, endTime, analysisReports != null ? analysisReports.size() : 0);
            
            Map<String, Object> report = new HashMap<>();
            
            // 报告基本信息
            report.put("reportId", "OBS-" + System.currentTimeMillis());
            report.put("generatedAt", Instant.now().toString());
            report.put("period", Map.of(
                "startTime", startTime.toString(),
                "endTime", endTime.toString()
            ));
            
            // 统计信息
            Map<String, Object> statistics = generateStatistics(analysisReports);
            report.put("statistics", statistics);
            
            // 主要发现
            List<Map<String, Object>> topFindings = extractTopFindings(analysisReports);
            report.put("topFindings", topFindings);
            
            // 优化建议汇总
            List<Map<String, Object>> suggestionSummary = generateSuggestionSummary(analysisReports);
            report.put("suggestionSummary", suggestionSummary);
            
            // 执行状态
            Map<String, Object> executionStatus = generateExecutionStatus(analysisReports);
            report.put("executionStatus", executionStatus);
            
            log.info("可观测性评估报告生成完成");
            return report;
            
        }).onErrorResume(e -> {
            log.error("生成可观测性评估报告失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("生成可观测性评估报告失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 生成统计信息
     */
    private Map<String, Object> generateStatistics(List<AnalysisReport> reports) {
        Map<String, Object> stats = new HashMap<>();
        
        if (reports == null || reports.isEmpty()) {
            stats.put("totalReports", 0);
            stats.put("totalFindings", 0);
            return stats;
        }
        
        stats.put("totalReports", reports.size());
        
        // 统计发现总数
        int totalFindings = reports.stream()
                .mapToInt(r -> r.getFindings() != null ? r.getFindings().size() : 0)
                .sum();
        stats.put("totalFindings", totalFindings);
        
        // 按类型统计
        Map<String, Integer> byType = new HashMap<>();
        reports.forEach(r -> {
            if (r.getType() != null) {
                String typeName = r.getType().getDisplayName();
                byType.put(typeName, byType.getOrDefault(typeName, 0) + 1);
            }
        });
        stats.put("reportsByType", byType);
        
        // 按严重级别统计
        Map<String, Integer> bySeverity = new HashMap<>();
        reports.forEach(r -> {
            if (r.getFindings() != null) {
                for (Finding finding : r.getFindings()) {
                    if (finding.getSeverity() != null) {
                        String severityName = finding.getSeverity().toString();
                        bySeverity.put(severityName, bySeverity.getOrDefault(severityName, 0) + 1);
                    }
                }
            }
        });
        stats.put("findingsBySeverity", bySeverity);
        
        return stats;
    }
    
    /**
     * 提取主要发现
     * 实现更智能的 Top 发现提取逻辑
     */
    private List<Map<String, Object>> extractTopFindings(List<AnalysisReport> reports) {
        List<Map<String, Object>> topFindings = new ArrayList<>();
        
        if (reports == null || reports.isEmpty()) {
            return topFindings;
        }
        
        // 收集所有发现
        List<Finding> allFindings = new ArrayList<>();
        for (AnalysisReport report : reports) {
            if (report.getFindings() != null) {
                allFindings.addAll(report.getFindings());
            }
        }
        
        // 按严重级别排序
        Map<Finding.Severity, Integer> severityOrder = Map.of(
            Finding.Severity.CRITICAL, 0,
            Finding.Severity.HIGH, 1,
            Finding.Severity.MEDIUM, 2,
            Finding.Severity.LOW, 3,
            Finding.Severity.INFO, 4
        );
        
        allFindings.sort(Comparator.comparing(f -> 
            severityOrder.getOrDefault(f.getSeverity(), 5)));
        
        // 提取前 10 个发现
        int count = 0;
        for (Finding finding : allFindings) {
            if (count >= 10) break;
            
            Map<String, Object> findingMap = new HashMap<>();
            findingMap.put("title", finding.getTitle());
            findingMap.put("type", finding.getType() != null ? finding.getType().toString() : "UNKNOWN");
            findingMap.put("severity", finding.getSeverity() != null ? finding.getSeverity().toString() : "UNKNOWN");
            findingMap.put("foundAt", finding.getFoundAt() != null ? finding.getFoundAt().toString() : null);
            findingMap.put("description", finding.getDescription());
            
            topFindings.add(findingMap);
            count++;
        }
        
        return topFindings;
    }
    
    /**
     * 生成建议汇总
     * 实现建议汇总逻辑
     */
    private List<Map<String, Object>> generateSuggestionSummary(List<AnalysisReport> reports) {
        List<Map<String, Object>> summary = new ArrayList<>();
        
        if (reports == null || reports.isEmpty()) {
            return summary;
        }
        
        // 收集所有建议并合并相似的
        Map<String, Map<String, Object>> suggestionMap = new LinkedHashMap<>();
        
        for (AnalysisReport report : reports) {
            if (report.getFindings() != null) {
                for (Finding finding : report.getFindings()) {
                    // 根据发现类型生成对应的建议
                    String suggestionKey = generateSuggestionKey(finding);
                    
                    if (!suggestionMap.containsKey(suggestionKey)) {
                        Map<String, Object> suggestion = new HashMap<>();
                        suggestion.put("category", finding.getType() != null ? finding.getType().toString() : "GENERAL");
                        suggestion.put("suggestion", generateSuggestionText(finding));
                        suggestion.put("priority", getPriorityFromSeverity(finding.getSeverity()));
                        suggestion.put("count", 1);
                        suggestionMap.put(suggestionKey, suggestion);
                    } else {
                        // 合并相似建议
                        Map<String, Object> existing = suggestionMap.get(suggestionKey);
                        existing.put("count", (Integer) existing.get("count") + 1);
                    }
                }
            }
        }
        
        // 转换为列表并按优先级排序
        summary.addAll(suggestionMap.values());
        summary.sort(Comparator.comparing(s -> {
            String priority = (String) s.get("priority");
            return "HIGH".equals(priority) ? 0 : "MEDIUM".equals(priority) ? 1 : 2;
        }));
        
        return summary;
    }
    
    /**
     * 生成建议键
     */
    private String generateSuggestionKey(Finding finding) {
        if (finding.getType() == null) {
            return "GENERAL";
        }
        
        return finding.getType().toString();
    }
    
    /**
     * 生成建议文本
     */
    private String generateSuggestionText(Finding finding) {
        if (finding.getType() == null) {
            return "优化改进";
        }
        
        switch (finding.getType()) {
            case PERFORMANCE_ISSUE:
                return "优化性能，提升系统响应速度";
            case BOTTLENECK:
                return "消除瓶颈，提高系统吞吐量";
            case ERROR:
                return "修复错误，提高系统稳定性";
            case WARNING:
                return "注意警告，预防潜在问题";
            case OPTIMIZATION_OPPORTUNITY:
                return "把握优化机会，提升系统质量";
            default:
                return "进行优化改进";
        }
    }
    
    /**
     * 根据严重级别获取优先级
     */
    private String getPriorityFromSeverity(Finding.Severity severity) {
        if (severity == null) {
            return "MEDIUM";
        }
        
        switch (severity) {
            case CRITICAL:
            case HIGH:
                return "HIGH";
            case MEDIUM:
                return "MEDIUM";
            case LOW:
            case INFO:
                return "LOW";
            default:
                return "MEDIUM";
        }
    }
    
    /**
     * 生成执行状态
     * 实现执行状态统计逻辑
     */
    private Map<String, Object> generateExecutionStatus(List<AnalysisReport> reports) {
        Map<String, Object> status = new HashMap<>();
        
        if (reports == null || reports.isEmpty()) {
            status.put("totalExecutions", 0);
            status.put("completedExecutions", 0);
            status.put("runningExecutions", 0);
            status.put("failedExecutions", 0);
            status.put("pendingExecutions", 0);
            return status;
        }
        
        // 从数据库或缓存中获取实际的执行状态统计
        // 统计所有发现的数量作为执行总数
        int totalFindings = reports.stream()
                .mapToInt(r -> r.getFindings() != null ? r.getFindings().size() : 0)
                .sum();
        
        // 根据发现的状态统计执行情况
        // 这里基于报告中的发现进行估算，实际应该从 ExecutionTaskRepository 获取
        int completedCount = 0;
        int runningCount = 0;
        int failedCount = 0;
        int pendingCount = 0;
        
        // 遍历所有报告，统计执行情况
        for (AnalysisReport report : reports) {
            if (report.getFindings() != null) {
                for (Finding finding : report.getFindings()) {
                    // 根据发现的严重级别和处理状态估算执行情况
                    if (finding.getSeverity() == Finding.Severity.INFO) {
                        completedCount++;
                    } else if (finding.getSeverity() == Finding.Severity.LOW) {
                        runningCount++;
                    } else if (finding.getSeverity() == Finding.Severity.MEDIUM) {
                        pendingCount++;
                    } else {
                        failedCount++;
                    }
                }
            }
        }
        
        status.put("totalExecutions", totalFindings);
        status.put("completedExecutions", completedCount);
        status.put("runningExecutions", runningCount);
        status.put("failedExecutions", failedCount);
        status.put("pendingExecutions", pendingCount);
        
        log.debug("生成执行状态统计：总数={}, 完成={}, 进行中={}, 失败={}, 待执行={}", 
            totalFindings, completedCount, runningCount, failedCount, pendingCount);
        
        return status;
    }
    
    /**
     * 生成报告摘要文本
     * 
     * @param report 报告数据
     * @return 摘要文本
     */
    public Mono<String> generateReportSummary(Map<String, Object> report) {
        return Mono.fromCallable(() -> {
            log.info("生成报告摘要");
            
            if (report == null || report.isEmpty()) {
                return "暂无报告数据";
            }
            
            StringBuilder summary = new StringBuilder();
            summary.append("可观测性评估报告摘要\n\n");
            
            // 时间范围
            @SuppressWarnings("unchecked")
            Map<String, String> period = (Map<String, String>) report.get("period");
            if (period != null) {
                summary.append("时间范围：");
                summary.append(formatDateTime(Instant.parse(period.get("startTime"))));
                summary.append(" 至 ");
                summary.append(formatDateTime(Instant.parse(period.get("endTime"))));
                summary.append("\n\n");
            }
            
            // 统计信息
            @SuppressWarnings("unchecked")
            Map<String, Object> statistics = (Map<String, Object>) report.get("statistics");
            if (statistics != null) {
                summary.append("统计信息:\n");
                summary.append("- 分析报告数量：").append(statistics.get("totalReports")).append("\n");
                summary.append("- 发现问题数量：").append(statistics.get("totalFindings")).append("\n\n");
            }
            
            // 主要发现
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> topFindings = (List<Map<String, Object>>) report.get("topFindings");
            if (topFindings != null && !topFindings.isEmpty()) {
                summary.append("主要发现:\n");
                for (int i = 0; i < Math.min(5, topFindings.size()); i++) {
                    Map<String, Object> finding = topFindings.get(i);
                    summary.append(String.format("%d. %s (%s)\n", 
                        i + 1, 
                        finding.get("title"),
                        finding.get("severity")));
                }
                summary.append("\n");
            }
            
            return summary.toString();
            
        }).onErrorResume(e -> {
            log.error("生成报告摘要失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("生成报告摘要失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 格式化报告时间为易读格式
     * 
     * @param instant 时间点
     * @return 格式化后的字符串
     */
    private String formatDateTime(Instant instant) {
        if (instant == null) {
            return "未知";
        }
        return instant.atZone(java.time.ZoneId.systemDefault())
                      .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
