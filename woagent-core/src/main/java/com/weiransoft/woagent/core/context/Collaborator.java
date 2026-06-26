package com.weiransoft.woagent.core.context;

/**
 * 协作者
 */
public class Collaborator {
    
    /**
     * 协作者ID
     */
    private String collaboratorId;
    
    /**
     * 协作者名称
     */
    private String name;
    
    /**
     * 角色
     */
    private String role;
    
    /**
     * 贡献度
     */
    private int contribution;

    public String getCollaboratorId() {
        return collaboratorId;
    }

    public void setCollaboratorId(String collaboratorId) {
        this.collaboratorId = collaboratorId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public int getContribution() {
        return contribution;
    }

    public void setContribution(int contribution) {
        this.contribution = contribution;
    }
}
