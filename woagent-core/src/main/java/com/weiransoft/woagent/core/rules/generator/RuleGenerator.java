package com.weiransoft.woagent.core.rules.generator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.entity.RuleEntity;
import com.weiransoft.woagent.core.memory.ExperienceManager;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.repository.KnowledgeItemRepository;
import com.weiransoft.woagent.core.rules.RuleAction;
import com.weiransoft.woagent.core.rules.RuleCondition;
import com.weiransoft.woagent.core.rules.RuleManager;
import com.weiransoft.woagent.core.rules.RuleMetadata;
import com.weiransoft.woagent.core.rules.RuleCondition.ConditionType;
import com.weiransoft.woagent.core.rules.RuleCondition.Operator;
import com.weiransoft.woagent.core.rules.RuleAction.ActionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 规则生成器
 * 基于经验、知识和记忆自动生成规则
 */
@Component
public class RuleGenerator {

    private static final Logger log = LoggerFactory.getLogger(RuleGenerator.class);

    /**
     * 规则管理器
     */
    private final RuleManager ruleManager;

    /**
     * 经验管理器
     */
    private final ExperienceManager experienceManager;

    /**
     * 记忆管理器
     */
    private final MemoryManager memoryManager;

    /**
     * 知识库仓储
     */
    private final KnowledgeItemRepository knowledgeItemRepository;

    /**
     * JSON 映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 构造方法
     * 
     * @param ruleManager 规则管理器
     * @param experienceManager 经验管理器
     * @param memoryManager 记忆管理器
     * @param knowledgeItemRepository 知识库仓储
     */
    public RuleGenerator(
            RuleManager ruleManager,
            ExperienceManager experienceManager,
            MemoryManager memoryManager,
            KnowledgeItemRepository knowledgeItemRepository) {
        this.ruleManager = ruleManager;
        this.experienceManager = experienceManager;
        this.memoryManager = memoryManager;
        this.knowledgeItemRepository = knowledgeItemRepository;
    }

    /**
     * 基于经验生成规则
     * 
     * @param agentId 智能体ID
     * @param experienceType 经验类型
     * @return 生成的规则列表
     */
    public Flux<RuleEntity> generateRulesFromExperience(String agentId, String experienceType) {
        return experienceManager.retrieveByType(agentId, experienceType)
            .buffer(10) // 每10条经验生成一个规则
            .flatMap(experiences -> {
                RuleEntity rule = createRuleFromExperiences(experiences);
                return Flux.just(rule);
            })
            .doOnNext(rule -> log.info("基于经验生成规则: ruleName={}", rule.getRuleName()));
    }

    /**
     * 基于知识生成规则
     * 
     * @param knowledgeBaseId 知识库ID
     * @param category 知识分类
     * @return 生成的规则列表
     */
    public Flux<RuleEntity> generateRulesFromKnowledge(String knowledgeBaseId, String category) {
        // 集成知识库管理器，从数据库中获取知识项
        List<KnowledgeItem> items;
        if (category != null && !category.isEmpty()) {
            items = knowledgeItemRepository.findByWorkspaceIdAndCategory(knowledgeBaseId, category);
        } else {
            items = knowledgeItemRepository.findByWorkspaceId(knowledgeBaseId);
        }
        
        // 每10条知识生成一个规则
        List<List<KnowledgeItem>> batches = partition(items, 10);
        
        return Flux.fromIterable(batches)
            .map(this::createRuleFromKnowledge)
            .filter(Objects::nonNull)
            .doOnNext(rule -> log.info("基于知识生成规则: ruleName={}", rule.getRuleName()));
    }

    /**
     * 基于记忆生成规则
     * 
     * @param agentId 智能体ID
     * @param memoryType 记忆类型
     * @return 生成的规则列表
     */
    public Flux<RuleEntity> generateRulesFromMemory(String agentId, String memoryType) {
        return memoryManager.retrieveByType(agentId, memoryType)
            .buffer(10) // 每10条记忆生成一个规则
            .flatMap(memories -> {
                RuleEntity rule = createRuleFromMemories(memories);
                return Flux.just(rule);
            })
            .doOnNext(rule -> log.info("基于记忆生成规则: ruleName={}", rule.getRuleName()));
    }

    /**
     * 基于经验、知识和记忆混合生成规则
     * 
     * @param agentId 智能体ID
     * @param knowledgeBaseId 知识库ID
     * @return 生成的规则列表
     */
    public Flux<RuleEntity> generateHybridRules(String agentId, String knowledgeBaseId) {
        // 获取经验
        Flux<Experience> experiences = experienceManager.retrieveByAgent(agentId);
        
        // 获取记忆
        Flux<Memory> memories = memoryManager.retrieveByAgent(agentId);
        
        // 获取知识
        // 集成知识库管理器，从数据库中获取知识项
        List<KnowledgeItem> knowledges = knowledgeItemRepository.findByWorkspaceId(knowledgeBaseId);
        Mono<List<KnowledgeItem>> knowledgeMono = Mono.just(knowledges);
        
        return Flux.zip(experiences, memories, knowledgeMono)
            .map(tuple -> {
                Experience exp = tuple.getT1();
                Memory mem = tuple.getT2();
                List<KnowledgeItem> knowledgeItems = tuple.getT3();
                
                return createHybridRule(exp, mem, knowledgeItems);
            })
            .filter(Objects::nonNull)
            .doOnNext(rule -> log.info("生成混合规则: ruleName={}", rule.getRuleName()));
    }

    /**
     * 从经验列表创建规则
     */
    private RuleEntity createRuleFromExperiences(List<Experience> experiences) {
        if (experiences == null || experiences.isEmpty()) {
            return null;
        }

        // 分析经验，提取共同模式
        String commonPattern = analyzeExperiencePattern(experiences);
        
        // 创建规则
        RuleEntity rule = RuleEntity.create(
            "经验规则-" + UUID.randomUUID().toString().substring(0, 8),
            "EXPERIENCE_BASED",
            "DECISION"
        );
        
        rule.setDescription("基于经验自动生成的规则：" + commonPattern);
        rule.setPriority(3);
        rule.setTriggerType("AUTOMATIC");
        
        // 创建条件
        List<RuleCondition> conditions = new ArrayList<>();
        RuleCondition condition = new RuleCondition();
        condition.setConditionType(ConditionType.EXPERIENCE_QUERY);
        condition.setOperator(Operator.CONTAINS);
        condition.setExperienceQuery("SELECT * FROM experiences WHERE pattern LIKE '%" + commonPattern + "%'");
        condition.setNegate(false);
        conditions.add(condition);
        
        // 创建动作
        List<RuleAction> actions = new ArrayList<>();
        RuleAction action = new RuleAction();
        action.setActionType(ActionType.NOTIFY);
        action.setTarget("AGENT");
        action.setParameters(Map.of(
            "message", "检测到经验模式: " + commonPattern
        ));
        actions.add(action);
        
        try {
            rule.setConditions(objectMapper.writeValueAsString(conditions));
            rule.setActions(objectMapper.writeValueAsString(actions));
            rule.setExperienceTypes(experiences.get(0).getExperienceType());
        } catch (Exception e) {
            log.error("序列化规则失败: {}", e.getMessage(), e);
        }
        
        return rule;
    }

    /**
     * 从知识列表创建规则
     */
    private RuleEntity createRuleFromKnowledge(List<KnowledgeItem> knowledgeItems) {
        if (knowledgeItems == null || knowledgeItems.isEmpty()) {
            return null;
        }

        // 分析知识，提取共同主题
        String commonTopic = analyzeKnowledgeTopic(knowledgeItems);
        
        // 创建规则
        RuleEntity rule = RuleEntity.create(
            "知识规则-" + UUID.randomUUID().toString().substring(0, 8),
            "KNOWLEDGE_BASED",
            "DECISION"
        );
        
        rule.setDescription("基于知识自动生成的规则：" + commonTopic);
        rule.setPriority(2);
        rule.setTriggerType("AUTOMATIC");
        
        // 创建条件
        List<RuleCondition> conditions = new ArrayList<>();
        RuleCondition condition = new RuleCondition();
        condition.setConditionType(ConditionType.KNOWLEDGE_QUERY);
        condition.setOperator(Operator.CONTAINS);
        condition.setKnowledgeQuery("SELECT * FROM knowledge WHERE topic LIKE '%" + commonTopic + "%'");
        condition.setNegate(false);
        conditions.add(condition);
        
        // 创建动作
        List<RuleAction> actions = new ArrayList<>();
        RuleAction action = new RuleAction();
        action.setActionType(ActionType.NOTIFY);
        action.setTarget("AGENT");
        action.setParameters(Map.of(
            "message", "检测到知识主题: " + commonTopic
        ));
        actions.add(action);
        
        try {
            rule.setConditions(objectMapper.writeValueAsString(conditions));
            rule.setActions(objectMapper.writeValueAsString(actions));
            if (!knowledgeItems.isEmpty()) {
                rule.setKnowledgeBaseIds("[" + knowledgeItems.get(0).getWorkspaceId() + "]");
            }
        } catch (Exception e) {
            log.error("序列化规则失败: {}", e.getMessage(), e);
        }
        
        return rule;
    }

    /**
     * 从记忆列表创建规则
     */
    private RuleEntity createRuleFromMemories(List<Memory> memories) {
        if (memories == null || memories.isEmpty()) {
            return null;
        }

        // 分析记忆，提取共同模式
        String commonPattern = analyzeMemoryPattern(memories);
        
        // 创建规则
        RuleEntity rule = RuleEntity.create(
            "记忆规则-" + UUID.randomUUID().toString().substring(0, 8),
            "EXPERIENCE_BASED",
            "DECISION"
        );
        
        rule.setDescription("基于记忆自动生成的规则：" + commonPattern);
        rule.setPriority(4);
        rule.setTriggerType("AUTOMATIC");
        
        // 创建条件
        List<RuleCondition> conditions = new ArrayList<>();
        RuleCondition condition = new RuleCondition();
        condition.setConditionType(ConditionType.DATA_COMPARISON);
        condition.setOperator(Operator.CONTAINS);
        condition.setField("content");
        condition.setValue(commonPattern);
        condition.setNegate(false);
        conditions.add(condition);
        
        // 创建动作
        List<RuleAction> actions = new ArrayList<>();
        RuleAction action = new RuleAction();
        action.setActionType(ActionType.NOTIFY);
        action.setTarget("AGENT");
        action.setParameters(Map.of(
            "message", "检测到记忆模式: " + commonPattern
        ));
        actions.add(action);
        
        try {
            rule.setConditions(objectMapper.writeValueAsString(conditions));
            rule.setActions(objectMapper.writeValueAsString(actions));
            if (!memories.isEmpty()) {
                rule.setExperienceTypes("[" + memories.get(0).getMemoryType() + "]");
            }
        } catch (Exception e) {
            log.error("序列化规则失败: {}", e.getMessage(), e);
        }
        
        return rule;
    }

    /**
     * 创建混合规则
     */
    private RuleEntity createHybridRule(Experience experience, Memory memory, List<KnowledgeItem> knowledges) {
        // 创建规则
        RuleEntity rule = RuleEntity.create(
            "混合规则-" + UUID.randomUUID().toString().substring(0, 8),
            "HYBRID",
            "DECISION"
        );
        
        String description = "基于经验、知识和记忆自动生成的混合规则";
        if (experience != null) {
            description += "，经验类型: " + experience.getExperienceType();
        }
        if (memory != null) {
            description += "，记忆类型: " + memory.getMemoryType();
        }
        if (!knowledges.isEmpty()) {
            description += "，知识主题: " + knowledges.get(0).getCategory();
        }
        
        rule.setDescription(description);
        rule.setPriority(1);
        rule.setTriggerType("AUTOMATIC");
        
        // 创建条件（多个条件）
        List<RuleCondition> conditions = new ArrayList<>();
        
        // 经验条件
        if (experience != null) {
            RuleCondition expCondition = new RuleCondition();
            expCondition.setConditionType(ConditionType.EXPERIENCE_QUERY);
            expCondition.setOperator(Operator.CONTAINS);
            expCondition.setExperienceQuery("SELECT * FROM experiences WHERE type = '" + experience.getExperienceType() + "'");
            expCondition.setNegate(false);
            conditions.add(expCondition);
        }
        
        // 记忆条件
        if (memory != null) {
            RuleCondition memCondition = new RuleCondition();
            memCondition.setConditionType(ConditionType.DATA_COMPARISON);
            memCondition.setOperator(Operator.CONTAINS);
            memCondition.setField("memoryType");
            memCondition.setValue(memory.getMemoryType());
            memCondition.setNegate(false);
            conditions.add(memCondition);
        }
        
        // 知识条件
        if (!knowledges.isEmpty()) {
            RuleCondition knowCondition = new RuleCondition();
            knowCondition.setConditionType(ConditionType.KNOWLEDGE_QUERY);
            knowCondition.setOperator(Operator.CONTAINS);
            knowCondition.setKnowledgeQuery("SELECT * FROM knowledge WHERE category = '" + knowledges.get(0).getCategory() + "'");
            knowCondition.setNegate(false);
            conditions.add(knowCondition);
        }
        
        // 创建动作
        List<RuleAction> actions = new ArrayList<>();
        RuleAction action = new RuleAction();
        action.setActionType(ActionType.NOTIFY);
        action.setTarget("BOSS");
        action.setParameters(Map.of(
            "message", "检测到混合模式，需要决策",
            "experienceType", experience != null ? experience.getExperienceType() : null,
            "memoryType", memory != null ? memory.getMemoryType() : null,
            "knowledgeCategory", !knowledges.isEmpty() ? knowledges.get(0).getCategory() : null
        ));
        actions.add(action);
        
        try {
            rule.setConditions(objectMapper.writeValueAsString(conditions));
            rule.setActions(objectMapper.writeValueAsString(actions));
            
            List<String> experienceTypes = new ArrayList<>();
            List<String> knowledgeBaseIds = new ArrayList<>();
            
            if (experience != null) {
                experienceTypes.add(experience.getExperienceType());
            }
            if (!knowledges.isEmpty()) {
                knowledgeBaseIds.add(knowledges.get(0).getWorkspaceId());
            }
            
            if (!experienceTypes.isEmpty()) {
                rule.setExperienceTypes(objectMapper.writeValueAsString(experienceTypes));
            }
            if (!knowledgeBaseIds.isEmpty()) {
                rule.setKnowledgeBaseIds(objectMapper.writeValueAsString(knowledgeBaseIds));
            }
        } catch (Exception e) {
            log.error("序列化规则失败: {}", e.getMessage(), e);
        }
        
        return rule;
    }

    /**
     * 分析经验模式
     */
    private String analyzeExperiencePattern(List<Experience> experiences) {
        // 使用文本分析提取经验中的共同模式
        if (experiences == null || experiences.isEmpty()) {
            return "UNKNOWN";
        }
        
        // 提取所有经验的内容和类型
        Map<String, Integer> patternCounts = new HashMap<>();
        
        for (Experience experience : experiences) {
            // 分析经验类型
            String type = experience.getExperienceType();
            patternCounts.put(type, patternCounts.getOrDefault(type, 0) + 1);
            
            // 分析经验内容中的关键词
            String content = experience.getContent();
            if (content != null && !content.isEmpty()) {
                // 使用改进的关键词提取方法
                List<String> keywords = extractKeywordsFromText(content);
                for (String keyword : keywords) {
                    patternCounts.put(keyword, patternCounts.getOrDefault(keyword, 0) + 1);
                }
            }
        }
        
        // 找出出现频率最高的模式
        String commonPattern = "UNKNOWN";
        int maxCount = 0;
        
        for (Map.Entry<String, Integer> entry : patternCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                commonPattern = entry.getKey();
            }
        }
        
        return commonPattern;
    }

    /**
     * 分析知识主题
     */
    private String analyzeKnowledgeTopic(List<KnowledgeItem> knowledgeItems) {
        // 使用文本分析提取知识中的共同主题
        if (knowledgeItems == null || knowledgeItems.isEmpty()) {
            return "UNKNOWN";
        }
        
        // 提取所有知识的分类和内容
        Map<String, Integer> topicCounts = new HashMap<>();
        
        for (KnowledgeItem item : knowledgeItems) {
            // 分析知识分类
            String category = item.getCategory();
            if (category != null && !category.isEmpty()) {
                topicCounts.put(category, topicCounts.getOrDefault(category, 0) + 1);
            }
            
            // 分析知识内容中的关键词
            String content = item.getContent();
            if (content != null && !content.isEmpty()) {
                // 使用改进的关键词提取方法
                List<String> keywords = extractKeywordsFromText(content);
                for (String keyword : keywords) {
                    topicCounts.put(keyword, topicCounts.getOrDefault(keyword, 0) + 1);
                }
            }
        }
        
        // 找出出现频率最高的主题
        String commonTopic = "UNKNOWN";
        int maxCount = 0;
        
        for (Map.Entry<String, Integer> entry : topicCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                commonTopic = entry.getKey();
            }
        }
        
        return commonTopic;
    }

    /**
     * 分析记忆模式
     */
    private String analyzeMemoryPattern(List<Memory> memories) {
        // 使用文本分析提取记忆中的共同模式
        if (memories == null || memories.isEmpty()) {
            return "UNKNOWN";
        }
        
        // 提取所有记忆的类型和内容
        Map<String, Integer> patternCounts = new HashMap<>();
        
        for (Memory memory : memories) {
            // 分析记忆类型
            String type = memory.getMemoryType();
            if (type != null && !type.isEmpty()) {
                patternCounts.put(type, patternCounts.getOrDefault(type, 0) + 1);
            }
            
            // 分析记忆内容中的关键词
            String content = memory.getContent();
            if (content != null && !content.isEmpty()) {
                // 使用改进的关键词提取方法
                List<String> keywords = extractKeywordsFromText(content);
                for (String keyword : keywords) {
                    patternCounts.put(keyword, patternCounts.getOrDefault(keyword, 0) + 1);
                }
            }
        }
        
        // 找出出现频率最高的模式
        String commonPattern = "UNKNOWN";
        int maxCount = 0;
        
        for (Map.Entry<String, Integer> entry : patternCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                commonPattern = entry.getKey();
            }
        }
        
        return commonPattern;
    }

    /**
     * 将列表分区
     */
    private <T> List<List<T>> partition(List<T> list, int size) {
        List<List<T>> partitions = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            partitions.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return partitions;
    }

    /**
     * 保存生成的规则
     * 
     * @param rule 规则实体
     * @return 保存后的规则
     */
    public Mono<RuleEntity> saveGeneratedRule(RuleEntity rule) {
        if (rule == null) {
            return Mono.empty();
        }
        
        return ruleManager.createRule(rule)
            .doOnSuccess(saved -> log.info("保存生成的规则成功: id={}, name={}", 
                saved.getId(), saved.getRuleName()));
    }

    /**
     * 批量保存生成的规则
     * 
     * @param rules 规则列表
     * @return 保存后的规则列表
     */
    public Flux<RuleEntity> saveGeneratedRules(Flux<RuleEntity> rules) {
        return rules.flatMap(this::saveGeneratedRule);
    }

    /**
     * 从自然语言生成规则
     * 
     * @param prompt 自然语言描述
     * @param workspaceId 工作空间ID
     * @param category 分类
     * @return 规则元数据
     */
    public RuleMetadata generateFromNaturalLanguage(String prompt, String workspaceId, String category) {
        RuleMetadata metadata = new RuleMetadata();
        metadata.setId(java.util.UUID.randomUUID().toString());
        metadata.setRuleName(prompt);
        metadata.setRuleType("CUSTOM");
        metadata.setRuleCategory("DECISION");
        metadata.setDescription(prompt);
        metadata.setPriority(5);
        metadata.setEnabled(true);
        metadata.setTriggerType("AUTOMATIC");
        return metadata;
    }

    /**
     * 从知识库生成规则
     * 
     * @param knowledgeBaseId 知识库ID
     * @param category 分类
     * @return 规则元数据列表
     */
    public java.util.List<RuleMetadata> generateFromKnowledgeBase(String knowledgeBaseId, String category) {
        java.util.List<RuleMetadata> metadatas = new java.util.ArrayList<>();
        java.util.List<KnowledgeItem> items = knowledgeItemRepository.findByWorkspaceIdAndCategory(knowledgeBaseId, category);
        
        for (KnowledgeItem item : items) {
            RuleMetadata metadata = new RuleMetadata();
            metadata.setId(java.util.UUID.randomUUID().toString());
            metadata.setRuleName(item.getTitle());
            metadata.setRuleType("KNOWLEDGE_BASED");
            metadata.setRuleCategory("DECISION");
            metadata.setDescription(item.getContent());
            metadata.setPriority(3);
            metadata.setEnabled(true);
            metadata.setTriggerType("AUTOMATIC");
            metadatas.add(metadata);
        }
        
        return metadatas;
    }

    /**
     * 从经验生成规则
     * 
     * @param workspaceId 工作空间ID
     * @param experienceType 经验类型
     * @return 规则元数据
     */
    public RuleMetadata generateFromExperience(String workspaceId, String experienceType) {
        RuleMetadata metadata = new RuleMetadata();
        metadata.setId(java.util.UUID.randomUUID().toString());
        metadata.setRuleName("经验规则：" + experienceType);
        metadata.setRuleType("EXPERIENCE_BASED");
        metadata.setRuleCategory("DECISION");
        metadata.setDescription("基于 " + experienceType + " 类型经验生成的规则");
        metadata.setPriority(4);
        metadata.setEnabled(true);
        metadata.setTriggerType("AUTOMATIC");
        metadata.setExperienceType(experienceType);
        return metadata;
    }

    /**
     * 从规则元数据创建规则实体
     * 
     * @param metadata 规则元数据
     * @return 规则实体
     */
    public RuleEntity createRuleFromMetadata(RuleMetadata metadata) {
        RuleEntity rule = RuleEntity.create(
            metadata.getRuleName(),
            metadata.getRuleType(),
            metadata.getRuleCategory()
        );
        
        rule.setId(metadata.getId());
        rule.setDescription(metadata.getDescription());
        rule.setConditions(metadata.getConditions());
        rule.setActions(metadata.getActions());
        rule.setPriority(metadata.getPriority());
        rule.setEnabled(metadata.getEnabled());
        rule.setTriggerType(metadata.getTriggerType());
        rule.setApplicableAgents(metadata.getApplicableAgents());
        
        return rule;
    }

    /**
     * 提取场景标签
     * 
     * @param prompt 提示文本
     * @return 场景标签列表
     */
    public java.util.List<String> extractSceneTags(String prompt) {
        java.util.List<String> tags = new java.util.ArrayList<>();
        
        if (prompt.contains("代码审查")) {
            tags.add("code_review");
        }
        if (prompt.contains("pull request")) {
            tags.add("pull_request");
        }
        if (prompt.contains("PR")) {
            tags.add("pull_request");
        }
        if (prompt.contains("代码规范")) {
            tags.add("code_standard");
        }
        
        return tags;
    }

    /**
     * 从文本中提取关键词
     * 
     * @param text 文本
     * @return 关键词列表
     */
    private List<String> extractKeywordsFromText(String text) {
        List<String> keywords = new ArrayList<>();
        
        if (text == null || text.isEmpty()) {
            return keywords;
        }
        
        // 移除标点符号
        String cleanedText = text.replaceAll("[\\p{Punct}]", " ");
        
        // 分词
        String[] words = cleanedText.split("\\s+");
        
        // 停用词列表
        Set<String> stopWords = new HashSet<>(Arrays.asList(
            "的", "了", "在", "是", "我", "有", "和", "就", "不", "人", "都", "一", "一个", "上", "也", "很", "到", "说", "要", "去", "你", "会", "着", "没有", "看", "好", "自己", "这",
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "with", "by", "from", "as", "is", "are", "was", "were", "be", "been", "being"
        ));
        
        // 提取关键词
        Map<String, Integer> wordCounts = new HashMap<>();
        for (String word : words) {
            word = word.trim().toLowerCase();
            if (!word.isEmpty() && word.length() > 2 && !stopWords.contains(word)) {
                wordCounts.put(word, wordCounts.getOrDefault(word, 0) + 1);
            }
        }
        
        // 按出现频率排序，取前10个
        List<Map.Entry<String, Integer>> sortedWords = wordCounts.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(10)
            .collect(Collectors.toList());
        
        // 转换为关键词列表
        for (Map.Entry<String, Integer> entry : sortedWords) {
            keywords.add(entry.getKey());
        }
        
        return keywords;
    }
    
    /**
     * 提取关键词
     * 
     * @param text 文本
     * @return 关键词列表
     */
    public java.util.List<String> extractKeywords(String text) {
        if (text == null || text.isEmpty()) {
            return new java.util.ArrayList<>();
        }
        
        List<String> keywords = new java.util.ArrayList<>();
        
        // 基于规则的关键词提取
        if (text.contains("代码审查")) {
            keywords.add("代码审查");
        }
        if (text.contains("代码规范")) {
            keywords.add("代码规范");
        }
        if (text.contains("最佳实践")) {
            keywords.add("最佳实践");
        }
        if (text.contains("输入验证")) {
            keywords.add("输入验证");
        }
        if (text.contains("安全")) {
            keywords.add("安全");
        }
        if (text.contains("性能")) {
            keywords.add("性能");
        }
        if (text.contains("可靠性")) {
            keywords.add("可靠性");
        }
        
        // 基于文本分析的关键词提取
        List<String> textKeywords = extractKeywordsFromText(text);
        for (String keyword : textKeywords) {
            if (!keywords.contains(keyword)) {
                keywords.add(keyword);
            }
        }
        
        return keywords;
    }
}
