package com.weiransoft.woagent.core.security.tools;

/**
 * 风险等级枚举
 * 
 * <p>定义工具执行的风险等级，用于决定是否需要审批以及审批级别</p>
 * 
 * @author WoAgent Security Team
 * @since 1.0.0
 */
public enum RiskLevel {
    
    /**
     * 低风险：安全工具，无风险，可直接执行
     */
    LOW("低风险", "安全工具，无风险", false, false),
    
    /**
     * 中风险：有一定风险，建议用户确认后执行
     */
    MEDIUM("中风险", "有一定风险，建议用户确认", true, false),
    
    /**
     * 高风险：高风险操作，需要审批后才能执行
     */
    HIGH("高风险", "高风险操作，需要审批", true, true),
    
    /**
     * 严重风险：极高风险操作，必须BOSS审批才能执行
     */
    CRITICAL("严重风险", "极高风险操作，必须BOSS审批", true, true);
    
    private final String displayName;
    private final String description;
    private final boolean requiresUserConfirmation;
    private final boolean requiresApproval;
    
    RiskLevel(String displayName, String description, boolean requiresUserConfirmation, boolean requiresApproval) {
        this.displayName = displayName;
        this.description = description;
        this.requiresUserConfirmation = requiresUserConfirmation;
        this.requiresApproval = requiresApproval;
    }
    
    /**
     * 获取显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
    
    /**
     * 获取描述
     */
    public String getDescription() {
        return description;
    }
    
    /**
     * 是否需要用户确认
     */
    public boolean requiresUserConfirmation() {
        return requiresUserConfirmation;
    }
    
    /**
     * 是否需要审批
     */
    public boolean requiresApproval() {
        return requiresApproval;
    }
    
    /**
     * 是否需要BOSS审批
     */
    public boolean requiresBossApproval() {
        return this == CRITICAL;
    }
}
