package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 跨域迁移管理器
 *
 * 核心功能：
 * 1. 知识迁移 - 将从一个领域学到的知识迁移到另一个领域
 * 2. 技能抽象 - 提取跨域通用的技能模式
 * 3. 适应度评估 - 评估迁移效果
 * 4. 黑科技工具识别 - 识别具有跨域价值的创新工具
 *
 * 根据HyperAgents论文，跨领域泛化能力是区分DGM和DGM-H的关键特征之一。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class CrossDomainTransfer {

    private static final Logger logger = LoggerFactory.getLogger(CrossDomainTransfer.class);

    /**
     * 默认最小相似度阈值
     */
    private static final double DEFAULT_MIN_SIMILARITY_THRESHOLD = 0.6;

    /**
     * 默认迁移成功率阈值
     */
    private static final double DEFAULT_MIGRATION_SUCCESS_THRESHOLD = 0.7;

    /**
     * 领域知识库：domain -> KnowledgeEntry列表
     */
    private final Map<String, List<KnowledgeEntry>> domainKnowledgeBase;

    /**
     * 跨域迁移历史
     */
    private final List<TransferRecord> transferHistory;

    /**
     * 技能抽象库：skillId -> SkillAbstraction
     */
    private final Map<String, SkillAbstraction> skillLibrary;

    /**
     * 黑科技工具库：toolId -> BlackTechTool
     */
    private final Map<String, BlackTechTool> blackTechToolLibrary;

    /**
     * 最小相似度阈值
     */
    private double minSimilarityThreshold;

    /**
     * 迁移成功率阈值
     */
    private double migrationSuccessThreshold;

    /**
     * 构造函数
     */
    public CrossDomainTransfer() {
        this.domainKnowledgeBase = new ConcurrentHashMap<>();
        this.transferHistory = Collections.synchronizedList(new ArrayList<>());
        this.skillLibrary = new ConcurrentHashMap<>();
        this.blackTechToolLibrary = new ConcurrentHashMap<>();
        this.minSimilarityThreshold = DEFAULT_MIN_SIMILARITY_THRESHOLD;
        this.migrationSuccessThreshold = DEFAULT_MIGRATION_SUCCESS_THRESHOLD;
        logger.info("CrossDomainTransfer初始化完成，最小相似度阈值: {}, 迁移成功率阈值: {}",
                minSimilarityThreshold, migrationSuccessThreshold);
    }

    /**
     * 添加领域知识
     *
     * @param domain 领域名称
     * @param knowledge 知识条目
     * @return 是否添加成功
     */
    public boolean addDomainKnowledge(String domain, KnowledgeEntry knowledge) {
        if (domain == null || domain.isEmpty() || knowledge == null) {
            logger.warn("领域或知识条目为空");
            return false;
        }

        domainKnowledgeBase.computeIfAbsent(domain, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(knowledge);

        logger.debug("领域知识已添加: domain={}, knowledgeId={}", domain, knowledge.getKnowledgeId());
        return true;
    }

    /**
     * 批量添加领域知识
     *
     * @param domain 领域名称
     * @param knowledgeList 知识条目列表
     * @return 成功添加的数量
     */
    public int addDomainKnowledgeBatch(String domain, List<KnowledgeEntry> knowledgeList) {
        if (knowledgeList == null || knowledgeList.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (KnowledgeEntry knowledge : knowledgeList) {
            if (addDomainKnowledge(domain, knowledge)) {
                count++;
            }
        }

        logger.info("批量添加领域知识: domain={}, count={}", domain, count);
        return count;
    }

    /**
     * 获取领域知识
     *
     * @param domain 领域名称
     * @return 知识条目列表
     */
    public List<KnowledgeEntry> getDomainKnowledge(String domain) {
        List<KnowledgeEntry> knowledge = domainKnowledgeBase.get(domain);
        return knowledge != null ? new ArrayList<>(knowledge) : Collections.emptyList();
    }

    /**
     * 执行跨域迁移
     *
     * @param sourceDomain 源领域
     * @param targetDomain 目标领域
     * @param component 可迁移的组件
     * @return 迁移结果
     */
    public TransferResult transfer(String sourceDomain, String targetDomain, AgentCodeComponent component) {
        if (sourceDomain == null || targetDomain == null || component == null) {
            return TransferResult.failure("参数不能为空");
        }

        if (sourceDomain.equals(targetDomain)) {
            return TransferResult.failure("源领域和目标领域相同，无需迁移");
        }

        logger.info("开始跨域迁移: source={}, target={}, componentId={}",
                sourceDomain, targetDomain, component.getComponentId());

        double similarity = calculateDomainSimilarity(sourceDomain, targetDomain);
        if (similarity < minSimilarityThreshold) {
            logger.warn("领域相似度低于阈值: similarity={}, threshold={}", similarity, minSimilarityThreshold);
            return TransferResult.failure("领域相似度不足: " + similarity);
        }

        List<KnowledgeEntry> sourceKnowledge = getDomainKnowledge(sourceDomain);
        if (sourceKnowledge.isEmpty()) {
            return TransferResult.failure("源领域没有可迁移的知识");
        }

        AgentCodeComponent adaptedComponent = adaptToTargetDomain(component, sourceDomain, targetDomain, similarity);

        TransferResult result = TransferResult.success(adaptedComponent, similarity);
        recordTransfer(sourceDomain, targetDomain, component, adaptedComponent, similarity);

        logger.info("跨域迁移完成: source={}, target={}, similarity={}, success={}",
                sourceDomain, targetDomain, similarity, result.isSuccess());

        return result;
    }

    /**
     * 计算领域相似度
     *
     * 使用知识条目重叠度和技能模式相似度来计算
     */
    public double calculateDomainSimilarity(String domain1, String domain2) {
        List<KnowledgeEntry> knowledge1 = getDomainKnowledge(domain1);
        List<KnowledgeEntry> knowledge2 = getDomainKnowledge(domain2);

        if (knowledge1.isEmpty() || knowledge2.isEmpty()) {
            return 0.0;
        }

        Set<String> keywords1 = extractKeywords(knowledge1);
        Set<String> keywords2 = extractKeywords(knowledge2);

        if (keywords1.isEmpty() || keywords2.isEmpty()) {
            return 0.0;
        }

        Set<String> intersection = new HashSet<>(keywords1);
        intersection.retainAll(keywords2);

        Set<String> union = new HashSet<>(keywords1);
        union.addAll(keywords2);

        return (double) intersection.size() / union.size();
    }

    /**
     * 提取知识条目关键词
     */
    private Set<String> extractKeywords(List<KnowledgeEntry> knowledgeList) {
        Set<String> keywords = new HashSet<>();
        for (KnowledgeEntry entry : knowledgeList) {
            keywords.addAll(entry.getKeywords());
        }
        return keywords;
    }

    /**
     * 适配到目标领域
     */
    private AgentCodeComponent adaptToTargetDomain(AgentCodeComponent component,
                                                   String sourceDomain,
                                                   String targetDomain,
                                                   double similarity) {
        AgentCodeComponent adapted = component.deepCopy();

        adapted.setDescription("[迁移:" + sourceDomain + "→" + targetDomain + "]" +
                " 相似度:" + String.format("%.2f", similarity) + " | " + adapted.getDescription());

        return adapted;
    }

    /**
     * 记录迁移历史
     */
    private void recordTransfer(String sourceDomain, String targetDomain,
                                AgentCodeComponent original,
                                AgentCodeComponent adapted,
                                double similarity) {
        TransferRecord record = new TransferRecord();
        record.setRecordId(UUID.randomUUID().toString());
        record.setSourceDomain(sourceDomain);
        record.setTargetDomain(targetDomain);
        record.setComponentId(original.getComponentId());
        record.setAdaptedComponentId(adapted.getComponentId());
        record.setSimilarity(similarity);
        record.setTimestamp(System.currentTimeMillis());

        transferHistory.add(record);

        if (transferHistory.size() > 1000) {
            transferHistory.remove(0);
        }
    }

    /**
     * 抽象跨域技能
     *
     * @param domain1 领域1
     * @param domain2 领域2
     * @return 技能抽象
     */
    public SkillAbstraction abstractCrossDomainSkill(String domain1, String domain2) {
        List<KnowledgeEntry> knowledge1 = getDomainKnowledge(domain1);
        List<KnowledgeEntry> knowledge2 = getDomainKnowledge(domain2);

        if (knowledge1.isEmpty() || knowledge2.isEmpty()) {
            return null;
        }

        Set<String> commonPatterns = findCommonPatterns(knowledge1, knowledge2);
        if (commonPatterns.isEmpty()) {
            return null;
        }

        String skillId = "skill_" + domain1 + "_" + domain2 + "_" + System.currentTimeMillis();
        SkillAbstraction skill = new SkillAbstraction();
        skill.setSkillId(skillId);
        skill.setSourceDomains(Arrays.asList(domain1, domain2));
        skill.setCommonPatterns(new ArrayList<>(commonPatterns));
        skill.setAbstractionLevel(calculateAbstractionLevel(commonPatterns, knowledge1, knowledge2));
        skill.setCreatedAt(System.currentTimeMillis());

        skillLibrary.put(skillId, skill);

        logger.info("跨域技能已抽象: skillId={}, domains={}, patterns={}",
                skillId, skill.getSourceDomains(), commonPatterns.size());

        return skill;
    }

    /**
     * 查找共同模式
     */
    private Set<String> findCommonPatterns(List<KnowledgeEntry> knowledge1, List<KnowledgeEntry> knowledge2) {
        Map<String, Integer> patternCount = new HashMap<>();

        for (KnowledgeEntry entry : knowledge1) {
            for (String pattern : entry.getPatterns()) {
                patternCount.merge(pattern, 1, Integer::sum);
            }
        }

        Set<String> commonPatterns = new HashSet<>();
        for (KnowledgeEntry entry : knowledge2) {
            for (String pattern : entry.getPatterns()) {
                if (patternCount.containsKey(pattern)) {
                    commonPatterns.add(pattern);
                }
            }
        }

        return commonPatterns;
    }

    /**
     * 计算抽象级别
     */
    private double calculateAbstractionLevel(Set<String> patterns,
                                            List<KnowledgeEntry> knowledge1,
                                            List<KnowledgeEntry> knowledge2) {
        double totalKnowledge = knowledge1.size() + knowledge2.size();
        if (totalKnowledge == 0) {
            return 0.0;
        }
        return patterns.size() / totalKnowledge;
    }

    /**
     * 注册黑科技工具
     *
     * @param tool 黑科技工具
     * @return 是否注册成功
     */
    public boolean registerBlackTechTool(BlackTechTool tool) {
        if (tool == null || tool.getToolId() == null) {
            return false;
        }

        blackTechToolLibrary.put(tool.getToolId(), tool);
        logger.info("黑科技工具已注册: toolId={}, name={}, crossDomainValue={}",
                tool.getToolId(), tool.getName(), tool.getCrossDomainValue());
        return true;
    }

    /**
     * 获取黑科技工具
     *
     * @param toolId 工具ID
     * @return 黑科技工具
     */
    public BlackTechTool getBlackTechTool(String toolId) {
        return blackTechToolLibrary.get(toolId);
    }

    /**
     * 获取具有跨域价值的工具
     *
     * @param minCrossDomainValue 最小跨域价值
     * @return 黑科技工具列表
     */
    public List<BlackTechTool> getHighCrossDomainValueTools(double minCrossDomainValue) {
        return blackTechToolLibrary.values().stream()
                .filter(tool -> tool.getCrossDomainValue() >= minCrossDomainValue)
                .sorted((t1, t2) -> Double.compare(t2.getCrossDomainValue(), t1.getCrossDomainValue()))
                .collect(Collectors.toList());
    }

    /**
     * 评估迁移成功率
     *
     * @param domain 领域
     * @return 迁移成功率
     */
    public double evaluateMigrationSuccessRate(String domain) {
        List<TransferRecord> domainTransfers = transferHistory.stream()
                .filter(r -> r.getSourceDomain().equals(domain) || r.getTargetDomain().equals(domain))
                .collect(Collectors.toList());

        if (domainTransfers.isEmpty()) {
            return 0.0;
        }

        long successfulTransfers = domainTransfers.stream()
                .filter(r -> r.getSimilarity() >= minSimilarityThreshold)
                .count();

        return (double) successfulTransfers / domainTransfers.size();
    }

    /**
     * 获取迁移历史
     *
     * @param limit 返回记录数限制
     * @return 迁移历史
     */
    public List<TransferRecord> getTransferHistory(int limit) {
        int size = transferHistory.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(transferHistory.subList(fromIndex, size));
    }

    /**
     * 获取技能库
     */
    public Collection<SkillAbstraction> getSkillLibrary() {
        return new ArrayList<>(skillLibrary.values());
    }

    /**
     * 获取黑科技工具库
     */
    public Collection<BlackTechTool> getBlackTechToolLibrary() {
        return new ArrayList<>(blackTechToolLibrary.values());
    }

    /**
     * 设置最小相似度阈值
     */
    public void setMinSimilarityThreshold(double threshold) {
        if (threshold >= 0.0 && threshold <= 1.0) {
            this.minSimilarityThreshold = threshold;
            logger.info("最小相似度阈值已更新: {}", threshold);
        }
    }

    /**
     * 设置迁移成功率阈值
     */
    public void setMigrationSuccessThreshold(double threshold) {
        if (threshold >= 0.0 && threshold <= 1.0) {
            this.migrationSuccessThreshold = threshold;
            logger.info("迁移成功率阈值已更新: {}", threshold);
        }
    }

    /**
     * 获取迁移统计
     */
    public TransferStatistics getStatistics() {
        TransferStatistics stats = new TransferStatistics();
        stats.setTotalTransfers(transferHistory.size());
        stats.setUniqueDomains(domainKnowledgeBase.size());
        stats.setTotalSkills(skillLibrary.size());
        stats.setTotalBlackTechTools(blackTechToolLibrary.size());

        if (!transferHistory.isEmpty()) {
            double avgSimilarity = transferHistory.stream()
                    .mapToDouble(TransferRecord::getSimilarity)
                    .average()
                    .orElse(0.0);
            stats.setAverageSimilarity(avgSimilarity);
        }

        return stats;
    }

    /**
     * 知识条目
     */
    public static class KnowledgeEntry {
        private String knowledgeId;
        private String domain;
        private String content;
        private Set<String> keywords;
        private Set<String> patterns;
        private double confidence;
        private long createdAt;
        private Map<String, Object> metadata;

        public KnowledgeEntry() {
            this.knowledgeId = UUID.randomUUID().toString();
            this.keywords = new HashSet<>();
            this.patterns = new HashSet<>();
            this.confidence = 1.0;
            this.createdAt = System.currentTimeMillis();
            this.metadata = new HashMap<>();
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public void setKnowledgeId(String knowledgeId) {
            this.knowledgeId = knowledgeId;
        }

        public String getDomain() {
            return domain;
        }

        public void setDomain(String domain) {
            this.domain = domain;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public Set<String> getKeywords() {
            return keywords;
        }

        public void setKeywords(Set<String> keywords) {
            this.keywords = keywords;
        }

        public void addKeyword(String keyword) {
            this.keywords.add(keyword);
        }

        public Set<String> getPatterns() {
            return patterns;
        }

        public void setPatterns(Set<String> patterns) {
            this.patterns = patterns;
        }

        public void addPattern(String pattern) {
            this.patterns.add(pattern);
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(long createdAt) {
            this.createdAt = createdAt;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }
    }

    /**
     * 技能抽象
     */
    public static class SkillAbstraction {
        private String skillId;
        private List<String> sourceDomains;
        private List<String> commonPatterns;
        private double abstractionLevel;
        private long createdAt;
        private Map<String, Object> metadata;

        public SkillAbstraction() {
            this.metadata = new HashMap<>();
        }

        public String getSkillId() {
            return skillId;
        }

        public void setSkillId(String skillId) {
            this.skillId = skillId;
        }

        public List<String> getSourceDomains() {
            return sourceDomains;
        }

        public void setSourceDomains(List<String> sourceDomains) {
            this.sourceDomains = sourceDomains;
        }

        public List<String> getCommonPatterns() {
            return commonPatterns;
        }

        public void setCommonPatterns(List<String> commonPatterns) {
            this.commonPatterns = commonPatterns;
        }

        public double getAbstractionLevel() {
            return abstractionLevel;
        }

        public void setAbstractionLevel(double abstractionLevel) {
            this.abstractionLevel = abstractionLevel;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(long createdAt) {
            this.createdAt = createdAt;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }
    }

    /**
     * 黑科技工具
     */
    public static class BlackTechTool {
        private String toolId;
        private String name;
        private String description;
        private String implementation;
        private List<String> applicableDomains;
        private double crossDomainValue;
        private double innovationScore;
        private long createdAt;
        private Map<String, Object> metadata;

        public BlackTechTool() {
            this.createdAt = System.currentTimeMillis();
            this.metadata = new HashMap<>();
        }

        public String getToolId() {
            return toolId;
        }

        public void setToolId(String toolId) {
            this.toolId = toolId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getImplementation() {
            return implementation;
        }

        public void setImplementation(String implementation) {
            this.implementation = implementation;
        }

        public List<String> getApplicableDomains() {
            return applicableDomains;
        }

        public void setApplicableDomains(List<String> applicableDomains) {
            this.applicableDomains = applicableDomains;
        }

        public double getCrossDomainValue() {
            return crossDomainValue;
        }

        public void setCrossDomainValue(double crossDomainValue) {
            this.crossDomainValue = crossDomainValue;
        }

        public double getInnovationScore() {
            return innovationScore;
        }

        public void setInnovationScore(double innovationScore) {
            this.innovationScore = innovationScore;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(long createdAt) {
            this.createdAt = createdAt;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }
    }

    /**
     * 迁移记录
     */
    public static class TransferRecord {
        private String recordId;
        private String sourceDomain;
        private String targetDomain;
        private String componentId;
        private String adaptedComponentId;
        private double similarity;
        private long timestamp;

        public String getRecordId() {
            return recordId;
        }

        public void setRecordId(String recordId) {
            this.recordId = recordId;
        }

        public String getSourceDomain() {
            return sourceDomain;
        }

        public void setSourceDomain(String sourceDomain) {
            this.sourceDomain = sourceDomain;
        }

        public String getTargetDomain() {
            return targetDomain;
        }

        public void setTargetDomain(String targetDomain) {
            this.targetDomain = targetDomain;
        }

        public String getComponentId() {
            return componentId;
        }

        public void setComponentId(String componentId) {
            this.componentId = componentId;
        }

        public String getAdaptedComponentId() {
            return adaptedComponentId;
        }

        public void setAdaptedComponentId(String adaptedComponentId) {
            this.adaptedComponentId = adaptedComponentId;
        }

        public double getSimilarity() {
            return similarity;
        }

        public void setSimilarity(double similarity) {
            this.similarity = similarity;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }
    }

    /**
     * 迁移结果
     */
    public static class TransferResult {
        private final boolean success;
        private final AgentCodeComponent adaptedComponent;
        private final double similarity;
        private final String errorMessage;

        private TransferResult(boolean success, AgentCodeComponent adaptedComponent,
                             double similarity, String errorMessage) {
            this.success = success;
            this.adaptedComponent = adaptedComponent;
            this.similarity = similarity;
            this.errorMessage = errorMessage;
        }

        public static TransferResult success(AgentCodeComponent adaptedComponent, double similarity) {
            return new TransferResult(true, adaptedComponent, similarity, null);
        }

        public static TransferResult failure(String errorMessage) {
            return new TransferResult(false, null, 0.0, errorMessage);
        }

        public boolean isSuccess() {
            return success;
        }

        public AgentCodeComponent getAdaptedComponent() {
            return adaptedComponent;
        }

        public double getSimilarity() {
            return similarity;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }

    /**
     * 迁移统计
     */
    public static class TransferStatistics {
        private int totalTransfers;
        private int uniqueDomains;
        private int totalSkills;
        private int totalBlackTechTools;
        private double averageSimilarity;

        public int getTotalTransfers() {
            return totalTransfers;
        }

        public void setTotalTransfers(int totalTransfers) {
            this.totalTransfers = totalTransfers;
        }

        public int getUniqueDomains() {
            return uniqueDomains;
        }

        public void setUniqueDomains(int uniqueDomains) {
            this.uniqueDomains = uniqueDomains;
        }

        public int getTotalSkills() {
            return totalSkills;
        }

        public void setTotalSkills(int totalSkills) {
            this.totalSkills = totalSkills;
        }

        public int getTotalBlackTechTools() {
            return totalBlackTechTools;
        }

        public void setTotalBlackTechTools(int totalBlackTechTools) {
            this.totalBlackTechTools = totalBlackTechTools;
        }

        public double getAverageSimilarity() {
            return averageSimilarity;
        }

        public void setAverageSimilarity(double averageSimilarity) {
            this.averageSimilarity = averageSimilarity;
        }
    }
}
