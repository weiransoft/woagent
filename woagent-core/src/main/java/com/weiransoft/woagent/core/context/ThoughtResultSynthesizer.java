package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 思考结果合成器
 * 负责合成多次思考的结果
 * 
 * 核心功能：
 * 1. 合成结果
 * 2. 提取关键洞察
 * 3. 生成最终答案
 * 4. 生成结果摘要
 */
@Component
public class ThoughtResultSynthesizer {

    private static final Logger log = LoggerFactory.getLogger(ThoughtResultSynthesizer.class);

    /**
     * 合成结果
     * @param context 思考上下文
     * @return 合成结果
     */
    public SynthesizedResult synthesizeResults(ThoughtContext context) {
        log.info("合成思考结果，上下文ID: {}, 思考次数: {}", 
            context.getContextId(), context.getThoughtChain().size());
        
        SynthesizedResult result = new SynthesizedResult();
        
        result.setKeyInsights(extractKeyInsights(context));
        result.setProblems(identifyProblems(context));
        result.setSolutions(identifySolutions(context));
        result.setSummary(generateSummary(context));
        result.setFinalAnswer(generateFinalAnswer(context));
        result.setSynthesisTime(java.time.Instant.now());
        
        log.debug("思考结果合成完成");
        return result;
    }

    /**
     * 提取关键洞察
     * @param context 思考上下文
     * @return 关键洞察列表
     */
    public List<String> extractKeyInsights(ThoughtContext context) {
        log.debug("提取关键洞察，上下文ID: {}", context.getContextId());
        
        List<String> insights = new ArrayList<>();
        
        if (context.getThoughtChain() == null || context.getThoughtChain().isEmpty()) {
            return insights;
        }
        
        for (ThoughtRecord record : context.getThoughtChain()) {
            if (record.getOutput() != null) {
                String output = record.getOutput();
                
                if (output.contains("发现") || output.contains("发现") || 
                    output.contains("insight") || output.contains("发现")) {
                    insights.add(extractInsight(output));
                }
            }
        }
        
        log.debug("关键洞察提取完成，数量: {}", insights.size());
        return insights;
    }

    /**
     * 识别问题
     * @param context 思考上下文
     * @return 问题列表
     */
    public List<String> identifyProblems(ThoughtContext context) {
        log.debug("识别问题，上下文ID: {}", context.getContextId());
        
        List<String> problems = new ArrayList<>();
        
        if (context.getThoughtChain() == null || context.getThoughtChain().isEmpty()) {
            return problems;
        }
        
        for (ThoughtRecord record : context.getThoughtChain()) {
            if (record.getOutput() != null) {
                String output = record.getOutput();
                
                if (output.contains("问题") || output.contains("问题") || 
                    output.contains("problem") || output.contains("挑战")) {
                    problems.add(extractProblem(output));
                }
            }
        }
        
        log.debug("问题识别完成，数量: {}", problems.size());
        return problems;
    }

    /**
     * 识别解决方案
     * @param context 思考上下文
     * @return 解决方案列表
     */
    public List<String> identifySolutions(ThoughtContext context) {
        log.debug("识别解决方案，上下文ID: {}", context.getContextId());
        
        List<String> solutions = new ArrayList<>();
        
        if (context.getThoughtChain() == null || context.getThoughtChain().isEmpty()) {
            return solutions;
        }
        
        for (ThoughtRecord record : context.getThoughtChain()) {
            if (record.getOutput() != null) {
                String output = record.getOutput();
                
                if (output.contains("解决") || output.contains("解决") || 
                    output.contains("solution") || output.contains("方法")) {
                    solutions.add(extractSolution(output));
                }
            }
        }
        
        log.debug("解决方案识别完成，数量: {}", solutions.size());
        return solutions;
    }

    /**
     * 生成摘要
     * @param context 思考上下文
     * @return 摘要
     */
    public String generateSummary(ThoughtContext context) {
        log.debug("生成摘要，上下文ID: {}", context.getContextId());
        
        StringBuilder summary = new StringBuilder();
        
        summary.append("## 思考过程摘要\n\n");
        summary.append("任务ID: ").append(context.getTaskId()).append("\n");
        summary.append("思考次数: ").append(context.getThoughtChain().size()).append("\n");
        summary.append("上下文版本: ").append(context.getVersion()).append("\n\n");
        
        if (!context.getThoughtChain().isEmpty()) {
            ThoughtRecord firstRecord = context.getThoughtChain().get(0);
            ThoughtRecord lastRecord = context.getThoughtChain().get(context.getThoughtChain().size() - 1);
            
            summary.append("### 初始思考\n");
            summary.append(firstRecord.getOutput()).append("\n\n");
            
            summary.append("### 最终思考\n");
            summary.append(lastRecord.getOutput()).append("\n\n");
        }
        
        log.debug("摘要生成完成");
        return summary.toString();
    }

    /**
     * 生成最终答案
     * @param context 思考上下文
     * @return 最终答案
     */
    public String generateFinalAnswer(ThoughtContext context) {
        log.debug("生成最终答案，上下文ID: {}", context.getContextId());
        
        StringBuilder answer = new StringBuilder();
        
        answer.append("## 最终答案\n\n");
        
        if (context.getThoughtChain() == null || context.getThoughtChain().isEmpty()) {
            answer.append("没有思考记录，无法生成最终答案。");
            return answer.toString();
        }
        
        ThoughtRecord lastRecord = context.getThoughtChain().get(context.getThoughtChain().size() - 1);
        
        if (lastRecord.getOutput() != null) {
            answer.append(lastRecord.getOutput());
        }
        
        answer.append("\n\n### 关键洞察\n");
        List<String> insights = extractKeyInsights(context);
        for (int i = 0; i < insights.size(); i++) {
            answer.append((i + 1)).append(". ").append(insights.get(i)).append("\n");
        }
        
        answer.append("\n### 解决方案\n");
        List<String> solutions = identifySolutions(context);
        for (int i = 0; i < solutions.size(); i++) {
            answer.append((i + 1)).append(". ").append(solutions.get(i)).append("\n");
        }
        
        log.debug("最终答案生成完成");
        return answer.toString();
    }

    /**
     * 提取洞察
     * @param text 文本
     * @return 洞察
     */
    private String extractInsight(String text) {
        String[] sentences = text.split("[。！？.!?]");
        for (String sentence : sentences) {
            if (sentence.contains("发现") || sentence.contains("发现") || 
                sentence.contains("insight")) {
                return sentence.trim();
            }
        }
        return text.substring(0, Math.min(100, text.length()));
    }

    /**
     * 提取问题
     * @param text 文本
     * @return 问题
     */
    private String extractProblem(String text) {
        String[] sentences = text.split("[。！？.!?]");
        for (String sentence : sentences) {
            if (sentence.contains("问题") || sentence.contains("问题") || 
                sentence.contains("problem") || sentence.contains("挑战")) {
                return sentence.trim();
            }
        }
        return text.substring(0, Math.min(100, text.length()));
    }

    /**
     * 提取解决方案
     * @param text 文本
     * @return 解决方案
     */
    private String extractSolution(String text) {
        String[] sentences = text.split("[。！？.!?]");
        for (String sentence : sentences) {
            if (sentence.contains("解决") || sentence.contains("解决") || 
                sentence.contains("solution") || sentence.contains("方法")) {
                return sentence.trim();
            }
        }
        return text.substring(0, Math.min(100, text.length()));
    }
}

/**
 * 合成结果
 */
class SynthesizedResult {
    private List<String> keyInsights;
    private List<String> problems;
    private List<String> solutions;
    private String summary;
    private String finalAnswer;
    private java.time.Instant synthesisTime;

    public List<String> getKeyInsights() {
        return keyInsights;
    }

    public void setKeyInsights(List<String> keyInsights) {
        this.keyInsights = keyInsights;
    }

    public List<String> getProblems() {
        return problems;
    }

    public void setProblems(List<String> problems) {
        this.problems = problems;
    }

    public List<String> getSolutions() {
        return solutions;
    }

    public void setSolutions(List<String> solutions) {
        this.solutions = solutions;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getFinalAnswer() {
        return finalAnswer;
    }

    public void setFinalAnswer(String finalAnswer) {
        this.finalAnswer = finalAnswer;
    }

    public java.time.Instant getSynthesisTime() {
        return synthesisTime;
    }

    public void setSynthesisTime(java.time.Instant synthesisTime) {
        this.synthesisTime = synthesisTime;
    }
}
