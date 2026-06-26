package com.weiransoft.woagent.business.observability.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 效果评估服务
 * 
 * 负责评估优化建议执行后的效果，生成评估报告
 */
@Service
public class EffectEvaluationService {
    
    private static final Logger log = LoggerFactory.getLogger(EffectEvaluationService.class);
    
    /**
     * 评估优化效果
     * 
     * @param executionTaskId 执行任务 ID
     * @param metrics 评估指标数据
     * @return 评估报告
     */
    public Mono<AnalysisReport> evaluateEffect(String executionTaskId, Map<String, Object> metrics) {
        return Mono.fromCallable(() -> {
            log.info("开始评估优化效果，执行任务 ID: {}", executionTaskId);
            
            if (metrics == null || metrics.isEmpty()) {
                throw new AnalysisException("评估指标数据不能为空");
            }
            
            // 创建评估报告
            AnalysisReport report = new AnalysisReport();
            report.setReportId(UUID.randomUUID().toString());
            report.setType(AnalysisType.PERFORMANCE);
            report.setAnalysisTime(Instant.now());
            
            // 分析评估数据
            List<Finding> findings = analyzeMetrics(metrics);
            report.setFindings(findings);
            report.setSummary("效果评估报告 - 执行任务：" + executionTaskId);
            
            log.info("效果评估完成，生成 {} 个发现", findings.size());
            return report;
            
        }).onErrorResume(e -> {
            log.error("评估优化效果失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("评估优化效果失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 分析指标数据
     * 
     * @param metrics 指标数据
     * @return 发现列表
     */
    private List<Finding> analyzeMetrics(Map<String, Object> metrics) {
        List<Finding> findings = new ArrayList<>();
        
        // 分析性能指标
        if (metrics.containsKey("responseTime")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> responseTime = (Map<String, Object>) metrics.get("responseTime");
            if (responseTime.containsKey("improvement")) {
                double improvement = (Double) responseTime.get("improvement");
                Finding finding = createMetricFinding("响应时间", improvement, "ms");
                findings.add(finding);
            }
        }
        
        // 分析吞吐量指标
        if (metrics.containsKey("throughput")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> throughput = (Map<String, Object>) metrics.get("throughput");
            if (throughput.containsKey("improvement")) {
                double improvement = (Double) throughput.get("improvement");
                Finding finding = createMetricFinding("吞吐量", improvement, "req/s");
                findings.add(finding);
            }
        }
        
        // 分析错误率指标
        if (metrics.containsKey("errorRate")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> errorRate = (Map<String, Object>) metrics.get("errorRate");
            if (errorRate.containsKey("improvement")) {
                double improvement = (Double) errorRate.get("improvement");
                Finding finding = createMetricFinding("错误率", improvement, "%");
                findings.add(finding);
            }
        }
        
        // 分析资源使用率指标
        if (metrics.containsKey("resourceUsage")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> resourceUsage = (Map<String, Object>) metrics.get("resourceUsage");
            if (resourceUsage.containsKey("cpu") || resourceUsage.containsKey("memory")) {
                Finding finding = new Finding();
                finding.setFindingId(UUID.randomUUID().toString());
                finding.setTitle("资源使用率优化");
                finding.setDescription("CPU 和内存使用率得到优化");
                finding.setType(Finding.FindingType.OPTIMIZATION_OPPORTUNITY);
                finding.setSeverity(Finding.Severity.INFO);
                finding.setFoundAt(Instant.now());
                findings.add(finding);
            }
        }
        
        return findings;
    }
    
    /**
     * 创建指标发现
     */
    private Finding createMetricFinding(String metricName, double improvement, String unit) {
        Finding finding = new Finding();
        finding.setFindingId(UUID.randomUUID().toString());
        finding.setTitle(metricName + "改进 " + String.format("%.2f", improvement) + unit);
        finding.setDescription("优化后" + metricName + "改善了 " + String.format("%.2f", improvement) + unit);
        finding.setType(Finding.FindingType.PERFORMANCE_ISSUE);
        
        // 根据改进程度设置严重级别
        if (improvement > 50) {
            finding.setSeverity(Finding.Severity.INFO);
        } else if (improvement > 20) {
            finding.setSeverity(Finding.Severity.LOW);
        } else {
            finding.setSeverity(Finding.Severity.MEDIUM);
        }
        
        finding.setFoundAt(Instant.now());
        return finding;
    }
    
    /**
     * 生成效果总结
     * 
     * @param reports 评估报告列表
     * @return 总结文本
     */
    public Mono<String> generateEffectSummary(List<AnalysisReport> reports) {
        return Mono.fromCallable(() -> {
            log.info("生成效果总结，报告数量：{}", reports.size());
            
            if (reports == null || reports.isEmpty()) {
                return "暂无评估报告";
            }
            
            StringBuilder summary = new StringBuilder();
            summary.append("优化效果总结\n\n");
            summary.append("共评估了 ").append(reports.size()).append(" 个优化项。\n\n");
            
            // 统计发现数量
            int totalFindings = 0;
            for (AnalysisReport report : reports) {
                if (report.getFindings() != null) {
                    totalFindings += report.getFindings().size();
                }
            }
            summary.append("共发现 ").append(totalFindings).append(" 个改进点。\n\n");
            
            // 根据评估数据生成详细总结
            summary.append("详细评估:\n");
            for (int i = 0; i < reports.size(); i++) {
                AnalysisReport report = reports.get(i);
                summary.append(String.format("%d. 报告 %s: %d 个发现\n", 
                    i + 1, 
                    report.getReportId(),
                    report.getFindings() != null ? report.getFindings().size() : 0));
            }
            
            return summary.toString();
            
        }).onErrorResume(e -> {
            log.error("生成效果总结失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("生成效果总结失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 对比优化前后的效果
     * 
     * @param beforeMetrics 优化前指标
     * @param afterMetrics 优化后指标
     * @return 对比结果
     */
    public Mono<Map<String, Object>> compareBeforeAfter(Map<String, Object> beforeMetrics, 
                                                         Map<String, Object> afterMetrics) {
        return Mono.fromCallable(() -> {
            log.info("对比优化前后效果");
            
            if (beforeMetrics == null || afterMetrics == null) {
                throw new AnalysisException("对比数据不能为空");
            }
            
            Map<String, Object> comparison = new HashMap<>();
            
            // 计算每个指标的改进百分比
            Map<String, Object> improvements = new HashMap<>();
            
            // 对比响应时间
            if (beforeMetrics.containsKey("responseTime") && afterMetrics.containsKey("responseTime")) {
                double before = ((Number) beforeMetrics.get("responseTime")).doubleValue();
                double after = ((Number) afterMetrics.get("responseTime")).doubleValue();
                double improvement = ((before - after) / before) * 100;
                improvements.put("responseTime", Map.of(
                    "before", before,
                    "after", after,
                    "improvement", improvement,
                    "unit", "ms"
                ));
            }
            
            // 对比吞吐量
            if (beforeMetrics.containsKey("throughput") && afterMetrics.containsKey("throughput")) {
                double before = ((Number) beforeMetrics.get("throughput")).doubleValue();
                double after = ((Number) afterMetrics.get("throughput")).doubleValue();
                double improvement = ((after - before) / before) * 100;
                improvements.put("throughput", Map.of(
                    "before", before,
                    "after", after,
                    "improvement", improvement,
                    "unit", "req/s"
                ));
            }
            
            // 对比错误率
            if (beforeMetrics.containsKey("errorRate") && afterMetrics.containsKey("errorRate")) {
                double before = ((Number) beforeMetrics.get("errorRate")).doubleValue();
                double after = ((Number) afterMetrics.get("errorRate")).doubleValue();
                double improvement = ((before - after) / before) * 100;
                improvements.put("errorRate", Map.of(
                    "before", before,
                    "after", after,
                    "improvement", improvement,
                    "unit", "%"
                ));
            }
            
            comparison.put("improvements", improvements);
            comparison.put("comparisonTime", Instant.now().toString());
            
            return comparison;
            
        }).onErrorResume(e -> {
            log.error("对比优化前后效果失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("对比优化前后效果失败：" + e.getMessage(), e));
        });
    }
}
