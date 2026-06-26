package com.weiransoft.woagent.business.observability.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * LLM 响应解析器
 * 
 * 用于解析大模型返回的分析报告，提取结构化的发现、建议、根因等信息
 */
@Component
public class LLMResponseParser {
    
    private static final Logger log = LoggerFactory.getLogger(LLMResponseParser.class);
    
    /**
     * 解析发现列表
     * 
     * @param content LLM 响应内容
     * @return 发现列表
     */
    public List<Finding> parseFindings(String content) {
        List<Finding> findings = new ArrayList<>();
        
        if (content == null || content.isEmpty()) {
            return findings;
        }
        
        // 使用简单直接的字符串查找方法
        // 查找"发现的问题:"或"发现:"到下一个section marker 之间的内容
        int startIndex = findSectionStart(content, new String[]{"发现的问题", "发现", "问题列表"});
        if (startIndex == -1) {
            log.debug("未找到问题发现部分，尝试逐行解析");
            return parseFindingsLineByLine(content);
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"优化建议", "建议", "预期效果", "总结", "促成因素"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String findingsSection = content.substring(startIndex, endIndex);
        
        // 逐行解析
        String[] lines = findingsSection.split("\\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            
            // 跳过标题行 (包含冒号的行)
            if (line.contains(":") || line.contains(":")) {
                continue;
            }
            
            // 匹配列表项 (1. 2. 3. 或 - 或 *)
            if (line.matches("^[\\d\\-\\*]+[\\.\\)\\s]+.*")) {
                Finding finding = new Finding();
                finding.setFindingId(UUID.randomUUID().toString());
                finding.setFoundAt(Instant.now());
                
                String title = line.replaceFirst("^[\\d\\-\\*]+[\\.\\)\\s]+", "").trim();
                finding.setTitle(title);
                
                // 根据关键词判断类型和严重级别
                categorizeFinding(finding, title);
                
                findings.add(finding);
            }
        }
        
        log.info("从 LLM 响应中解析出 {} 个发现", findings.size());
        return findings;
    }
    
    /**
     * 根据关键词对发现进行分类
     */
    private void categorizeFinding(Finding finding, String title) {
        // 按优先级顺序判断类型
        if (title.contains("瓶颈")) {
            finding.setType(Finding.FindingType.BOTTLENECK);
            finding.setSeverity(Finding.Severity.HIGH);
        } else if (title.contains("性能") || title.contains("慢") || title.contains("延迟")) {
            finding.setType(Finding.FindingType.PERFORMANCE_ISSUE);
            finding.setSeverity(Finding.Severity.MEDIUM);
        } else if (title.contains("错误") || title.contains("异常") || title.contains("失败")) {
            finding.setType(Finding.FindingType.ERROR);
            finding.setSeverity(Finding.Severity.HIGH);
        } else if (title.contains("警告")) {
            finding.setType(Finding.FindingType.WARNING);
            finding.setSeverity(Finding.Severity.LOW);
        } else if (title.contains("优化") || title.contains("改进") || title.contains("建议")) {
            finding.setType(Finding.FindingType.OPTIMIZATION_OPPORTUNITY);
            finding.setSeverity(Finding.Severity.INFO);
        } else {
            finding.setType(Finding.FindingType.ERROR);
            finding.setSeverity(Finding.Severity.MEDIUM);
        }
    }
    
    /**
     * 查找部分起始位置
     */
    private int findSectionStart(String content, String[] keywords) {
        for (String keyword : keywords) {
            int index = content.indexOf(keyword);
            if (index != -1) {
                // 跳过关键词和冒号、空白
                int afterKeyword = index + keyword.length();
                while (afterKeyword < content.length() && 
                       (content.charAt(afterKeyword) == ':' || 
                        content.charAt(afterKeyword) == ':' ||
                        Character.isWhitespace(content.charAt(afterKeyword)))) {
                    afterKeyword++;
                }
                return afterKeyword;
            }
        }
        return -1;
    }
    
    /**
     * 查找部分结束位置
     */
    private int findSectionEnd(String content, int startIndex, String[] markers) {
        int minIndex = -1;
        for (String marker : markers) {
            int index = content.indexOf(marker, startIndex);
            if (index != -1) {
                if (minIndex == -1 || index < minIndex) {
                    minIndex = index;
                }
            }
        }
        return minIndex;
    }
    
    /**
     * 逐行解析发现 (备用方法)
     */
    private List<Finding> parseFindingsLineByLine(String content) {
        List<Finding> findings = new ArrayList<>();
        String[] lines = content.split("\\n");
        
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.length() < 5) {
                continue;
            }
            
            // 检查是否包含问题关键词
            if (line.contains("问题") || line.contains("发现") || 
                line.contains("异常") || line.contains("错误")) {
                
                Finding finding = new Finding();
                finding.setFindingId(UUID.randomUUID().toString());
                finding.setTitle(line);
                finding.setDescription(line);
                finding.setFoundAt(Instant.now());
                finding.setType(Finding.FindingType.ERROR);
                finding.setSeverity(Finding.Severity.MEDIUM);
                
                findings.add(finding);
            }
        }
        
        return findings;
    }
    
    /**
     * 解析建议列表
     * 
     * @param content LLM 响应内容
     * @return 建议列表
     */
    public List<String> parseRecommendations(String content) {
        List<String> recommendations = new ArrayList<>();
        
        if (content == null || content.isEmpty()) {
            return recommendations;
        }
        
        // 查找"优化建议:"或"建议:"到下一个 section marker 之间的内容
        int startIndex = findSectionStart(content, new String[]{"优化建议", "建议", "改进方案", "改进建议"});
        if (startIndex == -1) {
            log.debug("未找到明确的建议部分");
            return recommendations;
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"预期效果", "总结", "促成因素", "建议措施"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String recommendationsSection = content.substring(startIndex, endIndex);
        
        // 逐行解析
        String[] lines = recommendationsSection.split("\\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            
            // 跳过标题行
            if (line.contains(":") || line.contains(":")) {
                continue;
            }
            
            // 移除列表标记
            String recommendation = line.replaceFirst("^[\\d\\-\\*]+[\\.\\)\\s]+", "").trim();
            if (!recommendation.isEmpty() && recommendation.length() >= 2) {
                recommendations.add(recommendation);
            }
        }
        
        log.info("从 LLM 响应中解析出 {} 个建议", recommendations.size());
        return recommendations;
    }
    
    /**
     * 解析根因
     * 
     * @param content LLM 响应内容
     * @return 根因描述
     */
    public String parseRootCause(String content) {
        if (content == null || content.isEmpty()) {
            return "未找到根本原因";
        }
        
        // 查找"根本原因:"或"根因:"到下一个 section marker 之间的内容
        int startIndex = findSectionStart(content, new String[]{"根本原因", "根因", "主要原因"});
        if (startIndex == -1) {
            log.debug("未找到明确的根因部分");
            return "未找到根本原因";
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"促成因素", "建议措施", "预防措施", "优化建议"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String rootCause = content.substring(startIndex, endIndex).trim();
        
        if (rootCause.isEmpty()) {
            return "未找到根本原因";
        }
        
        log.info("解析出根因：{}", rootCause.substring(0, Math.min(50, rootCause.length())));
        return rootCause;
    }
    
    /**
     * 解析促成因素列表
     * 
     * @param content LLM 响应内容
     * @return 促成因素列表
     */
    public List<String> parseContributingFactors(String content) {
        List<String> factors = new ArrayList<>();
        
        if (content == null || content.isEmpty()) {
            return factors;
        }
        
        // 查找"促成因素:"到下一个 section marker 之间的内容
        int startIndex = findSectionStart(content, new String[]{"促成因素", "相关因素", "影响因素"});
        if (startIndex == -1) {
            log.debug("未找到促成因素部分");
            return factors;
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"建议措施", "解决方案", "预防措施", "优化建议"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String factorsSection = content.substring(startIndex, endIndex);
        
        // 逐行解析
        String[] lines = factorsSection.split("\\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            
            // 跳过标题行
            if (line.contains(":") || line.contains(":")) {
                continue;
            }
            
            // 移除列表标记
            String factor = line.replaceFirst("^[\\d\\-\\*]+[\\.\\)\\s]+", "").trim();
            if (!factor.isEmpty() && factor.length() >= 2) {
                factors.add(factor);
            }
        }
        
        log.info("从 LLM 响应中解析出 {} 个促成因素", factors.size());
        return factors;
    }
    
    /**
     * 解析建议措施列表
     * 
     * @param content LLM 响应内容
     * @return 建议措施列表
     */
    public List<RootCauseAnalysis.RecommendedAction> parseRecommendedActions(String content) {
        List<RootCauseAnalysis.RecommendedAction> actions = new ArrayList<>();
        
        if (content == null || content.isEmpty()) {
            return actions;
        }
        
        // 查找"建议措施:"到下一个 section marker 之间的内容
        int startIndex = findSectionStart(content, new String[]{"建议措施", "解决方案", "改进措施"});
        if (startIndex == -1) {
            log.debug("未找到建议措施部分");
            return actions;
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"预防措施", "预期效果", "总结"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String actionsSection = content.substring(startIndex, endIndex);
        
        // 逐行解析
        String[] lines = actionsSection.split("\\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            
            // 跳过标题行
            if (line.contains(":") || line.contains(":")) {
                continue;
            }
            
            // 移除列表标记
            String actionDesc = line.replaceFirst("^[\\d\\-\\*]+[\\.\\)\\s]+", "").trim();
            if (!actionDesc.isEmpty() && actionDesc.length() >= 2) {
                RootCauseAnalysis.RecommendedAction action = new RootCauseAnalysis.RecommendedAction();
                action.setDescription(actionDesc);
                action.setPriority(getPriorityFromDescription(actionDesc));
                action.setEstimatedTime("未指定");
                action.setExpectedOutcome("性能提升");
                actions.add(action);
            }
        }
        
        log.info("从 LLM 响应中解析出 {} 个建议措施", actions.size());
        return actions;
    }
    
    /**
     * 从描述中提取优先级
     */
    private String getPriorityFromDescription(String description) {
        if (description.contains("短期") || description.contains("立即")) {
            return "HIGH";
        } else if (description.contains("中期")) {
            return "MEDIUM";
        } else if (description.contains("长期")) {
            return "LOW";
        }
        return "MEDIUM";
    }
    
    /**
     * 解析摘要
     * 
     * @param content LLM 响应内容
     * @return 摘要
     */
    public String parseSummary(String content) {
        if (content == null || content.isEmpty()) {
            return "无摘要";
        }
        
        // 尝试查找"总体情况概述"或"摘要"部分
        int startIndex = findSectionStart(content, new String[]{"总体情况概述", "摘要", "总结"});
        if (startIndex == -1) {
            // 如果没有明确的摘要部分，返回第一行非空内容
            String[] lines = content.split("\\n");
            for (String line : lines) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    return line.substring(0, Math.min(100, line.length()));
                }
            }
            return "无摘要";
        }
        
        int endIndex = findSectionEnd(content, startIndex, new String[]{"发现的问题", "优化建议", "根本原因"});
        if (endIndex == -1) {
            endIndex = content.length();
        }
        
        String summary = content.substring(startIndex, endIndex).trim();
        return summary.isEmpty() ? "无摘要" : summary;
    }
}
