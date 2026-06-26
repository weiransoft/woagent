package com.weiransoft.woagent.business.swarm;

/**
 * 提案状态枚举
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public enum ProposalStatus {
    PENDING("待投票", "提案已创建，等待投票"),
    VOTING("投票中", "正在进行投票"),
    COMPLETED("已完成", "投票已完成"),
    CANCELLED("已取消", "提案已取消");

    private final String displayName;
    private final String description;

    ProposalStatus(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    /**
     * 获取显示名称
     * @return 显示名称
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 获取描述
     * @return 描述
     */
    public String getDescription() {
        return description;
    }
}
