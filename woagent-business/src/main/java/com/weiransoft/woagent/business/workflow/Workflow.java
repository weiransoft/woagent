package com.weiransoft.woagent.business.workflow;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流
 */
public class Workflow {

    private final String workflowId;
    private final String name;
    private final String description;
    private final Map<String, WorkflowNode> nodes;
    private final Map<String, String> edges;
    private final long createdAt;
    private long lastModified;
    private String startNodeId;
    private int version;
    private String versionDescription;
    private String parentVersionId;

    /**
     * 构造方法
     * @param workflowId 工作流ID
     * @param name 工作流名称
     * @param description 工作流描述
     */
    public Workflow(String workflowId, String name, String description) {
        this.workflowId = workflowId;
        this.name = name;
        this.description = description;
        this.nodes = new ConcurrentHashMap<>();
        this.edges = new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
        this.version = 1;
        this.versionDescription = "初始版本";
        this.parentVersionId = null;
    }

    /**
     * 构造方法（用于版本复制）
     * @param workflowId 工作流ID
     * @param name 工作流名称
     * @param description 工作流描述
     * @param parentVersionId 父版本ID
     * @param version 版本号
     */
    public Workflow(String workflowId, String name, String description, String parentVersionId, int version) {
        this.workflowId = workflowId;
        this.name = name;
        this.description = description;
        this.nodes = new ConcurrentHashMap<>();
        this.edges = new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
        this.version = version;
        this.versionDescription = "版本 " + version;
        this.parentVersionId = parentVersionId;
    }

    /**
     * 获取工作流ID
     * @return 工作流ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 获取工作流名称
     * @return 工作流名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取工作流描述
     * @return 工作流描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后修改时间
     * @return 最后修改时间
     */
    public long getLastModified() {
        return lastModified;
    }

    /**
     * 更新最后修改时间
     */
    public void updateLastModified() {
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 添加节点
     * @param nodeId 节点ID
     * @param node 节点
     */
    public void addNode(String nodeId, WorkflowNode node) {
        updateLastModified();
        nodes.put(nodeId, node);
    }

    /**
     * 移除节点
     * @param nodeId 节点ID
     */
    public void removeNode(String nodeId) {
        updateLastModified();
        nodes.remove(nodeId);
        edges.entrySet().removeIf(entry -> entry.getValue().equals(nodeId));
    }

    /**
     * 获取节点
     * @param nodeId 节点ID
     * @return 节点
     */
    public WorkflowNode getNode(String nodeId) {
        return nodes.get(nodeId);
    }

    /**
     * 获取所有节点
     * @return 节点映射
     */
    public Map<String, WorkflowNode> getNodes() {
        return nodes;
    }

    /**
     * 添加边
     * @param fromNodeId 起始节点ID
     * @param toNodeId 目标节点ID
     */
    public void addEdge(String fromNodeId, String toNodeId) {
        updateLastModified();
        edges.put(fromNodeId, toNodeId);
    }

    /**
     * 移除边
     * @param fromNodeId 起始节点ID
     */
    public void removeEdge(String fromNodeId) {
        updateLastModified();
        edges.remove(fromNodeId);
    }

    /**
     * 获取所有边
     * @return 边映射
     */
    public Map<String, String> getEdges() {
        return edges;
    }

    /**
     * 获取开始节点ID
     * @return 开始节点ID
     */
    public String getStartNodeId() {
        return startNodeId;
    }

    /**
     * 设置开始节点ID
     * @param startNodeId 开始节点ID
     */
    public void setStartNodeId(String startNodeId) {
        updateLastModified();
        this.startNodeId = startNodeId;
    }

    /**
     * 获取版本号
     * @return 版本号
     */
    public int getVersion() {
        return version;
    }

    /**
     * 设置版本号
     * @param version 版本号
     */
    public void setVersion(int version) {
        updateLastModified();
        this.version = version;
    }

    /**
     * 获取版本描述
     * @return 版本描述
     */
    public String getVersionDescription() {
        return versionDescription;
    }

    /**
     * 设置版本描述
     * @param versionDescription 版本描述
     */
    public void setVersionDescription(String versionDescription) {
        updateLastModified();
        this.versionDescription = versionDescription;
    }

    /**
     * 获取父版本ID
     * @return 父版本ID
     */
    public String getParentVersionId() {
        return parentVersionId;
    }

    /**
     * 设置父版本ID
     * @param parentVersionId 父版本ID
     */
    public void setParentVersionId(String parentVersionId) {
        updateLastModified();
        this.parentVersionId = parentVersionId;
    }

    /**
     * 升级版本
     * @param newVersionDescription 新版本描述
     * @return 新版本号
     */
    public int upgradeVersion(String newVersionDescription) {
        updateLastModified();
        this.version++;
        this.versionDescription = newVersionDescription;
        return this.version;
    }

    /**
     * 复制工作流为新版本
     * @param newWorkflowId 新工作流ID
     * @param newVersionDescription 新版本描述
     * @return 新工作流实例
     */
    public Workflow copyAsNewVersion(String newWorkflowId, String newVersionDescription) {
        Workflow newWorkflow = new Workflow(
            newWorkflowId,
            this.name,
            this.description,
            this.workflowId,
            this.version + 1
        );
        
        // 复制节点
        for (Map.Entry<String, WorkflowNode> entry : this.nodes.entrySet()) {
            newWorkflow.addNode(entry.getKey(), entry.getValue());
        }
        
        // 复制边
        for (Map.Entry<String, String> entry : this.edges.entrySet()) {
            newWorkflow.addEdge(entry.getKey(), entry.getValue());
        }
        
        // 复制其他属性
        newWorkflow.setStartNodeId(this.startNodeId);
        newWorkflow.setVersionDescription(newVersionDescription);
        
        return newWorkflow;
    }

}
