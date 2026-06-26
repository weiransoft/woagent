package com.weiransoft.woagent.business.swarm.workflow;

import java.util.ArrayList;
import java.util.List;

/**
 * 阶段定义类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class PhaseDefinition {
    private String name;
    private String description;
    private List<String> dependencies = new ArrayList<>();
    private List<String> assignedAgents = new ArrayList<>();
    private boolean requiresApproval = false;

    /**
     * 获取名称
     * @return 名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置名称
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取描述
     * @return 描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置描述
     * @param description 描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取依赖列表
     * @return 依赖列表
     */
    public List<String> getDependencies() {
        return dependencies;
    }

    /**
     * 设置依赖列表
     * @param dependencies 依赖列表
     */
    public void setDependencies(List<String> dependencies) {
        this.dependencies = dependencies;
    }

    /**
     * 获取分配的智能体列表
     * @return 智能体列表
     */
    public List<String> getAssignedAgents() {
        return assignedAgents;
    }

    /**
     * 设置分配的智能体列表
     * @param assignedAgents 智能体列表
     */
    public void setAssignedAgents(List<String> assignedAgents) {
        this.assignedAgents = assignedAgents;
    }

    /**
     * 是否需要审批
     * @return 是否需要审批
     */
    public boolean isRequiresApproval() {
        return requiresApproval;
    }

    /**
     * 设置是否需要审批
     * @param requiresApproval 是否需要审批
     */
    public void setRequiresApproval(boolean requiresApproval) {
        this.requiresApproval = requiresApproval;
    }
}
