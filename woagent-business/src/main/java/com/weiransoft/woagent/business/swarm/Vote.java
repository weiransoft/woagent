package com.weiransoft.woagent.business.swarm;

import java.time.Instant;

/**
 * 投票类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class Vote {
    private final String voteId;
    private final String proposalId;
    private final String voterId;
    private final String voterRole;
    private final ConsensusManager.VoteOption option;
    private final String reason;
    private final double weight;
    private final Instant votedAt;

    /**
     * 构造方法
     * 
     * @param proposalId 提案 ID
     * @param voterId 投票者 ID
     * @param voterRole 投票者角色
     * @param option 投票选项
     * @param reason 投票理由
     * @param weight 投票权重
     */
    public Vote(String proposalId, String voterId, String voterRole, 
                ConsensusManager.VoteOption option, String reason, double weight) {
        this.voteId = java.util.UUID.randomUUID().toString();
        this.proposalId = proposalId;
        this.voterId = voterId;
        this.voterRole = voterRole;
        this.option = option;
        this.reason = reason;
        this.weight = weight;
        this.votedAt = Instant.now();
    }

    /**
     * 获取投票 ID
     * @return 投票 ID
     */
    public String getVoteId() {
        return voteId;
    }

    /**
     * 获取提案 ID
     * @return 提案 ID
     */
    public String getProposalId() {
        return proposalId;
    }

    /**
     * 获取投票者 ID
     * @return 投票者 ID
     */
    public String getVoterId() {
        return voterId;
    }

    /**
     * 获取投票者角色
     * @return 投票者角色
     */
    public String getVoterRole() {
        return voterRole;
    }

    /**
     * 获取投票选项
     * @return 投票选项
     */
    public ConsensusManager.VoteOption getOption() {
        return option;
    }

    /**
     * 获取投票理由
     * @return 投票理由
     */
    public String getReason() {
        return reason;
    }

    /**
     * 获取投票权重
     * @return 投票权重
     */
    public double getWeight() {
        return weight;
    }

    /**
     * 获取投票时间
     * @return 投票时间
     */
    public Instant getVotedAt() {
        return votedAt;
    }
}
