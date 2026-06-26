package com.weiransoft.woagent.business.observability.analysis;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * 优化建议服务
 * 
 * 基于分析发现的问题，生成具体的优化建议和方案
 */
@Service
public class OptimizationSuggestionService {
    
    private static final Logger log = LoggerFactory.getLogger(OptimizationSuggestionService.class);
    
    private final LLMService llmService;
    private final LLMResponseParser responseParser;
    
    public OptimizationSuggestionService(LLMService llmService, LLMResponseParser responseParser) {
        this.llmService = llmService;
        this.responseParser = responseParser;
    }
    
    /**
     * 基于发现的问题生成优化建议
     * 
     * @param findings 发现列表
     * @param context 上下文信息（可选）
     * @return 优化建议列表 Mono
     */
    public Mono<List<RootCauseAnalysis.RecommendedAction>> generateSuggestions(List<Finding> findings, String context) {
        return Mono.fromCallable(() -> {
            log.info("开始生成优化建议，发现数量：{}", findings.size());
            
            // 构建提示词
            String prompt = buildSuggestionPrompt(findings, context);
            
            // 调用 LLM 生成建议
            String llmResponse = callLLMWithRetry(prompt, 3);
            
            // 解析 LLM 响应
            return parseLLMResponse(llmResponse, findings);
            
        }).onErrorResume(e -> {
            log.error("生成优化建议失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("生成优化建议失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 构建生成优化建议的提示词
     */
    private String buildSuggestionPrompt(List<Finding> findings, String context) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一位资深的系统架构师和性能优化专家。\n\n");
        prompt.append("请根据以下发现的问题，提供具体的优化建议和实施方案：\n\n");
        
        // 列出所有发现
        prompt.append("发现的问题:\n");
        for (int i = 0; i < findings.size(); i++) {
            Finding finding = findings.get(i);
            prompt.append(String.format("%d. %s\n", i + 1, finding.getTitle()));
            
            if (finding.getDescription() != null && !finding.getDescription().isEmpty()) {
                prompt.append("   描述：").append(finding.getDescription()).append("\n");
            }
        }
        
        // 添加上下文信息
        if (context != null && !context.isEmpty()) {
            prompt.append("\n补充信息:\n").append(context).append("\n");
        }
        
        // 明确要求
        prompt.append("\n请提供:\n");
        prompt.append("1. 针对每个问题的具体优化建议\n");
        prompt.append("2. 建议的实施优先级（短期/中期/长期）\n");
        prompt.append("3. 预期的改进效果\n");
        prompt.append("\n请使用以下格式:\n");
        prompt.append("建议措施:\n");
        prompt.append("1. 【短期】具体建议 1\n");
        prompt.append("2. 【中期】具体建议 2\n");
        prompt.append("3. 【长期】具体建议 3\n");
        
        return prompt.toString();
    }
    
    /**
     * 调用 LLM（带重试）
     */
    private String callLLMWithRetry(String prompt, int maxRetries) {
        int attempts = 0;
        String lastError = null;
        
        while (attempts < maxRetries) {
            try {
                LLMResponse response = llmService.chat(prompt).block();
                if (response != null && response.content() != null) {
                    return response.content();
                }
                throw new RuntimeException("LLM 响应为空");
            } catch (Exception e) {
                lastError = e.getMessage();
                attempts++;
                log.warn("调用 LLM 失败，第 {} 次重试：{}", attempts, lastError);
                
                if (attempts >= maxRetries) {
                    break;
                }
                
                try {
                    Thread.sleep(1000 * attempts); // 指数退避
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        
        throw new RuntimeException("调用 LLM 失败，已重试 " + maxRetries + " 次：" + lastError);
    }
    
    /**
     * 解析 LLM 响应
     */
    private List<RootCauseAnalysis.RecommendedAction> parseLLMResponse(String llmResponse, List<Finding> findings) {
        // 使用解析器解析建议措施
        List<RootCauseAnalysis.RecommendedAction> actions = responseParser.parseRecommendedActions(llmResponse);
        
        // 如果没有解析出建议，使用默认建议
        if (actions.isEmpty()) {
            log.warn("未能从 LLM 响应中解析出建议，使用默认建议");
            return createDefaultActions(findings);
        }
        
        log.info("成功生成 {} 条优化建议", actions.size());
        return actions;
    }
    
    /**
     * 创建默认建议（当 LLM 解析失败时）
     */
    private List<RootCauseAnalysis.RecommendedAction> createDefaultActions(List<Finding> findings) {
        List<RootCauseAnalysis.RecommendedAction> actions = new ArrayList<>();
        
        for (Finding finding : findings) {
            RootCauseAnalysis.RecommendedAction action = new RootCauseAnalysis.RecommendedAction();
            action.setDescription("针对问题 \"" + finding.getTitle() + "\" 进行优化");
            action.setPriority(getPriorityFromSeverity(finding.getSeverity()));
            action.setEstimatedTime("未指定");
            action.setExpectedOutcome("问题解决");
            actions.add(action);
        }
        
        return actions;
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
}
