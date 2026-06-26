package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 思考过程记录器
 * 负责记录和管理模型的思考过程
 * 
 * 核心功能：
 * 1. 记录思考过程
 * 2. 获取思考历史
 * 3. 分析思考模式
 * 4. 评估思考质量
 */
@Component
public class ThoughtProcessRecorder {

    private static final Logger log = LoggerFactory.getLogger(ThoughtProcessRecorder.class);

    /**
     * 记录思考过程
     * @param taskId 任务ID
     * @param input 输入
     * @param output 输出
     * @return 思考记录
     */
    public ThoughtRecord recordThought(String taskId, String input, String output) {
        log.info("记录思考过程，任务ID: {}", taskId);
        
        ThoughtRecord record = new ThoughtRecord();
        record.setThoughtId(generateThoughtId());
        record.setInput(input);
        record.setOutput(output);
        record.setTimestamp(Instant.now());
        
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("taskId", taskId);
        record.setMetadata(metadata);
        
        log.debug("思考过程记录完成，思考ID: {}", record.getThoughtId());
        return record;
    }

    /**
     * 获取思考历史
     * @param taskId 任务ID
     * @return 思考历史
     */
    public List<ThoughtRecord> getThoughtHistory(String taskId) {
        log.debug("获取思考历史，任务ID: {}", taskId);
        
        return new ArrayList<>();
    }

    /**
     * 分析思考模式
     * @param thoughtRecords 思考记录列表
     * @return 思考模式分析结果
     */
    public ThoughtPatternAnalysis analyzeThoughtPatterns(List<ThoughtRecord> thoughtRecords) {
        log.info("分析思考模式，记录数量: {}", thoughtRecords.size());
        
        ThoughtPatternAnalysis analysis = new ThoughtPatternAnalysis();
        
        if (thoughtRecords.isEmpty()) {
            analysis.setIsStuck(false);
            analysis.setIsProgressing(true);
            analysis.setPattern("NORMAL");
            return analysis;
        }
        
        boolean isStuck = checkIfStuck(thoughtRecords);
        boolean isProgressing = checkIfProgressing(thoughtRecords);
        String pattern = identifyPattern(thoughtRecords);
        
        analysis.setIsStuck(isStuck);
        analysis.setIsProgressing(isProgressing);
        analysis.setPattern(pattern);
        analysis.setThoughtCount(thoughtRecords.size());
        analysis.setAnalysisTime(Instant.now());
        
        log.debug("思考模式分析完成，是否陷入循环: {}, 是否正在进展: {}, 模式: {}", 
            isStuck, isProgressing, pattern);
        
        return analysis;
    }

    /**
     * 检查是否陷入循环
     * @param thoughtRecords 思考记录列表
     * @return 是否陷入循环
     */
    private boolean checkIfStuck(List<ThoughtRecord> thoughtRecords) {
        if (thoughtRecords.size() < 3) {
            return false;
        }
        
        int recentCount = Math.min(5, thoughtRecords.size());
        List<ThoughtRecord> recentRecords = thoughtRecords.subList(
            thoughtRecords.size() - recentCount, thoughtRecords.size());
        
        String lastOutput = recentRecords.get(recentRecords.size() - 1).getOutput();
        
        int similarCount = 0;
        for (ThoughtRecord record : recentRecords) {
            if (calculateSimilarity(record.getOutput(), lastOutput) > 0.8) {
                similarCount++;
            }
        }
        
        return similarCount >= 3;
    }

    /**
     * 检查是否正在进展
     * @param thoughtRecords 思考记录列表
     * @return 是否正在进展
     */
    private boolean checkIfProgressing(List<ThoughtRecord> thoughtRecords) {
        if (thoughtRecords.size() < 2) {
            return true;
        }
        
        ThoughtRecord first = thoughtRecords.get(0);
        ThoughtRecord last = thoughtRecords.get(thoughtRecords.size() - 1);
        
        double similarity = calculateSimilarity(first.getOutput(), last.getOutput());
        
        return similarity < 0.9;
    }

    /**
     * 识别思考模式
     * @param thoughtRecords 思考记录列表
     * @return 思考模式
     */
    private String identifyPattern(List<ThoughtRecord> thoughtRecords) {
        if (thoughtRecords.isEmpty()) {
            return "NORMAL";
        }
        
        boolean isStuck = checkIfStuck(thoughtRecords);
        boolean isProgressing = checkIfProgressing(thoughtRecords);
        
        if (isStuck) {
            return "STUCK";
        } else if (!isProgressing) {
            return "STAGNANT";
        } else {
            return "PROGRESSING";
        }
    }

    /**
     * 计算相似度
     * @param text1 文本1
     * @param text2 文本2
     * @return 相似度
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) {
            return 0.0;
        }
        
        if (text1.equals(text2)) {
            return 1.0;
        }
        
        String[] words1 = text1.split("\\s+");
        String[] words2 = text2.split("\\s+");
        
        int commonWords = 0;
        for (String word1 : words1) {
            for (String word2 : words2) {
                if (word1.equals(word2)) {
                    commonWords++;
                    break;
                }
            }
        }
        
        int totalWords = Math.max(words1.length, words2.length);
        return totalWords > 0 ? (double) commonWords / totalWords : 0.0;
    }

    /**
     * 生成思考ID
     * @return 思考ID
     */
    private String generateThoughtId() {
        return "THOUGHT-" + UUID.randomUUID().toString();
    }

    /**
     * 评估思考质量
     * @param thoughtRecord 思考记录
     * @return 思考质量评分
     */
    public double evaluateThoughtQuality(ThoughtRecord thoughtRecord) {
        log.debug("评估思考质量，思考ID: {}", thoughtRecord.getThoughtId());
        
        double quality = 0.0;
        
        if (thoughtRecord.getOutput() != null) {
            int outputLength = thoughtRecord.getOutput().length();
            quality += Math.min(1.0, outputLength / 1000.0) * 0.3;
        }
        
        if (thoughtRecord.getInput() != null && thoughtRecord.getOutput() != null) {
            double similarity = calculateSimilarity(thoughtRecord.getInput(), thoughtRecord.getOutput());
            quality += (1.0 - similarity) * 0.4;
        }
        
        quality += 0.3;
        
        log.debug("思考质量评估完成，质量评分: {}", quality);
        return quality;
    }
}

/**
 * 思考模式分析
 */
class ThoughtPatternAnalysis {
    private boolean isStuck;
    private boolean isProgressing;
    private String pattern;
    private int thoughtCount;
    private Instant analysisTime;

    public boolean isStuck() {
        return isStuck;
    }

    public void setIsStuck(boolean isStuck) {
        this.isStuck = isStuck;
    }

    public boolean isProgressing() {
        return isProgressing;
    }

    public void setIsProgressing(boolean isProgressing) {
        this.isProgressing = isProgressing;
    }

    public String getPattern() {
        return pattern;
    }

    public void setPattern(String pattern) {
        this.pattern = pattern;
    }

    public int getThoughtCount() {
        return thoughtCount;
    }

    public void setThoughtCount(int thoughtCount) {
        this.thoughtCount = thoughtCount;
    }

    public Instant getAnalysisTime() {
        return analysisTime;
    }

    public void setAnalysisTime(Instant analysisTime) {
        this.analysisTime = analysisTime;
    }
}
