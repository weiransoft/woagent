package com.weiransoft.woagent.core.memory.update;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * 更新验证器
 * 验证知识更新的有效性、一致性和可信度
 */
@Component
public class UpdateValidator {

    private static final Logger log = LoggerFactory.getLogger(UpdateValidator.class);

    /**
     * 验证结果
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String message;
        private final double confidence;
        private final Set<String> issues;

        public ValidationResult(boolean valid, String message, double confidence) {
            this.valid = valid;
            this.message = message;
            this.confidence = confidence;
            this.issues = new HashSet<>();
        }

        public boolean isValid() {
            return valid;
        }

        public String getMessage() {
            return message;
        }

        public double getConfidence() {
            return confidence;
        }

        public Set<String> getIssues() {
            return issues;
        }

        public void addIssue(String issue) {
            issues.add(issue);
        }

        @Override
        public String toString() {
            return "ValidationResult{" +
                    "valid=" + valid +
                    ", message='" + message + '\'' +
                    ", confidence=" + confidence +
                    ", issues=" + issues +
                    '}';
        }
    }

    /**
     * 验证更新内容
     * @param currentContent 当前内容
     * @param newContent 新内容
     * @param source 更新来源
     * @param credibility 可信度
     * @return 验证结果
     */
    public ValidationResult validate(String currentContent, String newContent, 
                                    String source, double credibility) {
        log.debug("验证更新：source={}, credibility={}", source, credibility);

        // 基础验证
        if (newContent == null || newContent.trim().isEmpty()) {
            return new ValidationResult(false, "更新内容为空", 0.0);
        }

        if (currentContent == null || currentContent.trim().isEmpty()) {
            return new ValidationResult(true, "新增内容（无当前内容）", credibility);
        }

        // 检查内容是否相同
        if (newContent.trim().equals(currentContent.trim())) {
            return new ValidationResult(false, "内容未发生变化", 0.0);
        }

        // 计算相似度
        double similarity = calculateSimilarity(currentContent, newContent);
        
        // 相似度太高（几乎相同）
        if (similarity > 0.95) {
            ValidationResult result = new ValidationResult(false, "内容变化过小", credibility);
            result.addIssue("相似度：" + String.format("%.2f", similarity));
            return result;
        }

        // 相似度太低（完全不同）
        if (similarity < 0.1) {
            ValidationResult result = new ValidationResult(false, "内容差异过大", credibility * 0.5);
            result.addIssue("相似度：" + String.format("%.2f", similarity));
            result.addIssue("可能是完全无关的内容");
            return result;
        }

        // 验证来源可信度
        if (credibility < 0.5) {
            ValidationResult result = new ValidationResult(false, "来源可信度过低", credibility);
            result.addIssue("可信度：" + credibility);
            return result;
        }

        // 检查内容质量
        ValidationResult qualityCheck = checkContentQuality(newContent);
        if (!qualityCheck.isValid()) {
            return qualityCheck;
        }

        // 综合评分
        double finalConfidence = (similarity * 0.3 + credibility * 0.7) * qualityCheck.getConfidence();
        
        return new ValidationResult(true, "验证通过", finalConfidence);
    }

    /**
     * 计算文本相似度（Jaccard 相似度）
     * @param text1 文本 1
     * @param text2 文本 2
     * @return 相似度
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) return 0.0;
        if (text1.equals(text2)) return 1.0;

        Set<String> words1 = tokenize(text1);
        Set<String> words2 = tokenize(text2);

        if (words1.isEmpty() && words2.isEmpty()) return 1.0;
        if (words1.isEmpty() || words2.isEmpty()) return 0.0;

        Set<String> intersection = new HashSet<>(words1);
        intersection.retainAll(words2);

        Set<String> union = new HashSet<>(words1);
        union.addAll(words2);

        return (double) intersection.size() / union.size();
    }

    /**
     * 文本分词
     * @param text 文本
     * @return 词汇集合
     */
    private Set<String> tokenize(String text) {
        Set<String> words = new HashSet<>();
        if (text == null) return words;
        
        // 简单分词：按空格和标点符号分割
        String[] tokens = text.toLowerCase().split("[\\s\\p{Punct}]+");
        for (String token : tokens) {
            if (!token.isEmpty() && token.length() > 1) {
                words.add(token);
            }
        }
        return words;
    }

    /**
     * 检查内容质量
     * @param content 内容
     * @return 验证结果
     */
    private ValidationResult checkContentQuality(String content) {
        // 检查内容长度
        if (content.length() < 10) {
            return new ValidationResult(false, "内容过短", 0.3);
        }

        // 检查是否包含有效信息（非纯数字、符号）
        String cleaned = content.replaceAll("[\\s\\p{Punct}0-9]", "");
        if (cleaned.isEmpty()) {
            return new ValidationResult(false, "内容无效（纯数字或符号）", 0.0);
        }

        // 检查重复字符（检测垃圾内容）
        if (hasExcessiveRepetition(content)) {
            return new ValidationResult(false, "内容包含过多重复字符", 0.2);
        }

        return new ValidationResult(true, "内容质量良好", 1.0);
    }

    /**
     * 检查是否有过多重复
     * @param content 内容
     * @return 是否有过多重复
     */
    private boolean hasExcessiveRepetition(String content) {
        if (content.length() < 20) return false;
        
        // 检查连续重复字符
        int consecutiveCount = 1;
        int maxConsecutive = 5;
        
        for (int i = 1; i < content.length(); i++) {
            if (content.charAt(i) == content.charAt(i - 1)) {
                consecutiveCount++;
                if (consecutiveCount > maxConsecutive) {
                    return true;
                }
            } else {
                consecutiveCount = 1;
            }
        }
        
        return false;
    }

    /**
     * 批量验证多个更新
     * @param currentContent 当前内容
     * @param updates 更新列表
     * @return 验证结果列表
     */
    public java.util.List<ValidationResult> validateBatch(String currentContent, 
                                                          java.util.List<ExternalDataSource.UpdateContent> updates) {
        java.util.List<ValidationResult> results = new java.util.ArrayList<>();
        
        for (ExternalDataSource.UpdateContent update : updates) {
            ValidationResult result = validate(currentContent, update.getContent(), 
                                             update.getSource(), update.getCredibility());
            results.add(result);
        }
        
        return results;
    }
}
