package com.weiransoft.woagent.business.swarm.planning;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动态规划引擎
 * LLM 驱动的任务分解和工作流生成
 * 
 * 根据智能代理集群模块 PRD，DynamicPlanningEngine 负责：
 * - 智能分解复杂任务
 * - 动态调整工作流
 * - 预测任务完成时间
 * - 利用知识库和经验库
 */
@Component
public class DynamicPlanningEngine {

    private static final Logger logger = LoggerFactory.getLogger(DynamicPlanningEngine.class);

    /**
     * 知识库
     */
    private final KnowledgeBase knowledgeBase;

    /**
     * 经验库
     */
    private final ExperienceStore experienceStore;

    /**
     * 规划缓存
     */
    private final Map<String, CachedPlan> planningCache;

    /**
     * 构造方法
     */
    public DynamicPlanningEngine() {
        this.knowledgeBase = new KnowledgeBase();
        this.experienceStore = new ExperienceStore();
        this.planningCache = new ConcurrentHashMap<>();
    }

    /**
     * 生成工作流
     *
     * @param taskDescription 任务描述
     * @param constraints 工作流约束
     * @return 生成的工作流 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_START,
            message = "动态生成工作流: #taskDescription",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "dynamic-planning-engine"
    )
    public Mono<GeneratedWorkflow> generateWorkflow(String taskDescription,
                                                     WorkflowConstraints constraints) {
        return Mono.fromCallable(() -> {
            if (taskDescription == null || taskDescription.trim().isEmpty()) {
                throw new IllegalArgumentException("任务描述不能为空");
            }

            logger.info("生成工作流: {}", taskDescription.substring(0, Math.min(50, taskDescription.length())));

            // 检查缓存
            String cacheKey = generateCacheKey(taskDescription, constraints);
            CachedPlan cached = planningCache.get(cacheKey);
            if (cached != null && !cached.isExpired()) {
                logger.debug("使用缓存的规划结果");
                return cached.getWorkflow();
            }

            // 分析任务复杂度
            TaskComplexity complexity = analyzeComplexity(taskDescription);

            // 生成工作流
            GeneratedWorkflow workflow = doGenerateWorkflow(taskDescription, constraints, complexity);

            // 缓存结果
            planningCache.put(cacheKey, new CachedPlan(workflow, Duration.ofHours(1)));

            return workflow;
        });
    }

    /**
     * 调整工作流
     * 
     * @param workflowId 工作流 ID
     * @param adjustmentReason 调整原因
     * @param context 调整上下文
     * @return 工作流调整 Mono
     */
    public Mono<WorkflowAdjustment> adjustWorkflow(String workflowId, String adjustmentReason,
                                                    AdjustmentContext context) {
        return Mono.fromCallable(() -> {
            logger.info("调整工作流: {} (原因: {})", workflowId, adjustmentReason);

            WorkflowAdjustment adjustment = new WorkflowAdjustment();
            adjustment.setWorkflowId(workflowId);
            adjustment.setReason(adjustmentReason);
            adjustment.setTimestamp(Instant.now());

            // 分析调整需求
            List<AdjustmentAction> actions = analyzeAdjustmentNeeds(workflowId, adjustmentReason, context);
            adjustment.setActions(actions);

            // 记录经验
            experienceStore.recordAdjustment(workflowId, adjustmentReason, actions);

            return adjustment;
        });
    }

    /**
     * 预测完成时间
     * 
     * @param workflowId 工作流 ID
     * @return 完成预测 Mono
     */
    public Mono<CompletionPrediction> predictCompletion(String workflowId) {
        return Mono.fromCallable(() -> {
            CompletionPrediction prediction = new CompletionPrediction();
            prediction.setWorkflowId(workflowId);
            prediction.setPredictionTime(Instant.now());

            // 基于历史数据预测
            List<HistoricalData> history = experienceStore.getWorkflowHistory(workflowId);
            if (!history.isEmpty()) {
                double avgDuration = history.stream()
                        .mapToLong(HistoricalData::getDurationMs)
                        .average()
                        .orElse(0);

                prediction.setEstimatedDurationMs((long) avgDuration);
                prediction.setConfidence(calculateConfidence(history));
            } else {
                // 使用默认预测
                prediction.setEstimatedDurationMs(300000); // 5 分钟
                prediction.setConfidence(0.5);
            }

            return prediction;
        });
    }

    /**
     * 分解任务
     * 
     * @param parentTask 父任务描述
     * @param complexity 任务复杂度
     * @return 任务分解 Mono
     */
    public Mono<TaskDecomposition> decomposeTask(String parentTask, TaskComplexity complexity) {
        return Mono.fromCallable(() -> {
            logger.info("分解任务: {}", parentTask.substring(0, Math.min(50, parentTask.length())));

            TaskDecomposition decomposition = new TaskDecomposition();
            decomposition.setParentTask(parentTask);
            decomposition.setComplexity(complexity);
            decomposition.setTimestamp(Instant.now());

            // 根据复杂度决定分解策略
            List<SubTask> subTasks;
            switch (complexity.getLevel()) {
                case LOW:
                    subTasks = decomposeSimple(parentTask);
                    break;
                case MEDIUM:
                    subTasks = decomposeMedium(parentTask);
                    break;
                case HIGH:
                    subTasks = decomposeComplex(parentTask);
                    break;
                case VERY_HIGH:
                    subTasks = decomposeVeryComplex(parentTask);
                    break;
                default:
                    subTasks = decomposeSimple(parentTask);
            }

            decomposition.setSubTasks(subTasks);
            decomposition.setEstimatedTotalDuration(
                    subTasks.stream()
                            .mapToLong(SubTask::getEstimatedDurationMs)
                            .sum());

            return decomposition;
        });
    }

    /**
     * 获取规划建议
     * 
     * @param taskDescription 任务描述
     * @return 规划建议 Mono
     */
    public Mono<PlanningSuggestion> getPlanningSuggestion(String taskDescription) {
        return Mono.fromCallable(() -> {
            PlanningSuggestion suggestion = new PlanningSuggestion();
            suggestion.setTaskDescription(taskDescription);

            // 查询知识库
            List<KnowledgeEntry> relevantKnowledge = knowledgeBase.search(taskDescription);
            suggestion.setRelevantKnowledge(relevantKnowledge);

            // 查询经验库
            List<ExperienceEntry> similarExperiences = experienceStore.findSimilar(taskDescription);
            suggestion.setSimilarExperiences(similarExperiences);

            // 生成建议
            List<String> recommendations = generateRecommendations(relevantKnowledge, similarExperiences);
            suggestion.setRecommendations(recommendations);

            return suggestion;
        });
    }

    // ==================== 私有方法 ====================

    /**
     * 执行工作流生成
     */
    private GeneratedWorkflow doGenerateWorkflow(String taskDescription, 
                                                  WorkflowConstraints constraints,
                                                  TaskComplexity complexity) {
        GeneratedWorkflow workflow = new GeneratedWorkflow();
        workflow.setTaskDescription(taskDescription);
        workflow.setConstraints(constraints);
        workflow.setComplexity(complexity);
        workflow.setGeneratedAt(Instant.now());

        // 生成阶段
        List<GeneratedPhase> phases = generatePhases(taskDescription, complexity, constraints);
        workflow.setPhases(phases);

        // 生成依赖关系
        Map<String, List<String>> dependencies = generateDependencies(phases);
        workflow.setDependencies(dependencies);

        // 估算总时间
        long totalDuration = phases.stream()
                .mapToLong(GeneratedPhase::getEstimatedDurationMs)
                .sum();
        workflow.setEstimatedTotalDurationMs(totalDuration);

        return workflow;
    }

    /**
     * 分析任务复杂度
     */
    private TaskComplexity analyzeComplexity(String taskDescription) {
        TaskComplexity complexity = new TaskComplexity();

        // 增强的启发式分析
        int wordCount = taskDescription.split("\\s+").length;
        int sentenceCount = taskDescription.split("[.!?]+").length;

        // 检查关键词
        boolean hasMultipleSteps = taskDescription.contains("然后") || 
                                   taskDescription.contains("接着") ||
                                   taskDescription.contains("之后") ||
                                   taskDescription.contains("步骤") ||
                                   taskDescription.contains("流程");
        boolean hasConditions = taskDescription.contains("如果") || 
                                taskDescription.contains("当") ||
                                taskDescription.contains("条件") ||
                                taskDescription.contains("判断") ||
                                taskDescription.contains("是否");
        boolean hasIterations = taskDescription.contains("循环") || 
                                taskDescription.contains("重复") ||
                                taskDescription.contains("遍历") ||
                                taskDescription.contains("批量") ||
                                taskDescription.contains("处理所有");
        boolean hasDependencies = taskDescription.contains("依赖") ||
                                 taskDescription.contains("关联") ||
                                 taskDescription.contains("基于");
        boolean hasResourceRequirements = taskDescription.contains("资源") ||
                                         taskDescription.contains("计算") ||
                                         taskDescription.contains("存储") ||
                                         taskDescription.contains("网络");
        boolean hasTimeConstraints = taskDescription.contains("时间") ||
                                    taskDescription.contains("截止") ||
                                    taskDescription.contains("期限") ||
                                    taskDescription.contains("紧急");

        // 计算复杂度分数
        int score = 0;
        score += Math.min(wordCount / 20, 3); // 文本长度
        score += Math.min(sentenceCount / 3, 2); // 句子数量
        score += hasMultipleSteps ? 2 : 0; // 多步骤
        score += hasConditions ? 2 : 0; // 条件判断
        score += hasIterations ? 2 : 0; // 循环迭代
        score += hasDependencies ? 1 : 0; // 依赖关系
        score += hasResourceRequirements ? 1 : 0; // 资源需求
        score += hasTimeConstraints ? 1 : 0; // 时间约束

        // 设置复杂度级别
        if (score <= 3) {
            complexity.setLevel(TaskComplexity.ComplexityLevel.LOW);
        } else if (score <= 6) {
            complexity.setLevel(TaskComplexity.ComplexityLevel.MEDIUM);
        } else if (score <= 9) {
            complexity.setLevel(TaskComplexity.ComplexityLevel.HIGH);
        } else {
            complexity.setLevel(TaskComplexity.ComplexityLevel.VERY_HIGH);
        }

        complexity.setScore(score);
        complexity.setFactors(Map.of(
                "wordCount", wordCount,
                "sentenceCount", sentenceCount,
                "hasMultipleSteps", hasMultipleSteps,
                "hasConditions", hasConditions,
                "hasIterations", hasIterations,
                "hasDependencies", hasDependencies,
                "hasResourceRequirements", hasResourceRequirements,
                "hasTimeConstraints", hasTimeConstraints
        ));

        return complexity;
    }

    /**
     * 生成阶段
     */
    private List<GeneratedPhase> generatePhases(String taskDescription, 
                                                 TaskComplexity complexity,
                                                 WorkflowConstraints constraints) {
        List<GeneratedPhase> phases = new ArrayList<>();

        // 根据复杂度生成不同数量的阶段
        int phaseCount;
        switch (complexity.getLevel()) {
            case LOW:
                phaseCount = 1;
                break;
            case MEDIUM:
                phaseCount = 2;
                break;
            case HIGH:
                phaseCount = 3;
                break;
            case VERY_HIGH:
                phaseCount = 4;
                break;
            default:
                phaseCount = 2;
        }

        // 生成阶段
        String[] phaseNames = {"分析", "设计", "实现", "验证"};
        String[] phaseDescriptions = {
                "分析任务需求和约束条件",
                "设计解决方案和执行计划",
                "实现具体功能和逻辑",
                "验证结果并确保质量"
        };

        for (int i = 0; i < phaseCount; i++) {
            GeneratedPhase phase = new GeneratedPhase();
            phase.setPhaseId(UUID.randomUUID().toString());
            phase.setName(phaseNames[i]);
            phase.setDescription(phaseDescriptions[i]);
            phase.setOrder(i);
            phase.setEstimatedDurationMs(60000L * (i + 1)); // 递增的时间估算

            // 分配智能体类型
            phase.setRequiredAgentTypes(List.of("worker"));

            phases.add(phase);
        }

        return phases;
    }

    /**
     * 生成依赖关系
     */
    private Map<String, List<String>> generateDependencies(List<GeneratedPhase> phases) {
        Map<String, List<String>> dependencies = new HashMap<>();

        for (int i = 1; i < phases.size(); i++) {
            String currentPhaseId = phases.get(i).getPhaseId();
            String previousPhaseId = phases.get(i - 1).getPhaseId();
            dependencies.put(currentPhaseId, List.of(previousPhaseId));
        }

        return dependencies;
    }

    /**
     * 分析调整需求
     */
    private List<AdjustmentAction> analyzeAdjustmentNeeds(String workflowId, 
                                                          String reason,
                                                          AdjustmentContext context) {
        List<AdjustmentAction> actions = new ArrayList<>();

        // 增强的调整逻辑
        if (reason.contains("超时") || reason.contains("延迟")) {
            // 分析延迟原因
            Object delayReasonObj = context != null ? context.getMetrics().getOrDefault("delayReason", "unknown") : "unknown";
            String delayReason = delayReasonObj != null ? delayReasonObj.toString() : "unknown";
            
            if (delayReason.equals("resource_shortage")) {
                actions.add(new AdjustmentAction("add_resources", "增加资源"));
                actions.add(new AdjustmentAction("optimize_resources", "优化资源分配"));
            } else if (delayReason.equals("dependency_issue")) {
                actions.add(new AdjustmentAction("resolve_dependencies", "解决依赖问题"));
                actions.add(new AdjustmentAction("parallelize_tasks", "并行化任务"));
            } else {
                actions.add(new AdjustmentAction("add_resources", "增加资源"));
                actions.add(new AdjustmentAction("extend_deadline", "延长截止时间"));
            }
        } else if (reason.contains("错误") || reason.contains("失败")) {
            // 分析错误类型
            Object errorTypeObj = context != null ? context.getMetrics().getOrDefault("errorType", "unknown") : "unknown";
            String errorType = errorTypeObj != null ? errorTypeObj.toString() : "unknown";
            
            if (errorType.equals("system_error")) {
                actions.add(new AdjustmentAction("retry", "重试失败任务"));
                actions.add(new AdjustmentAction("switch_fallback", "切换到备用系统"));
            } else if (errorType.equals("data_error")) {
                actions.add(new AdjustmentAction("validate_data", "验证数据"));
                actions.add(new AdjustmentAction("rollback", "回滚到上一个稳定状态"));
            } else {
                actions.add(new AdjustmentAction("retry", "重试失败任务"));
                actions.add(new AdjustmentAction("rollback", "回滚到上一个稳定状态"));
            }
        } else if (reason.contains("需求变更")) {
            // 分析变更范围
            Object changeScopeObj = context != null ? context.getMetrics().getOrDefault("changeScope", "minor") : "minor";
            String changeScope = changeScopeObj != null ? changeScopeObj.toString() : "minor";
            
            if (changeScope.equals("major")) {
                actions.add(new AdjustmentAction("update_requirements", "更新需求"));
                actions.add(new AdjustmentAction("replan", "重新规划"));
                actions.add(new AdjustmentAction("reestimate", "重新估算时间和资源"));
            } else if (changeScope.equals("medium")) {
                actions.add(new AdjustmentAction("update_requirements", "更新需求"));
                actions.add(new AdjustmentAction("adjust_plan", "调整计划"));
            } else {
                actions.add(new AdjustmentAction("update_requirements", "更新需求"));
                actions.add(new AdjustmentAction("minor_adjustment", "小幅调整"));
            }
        } else if (reason.contains("资源不足")) {
            actions.add(new AdjustmentAction("reallocate_resources", "重新分配资源"));
            actions.add(new AdjustmentAction("prioritize_tasks", "优先处理关键任务"));
        } else if (reason.contains("质量问题")) {
            actions.add(new AdjustmentAction("enhance_quality_check", "增强质量检查"));
            actions.add(new AdjustmentAction("rework", "重新工作"));
        }

        return actions;
    }

    /**
     * 计算置信度
     */
    private double calculateConfidence(List<HistoricalData> history) {
        if (history.size() < 3) {
            return 0.5;
        }

        // 计算标准差
        double mean = history.stream()
                .mapToLong(HistoricalData::getDurationMs)
                .average()
                .orElse(0);

        double variance = history.stream()
                .mapToDouble(d -> Math.pow(d.getDurationMs() - mean, 2))
                .average()
                .orElse(0);

        double stdDev = Math.sqrt(variance);
        double coefficientOfVariation = mean > 0 ? stdDev / mean : 1;

        // 置信度与变异系数成反比
        return Math.max(0.1, 1 - coefficientOfVariation);
    }

    /**
     * 分解简单任务
     */
    private List<SubTask> decomposeSimple(String parentTask) {
        return List.of(new SubTask(UUID.randomUUID().toString(), parentTask, 60000L));
    }

    /**
     * 分解中等任务
     */
    private List<SubTask> decomposeMedium(String parentTask) {
        return List.of(
                new SubTask(UUID.randomUUID().toString(), "准备阶段", 30000L),
                new SubTask(UUID.randomUUID().toString(), "执行阶段", 60000L),
                new SubTask(UUID.randomUUID().toString(), "验证阶段", 30000L)
        );
    }

    /**
     * 分解复杂任务
     */
    private List<SubTask> decomposeComplex(String parentTask) {
        return List.of(
                new SubTask(UUID.randomUUID().toString(), "需求分析", 45000L),
                new SubTask(UUID.randomUUID().toString(), "方案设计", 60000L),
                new SubTask(UUID.randomUUID().toString(), "实现开发", 90000L),
                new SubTask(UUID.randomUUID().toString(), "测试验证", 60000L),
                new SubTask(UUID.randomUUID().toString(), "部署交付", 45000L)
        );
    }

    /**
     * 分解非常复杂任务
     */
    private List<SubTask> decomposeVeryComplex(String parentTask) {
        return List.of(
                new SubTask(UUID.randomUUID().toString(), "需求调研", 60000L),
                new SubTask(UUID.randomUUID().toString(), "架构设计", 90000L),
                new SubTask(UUID.randomUUID().toString(), "详细设计", 75000L),
                new SubTask(UUID.randomUUID().toString(), "模块开发", 120000L),
                new SubTask(UUID.randomUUID().toString(), "集成测试", 90000L),
                new SubTask(UUID.randomUUID().toString(), "性能优化", 60000L),
                new SubTask(UUID.randomUUID().toString(), "部署上线", 45000L)
        );
    }

    /**
     * 生成缓存键
     */
    private String generateCacheKey(String taskDescription, WorkflowConstraints constraints) {
        return Integer.toHexString((taskDescription + constraints.toString()).hashCode());
    }

    /**
     * 生成建议
     */
    private List<String> generateRecommendations(List<KnowledgeEntry> knowledge,
                                                  List<ExperienceEntry> experiences) {
        List<String> recommendations = new ArrayList<>();

        if (!knowledge.isEmpty()) {
            recommendations.add("参考知识库中的相关案例");
        }

        if (!experiences.isEmpty()) {
            recommendations.add("借鉴历史经验中的成功做法");
        }

        recommendations.add("建议先进行小规模试验");
        recommendations.add("定期检查进度并调整计划");

        return recommendations;
    }

    // ==================== 内部类 ====================

    /**
     * 知识库类
     */
    private static class KnowledgeBase {
        private final Map<String, KnowledgeEntry> entries = new ConcurrentHashMap<>();

        List<KnowledgeEntry> search(String query) {
            List<KnowledgeEntry> results = new ArrayList<>();
            
            // 初始化一些默认的知识库条目
            initializeDefaultEntries();
            
            // 简单的关键词匹配
            for (KnowledgeEntry entry : entries.values()) {
                if (matchesQuery(entry, query)) {
                    results.add(entry);
                }
            }
            
            // 按相关性排序
            results.sort((e1, e2) -> {
                int score1 = calculateRelevance(e1, query);
                int score2 = calculateRelevance(e2, query);
                return Integer.compare(score2, score1); // 降序排序
            });
            
            // 限制返回结果数量
            return results.subList(0, Math.min(5, results.size()));
        }
        
        /**
         * 初始化默认知识库条目
         */
        private void initializeDefaultEntries() {
            if (entries.isEmpty()) {
                // 添加一些常见的任务类型和解决方案
                addEntry("数据分析任务", "数据分析任务通常包括数据收集、清洗、分析和可视化四个步骤。");
                addEntry("软件开发任务", "软件开发任务通常包括需求分析、设计、编码、测试和部署五个阶段。");
                addEntry("系统集成任务", "系统集成任务需要考虑系统间的接口、数据格式和通信协议。");
                addEntry("文档处理任务", "文档处理任务包括文档解析、内容提取和格式转换等步骤。");
                addEntry("网络配置任务", "网络配置任务需要考虑网络拓扑、安全策略和性能优化。");
            }
        }
        
        /**
         * 添加知识库条目
         */
        private void addEntry(String title, String content) {
            KnowledgeEntry entry = new KnowledgeEntry();
            entry.setTitle(title);
            entry.setContent(content);
            // 使用metadata存储关键词
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("keywords", extractKeywords(title + " " + content));
            entry.setMetadata(metadata);
            entries.put(title, entry);
        }
        
        /**
         * 提取关键词
         */
        private List<String> extractKeywords(String text) {
            // 简单的关键词提取
            List<String> keywords = new ArrayList<>();
            String[] words = text.split("\\s+");
            for (String word : words) {
                // 过滤短词和常见词
                if (word.length() > 2 && !isCommonWord(word)) {
                    keywords.add(word);
                }
            }
            return keywords;
        }
        
        /**
         * 检查是否为常见词
         */
        private boolean isCommonWord(String word) {
            Set<String> commonWords = Set.of("的", "了", "和", "与", "或", "是", "在", "有", "为", "以");
            return commonWords.contains(word);
        }
        
        /**
         * 检查条目是否匹配查询
         */
        private boolean matchesQuery(KnowledgeEntry entry, String query) {
            String lowerQuery = query.toLowerCase();
            // 从metadata中获取关键词
            @SuppressWarnings("unchecked")
            List<String> keywords = entry.getMetadata() != null ? 
                (List<String>) entry.getMetadata().get("keywords") : new ArrayList<>();
            
            return entry.getTitle().toLowerCase().contains(lowerQuery) ||
                   entry.getContent().toLowerCase().contains(lowerQuery) ||
                   keywords.stream().anyMatch(keyword -> 
                       keyword.toLowerCase().contains(lowerQuery));
        }
        
        /**
         * 计算相关性得分
         */
        private int calculateRelevance(KnowledgeEntry entry, String query) {
            int score = 0;
            String lowerQuery = query.toLowerCase();
            
            // 标题匹配加分
            if (entry.getTitle().toLowerCase().contains(lowerQuery)) {
                score += 10;
            }
            
            // 内容匹配加分
            if (entry.getContent().toLowerCase().contains(lowerQuery)) {
                score += 5;
            }
            
            // 从metadata中获取关键词
            @SuppressWarnings("unchecked")
            List<String> keywords = entry.getMetadata() != null ? 
                (List<String>) entry.getMetadata().get("keywords") : new ArrayList<>();
            
            // 关键词匹配加分
            for (String keyword : keywords) {
                if (keyword.toLowerCase().contains(lowerQuery)) {
                    score += 3;
                }
            }
            
            return score;
        }
    }

    /**
     * 经验库类
     */
    private static class ExperienceStore {
        private final Map<String, List<HistoricalData>> workflowHistory = new ConcurrentHashMap<>();

        List<ExperienceEntry> findSimilar(String taskDescription) {
            return new ArrayList<>();
        }

        void recordAdjustment(String workflowId, String reason, List<AdjustmentAction> actions) {
            // 记录调整经验
        }

        List<HistoricalData> getWorkflowHistory(String workflowId) {
            return workflowHistory.getOrDefault(workflowId, new ArrayList<>());
        }
    }

    /**
     * 缓存计划类
     */
    private static class CachedPlan {
        private final GeneratedWorkflow workflow;
        private final Instant expiresAt;

        CachedPlan(GeneratedWorkflow workflow, Duration ttl) {
            this.workflow = workflow;
            this.expiresAt = Instant.now().plus(ttl);
        }

        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }

        GeneratedWorkflow getWorkflow() {
            return workflow;
        }
    }
}
