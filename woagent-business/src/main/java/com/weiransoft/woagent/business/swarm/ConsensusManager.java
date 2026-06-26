package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 共识管理器
 * 管理多代理共识决策
 * 
 * 根据智能代理集群模块 PRD，ConsensusManager 负责：
 * - 提案管理
 * - 投票机制
 * - 决策执行
 * 
 * 共识决策流程：
 * 1. 提案阶段：任何团队成员可发起提案
 * 2. 投票阶段：所有相关角色参与投票
 * 3. 解释阶段：投票者需要解释投票理由
 * 4. 决策执行：根据投票结果执行决策
 */
@Component
public class ConsensusManager {

    private static final Logger logger = LoggerFactory.getLogger(ConsensusManager.class);

    /**
     * 投票选项枚举
     */
    public enum VoteOption {
        AGREE("同意", "支持该提案"),
        DISAGREE("反对", "反对该提案"),
        ABSTAIN("弃权", "不参与投票");

        private final String displayName;
        private final String description;

        VoteOption(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 提案状态枚举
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

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 提案类
     */
    public static class Proposal {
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

        public void addTargetRole(String role) {
            targetRoles.add(role);
        }

        public void setOption(String key, Object value) {
            options.put(key, value);
        }

        public void startVoting() {
            this.status = ProposalStatus.VOTING;
            this.votingStartedAt = Instant.now();
        }

        public void endVoting() {
            this.status = ProposalStatus.COMPLETED;
            this.votingEndedAt = Instant.now();
            calculateResult();
        }

        public void cancel() {
            this.status = ProposalStatus.CANCELLED;
        }

        public void addVote(Vote vote) {
            votes.put(vote.getVoterId(), vote);
        }

        /**
         * 计算投票结果 - 使用加权计算
         * 修复 P1-6: 原实现未使用 Vote 的 weight 字段进行加权计算
         */
        public void calculateResult() {
            // 使用加权计算同意票数和总票数
            double agreeWeight = votes.values().stream()
                    .filter(v -> v.getOption() == VoteOption.AGREE)
                    .mapToDouble(Vote::getWeight)
                    .sum();
            double totalWeight = votes.values().stream()
                    .mapToDouble(Vote::getWeight)
                    .sum();

            if (totalWeight == 0) {
                result = "无投票";
                return;
            }

            // 使用加权同意率与阈值比较
            double agreementRate = agreeWeight / totalWeight;
            if (agreementRate >= agreementThreshold) {
                result = "通过";
            } else {
                result = "否决";
            }
        }

        // Getters
        public String getProposalId() { return proposalId; }
        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public String getProposerId() { return proposerId; }
        public String getTeamId() { return teamId; }
        public List<String> getTargetRoles() { return targetRoles; }
        public Map<String, Object> getOptions() { return options; }
        public ProposalStatus getStatus() { return status; }
        public Instant getCreatedAt() { return createdAt; }
        public Instant getVotingStartedAt() { return votingStartedAt; }
        public Instant getVotingEndedAt() { return votingEndedAt; }
        public Map<String, Vote> getVotes() { return votes; }
        public String getResult() { return result; }
        public double getAgreementThreshold() { return agreementThreshold; }
        public void setAgreementThreshold(double threshold) { this.agreementThreshold = threshold; }
    }

    /**
     * 投票类
     */
    public static class Vote {
        private final String voteId;
        private final String proposalId;
        private final String voterId;
        private final String voterRole;
        private final VoteOption option;
        private final String reason;
        private final double weight;
        private final Instant votedAt;

        public Vote(String proposalId, String voterId, String voterRole, 
                    VoteOption option, String reason, double weight) {
            this.voteId = UUID.randomUUID().toString();
            this.proposalId = proposalId;
            this.voterId = voterId;
            this.voterRole = voterRole;
            this.option = option;
            this.reason = reason;
            this.weight = weight;
            this.votedAt = Instant.now();
        }

        // Getters
        public String getVoteId() { return voteId; }
        public String getProposalId() { return proposalId; }
        public String getVoterId() { return voterId; }
        public String getVoterRole() { return voterRole; }
        public VoteOption getOption() { return option; }
        public String getReason() { return reason; }
        public double getWeight() { return weight; }
        public Instant getVotedAt() { return votedAt; }
    }

    /**
     * 提案存储
     */
    private final Map<String, Proposal> proposals;

    /**
     * 构造方法
     */
    public ConsensusManager() {
        this.proposals = new ConcurrentHashMap<>();
    }

    /**
     * 创建提案
     *
     * @param title 提案标题
     * @param description 提案描述
     * @param proposerId 提案者 ID
     * @param teamId 团队 ID
     * @return 提案 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONSENSUS_CREATE,
            message = "创建共识提案: #title, proposer=#proposerId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "consensus-manager"
    )
    public Mono<Proposal> createProposal(String title, String description,
                                          String proposerId, String teamId) {
        return Mono.fromCallable(() -> {
            if (title == null || title.trim().isEmpty()) {
                throw new IllegalArgumentException("提案标题不能为空");
            }
            if (proposerId == null || proposerId.trim().isEmpty()) {
                throw new IllegalArgumentException("提案者 ID 不能为空");
            }

            Proposal proposal = new Proposal(title, description, proposerId, teamId);
            proposals.put(proposal.getProposalId(), proposal);
            
            logger.info("创建提案: {} (提案者: {})", title, proposerId);
            return proposal;
        });
    }

    /**
     * 获取提案
     * 
     * @param proposalId 提案 ID
     * @return 提案 Mono
     */
    public Mono<Proposal> getProposal(String proposalId) {
        return Mono.justOrEmpty(proposals.get(proposalId));
    }

    /**
     * 开始投票
     * 
     * @param proposalId 提案 ID
     * @return 是否成功
     */
    public Mono<Boolean> startVoting(String proposalId) {
        return Mono.fromCallable(() -> {
            Proposal proposal = proposals.get(proposalId);
            if (proposal == null || proposal.getStatus() != ProposalStatus.PENDING) {
                return false;
            }
            
            proposal.startVoting();
            logger.info("开始投票: {}", proposal.getTitle());
            return true;
        });
    }

    /**
     * 投票
     *
     * @param proposalId 提案 ID
     * @param voterId 投票者 ID
     * @param voterRole 投票者角色
     * @param option 投票选项
     * @param reason 投票理由
     * @param weight 投票权重
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONSENSUS_VOTE,
            message = "共识投票: proposal=#proposalId, voter=#voterId, option=#option",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "consensus-manager"
    )
    public Mono<Boolean> vote(String proposalId, String voterId, String voterRole,
                               VoteOption option, String reason, double weight) {
        return Mono.fromCallable(() -> {
            Proposal proposal = proposals.get(proposalId);
            if (proposal == null || proposal.getStatus() != ProposalStatus.VOTING) {
                return false;
            }

            // 检查是否已投票
            if (proposal.getVotes().containsKey(voterId)) {
                logger.warn("投票者已投票: {}", voterId);
                return false;
            }

            Vote vote = new Vote(proposalId, voterId, voterRole, option, reason, weight);
            proposal.addVote(vote);
            
            logger.info("投票: {} -> {} (理由: {})", voterId, option.getDisplayName(), reason);
            return true;
        });
    }

    /**
     * 结束投票
     *
     * @param proposalId 提案 ID
     * @return 投票结果 Mono，如果提案不存在或状态不正确则返回 Mono.empty()
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONSENSUS_COMPLETE,
            message = "结束共识投票: proposal=#proposalId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "consensus-manager"
    )
    public Mono<String> endVoting(String proposalId) {
        return Mono.fromCallable(() -> {
            Proposal proposal = proposals.get(proposalId);
            if (proposal == null) {
                logger.warn("提案不存在: {}", proposalId);
                return null;
            }
            if (proposal.getStatus() != ProposalStatus.VOTING) {
                logger.warn("提案状态不是 VOTING: {} (当前状态: {})", proposalId, proposal.getStatus());
                return null;
            }

            proposal.endVoting();
            logger.info("结束投票: {} -> {}", proposal.getTitle(), proposal.getResult());
            return proposal.getResult();
        }).flatMap(result -> {
            if (result == null) {
                return Mono.empty();
            }
            return Mono.just(result);
        });
    }

    /**
     * 取消提案
     * 
     * @param proposalId 提案 ID
     * @return 是否成功
     */
    public Mono<Boolean> cancelProposal(String proposalId) {
        return Mono.fromCallable(() -> {
            Proposal proposal = proposals.get(proposalId);
            if (proposal == null) {
                return false;
            }

            proposal.cancel();
            logger.info("取消提案: {}", proposal.getTitle());
            return true;
        });
    }

    /**
     * 获取团队的所有提案
     * 
     * @param teamId 团队 ID
     * @return 提案列表 Flux
     */
    public Flux<Proposal> getTeamProposals(String teamId) {
        return Flux.fromIterable(proposals.values())
                .filter(p -> p.getTeamId().equals(teamId));
    }

    /**
     * 获取待投票的提案
     * 
     * @param teamId 团队 ID
     * @return 提案列表 Flux
     */
    public Flux<Proposal> getPendingProposals(String teamId) {
        return Flux.fromIterable(proposals.values())
                .filter(p -> p.getTeamId().equals(teamId))
                .filter(p -> p.getStatus() == ProposalStatus.PENDING || 
                             p.getStatus() == ProposalStatus.VOTING);
    }

    /**
     * 获取投票统计
     * 
     * @param proposalId 提案 ID
     * @return 投票统计 Mono，如果提案不存在则返回 Mono.empty()
     */
    public Mono<VoteStats> getVoteStats(String proposalId) {
        return Mono.fromCallable(() -> {
            Proposal proposal = proposals.get(proposalId);
            if (proposal == null) {
                logger.warn("提案不存在: {}", proposalId);
                return null;
            }

            VoteStats stats = new VoteStats();
            for (Vote vote : proposal.getVotes().values()) {
                switch (vote.getOption()) {
                    case AGREE:
                        stats.addAgree(vote.getWeight());
                        break;
                    case DISAGREE:
                        stats.addDisagree(vote.getWeight());
                        break;
                    case ABSTAIN:
                        stats.addAbstain(vote.getWeight());
                        break;
                }
            }
            stats.setTotalVotes(proposal.getVotes().size());
            return stats;
        }).flatMap(stats -> {
            if (stats == null) {
                return Mono.empty();
            }
            return Mono.just(stats);
        });
    }

    /**
     * 投票统计类
     */
    public static class VoteStats {
        private double agreeWeight = 0;
        private double disagreeWeight = 0;
        private double abstainWeight = 0;
        private int totalVotes = 0;

        public void addAgree(double weight) { agreeWeight += weight; }
        public void addDisagree(double weight) { disagreeWeight += weight; }
        public void addAbstain(double weight) { abstainWeight += weight; }

        public double getAgreeWeight() { return agreeWeight; }
        public double getDisagreeWeight() { return disagreeWeight; }
        public double getAbstainWeight() { return abstainWeight; }
        public int getTotalVotes() { return totalVotes; }
        public void setTotalVotes(int totalVotes) { this.totalVotes = totalVotes; }
    }
}
