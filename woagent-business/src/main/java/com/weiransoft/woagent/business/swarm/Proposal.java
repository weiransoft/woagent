package com.weiransoft.woagent.business.swarm;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 提案类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class Proposal {
    private final String proposalId;
    private final String title;
    private final String description;
    private final String proposerId;
    private final String teamId;
    private final List<String> targetRoles;
    private final Map<String, Object> options;
    private ProposalStatus status;
    private final Instant createdAt;
    private Instant votingStartedAt;
    private Instant votingEndedAt;
    private final Map<String, Vote> votes;
    private String result;
    private double agreementThreshold;

    /**
     * 构造方法
     * 
     * @param title 提案标题
     * @param description 提案描述
     * @param proposerId 提案者 ID
     * @param teamId 团队 ID
     */
    public Proposal(String title, String description, String proposerId, String teamId) {
        this.proposalId = UUID.randomUUID().toString();
        this.title = title;
        this.description = description;
        this.proposerId = proposerId;
        this.teamId = teamId;
        this.targetRoles = new ArrayList<>();
        this.options = new HashMap<>();
        this.status = ProposalStatus.PENDING;
        this.createdAt = Instant.now();
        this.votes = new ConcurrentHashMap<>();
        this.agreementThreshold = 0.5; // 默认 50% 同意即可通过
    }

    /**
     * 添加目标角色
     * @param role 角色
     */
    public void addTargetRole(String role) {
        targetRoles.add(role);
    }

    /**
     * 设置选项
     * 
     * @param key 键
     * @param value 值
     */
    public void setOption(String key, Object value) {
        options.put(key, value);
    }

    /**
     * 开始投票
     */
    public void startVoting() {
        this.status = ProposalStatus.VOTING;
        this.votingStartedAt = Instant.now();
    }

    /**
     * 结束投票
     */
    public void endVoting() {
        this.status = ProposalStatus.COMPLETED;
        this.votingEndedAt = Instant.now();
        calculateResult();
    }

    /**
     * 取消提案
     */
    public void cancel() {
        this.status = ProposalStatus.CANCELLED;
    }

    /**
     * 添加投票
     * 
     * @param vote 投票
     */
    public void addVote(Vote vote) {
        votes.put(vote.getVoterId(), vote);
    }

    /**
     * 计算结果
     */
    public void calculateResult() {
        long agreeCount = votes.values().stream()
                .filter(v -> v.getOption() == ConsensusManager.VoteOption.AGREE)
                .count();
        long totalVotes = votes.size();
        
        if (totalVotes == 0) {
            result = "无投票";
            return;
        }

        double agreementRate = (double) agreeCount / totalVotes;
        if (agreementRate >= agreementThreshold) {
            result = "通过";
        } else {
            result = "否决";
        }
    }

    /**
     * 获取提案 ID
     * @return 提案 ID
     */
    public String getProposalId() {
        return proposalId;
    }

    /**
     * 获取标题
     * @return 标题
     */
    public String getTitle() {
        return title;
    }

    /**
     * 获取描述
     * @return 描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 获取提案者 ID
     * @return 提案者 ID
     */
    public String getProposerId() {
        return proposerId;
    }

    /**
     * 获取团队 ID
     * @return 团队 ID
     */
    public String getTeamId() {
        return teamId;
    }

    /**
     * 获取目标角色列表
     * @return 目标角色列表
     */
    public List<String> getTargetRoles() {
        return targetRoles;
    }

    /**
     * 获取选项映射
     * @return 选项映射
     */
    public Map<String, Object> getOptions() {
        return options;
    }

    /**
     * 获取状态
     * @return 状态
     */
    public ProposalStatus getStatus() {
        return status;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取投票开始时间
     * @return 投票开始时间
     */
    public Instant getVotingStartedAt() {
        return votingStartedAt;
    }

    /**
     * 获取投票结束时间
     * @return 投票结束时间
     */
    public Instant getVotingEndedAt() {
        return votingEndedAt;
    }

    /**
     * 获取投票映射
     * @return 投票映射
     */
    public Map<String, Vote> getVotes() {
        return votes;
    }

    /**
     * 获取结果
     * @return 结果
     */
    public String getResult() {
        return result;
    }

    /**
     * 获取同意阈值
     * @return 同意阈值
     */
    public double getAgreementThreshold() {
        return agreementThreshold;
    }

    /**
     * 设置同意阈值
     * 
     * @param threshold 同意阈值
     */
    public void setAgreementThreshold(double threshold) {
        this.agreementThreshold = threshold;
    }
}
