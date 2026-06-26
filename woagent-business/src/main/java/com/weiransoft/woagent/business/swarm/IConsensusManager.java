package com.weiransoft.woagent.business.swarm;

import reactor.core.publisher.Mono;

/**
 * 共识管理器接口
 * 定义多代理共识决策的核心操作
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public interface IConsensusManager {

    /**
     * 创建提案
     * 
     * @param title 提案标题
     * @param description 提案描述
     * @param proposerId 提案者 ID
     * @param proposerRole 提案者角色
     * @param options 投票选项
     * @param requiredVoters 必须投票者列表
     * @return 提案 Mono
     */
    Mono<Proposal> createProposal(String title, String description, String proposerId, 
                               String proposerRole, String options, String requiredVoters);

    /**
     * 获取提案
     * 
     * @param proposalId 提案 ID
     * @return 提案 Mono
     */
    Mono<Proposal> getProposal(String proposalId);

    /**
     * 开始投票
     * 
     * @param proposalId 提案 ID
     * @return 是否成功 Mono
     */
    Mono<Boolean> startVoting(String proposalId);

    /**
     * 投票
     * 
     * @param proposalId 提案 ID
     * @param voterId 投票者 ID
     * @param voterRole 投票者角色
     * @param voteOption 投票选项
     * @param explanation 投票理由
     * @return 是否成功 Mono
     */
    Mono<Boolean> vote(String proposalId, String voterId, String voterRole, 
                    String voteOption, String explanation);

    /**
     * 结束投票
     * 
     * @param proposalId 提案 ID
     * @return 决策结果 Mono
     */
    Mono<String> endVoting(String proposalId);

    /**
     * 取消提案
     * 
     * @param proposalId 提案 ID
     * @return 是否成功 Mono
     */
    Mono<Boolean> cancelProposal(String proposalId);

    /**
     * 获取投票统计
     * 
     * @param proposalId 提案 ID
     * @return 投票统计 Mono
     */
    Mono<VoteStats> getVoteStats(String proposalId);
}
