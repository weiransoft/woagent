package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 知识图谱构建器
 * 负责构建和管理知识图谱
 * 
 * 核心功能：
 * 1. 构建知识图谱
 * 2. 添加经验节点
 * 3. 构建边
 * 4. 查询知识图谱
 */
@Component
public class KnowledgeGraphBuilder {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeGraphBuilder.class);

    /**
     * 构建知识图谱
     * @param experiences 经验列表
     * @param memories 记忆列表
     * @return 知识图谱
     */
    public KnowledgeGraph buildKnowledgeGraph(List<SuccessExperience> experiences, 
                                            List<FailureExperience> memories) {
        log.info("构建知识图谱，经验数量: {}, 记忆数量: {}", 
            experiences.size(), memories.size());
        
        KnowledgeGraph graph = new KnowledgeGraph();
        graph.setGraphId("KG-" + System.currentTimeMillis());
        graph.setNodes(new ArrayList<>());
        graph.setEdges(new ArrayList<>());
        
        addExperienceNodes(graph, experiences);
        addMemoryNodes(graph, memories);
        addConceptNodes(graph, experiences, memories);
        buildEdges(graph, experiences, memories);
        
        log.debug("知识图谱构建完成，节点数量: {}, 边数量: {}", 
            graph.getNodes().size(), graph.getEdges().size());
        
        return graph;
    }

    /**
     * 添加经验节点
     * @param graph 知识图谱
     * @param experiences 经验列表
     */
    private void addExperienceNodes(KnowledgeGraph graph, List<SuccessExperience> experiences) {
        log.debug("添加经验节点，数量: {}", experiences.size());
        
        for (SuccessExperience experience : experiences) {
            KnowledgeNode node = new KnowledgeNode();
            node.setId("EXP-" + experience.getId());
            node.setType("EXPERIENCE");
            node.setText(experience.getDescription());
            
            Map<String, Object> properties = new HashMap<>();
            properties.put("type", "SUCCESS");
            properties.put("taskId", experience.getTaskId());
            properties.put("importance", experience.getImportance());
            if (experience.getTags() != null) {
                properties.put("tags", experience.getTags());
            }
            node.setProperties(properties);
            
            graph.getNodes().add(node);
        }
    }

    /**
     * 添加记忆节点
     * @param graph 知识图谱
     * @param memories 记忆列表
     */
    private void addMemoryNodes(KnowledgeGraph graph, List<FailureExperience> memories) {
        log.debug("添加记忆节点，数量: {}", memories.size());
        
        for (FailureExperience memory : memories) {
            KnowledgeNode node = new KnowledgeNode();
            node.setId("MEM-" + memory.getId());
            node.setType("MEMORY");
            node.setText(memory.getDescription());
            
            Map<String, Object> properties = new HashMap<>();
            properties.put("type", "FAILURE");
            properties.put("taskId", memory.getTaskId());
            properties.put("importance", memory.getImportance());
            if (memory.getTags() != null) {
                properties.put("tags", memory.getTags());
            }
            node.setProperties(properties);
            
            graph.getNodes().add(node);
        }
    }

    /**
     * 添加概念节点
     * @param graph 知识图谱
     * @param experiences 经验列表
     * @param memories 记忆列表
     */
    private void addConceptNodes(KnowledgeGraph graph, List<SuccessExperience> experiences, 
                                 List<FailureExperience> memories) {
        log.debug("添加概念节点");
        
        Map<String, ConceptNode> conceptMap = new HashMap<>();
        
        for (SuccessExperience experience : experiences) {
            if (experience.getTags() != null) {
                for (String tag : experience.getTags()) {
                    conceptMap.putIfAbsent(tag, new ConceptNode(tag));
                }
            }
        }
        
        for (FailureExperience memory : memories) {
            if (memory.getTags() != null) {
                for (String tag : memory.getTags()) {
                    conceptMap.putIfAbsent(tag, new ConceptNode(tag));
                }
            }
        }
        
        for (ConceptNode conceptNode : conceptMap.values()) {
            KnowledgeNode node = new KnowledgeNode();
            node.setId("CON-" + conceptNode.getName());
            node.setType("CONCEPT");
            node.setText(conceptNode.getName());
            
            Map<String, Object> properties = new HashMap<>();
            properties.put("occurrence", conceptNode.getOccurrence());
            node.setProperties(properties);
            
            graph.getNodes().add(node);
        }
    }

    /**
     * 构建边
     * @param graph 知识图谱
     * @param experiences 经验列表
     * @param memories 记忆列表
     */
    private void buildEdges(KnowledgeGraph graph, List<SuccessExperience> experiences, 
                           List<FailureExperience> memories) {
        log.debug("构建边");
        
        for (SuccessExperience experience : experiences) {
            String experienceNodeId = "EXP-" + experience.getId();
            
            if (experience.getTags() != null) {
                for (String tag : experience.getTags()) {
                    String conceptNodeId = "CON-" + tag;
                    
                    KnowledgeEdge edge = new KnowledgeEdge();
                    edge.setId("EDGE-" + experienceNodeId + "-" + conceptNodeId);
                    edge.setSourceId(experienceNodeId);
                    edge.setTargetId(conceptNodeId);
                    edge.setRelationType("HAS_TAG");
                    edge.setWeight(1.0);
                    
                    graph.getEdges().add(edge);
                }
            }
        }
        
        for (FailureExperience memory : memories) {
            String memoryNodeId = "MEM-" + memory.getId();
            
            if (memory.getTags() != null) {
                for (String tag : memory.getTags()) {
                    String conceptNodeId = "CON-" + tag;
                    
                    KnowledgeEdge edge = new KnowledgeEdge();
                    edge.setId("EDGE-" + memoryNodeId + "-" + conceptNodeId);
                    edge.setSourceId(memoryNodeId);
                    edge.setTargetId(conceptNodeId);
                    edge.setRelationType("HAS_TAG");
                    edge.setWeight(1.0);
                    
                    graph.getEdges().add(edge);
                }
            }
        }
    }

    /**
     * 查询知识图谱
     * @param graph 知识图谱
     * @param query 查询条件
     * @return 查询结果
     */
    public List<KnowledgeNode> queryKnowledgeGraph(KnowledgeGraph graph, String query) {
        log.debug("查询知识图谱，查询条件: {}", query);
        
        List<KnowledgeNode> results = graph.getNodes().stream()
            .filter(node -> node.getText() != null && node.getText().contains(query))
            .collect(Collectors.toList());
        
        log.debug("知识图谱查询完成，结果数量: {}", results.size());
        return results;
    }

    /**
     * 获取相关节点
     * @param graph 知识图谱
     * @param nodeId 节点ID
     * @return 相关节点列表
     */
    public List<KnowledgeNode> getRelatedNodes(KnowledgeGraph graph, String nodeId) {
        log.debug("获取相关节点，节点ID: {}", nodeId);
        
        List<String> relatedNodeIds = graph.getEdges().stream()
            .filter(edge -> edge.getSourceId().equals(nodeId) || edge.getTargetId().equals(nodeId))
            .map(edge -> edge.getSourceId().equals(nodeId) ? edge.getTargetId() : edge.getSourceId())
            .collect(Collectors.toList());
        
        List<KnowledgeNode> relatedNodes = graph.getNodes().stream()
            .filter(node -> relatedNodeIds.contains(node.getId()))
            .collect(Collectors.toList());
        
        log.debug("相关节点获取完成，数量: {}", relatedNodes.size());
        return relatedNodes;
    }
}

/**
 * 概念节点
 */
class ConceptNode {
    private String name;
    private int occurrence;

    public ConceptNode(String name) {
        this.name = name;
        this.occurrence = 1;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getOccurrence() {
        return occurrence;
    }

    public void setOccurrence(int occurrence) {
        this.occurrence = occurrence;
    }

    public void incrementOccurrence() {
        this.occurrence++;
    }
}
