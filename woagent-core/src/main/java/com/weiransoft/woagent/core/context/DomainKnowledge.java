package com.weiransoft.woagent.core.context;

import java.util.List;
import java.util.Map;

/**
 * 领域知识库
 * 存储特定领域的知识和信息
 */
public class DomainKnowledge {
    
    /**
     * 知识图谱
     */
    private KnowledgeGraph knowledgeGraph;
    
    /**
     * 概念库
     */
    private ConceptLibrary conceptLibrary;
    
    /**
     * 规则库
     */
    private RuleLibrary ruleLibrary;
    
    /**
     * 案例库
     */
    private CaseLibrary caseLibrary;
    
    /**
     * 最佳实践库
     */
    private BestPracticeLibrary bestPracticeLibrary;
    
    /**
     * 构造函数
     */
    public DomainKnowledge() {
    }
    
    /**
     * 获取知识图谱
     */
    public KnowledgeGraph getKnowledgeGraph() {
        return knowledgeGraph;
    }
    
    /**
     * 设置知识图谱
     */
    public void setKnowledgeGraph(KnowledgeGraph knowledgeGraph) {
        this.knowledgeGraph = knowledgeGraph;
    }
    
    /**
     * 获取概念库
     */
    public ConceptLibrary getConceptLibrary() {
        return conceptLibrary;
    }
    
    /**
     * 设置概念库
     */
    public void setConceptLibrary(ConceptLibrary conceptLibrary) {
        this.conceptLibrary = conceptLibrary;
    }
    
    /**
     * 获取规则库
     */
    public RuleLibrary getRuleLibrary() {
        return ruleLibrary;
    }
    
    /**
     * 设置规则库
     */
    public void setRuleLibrary(RuleLibrary ruleLibrary) {
        this.ruleLibrary = ruleLibrary;
    }
    
    /**
     * 获取案例库
     */
    public CaseLibrary getCaseLibrary() {
        return caseLibrary;
    }
    
    /**
     * 设置案例库
     */
    public void setCaseLibrary(CaseLibrary caseLibrary) {
        this.caseLibrary = caseLibrary;
    }
    
    /**
     * 获取最佳实践库
     */
    public BestPracticeLibrary getBestPracticeLibrary() {
        return bestPracticeLibrary;
    }
    
    /**
     * 设置最佳实践库
     */
    public void setBestPracticeLibrary(BestPracticeLibrary bestPracticeLibrary) {
        this.bestPracticeLibrary = bestPracticeLibrary;
    }
}

/**
 * 知识图谱
 */
class KnowledgeGraph {
    private String graphId;
    private List<KnowledgeNode> nodes;
    private List<KnowledgeEdge> edges;
    
    public String getGraphId() {
        return graphId;
    }
    
    public void setGraphId(String graphId) {
        this.graphId = graphId;
    }
    
    public List<KnowledgeNode> getNodes() {
        return nodes;
    }
    
    public void setNodes(List<KnowledgeNode> nodes) {
        this.nodes = nodes;
    }
    
    public List<KnowledgeEdge> getEdges() {
        return edges;
    }
    
    public void setEdges(List<KnowledgeEdge> edges) {
        this.edges = edges;
    }
}

/**
 * 知识节点
 */
class KnowledgeNode {
    private String id;
    private String type;
    private String text;
    private Map<String, Object> properties;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getType() {
        return type;
    }
    
    public void setType(String type) {
        this.type = type;
    }
    
    public Map<String, Object> getProperties() {
        return properties;
    }
    
    public void setProperties(Map<String, Object> properties) {
        this.properties = properties;
    }
    
    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return text;
    }
    
    /**
     * 设置文本内容
     * @param text 文本内容
     */
    public void setText(String text) {
        this.text = text;
    }
}

/**
 * 知识边
 */
class KnowledgeEdge {
    private String id;
    private String sourceId;
    private String targetId;
    private String relationType;
    private Double weight;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getSourceId() {
        return sourceId;
    }
    
    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }
    
    public String getTargetId() {
        return targetId;
    }
    
    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }
    
    public String getRelationType() {
        return relationType;
    }
    
    public void setRelationType(String relationType) {
        this.relationType = relationType;
    }
    
    public Double getWeight() {
        return weight;
    }
    
    public void setWeight(Double weight) {
        this.weight = weight;
    }
}

/**
 * 概念库
 */
class ConceptLibrary {
    private List<Concept> concepts;
    
    public List<Concept> getConcepts() {
        return concepts;
    }
    
    public void setConcepts(List<Concept> concepts) {
        this.concepts = concepts;
    }
}

/**
 * 概念
 */
class Concept {
    private String id;
    private String name;
    private String definition;
    private List<String> synonyms;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getDefinition() {
        return definition;
    }
    
    public void setDefinition(String definition) {
        this.definition = definition;
    }
    
    public List<String> getSynonyms() {
        return synonyms;
    }
    
    public void setSynonyms(List<String> synonyms) {
        this.synonyms = synonyms;
    }
}

/**
 * 规则库
 */
class RuleLibrary {
    private List<Rule> rules;
    
    public List<Rule> getRules() {
        return rules;
    }
    
    public void setRules(List<Rule> rules) {
        this.rules = rules;
    }
}

/**
 * 规则
 */
class Rule {
    private String id;
    private String name;
    private String condition;
    private String action;
    private Integer priority;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getCondition() {
        return condition;
    }
    
    public void setCondition(String condition) {
        this.condition = condition;
    }
    
    public String getAction() {
        return action;
    }
    
    public void setAction(String action) {
        this.action = action;
    }
    
    public Integer getPriority() {
        return priority;
    }
    
    public void setPriority(Integer priority) {
        this.priority = priority;
    }
}

/**
 * 案例库
 */
class CaseLibrary {
    private List<Case> cases;
    
    public List<Case> getCases() {
        return cases;
    }
    
    public void setCases(List<Case> cases) {
        this.cases = cases;
    }
}

/**
 * 案例
 */
class Case {
    private String id;
    private String title;
    private String description;
    private String solution;
    private List<String> tags;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getTitle() {
        return title;
    }
    
    public void setTitle(String title) {
        this.title = title;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public String getSolution() {
        return solution;
    }
    
    public void setSolution(String solution) {
        this.solution = solution;
    }
    
    public List<String> getTags() {
        return tags;
    }
    
    public void setTags(List<String> tags) {
        this.tags = tags;
    }
}

/**
 * 最佳实践库
 */
class BestPracticeLibrary {
    private List<BestPractice> bestPractices;
    
    public List<BestPractice> getBestPractices() {
        return bestPractices;
    }
    
    public void setBestPractices(List<BestPractice> bestPractices) {
        this.bestPractices = bestPractices;
    }
}

/**
 * 最佳实践
 */
class BestPractice {
    private String id;
    private String title;
    private String description;
    private String category;
    private Integer effectiveness;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getTitle() {
        return title;
    }
    
    public void setTitle(String title) {
        this.title = title;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public String getCategory() {
        return category;
    }
    
    public void setCategory(String category) {
        this.category = category;
    }
    
    public Integer getEffectiveness() {
        return effectiveness;
    }
    
    public void setEffectiveness(Integer effectiveness) {
        this.effectiveness = effectiveness;
    }
}
