package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Few-shot 示例管理器
 *
 * 核心功能：
 * 1. 管理任务类型的示例 Prompt
 * 2. 基于当前查询自动选择最相关的示例
 * 3. 管理 Token 预算，避免示例过多超出限制
 *
 * 设计原理：
 * - 每个任务类型关联多个 ExamplePair
 * - 根据输入与示例输入的相似度选择最相关的示例
 * - 示例按相关性排序后取 TopN
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class FewShotExampleManager {

    private static final Logger log = LoggerFactory.getLogger(FewShotExampleManager.class);

    /**
     * 默认最大示例数量
     */
    private static final int DEFAULT_MAX_EXAMPLES = 3;

    /**
     * 默认最大 Token 预算
     */
    private static final int DEFAULT_MAX_TOKEN_BUDGET = 500;

    /**
     * 示例映射表
     * key: 任务类型名称
     * value: 示例列表
     */
    private final Map<String, List<ExamplePair>> examplesByTaskType;

    /**
     * 简单文本相似度计算器
     */
    private final SimpleTextSimilarity similarityCalculator;

    /**
     * 构造函数
     */
    public FewShotExampleManager() {
        this.examplesByTaskType = new ConcurrentHashMap<>();
        this.similarityCalculator = new SimpleTextSimilarity();
        initializeDefaultExamples();
    }

    /**
     * 初始化默认示例
     */
    private void initializeDefaultExamples() {
        // TECHNICAL 任务示例
        addExample(TaskType.TECHNICAL.name(), new ExamplePair(
            "如何实现一个线程安全的单例模式？",
            "可以使用双重检查锁定（Double-Checked Locking）实现：\n\n```java\npublic class Singleton {\n    private static volatile Singleton instance;\n    \n    private Singleton() {}\n    \n    public static Singleton getInstance() {\n        if (instance == null) {\n            synchronized (Singleton.class) {\n                if (instance == null) {\n                    instance = new Singleton();\n                }\n            }\n        }\n        return instance;\n    }\n}\n```\n\n关键点：volatile 关键字防止指令重排序。",
            "technical",
            null
        ));

        // CREATIVE 任务示例
        addExample(TaskType.CREATIVE.name(), new ExamplePair(
            "写一个关于时间旅行的短故事开头",
            "# 时间旅人\n\n2054年的一个雨夜，我站在东京塔的观景台上，手中紧握着一张泛黄的照片。照片里的女孩对我微笑着，那是我从未见过的母亲。\n\n\"你终于来了。\"一个苍老的声音从身后传来。\n\n我转过身，看见一个坐着轮椅的老人。他的眼睛深陷，却闪烁着某种熟悉的光芒。\n\n\"你是...\" 我的声音颤抖着。\n\n\"我是你，\" 他说，\"76岁的你。\"",
            "creative",
            null
        ));

        // COMPLEX 任务示例
        addExample(TaskType.COMPLEX.name(), new ExamplePair(
            "分析电商平台的推荐系统设计要点",
            "# 电商推荐系统分析\n\n## 1. 问题理解\n\n电商推荐系统需要解决：\n- **冷启动问题**：新用户/商品无历史数据\n- **稀疏性问题**：用户-商品矩阵极度稀疏\n- **实时性要求**：需要快速响应用户行为变化\n\n## 2. 核心模块\n\n### 2.1 用户画像\n- 基础属性（年龄、性别、地区）\n- 行为特征（浏览、点击、购买）\n- 兴趣偏好（类目、品牌、价格带）\n\n### 2.2 商品理解\n- 类目层级\n- 标签体系\n- 销量/评分\n\n### 2.3 推荐算法\n- 协同过滤（User-CF, Item-CF）\n- 矩阵分解（SVD, ALS）\n- 深度学习（DIN, DIEN）\n\n## 3. 结论建议\n\n推荐系统应采用多路召回+精排架构，平衡效果与性能。",
            "analysis",
            null
        ));

        log.info("FewShotExampleManager 初始化完成，共加载 {} 个任务类型的示例",
                examplesByTaskType.size());
    }

    /**
     * 添加示例
     *
     * @param taskType 任务类型
     * @param example 示例
     */
    public void addExample(String taskType, ExamplePair example) {
        if (taskType == null || example == null) {
            log.warn("添加示例失败：参数不能为空");
            return;
        }

        examplesByTaskType.computeIfAbsent(taskType, k -> new ArrayList<>()).add(example);
        log.debug("添加示例到任务类型 {}: {}", taskType, example.getDescription());
    }

    /**
     * 获取某任务类型的示例
     *
     * @param taskType 任务类型
     * @return 示例列表
     */
    public List<ExamplePair> getExamples(String taskType) {
        if (taskType == null) {
            return Collections.emptyList();
        }
        return examplesByTaskType.getOrDefault(taskType, Collections.emptyList());
    }

    /**
     * 获取某任务类型的示例数量
     *
     * @param taskType 任务类型
     * @return 示例数量
     */
    public int getExampleCount(String taskType) {
        return getExamples(taskType).size();
    }

    /**
     * 为给定查询选择最相关的示例
     *
     * @param taskType 任务类型
     * @param query 当前查询
     * @param maxExamples 最大示例数量
     * @return 筛选后的示例列表
     */
    public List<ExamplePair> selectRelevantExamples(String taskType, String query, int maxExamples) {
        List<ExamplePair> examples = getExamples(taskType);
        if (examples.isEmpty()) {
            log.debug("任务类型 {} 没有可用示例", taskType);
            return Collections.emptyList();
        }

        if (query == null || query.isEmpty()) {
            return examples.subList(0, Math.min(examples.size(), maxExamples));
        }

        // 计算每个示例与查询的相似度
        List<ScoredExample> scoredExamples = examples.stream()
                .map(example -> new ScoredExample(
                    example,
                    similarityCalculator.calculateSimilarity(query, example.getInput())
                ))
                .sorted((a, b) -> Double.compare(b.similarity, a.similarity))
                .collect(Collectors.toList());

        // 返回 TopN
        return scoredExamples.stream()
                .limit(maxExamples)
                .map(scored -> scored.example)
                .collect(Collectors.toList());
    }

    /**
     * 为给定查询选择最相关的示例（使用 Token 预算限制）
     *
     * @param taskType 任务类型
     * @param query 当前查询
     * @param maxExamples 最大示例数量
     * @param maxTokenBudget 最大 Token 预算
     * @return 筛选后的示例列表
     */
    public List<ExamplePair> selectRelevantExamplesWithBudget(
            String taskType, String query, int maxExamples, int maxTokenBudget) {

        List<ExamplePair> candidates = selectRelevantExamples(taskType, query, maxExamples * 2);
        List<ExamplePair> selected = new ArrayList<>();
        int totalTokens = 0;

        for (ExamplePair example : candidates) {
            int exampleTokens = example.estimateTokens();
            if (selected.size() >= maxExamples) {
                break;
            }
            if (totalTokens + exampleTokens > maxTokenBudget) {
                continue;
            }
            selected.add(example);
            totalTokens += exampleTokens;
        }

        log.debug("Token 预算限制选择: 候选 {} 个, 最终 {} 个, tokens={}/{}",
                candidates.size(), selected.size(), totalTokens, maxTokenBudget);

        return selected;
    }

    /**
     * 构建 Few-shot Prompt
     *
     * @param taskType 任务类型
     * @param query 当前查询
     * @param systemPrompt 系统提示
     * @return Few-shot Prompt
     */
    public String buildFewShotPrompt(String taskType, String query, String systemPrompt) {
        List<ExamplePair> examples = selectRelevantExamples(taskType, query, DEFAULT_MAX_EXAMPLES);

        if (examples.isEmpty()) {
            return systemPrompt;
        }

        StringBuilder sb = new StringBuilder();
        sb.append(systemPrompt).append("\n\n");
        sb.append("## 参考示例\n\n");

        for (int i = 0; i < examples.size(); i++) {
            ExamplePair example = examples.get(i);
            sb.append("**示例 ").append(i + 1).append("**:\n");
            sb.append("**输入**: ").append(example.getInput()).append("\n\n");
            sb.append("**输出**: ").append(example.getOutput()).append("\n\n");
        }

        return sb.toString();
    }

    /**
     * 检查任务类型是否有示例
     *
     * @param taskType 任务类型
     * @return 是否有示例
     */
    public boolean hasExamples(String taskType) {
        return !getExamples(taskType).isEmpty();
    }

    /**
     * 获取所有任务类型
     *
     * @return 任务类型列表
     */
    public Set<String> getAllTaskTypes() {
        return new HashSet<>(examplesByTaskType.keySet());
    }

    /**
     * 清空某任务类型的示例
     *
     * @param taskType 任务类型
     */
    public void clearExamples(String taskType) {
        if (taskType != null) {
            examplesByTaskType.remove(taskType);
            log.debug("清空任务类型 {} 的示例", taskType);
        }
    }

    /**
     * 清空所有示例
     */
    public void clearAllExamples() {
        examplesByTaskType.clear();
        log.info("清空所有示例");
    }

    /**
     * 获取注册的任务类型数量
     *
     * @return 任务类型数量
     */
    public int getTaskTypeCount() {
        return examplesByTaskType.size();
    }

    /**
     * 示例对
     */
    public static class ExamplePair {
        /**
         * 输入
         */
        private final String input;

        /**
         * 输出
         */
        private final String output;

        /**
         * 示例描述（用于日志）
         */
        private final String description;

        /**
         * 元数据
         */
        private final Map<String, Object> metadata;

        /**
         * 构造函数
         */
        public ExamplePair(String input, String output) {
            this(input, output, null, null);
        }

        /**
         * 三参数构造函数（不包含metadata）
         */
        public ExamplePair(String input, String output, String description) {
            this(input, output, description, null);
        }

        /**
         * 全参数构造函数
         */
        public ExamplePair(String input, String output, String description, Map<String, Object> metadata) {
            this.input = input;
            this.output = output;
            this.description = description != null ? description : input.substring(0, Math.min(20, input.length()));
            this.metadata = metadata != null ? metadata : new HashMap<>();
        }

        public String getInput() {
            return input;
        }

        public String getOutput() {
            return output;
        }

        public String getDescription() {
            return description;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        /**
         * 估算 Token 数量
         */
        public int estimateTokens() {
            String text = input + output;
            int charCount = text.length();
            int chineseCount = (int) text.chars()
                    .filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)
                    .count();
            int englishCount = charCount - chineseCount;
            return (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
        }

        @Override
        public String toString() {
            return "ExamplePair{" +
                    "description='" + description + '\'' +
                    ", tokens=" + estimateTokens() +
                    '}';
        }
    }

    /**
     * 简单文本相似度计算器
     * 基于词集合的 Jaccard 相似度
     */
    private static class SimpleTextSimilarity {

        /**
         * 计算两个文本的相似度
         *
         * @param text1 文本1
         * @param text2 文本2
         * @return 相似度 (0-1)
         */
        public double calculateSimilarity(String text1, String text2) {
            if (text1 == null || text2 == null) {
                return 0.0;
            }

            Set<String> words1 = extractWords(text1);
            Set<String> words2 = extractWords(text2);

            if (words1.isEmpty() || words2.isEmpty()) {
                return 0.0;
            }

            // Jaccard 相似度
            Set<String> intersection = new HashSet<>(words1);
            intersection.retainAll(words2);

            Set<String> union = new HashSet<>(words1);
            union.addAll(words2);

            return (double) intersection.size() / union.size();
        }

        /**
         * 提取文本中的词集合
         */
        private Set<String> extractWords(String text) {
            Set<String> words = new HashSet<>();
            // 简单的中英文分词
            // 中文：按字符分解
            // 英文：按空格和标点分解
            StringBuilder currentWord = new StringBuilder();

            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);

                if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN) {
                    // 中文字符，作为独立词
                    if (currentWord.length() > 0) {
                        words.add(currentWord.toString().toLowerCase());
                        currentWord = new StringBuilder();
                    }
                    words.add(String.valueOf(c));
                } else if (Character.isLetterOrDigit(c)) {
                    currentWord.append(c);
                } else {
                    if (currentWord.length() > 0) {
                        words.add(currentWord.toString().toLowerCase());
                        currentWord = new StringBuilder();
                    }
                }
            }

            if (currentWord.length() > 0) {
                words.add(currentWord.toString().toLowerCase());
            }

            return words;
        }
    }

    /**
     * 带评分的示例
     */
    private static class ScoredExample {
        final ExamplePair example;
        final double similarity;

        ScoredExample(ExamplePair example, double similarity) {
            this.example = example;
            this.similarity = similarity;
        }
    }
}