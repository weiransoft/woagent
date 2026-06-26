package com.weiransoft.woagent.core.memory.classification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 知识分类器
 * 负责对知识进行层次化分类
 *
 * 支持的分类体系：
 * - 通用知识 (General Knowledge)
 * - 行业知识 (Industry Knowledge)
 * - 企业知识 (Enterprise Knowledge)
 * - 智能体群组知识 (Agent Group Knowledge)
 * - 项目/任务知识 (Project/Task Knowledge)
 */
@Component
public class KnowledgeClassifier {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeClassifier.class);

    /**
     * 知识分类级别
     */
    public enum ClassificationLevel {
        /**
         * 通用知识
         */
        GENERAL("通用知识", "General Knowledge", 1),

        /**
         * 行业知识
         */
        INDUSTRY("行业知识", "Industry Knowledge", 2),

        /**
         * 企业知识
         */
        ENTERPRISE("企业知识", "Enterprise Knowledge", 3),

        /**
         * 智能体群组知识
         */
        AGENT_GROUP("智能体群组知识", "Agent Group Knowledge", 4),

        /**
         * 项目/任务知识
         */
        PROJECT_TASK("项目/任务知识", "Project/Task Knowledge", 5);

        private final String name;
        private final String englishName;
        private final int level;

        ClassificationLevel(String name, String englishName, int level) {
            this.name = name;
            this.englishName = englishName;
            this.level = level;
        }

        public String getName() {
            return name;
        }

        public String getEnglishName() {
            return englishName;
        }

        public int getLevel() {
            return level;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * 分类结果
     */
    public static class ClassificationResult {
        private final ClassificationLevel level;
        private final String category;
        private final double confidence;
        private final List<String> keywords;

        public ClassificationResult(ClassificationLevel level, String category, double confidence, List<String> keywords) {
            this.level = level;
            this.category = category;
            this.confidence = confidence;
            this.keywords = keywords;
        }

        public ClassificationLevel getLevel() {
            return level;
        }

        public String getCategory() {
            return category;
        }

        public double getConfidence() {
            return confidence;
        }

        public List<String> getKeywords() {
            return keywords;
        }

        @Override
        public String toString() {
            return "ClassificationResult{" +
                    "level=" + level +
                    ", category='" + category + '\'' +
                    ", confidence=" + confidence +
                    ", keywords=" + keywords +
                    '}';
        }
    }

    /**
     * 分类规则
     */
    public static class ClassificationRule {
        private final ClassificationLevel level;
        private final String category;
        private final Pattern pattern;
        private final double weight;

        public ClassificationRule(ClassificationLevel level, String category, String regex, double weight) {
            this.level = level;
            this.category = category;
            this.pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
            this.weight = weight;
        }

        public ClassificationLevel getLevel() {
            return level;
        }

        public String getCategory() {
            return category;
        }

        public Pattern getPattern() {
            return pattern;
        }

        public double getWeight() {
            return weight;
        }
    }

    /**
     * 分类规则列表
     */
    private final List<ClassificationRule> classificationRules;

    /**
     * 分类缓存
     */
    private final Map<String, ClassificationResult> classificationCache;

    /**
     * 缓存大小限制
     */
    private static final int MAX_CACHE_SIZE = 1000;

    public KnowledgeClassifier() {
        this.classificationRules = new ArrayList<>();
        this.classificationCache = new ConcurrentHashMap<>();
        initializeRules();
    }

    /**
     * 初始化分类规则
     */
    private void initializeRules() {
        // 通用知识规则
        addRule(ClassificationLevel.GENERAL, "基础常识", "(常识|基本知识|基础概念|通用规则|普遍真理)", 0.8);
        addRule(ClassificationLevel.GENERAL, "通用技能", "(技能|能力|方法|技巧|通用工具)", 0.7);
        addRule(ClassificationLevel.GENERAL, "跨领域知识", "(跨领域|多学科|综合知识|通用原理)", 0.6);

        // 行业知识规则
        addRule(ClassificationLevel.INDUSTRY, "行业规范", "(行业规范|标准|准则|行业规则|行业标准)", 0.9);
        addRule(ClassificationLevel.INDUSTRY, "最佳实践", "(最佳实践|行业经验|成功案例|行业方法)", 0.8);
        addRule(ClassificationLevel.INDUSTRY, "行业动态", "(行业动态|行业趋势|市场分析|行业报告)", 0.7);

        // 企业知识规则
        addRule(ClassificationLevel.ENTERPRISE, "企业文化", "(企业文化|企业价值观|企业精神|企业理念)", 0.9);
        addRule(ClassificationLevel.ENTERPRISE, "内部流程", "(流程|工作流程|业务流程|内部制度)", 0.8);
        addRule(ClassificationLevel.ENTERPRISE, "组织架构", "(组织架构|部门设置|岗位职责|公司结构)", 0.8);

        // 智能体群组知识规则
        addRule(ClassificationLevel.AGENT_GROUP, "团队协作", "(团队协作|协作方式|团队规则|群组规范)", 0.8);
        addRule(ClassificationLevel.AGENT_GROUP, "角色职责", "(角色|职责|任务分配|工作内容)", 0.7);
        addRule(ClassificationLevel.AGENT_GROUP, "共享经验", "(经验分享|群组经验|团队知识|协作案例)", 0.6);

        // 项目/任务知识规则
        addRule(ClassificationLevel.PROJECT_TASK, "项目背景", "(项目背景|项目介绍|项目概述|项目目标)", 0.8);
        addRule(ClassificationLevel.PROJECT_TASK, "需求文档", "(需求|需求文档|功能需求|用户需求)", 0.9);
        addRule(ClassificationLevel.PROJECT_TASK, "技术决策", "(技术决策|技术方案|架构设计|技术选型)", 0.8);
        addRule(ClassificationLevel.PROJECT_TASK, "任务产出", "(产出|成果|交付物|任务结果)", 0.7);

        log.info("知识分类规则初始化完成，共 {} 条规则", classificationRules.size());
    }

    /**
     * 添加分类规则
     */
    public void addRule(ClassificationLevel level, String category, String regex, double weight) {
        classificationRules.add(new ClassificationRule(level, category, regex, weight));
    }

    /**
     * 对知识内容进行分类
     * @param content 知识内容
     * @return 分类结果
     */
    public Mono<ClassificationResult> classify(String content) {
        return Mono.fromCallable(() -> {
            // 检查缓存
            if (classificationCache.containsKey(content)) {
                log.debug("使用缓存的分类结果");
                return classificationCache.get(content);
            }

            // 计算分类得分
            Map<ClassificationLevel, Double> levelScores = new EnumMap<>(ClassificationLevel.class);
            Map<ClassificationLevel, String> levelCategories = new EnumMap<>(ClassificationLevel.class);
            Map<ClassificationLevel, List<String>> levelKeywords = new EnumMap<>(ClassificationLevel.class);

            // 初始化得分
            for (ClassificationLevel level : ClassificationLevel.values()) {
                levelScores.put(level, 0.0);
                levelKeywords.put(level, new ArrayList<>());
            }

            // 应用规则
            for (ClassificationRule rule : classificationRules) {
                if (rule.getPattern().matcher(content).find()) {
                    double score = rule.getWeight();
                    ClassificationLevel level = rule.getLevel();
                    
                    // 更新得分
                    double currentScore = levelScores.get(level);
                    levelScores.put(level, currentScore + score);
                    
                    // 更新分类
                    if (!levelCategories.containsKey(level) || score > currentScore) {
                        levelCategories.put(level, rule.getCategory());
                    }

                    // 提取关键词
                    levelKeywords.get(level).add(rule.getCategory());
                }
            }

            // 找出得分最高的分类
            ClassificationLevel bestLevel = ClassificationLevel.GENERAL;
            double bestScore = 0.0;

            for (Map.Entry<ClassificationLevel, Double> entry : levelScores.entrySet()) {
                if (entry.getValue() > bestScore) {
                    bestScore = entry.getValue();
                    bestLevel = entry.getKey();
                }
            }

            // 计算置信度
            double confidence = calculateConfidence(bestScore, levelScores.values());

            // 获取分类和关键词
            String category = levelCategories.getOrDefault(bestLevel, "未分类");
            List<String> keywords = levelKeywords.get(bestLevel);

            // 创建分类结果
            ClassificationResult result = new ClassificationResult(
                    bestLevel,
                    category,
                    confidence,
                    keywords
            );

            // 缓存结果
            if (classificationCache.size() >= MAX_CACHE_SIZE) {
                // 移除最旧的缓存项
                String oldestKey = classificationCache.keySet().iterator().next();
                classificationCache.remove(oldestKey);
            }
            classificationCache.put(content, result);

            log.debug("分类结果: {}", result);
            return result;
        });
    }

    /**
     * 计算分类置信度
     */
    private double calculateConfidence(double bestScore, Collection<Double> allScores) {
        if (bestScore == 0) {
            return 0.5; // 默认置信度
        }

        double totalScore = allScores.stream().mapToDouble(Double::doubleValue).sum();
        if (totalScore == 0) {
            return 0.5;
        }

        double confidence = bestScore / totalScore;
        // 归一化到 0-1 范围
        return Math.min(1.0, Math.max(0.1, confidence));
    }

    /**
     * 批量分类
     * @param contents 内容列表
     * @return 分类结果列表
     */
    public Mono<List<ClassificationResult>> classifyBatch(List<String> contents) {
        return Mono.fromCallable(() -> {
            List<ClassificationResult> results = new ArrayList<>();
            for (String content : contents) {
                ClassificationResult result = classify(content).block();
                results.add(result);
            }
            return results;
        });
    }

    /**
     * 验证分类结果
     * @param result 分类结果
     * @param content 原始内容
     * @return 验证结果
     */
    public Mono<Boolean> validateClassification(ClassificationResult result, String content) {
        return Mono.fromCallable(() -> {
            // 简单验证：检查分类结果是否合理
            double confidence = result.getConfidence();
            return confidence >= 0.3; // 最低置信度要求
        });
    }

    /**
     * 获取分类体系
     * @return 分类级别列表
     */
    public List<ClassificationLevel> getClassificationLevels() {
        return Arrays.asList(ClassificationLevel.values());
    }

    /**
     * 清除分类缓存
     */
    public void clearCache() {
        classificationCache.clear();
        log.info("分类缓存已清除");
    }

    /**
     * 获取缓存大小
     * @return 缓存大小
     */
    public int getCacheSize() {
        return classificationCache.size();
    }
}
