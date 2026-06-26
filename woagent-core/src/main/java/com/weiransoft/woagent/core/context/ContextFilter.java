package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.vector.VectorSearchResult;
import com.weiransoft.woagent.core.vector.VectorSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能上下文过滤器
 * 根据任务类型、优先级和相关性过滤全局上下文，避免上下文膨胀
 * 
 * 核心功能：
 * 1. 基于任务类型过滤领域知识
 * 2. 基于任务优先级过滤历史经验
 * 3. 基于相关性评分过滤用户偏好
 * 4. 基于 token 数限制裁剪上下文
 */
@Component
public class ContextFilter {

    private static final Logger log = LoggerFactory.getLogger(ContextFilter.class);

    /**
     * 向量搜索服务（可选）
     */
    @Autowired(required = false)
    private VectorSearchService vectorSearchService;

    /**
     * 默认最大 token 数（根据模型上下文窗口调整）
     */
    private static final int DEFAULT_MAX_TOKENS = 8000;

    /**
     * 估算 token 数的系数（中文字符约 1.5 token/字符）
     */
    private static final double TOKEN_ESTIMATION_FACTOR = 1.5;

    /**
     * 领域知识与任务类型的映射关系
     */
    private final Map<TaskType, Set<String>> domainKnowledgeMapping = new EnumMap<>(TaskType.class);

    /**
     * 历史经验与任务类型的映射关系
     */
    private final Map<TaskType, Set<String>> experienceMapping = new EnumMap<>(TaskType.class);

    /**
     * 构造函数，初始化映射关系
     */
    public ContextFilter() {
        initializeMappings();
    }

    /**
     * 初始化任务类型与领域知识、历史经验的映射关系
     */
    private void initializeMappings() {
        // 技术任务 - 需要技术文档、API 规范、代码示例
        domainKnowledgeMapping.put(TaskType.TECHNICAL, Set.of(
            "technical_docs", "api_specs", "code_examples", "best_practices"
        ));
        experienceMapping.put(TaskType.TECHNICAL, Set.of(
            "debugging", "optimization", "implementation"
        ));

        // 创意任务 - 需要创意案例、设计模式、灵感素材
        domainKnowledgeMapping.put(TaskType.CREATIVE, Set.of(
            "creative_cases", "design_patterns", "inspiration_materials"
        ));
        experienceMapping.put(TaskType.CREATIVE, Set.of(
            "brainstorming", "iteration", "feedback"
        ));

        // 复杂任务 - 需要完整的方法论、案例研究
        domainKnowledgeMapping.put(TaskType.COMPLEX, Set.of(
            "methodologies", "case_studies", "frameworks"
        ));
        experienceMapping.put(TaskType.COMPLEX, Set.of(
            "decomposition", "coordination", "risk_management"
        ));

        // 简单任务 - 只需要基础知识
        domainKnowledgeMapping.put(TaskType.SIMPLE, Set.of(
            "basics", "quick_guides"
        ));
        experienceMapping.put(TaskType.SIMPLE, Set.of(
            "quick_wins"
        ));

        // 紧急任务 - 需要快速参考、应急预案
        domainKnowledgeMapping.put(TaskType.URGENT, Set.of(
            "quick_reference", "emergency_plans", "checklists"
        ));
        experienceMapping.put(TaskType.URGENT, Set.of(
            "fast_resolution", "workarounds"
        ));

        // 常规任务 - 需要标准流程、规范
        domainKnowledgeMapping.put(TaskType.ROUTINE, Set.of(
            "standard_procedures", "specifications", "templates"
        ));
        experienceMapping.put(TaskType.ROUTINE, Set.of(
            "standard_solutions", "reusable_patterns"
        ));

        // 为其他任务类型设置默认值
        domainKnowledgeMapping.put(TaskType.STANDARD, domainKnowledgeMapping.get(TaskType.ROUTINE));
        experienceMapping.put(TaskType.STANDARD, experienceMapping.get(TaskType.ROUTINE));

        domainKnowledgeMapping.put(TaskType.QUICK, domainKnowledgeMapping.get(TaskType.SIMPLE));
        experienceMapping.put(TaskType.QUICK, experienceMapping.get(TaskType.SIMPLE));
    }

    /**
     * 根据任务类型过滤全局上下文
     * 
     * @param globalContext 原始全局上下文
     * @param taskType 任务类型
     * @return 过滤后的全局上下文
     */
    public GlobalContext filterByTaskType(GlobalContext globalContext, TaskType taskType) {
        log.info("根据任务类型过滤全局上下文，任务类型：{}", taskType);

        if (globalContext == null || taskType == null) {
            return globalContext;
        }

        // 创建新的全局上下文，避免修改原始数据
        GlobalContext filteredContext = new GlobalContext();

        // 1. 复制用户画像（始终保留）
        filteredContext.setUserProfile(globalContext.getUserProfile());

        // 2. 根据任务类型过滤领域知识
        DomainKnowledge filteredDomainKnowledge = filterDomainKnowledge(
            globalContext.getDomainKnowledge(), 
            taskType
        );
        filteredContext.setDomainKnowledge(filteredDomainKnowledge);

        // 3. 根据任务类型过滤历史经验
        HistoricalExperience filteredExperience = filterHistoricalExperience(
            globalContext.getHistoricalExperience(), 
            taskType
        );
        filteredContext.setHistoricalExperience(filteredExperience);

        // 4. 复制协作网络（始终保留）
        filteredContext.setCollaborationNetwork(globalContext.getCollaborationNetwork());

        // 5. 复制能力模型（始终保留）
        filteredContext.setCapabilityModel(globalContext.getCapabilityModel());

        // 6. 复制版本信息
        filteredContext.setVersion(globalContext.getVersion());
        filteredContext.setLastUpdatedAt(globalContext.getLastUpdatedAt());

        log.debug("全局上下文过滤完成，任务类型：{}", taskType);
        return filteredContext;
    }

    /**
     * 过滤领域知识
     * 
     * @param domainKnowledge 原始领域知识
     * @param taskType 任务类型
     * @return 过滤后的领域知识
     */
    private DomainKnowledge filterDomainKnowledge(DomainKnowledge domainKnowledge, TaskType taskType) {
        if (domainKnowledge == null) {
            return new DomainKnowledge();
        }

        DomainKnowledge filtered = new DomainKnowledge();
        Set<String> relevantCategories = domainKnowledgeMapping.getOrDefault(
            taskType, 
            Collections.emptySet()
        );

        log.debug("过滤领域知识，相关类别：{}", relevantCategories);

        // 根据类别过滤知识图谱
        if (domainKnowledge.getKnowledgeGraph() != null) {
            KnowledgeGraph filteredGraph = filterKnowledgeGraph(
                domainKnowledge.getKnowledgeGraph(), 
                relevantCategories
            );
            filtered.setKnowledgeGraph(filteredGraph);
        }

        // 根据类别过滤概念库
        if (domainKnowledge.getConceptLibrary() != null) {
            ConceptLibrary filteredLibrary = filterConceptLibrary(
                domainKnowledge.getConceptLibrary(), 
                relevantCategories
            );
            filtered.setConceptLibrary(filteredLibrary);
        }

        // 规则库和案例库始终保留（但可以在后续按 token 数裁剪）
        filtered.setRuleLibrary(domainKnowledge.getRuleLibrary());
        filtered.setCaseLibrary(domainKnowledge.getCaseLibrary());
        filtered.setBestPracticeLibrary(domainKnowledge.getBestPracticeLibrary());

        return filtered;
    }

    /**
     * 过滤知识图谱
     * 简化实现：限制节点数量
     * 
     * @param graph 原始知识图谱
     * @param categories 相关类别
     * @return 过滤后的知识图谱
     */
    private KnowledgeGraph filterKnowledgeGraph(KnowledgeGraph graph, Set<String> categories) {
        if (graph == null) {
            return null;
        }

        // 简化实现：限制节点数量，避免上下文膨胀
        if (graph.getNodes() != null && graph.getNodes().size() > 50) {
            List<KnowledgeNode> limitedNodes = graph.getNodes().stream()
                .limit(50)
                .collect(Collectors.toList());
            graph.setNodes(limitedNodes);
        }

        return graph;
    }

    /**
     * 过滤概念库
     * 简化实现：限制概念数量
     * 
     * @param library 原始概念库
     * @param categories 相关类别
     * @return 过滤后的概念库
     */
    private ConceptLibrary filterConceptLibrary(ConceptLibrary library, Set<String> categories) {
        if (library == null) {
            return null;
        }

        // 简化实现：限制概念数量
        if (library.getConcepts() != null && library.getConcepts().size() > 100) {
            List<Concept> limitedConcepts = library.getConcepts().stream()
                .limit(100)
                .collect(Collectors.toList());
            library.setConcepts(limitedConcepts);
        }

        return library;
    }

    /**
     * 过滤历史经验
     * 
     * @param experience 原始历史经验
     * @param taskType 任务类型
     * @return 过滤后的历史经验
     */
    private HistoricalExperience filterHistoricalExperience(
        HistoricalExperience experience, 
        TaskType taskType
    ) {
        if (experience == null) {
            return new HistoricalExperience();
        }

        HistoricalExperience filtered = new HistoricalExperience();
        Set<String> relevantTypes = experienceMapping.getOrDefault(
            taskType, 
            Collections.emptySet()
        );

        log.debug("过滤历史经验，相关类型：{}", relevantTypes);

        // 过滤成功经验
        if (experience.getSuccessExperiences() != null) {
            List<SuccessExperience> filteredSuccess = experience.getSuccessExperiences().stream()
                .filter(exp -> isRelevant(exp, relevantTypes))
                .limit(10) // 限制数量，避免过多
                .collect(Collectors.toList());
            filtered.setSuccessExperiences(filteredSuccess);
        }

        // 过滤失败经验
        if (experience.getFailureExperiences() != null) {
            List<FailureExperience> filteredFailure = experience.getFailureExperiences().stream()
                .filter(exp -> isRelevant(exp, relevantTypes))
                .limit(10) // 限制数量，避免过多
                .collect(Collectors.toList());
            filtered.setFailureExperiences(filteredFailure);
        }

        // 过滤经验模式
        if (experience.getExperiencePatterns() != null) {
            List<ExperiencePattern> filteredPatterns = experience.getExperiencePatterns().stream()
                .filter(pattern -> isRelevant(pattern, relevantTypes))
                .limit(5) // 限制数量
                .collect(Collectors.toList());
            filtered.setExperiencePatterns(filteredPatterns);
        }

        // 保留经验推荐器
        filtered.setExperienceRecommender(experience.getExperienceRecommender());

        return filtered;
    }

    /**
     * 判断成功经验是否相关
     * 
     * @param experience 成功经验
     * @param types 相关类型
     * @return 是否相关
     */
    private boolean isRelevant(SuccessExperience experience, Set<String> types) {
        if (experience == null || experience.getTags() == null) {
            return true; // 没有标签的经验默认保留
        }
        
        // 检查经验的标签是否与任务类型相关
        return experience.getTags().stream()
            .anyMatch(tag -> types.contains(tag.toLowerCase()));
    }

    /**
     * 判断失败经验是否相关
     * 
     * @param experience 失败经验
     * @param types 相关类型
     * @return 是否相关
     */
    private boolean isRelevant(FailureExperience experience, Set<String> types) {
        if (experience == null || experience.getTags() == null) {
            return true; // 没有标签的经验默认保留
        }
        
        // 检查经验的标签是否与任务类型相关
        return experience.getTags().stream()
            .anyMatch(tag -> types.contains(tag.toLowerCase()));
    }

    /**
     * 判断经验模式是否相关
     * 
     * @param pattern 经验模式
     * @param types 相关类型
     * @return 是否相关
     */
    private boolean isRelevant(ExperiencePattern pattern, Set<String> types) {
        if (pattern == null || pattern.getTaskTypes() == null) {
            return true; // 没有任务类型的模式默认保留
        }
        
        // 检查模式的任务类型是否匹配
        return pattern.getTaskTypes().stream()
            .anyMatch(types::contains);
    }

    /**
     * 根据 token 数限制裁剪上下文
     * 
     * @param context 完整上下文
     * @param maxTokens 最大 token 数
     * @return 裁剪后的上下文
     */
    public CompleteContext optimizeContextSize(CompleteContext context, int maxTokens) {
        log.info("优化上下文大小，最大 token 数：{}", maxTokens);

        if (context == null) {
            return null;
        }

        // 估算当前 token 数
        int estimatedTokens = estimateTokens(context);
        
        if (estimatedTokens <= maxTokens) {
            log.debug("上下文大小在限制范围内，无需裁剪：{} tokens", estimatedTokens);
            return context;
        }

        log.warn("上下文超出限制，开始裁剪：{} tokens -> {} tokens", 
            estimatedTokens, maxTokens);

        // 逐步裁剪
        CompleteContext optimized = context;
        
        // 1. 首先裁剪思考历史（最不重要的临时信息）
        optimized = trimThoughtHistory(optimized, maxTokens);
        estimatedTokens = estimateTokens(optimized);
        
        if (estimatedTokens <= maxTokens) {
            return optimized;
        }

        // 2. 裁剪中间结果
        optimized = trimIntermediateResults(optimized, maxTokens);
        estimatedTokens = estimateTokens(optimized);
        
        if (estimatedTokens <= maxTokens) {
            return optimized;
        }

        // 3. 裁剪历史经验
        optimized = trimHistoricalExperiences(optimized, maxTokens);
        estimatedTokens = estimateTokens(optimized);
        
        if (estimatedTokens <= maxTokens) {
            return optimized;
        }

        // 4. 裁剪领域知识
        optimized = trimDomainKnowledge(optimized, maxTokens);
        
        return optimized;
    }

    /**
     * 估算上下文的 token 数
     * 
     * @param context 完整上下文
     * @return 估算的 token 数
     */
    private int estimateTokens(CompleteContext context) {
        if (context == null) {
            return 0;
        }

        int totalChars = 0;

        // 估算任务上下文字符数
        if (context.getTaskContext() != null) {
            TaskContext task = context.getTaskContext();
            
            if (task.getTaskDefinition() != null) {
                totalChars += estimateStringLength(task.getTaskDefinition().getGoal());
            }
            
            if (task.getWorkingMemory() != null) {
                if (task.getWorkingMemory().getThoughtHistory() != null) {
                    for (ThoughtRecord thought : task.getWorkingMemory().getThoughtHistory()) {
                        totalChars += estimateStringLength(thought.getInput());
                        totalChars += estimateStringLength(thought.getOutput());
                    }
                }
                
                if (task.getWorkingMemory().getIntermediateResults() != null) {
                    for (IntermediateResult result : task.getWorkingMemory().getIntermediateResults()) {
                        totalChars += estimateStringLength(result.getContent());
                    }
                }
            }
        }

        // 估算全局上下文字符数
        if (context.getGlobalContext() != null) {
            GlobalContext global = context.getGlobalContext();
            
            if (global.getDomainKnowledge() != null) {
                // 简化估算
                totalChars += 1000; // 领域知识基础估算
            }
            
            if (global.getHistoricalExperience() != null) {
                totalChars += 500; // 历史经验基础估算
            }
        }

        // 转换为 token 数（中文字符约 1.5 token/字符）
        return (int) (totalChars * TOKEN_ESTIMATION_FACTOR);
    }

    /**
     * 估算字符串长度
     * 
     * @param str 字符串
     * @return 字符数
     */
    private int estimateStringLength(String str) {
        if (str == null) {
            return 0;
        }
        return str.length();
    }

    /**
     * 裁剪思考历史
     * 
     * @param context 完整上下文
     * @param maxTokens 最大 token 数
     * @return 裁剪后的上下文
     */
    private CompleteContext trimThoughtHistory(CompleteContext context, int maxTokens) {
        if (context.getTaskContext() == null || 
            context.getTaskContext().getWorkingMemory() == null ||
            context.getTaskContext().getWorkingMemory().getThoughtHistory() == null) {
            return context;
        }

        List<ThoughtRecord> thoughtHistory = context.getTaskContext()
            .getWorkingMemory().getThoughtHistory();

        // 只保留最近的思考记录
        int keepCount = Math.max(5, thoughtHistory.size() / 2);
        List<ThoughtRecord> trimmed = thoughtHistory.stream()
            .skip(thoughtHistory.size() - keepCount)
            .collect(Collectors.toList());

        context.getTaskContext().getWorkingMemory().setThoughtHistory(trimmed);
        
        log.debug("裁剪思考历史：{} -> {}", thoughtHistory.size(), trimmed.size());
        return context;
    }

    /**
     * 裁剪中间结果
     * 
     * @param context 完整上下文
     * @param maxTokens 最大 token 数
     * @return 裁剪后的上下文
     */
    private CompleteContext trimIntermediateResults(CompleteContext context, int maxTokens) {
        if (context.getTaskContext() == null || 
            context.getTaskContext().getWorkingMemory() == null ||
            context.getTaskContext().getWorkingMemory().getIntermediateResults() == null) {
            return context;
        }

        List<IntermediateResult> results = context.getTaskContext()
            .getWorkingMemory().getIntermediateResults();

        // 只保留最近的中间结果
        int keepCount = Math.max(3, results.size() / 2);
        List<IntermediateResult> trimmed = results.stream()
            .skip(results.size() - keepCount)
            .collect(Collectors.toList());

        context.getTaskContext().getWorkingMemory().setIntermediateResults(trimmed);
        
        log.debug("裁剪中间结果：{} -> {}", results.size(), trimmed.size());
        return context;
    }

    /**
     * 裁剪历史经验
     * 
     * @param context 完整上下文
     * @param maxTokens 最大 token 数
     * @return 裁剪后的上下文
     */
    private CompleteContext trimHistoricalExperiences(CompleteContext context, int maxTokens) {
        if (context.getGlobalContext() == null || 
            context.getGlobalContext().getHistoricalExperience() == null) {
            return context;
        }

        HistoricalExperience experience = context.getGlobalContext()
            .getHistoricalExperience();

        // 裁剪成功经验
        if (experience.getSuccessExperiences() != null && 
            experience.getSuccessExperiences().size() > 5) {
            List<SuccessExperience> trimmed = experience.getSuccessExperiences()
                .stream()
                .limit(5)
                .collect(Collectors.toList());
            experience.setSuccessExperiences(trimmed);
        }

        // 裁剪失败经验
        if (experience.getFailureExperiences() != null && 
            experience.getFailureExperiences().size() > 5) {
            List<FailureExperience> trimmed = experience.getFailureExperiences()
                .stream()
                .limit(5)
                .collect(Collectors.toList());
            experience.setFailureExperiences(trimmed);
        }

        log.debug("裁剪历史经验完成");
        return context;
    }

    /**
     * 裁剪领域知识
     * 
     * @param context 完整上下文
     * @param maxTokens 最大 token 数
     * @return 裁剪后的上下文
     */
    private CompleteContext trimDomainKnowledge(CompleteContext context, int maxTokens) {
        if (context.getGlobalContext() == null || 
            context.getGlobalContext().getDomainKnowledge() == null) {
            return context;
        }

        DomainKnowledge knowledge = context.getGlobalContext()
            .getDomainKnowledge();

        // 简化领域知识（只保留核心部分）
        if (knowledge.getKnowledgeGraph() != null && 
            knowledge.getKnowledgeGraph().getNodes() != null) {
            List<KnowledgeNode> nodes = knowledge.getKnowledgeGraph().getNodes();
            if (nodes.size() > 20) {
                List<KnowledgeNode> trimmed = nodes.stream()
                    .limit(20)
                    .collect(Collectors.toList());
                knowledge.getKnowledgeGraph().setNodes(trimmed);
            }
        }

        log.debug("裁剪领域知识完成");
        return context;
    }

    /**
     * 计算上下文的相关性评分
     * 
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 相关性评分 (0-1)
     */
    public double calculateRelevanceScore(GlobalContext globalContext, TaskContext taskContext) {
        if (globalContext == null || taskContext == null) {
            return 0.0;
        }

        double score = 0.0;
        int factors = 0;

        // 1. 领域知识相关性
        if (globalContext.getDomainKnowledge() != null) {
            double domainRelevance = calculateDomainRelevance(
                globalContext.getDomainKnowledge(), 
                taskContext.getTaskDefinition()
            );
            score += domainRelevance;
            factors++;
        }

        // 2. 历史经验相关性
        if (globalContext.getHistoricalExperience() != null) {
            double experienceRelevance = calculateExperienceRelevance(
                globalContext.getHistoricalExperience(), 
                taskContext.getTaskDefinition()
            );
            score += experienceRelevance;
            factors++;
        }

        // 3. 用户偏好相关性
        if (globalContext.getUserProfile() != null && 
            globalContext.getUserProfile().getPreferenceSettings() != null) {
            double preferenceRelevance = calculatePreferenceRelevance(
                globalContext.getUserProfile().getPreferenceSettings(), 
                taskContext.getTaskDefinition()
            );
            score += preferenceRelevance;
            factors++;
        }

        return factors > 0 ? score / factors : 0.0;
    }

    /**
     * 计算领域知识相关性
     * 
     * @param domainKnowledge 领域知识
     * @param taskDefinition 任务定义
     * @return 相关性评分
     */
    private double calculateDomainRelevance(DomainKnowledge domainKnowledge, 
                                           TaskDefinition taskDefinition) {
        if (taskDefinition == null || taskDefinition.getTaskType() == null) {
            return 0.5;
        }

        Set<String> relevantCategories = domainKnowledgeMapping.getOrDefault(
            taskDefinition.getTaskType(), 
            Collections.emptySet()
        );

        if (relevantCategories.isEmpty()) {
            return 0.5;
        }

        // 简化实现：根据领域知识的存在判断相关性
        int score = 0;
        if (domainKnowledge.getKnowledgeGraph() != null) {
            score++;
        }
        if (domainKnowledge.getConceptLibrary() != null) {
            score++;
        }
        if (domainKnowledge.getRuleLibrary() != null) {
            score++;
        }
        
        // 归一化到 0-1
        return Math.min(1.0, (double) score / 3.0);
    }

    /**
     * 计算历史经验相关性
     * 
     * @param historicalExperience 历史经验
     * @param taskDefinition 任务定义
     * @return 相关性评分
     */
    private double calculateExperienceRelevance(HistoricalExperience historicalExperience, 
                                               TaskDefinition taskDefinition) {
        if (taskDefinition == null || taskDefinition.getTaskType() == null) {
            return 0.5;
        }

        if (historicalExperience == null) {
            return 0.5;
        }

        // 根据经验数量计算相关性
        int experienceCount = 0;
        if (historicalExperience.getSuccessExperiences() != null) {
            experienceCount += historicalExperience.getSuccessExperiences().size();
        }
        if (historicalExperience.getFailureExperiences() != null) {
            experienceCount += historicalExperience.getFailureExperiences().size();
        }
        
        // 归一化到 0-1
        return Math.min(1.0, (double) experienceCount / 10.0);
    }

    /**
     * 计算用户偏好相关性
     * 
     * @param preferences 用户偏好
     * @param taskDefinition 任务定义
     * @return 相关性评分
     */
    private double calculatePreferenceRelevance(PreferenceSettings preferences, 
                                               TaskDefinition taskDefinition) {
        // 简化实现：如果用户有相关偏好设置，则认为相关性高
        if (preferences == null) {
            return 0.5;
        }

        // 检查是否有与任务类型相关的偏好
        if (taskDefinition != null && taskDefinition.getTaskType() != null) {
            // 这里可以根据具体的偏好设置进行判断
            return 0.8; // 默认较高相关性
        }

        return 0.5;
    }

    /**
     * 基于语义相似度检索上下文片段
     * 
     * @param query 查询文本
     * @param globalContext 全局上下文
     * @param topK 返回结果数量
     * @return 上下文片段列表
     */
    public List<ContextSnippet> retrieveBySemanticSimilarity(
        String query,
        GlobalContext globalContext,
        int topK
    ) {
        if (vectorSearchService == null || !vectorSearchService.isAvailable()) {
            log.warn("向量搜索服务不可用，回退到关键词检索");
            return retrieveByKeywords(query, globalContext, topK);
        }

        try {
            log.info("基于语义相似度检索上下文，查询：{}, topK: {}", query, topK);

            // 1. 执行向量搜索
            List<VectorSearchResult> results = vectorSearchService.search(query, topK, 0.5);

            // 2. 转换为上下文片段
            return convertToContextSnippets(results, globalContext);

        } catch (Exception e) {
            log.error("语义检索失败，回退到关键词检索", e);
            return retrieveByKeywords(query, globalContext, topK);
        }
    }

    /**
     * 基于关键词检索上下文片段（回退方案）
     * 
     * @param query 查询文本
     * @param globalContext 全局上下文
     * @param topK 返回结果数量
     * @return 上下文片段列表
     */
    private List<ContextSnippet> retrieveByKeywords(
        String query,
        GlobalContext globalContext,
        int topK
    ) {
        log.debug("基于关键词检索上下文，查询：{}", query);
        
        List<ContextSnippet> snippets = new ArrayList<>();
        
        if (query == null || query.trim().isEmpty() || globalContext == null) {
            return snippets;
        }
        
        // 从用户画像中提取相关信息
        if (globalContext.getUserProfile() != null) {
            UserProfile profile = globalContext.getUserProfile();
            String profileInfo = String.format("用户 ID: %s, 偏好：%s, 行为模式：%s", 
                profile.getUserId(), 
                profile.getPreferenceSettings(), 
                profile.getBehaviorPatterns());
            
            if (profileInfo.toLowerCase().contains(query.toLowerCase())) {
                snippets.add(new ContextSnippet(
                    profileInfo,
                    "UserProfile",
                    0.7
                ));
            }
        }
        
        // 从领域知识库中提取相关信息
        if (globalContext.getDomainKnowledge() != null) {
            DomainKnowledge knowledge = globalContext.getDomainKnowledge();
            String knowledgeInfo = String.format("知识图谱：%s, 规则库：%s", 
                knowledge.getKnowledgeGraph(), 
                knowledge.getRuleLibrary());
            
            if (knowledgeInfo.toLowerCase().contains(query.toLowerCase())) {
                snippets.add(new ContextSnippet(
                    knowledgeInfo,
                    "DomainKnowledge",
                    0.8
                ));
            }
        }
        
        // 从历史经验库中提取相关信息
        if (globalContext.getHistoricalExperience() != null) {
            HistoricalExperience experience = globalContext.getHistoricalExperience();
            String experienceInfo = String.format("成功经验：%s, 失败经验：%s", 
                experience.getSuccessExperiences(), experience.getFailureExperiences());
            
            if (experienceInfo.toLowerCase().contains(query.toLowerCase())) {
                snippets.add(new ContextSnippet(
                    experienceInfo,
                    "HistoricalExperience",
                    0.6
                ));
            }
        }
        
        // 按相关性排序并返回 TopK
        snippets.sort((a, b) -> Double.compare(b.getRelevanceScore(), a.getRelevanceScore()));
        
        return snippets.stream()
                .limit(topK)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 将向量搜索结果转换为上下文片段
     * 
     * @param results 向量搜索结果
     * @param globalContext 全局上下文
     * @return 上下文片段列表
     */
    private List<ContextSnippet> convertToContextSnippets(
        List<VectorSearchResult> results,
        GlobalContext globalContext
    ) {
        log.debug("转换向量搜索结果为上下文片段，结果数量：{}", results.size());
        
        List<ContextSnippet> snippets = new ArrayList<>();
        
        if (results == null || results.isEmpty() || globalContext == null) {
            return snippets;
        }
        
        // 遍历所有搜索结果
        for (VectorSearchResult result : results) {
            String id = result.getId();
            double score = result.getScore();
            
            // 根据 ID 从 globalContext 中提取对应的片段
            // 尝试从不同的上下文库中查找匹配的内容
            
            // 从用户画像中查找
            if (id.startsWith("user_") && globalContext.getUserProfile() != null) {
                UserProfile profile = globalContext.getUserProfile();
                String content = String.format("用户信息：%s", profile);
                snippets.add(new ContextSnippet(content, "UserProfile", score));
            }
            // 从领域知识库中查找
            else if (id.startsWith("knowledge_") && globalContext.getDomainKnowledge() != null) {
                DomainKnowledge knowledge = globalContext.getDomainKnowledge();
                String content = String.format("领域知识：%s", knowledge);
                snippets.add(new ContextSnippet(content, "DomainKnowledge", score));
            }
            // 从历史经验库中查找
            else if (id.startsWith("experience_") && globalContext.getHistoricalExperience() != null) {
                HistoricalExperience experience = globalContext.getHistoricalExperience();
                String content = String.format("历史经验：%s", experience);
                snippets.add(new ContextSnippet(content, "HistoricalExperience", score));
            }
            // 从协作网络中查找
            else if (id.startsWith("collaboration_") && globalContext.getCollaborationNetwork() != null) {
                CollaborationNetwork network = globalContext.getCollaborationNetwork();
                String content = String.format("协作网络：%s", network);
                snippets.add(new ContextSnippet(content, "CollaborationNetwork", score));
            }
            // 从能力模型中查找
            else if (id.startsWith("capability_") && globalContext.getCapabilityModel() != null) {
                CapabilityModel model = globalContext.getCapabilityModel();
                String content = String.format("能力模型：%s", model);
                snippets.add(new ContextSnippet(content, "CapabilityModel", score));
            }
            // 其他未识别的来源
            else {
                snippets.add(new ContextSnippet(
                    String.format("上下文内容 ID: %s", id),
                    "Unknown",
                    score
                ));
            }
        }
        
        // 按相关性分数降序排序
        snippets.sort((a, b) -> Double.compare(b.getRelevanceScore(), a.getRelevanceScore()));
        
        log.debug("转换完成，生成 {} 个上下文片段", snippets.size());
        return snippets;
    }

    /**
     * 上下文片段
     */
    public static class ContextSnippet {
        private final String content;
        private final String source;
        private final double relevanceScore;

        public ContextSnippet(String content, String source, double relevanceScore) {
            this.content = content;
            this.source = source;
            this.relevanceScore = relevanceScore;
        }

        public String getContent() {
            return content;
        }

        public String getSource() {
            return source;
        }

        public double getRelevanceScore() {
            return relevanceScore;
        }
    }
}
