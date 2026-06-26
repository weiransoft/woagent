package com.weiransoft.woagent.core.context;

import java.time.Instant;

/**
 * 全局上下文
 * 跨任务、跨会话的长期上下文
 * 
 * 核心功能：
 * 1. 用户画像：基本信息、偏好设置、行为模式、交互历史摘要、能力评估
 * 2. 领域知识库：知识图谱、概念库、规则库、案例库、最佳实践库
 * 3. 历史经验库：成功经验、失败经验、经验模式、经验推荐器
 * 4. 协作网络：智能体之间的协作关系和经验
 * 5. 能力模型：用户和智能体的能力评估模型
 */
public class GlobalContext {
    
    /**
     * 用户画像
     */
    private UserProfile userProfile;
    
    /**
     * 领域知识库
     */
    private DomainKnowledge domainKnowledge;
    
    /**
     * 历史经验库
     */
    private HistoricalExperience historicalExperience;
    
    /**
     * 协作网络
     */
    private CollaborationNetwork collaborationNetwork;
    
    /**
     * 能力模型
     */
    private CapabilityModel capabilityModel;
    
    /**
     * 上下文版本
     */
    private long version;
    
    /**
     * 最后更新时间
     */
    private Instant lastUpdatedAt;
    
    /**
     * 构造函数
     */
    public GlobalContext() {
        this.version = 1;
        this.lastUpdatedAt = Instant.now();
        this.userProfile = new UserProfile();
        this.domainKnowledge = new DomainKnowledge();
        this.historicalExperience = new HistoricalExperience();
        this.collaborationNetwork = new CollaborationNetwork();
        this.capabilityModel = new CapabilityModel();
    }
    
    /**
     * 获取用户画像
     */
    public UserProfile getUserProfile() {
        return userProfile;
    }
    
    /**
     * 设置用户画像
     */
    public void setUserProfile(UserProfile userProfile) {
        this.userProfile = userProfile;
    }
    
    /**
     * 获取领域知识库
     */
    public DomainKnowledge getDomainKnowledge() {
        return domainKnowledge;
    }
    
    /**
     * 设置领域知识库
     */
    public void setDomainKnowledge(DomainKnowledge domainKnowledge) {
        this.domainKnowledge = domainKnowledge;
    }
    
    /**
     * 获取历史经验库
     */
    public HistoricalExperience getHistoricalExperience() {
        return historicalExperience;
    }
    
    /**
     * 设置历史经验库
     */
    public void setHistoricalExperience(HistoricalExperience historicalExperience) {
        this.historicalExperience = historicalExperience;
    }
    
    /**
     * 获取协作网络
     */
    public CollaborationNetwork getCollaborationNetwork() {
        return collaborationNetwork;
    }
    
    /**
     * 设置协作网络
     */
    public void setCollaborationNetwork(CollaborationNetwork collaborationNetwork) {
        this.collaborationNetwork = collaborationNetwork;
    }
    
    /**
     * 获取能力模型
     */
    public CapabilityModel getCapabilityModel() {
        return capabilityModel;
    }
    
    /**
     * 设置能力模型
     */
    public void setCapabilityModel(CapabilityModel capabilityModel) {
        this.capabilityModel = capabilityModel;
    }
    
    /**
     * 获取上下文版本
     */
    public long getVersion() {
        return version;
    }
    
    /**
     * 设置上下文版本
     */
    public void setVersion(long version) {
        this.version = version;
    }
    
    /**
     * 获取最后更新时间
     */
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    /**
     * 设置最后更新时间
     */
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    /**
     * 递增版本号
     */
    public void incrementVersion() {
        this.version++;
        this.lastUpdatedAt = Instant.now();
    }
}
