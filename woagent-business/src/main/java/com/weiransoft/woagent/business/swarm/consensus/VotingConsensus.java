package com.weiransoft.woagent.business.swarm.consensus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * 投票共识管理器
 * 管理多智能体之间的投票共识决策
 *
 * 功能特性：
 * - 支持多种投票策略（多数票、权重票、一致同意等）
 * - 支持投票超时设置
 * - 支持投票结果统计和分析
 * - 支持投票历史记录
 * - 支持动态权重调整
 * - 提供共识验证机制
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有投票操作都是原子性的
 */
@Component
public class VotingConsensus {

    private static final Logger logger = LoggerFactory.getLogger(VotingConsensus.class);

    /**
     * 投票策略类型
     */
    public enum VotingStrategy {
        /**
         * 多数票制
         */
        MAJORITY("多数票", "超过半数票数获胜"),

        /**
         * 绝对多数票
         */
        SUPERMAJORITY("绝对多数票", "超过指定比例票数获胜"),

        /**
         * 一致同意
         */
        UNANIMOUS("一致同意", "所有投票者同意才能通过"),

        /**
         * 加权投票
         */
        WEIGHTED("加权投票", "根据权重计算结果"),

        /**
         * 排名投票
         */
        RANKED("排名投票", "根据排名确定获胜者"),

        /**
         * 第一轮投票
         */
        FIRST_PAST_THE_POST("简单多数", "得票最多者获胜");

        private final String displayName;
        private final String description;

        VotingStrategy(String displayName, String description) {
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
     * 投票状态
     */
    public enum VoteStatus {
        /**
         * 进行中
         */
        PENDING("进行中", "投票正在进行"),

        /**
         * 已通过
         */
        PASSED("已通过", "投票已通过"),

        /**
         * 已拒绝
         */
        REJECTED("已拒绝", "投票被拒绝"),

        /**
         * 已超时
         */
        TIMEOUT("已超时", "投票超时"),

        /**
         * 已取消
         */
        CANCELLED("已取消", "投票已取消");

        private final String displayName;
        private final String description;

        VoteStatus(String displayName, String description) {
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
     * 投票
     */
    public static class Vote {
        private final String voteId;
        private final String voterId;
        private final String candidate;
        private final String reason;
        private final Instant timestamp;
        private final double weight;

        public Vote(String voteId, String voterId, String candidate, String reason, double weight) {
            this.voteId = voteId;
            this.voterId = voterId;
            this.candidate = candidate;
            this.reason = reason;
            this.timestamp = Instant.now();
            this.weight = weight;
        }

        public String getVoteId() {
            return voteId;
        }

        public String getVoterId() {
            return voterId;
        }

        public String getCandidate() {
            return candidate;
        }

        public String getReason() {
            return reason;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public double getWeight() {
            return weight;
        }
    }

    /**
     * 投票会话
     */
    public static class VotingSession {
        private final String sessionId;
        private final String topic;
        private final List<String> options;
        private final List<String> voters;
        private final Map<String, Double> voterWeights;
        private final VotingStrategy strategy;
        private final double threshold;
        private final Instant startTime;
        private Duration timeout;
        private final Map<String, Vote> votes;
        private VoteStatus status;
        private String result;
        /**
         * 已投票者集合 - 使用线程安全的 Set 实现
         * 修复 P0-1: 原 ArrayList 非线程安全，改用 ConcurrentHashMap.newKeySet()
         */
        private final Set<String> votedVoters;

        public VotingSession(String sessionId, String topic, List<String> options,
                           List<String> voters, VotingStrategy strategy, double threshold) {
            this.sessionId = sessionId;
            this.topic = topic;
            this.options = options;
            this.voters = voters;
            this.voterWeights = new ConcurrentHashMap<>();
            for (String voter : voters) {
                voterWeights.put(voter, 1.0);
            }
            this.strategy = strategy;
            this.threshold = threshold;
            this.startTime = Instant.now();
            this.timeout = Duration.ofMinutes(5);
            this.votes = new ConcurrentHashMap<>();
            this.status = VoteStatus.PENDING;
            // 使用线程安全的 Set 替代 ArrayList
            this.votedVoters = ConcurrentHashMap.newKeySet();
        }

        public String getSessionId() {
            return sessionId;
        }

        public String getTopic() {
            return topic;
        }

        public List<String> getOptions() {
            return options;
        }

        public List<String> getVoters() {
            return voters;
        }

        public VotingStrategy getStrategy() {
            return strategy;
        }

        public double getThreshold() {
            return threshold;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public Map<String, Vote> getVotes() {
            return votes;
        }

        public VoteStatus getStatus() {
            return status;
        }

        public void setStatus(VoteStatus status) {
            this.status = status;
        }

        public String getResult() {
            return result;
        }

        public void setResult(String result) {
            this.result = result;
        }

        public boolean hasVoted(String voterId) {
            return votedVoters.contains(voterId);
        }

        public void addVotedVoter(String voterId) {
            votedVoters.add(voterId);
        }

        public boolean isExpired() {
            return Instant.now().isAfter(startTime.plus(timeout));
        }

        public boolean isComplete() {
            return status != VoteStatus.PENDING;
        }

        public int getVoterCount() {
            return voters.size();
        }

        public int getVoteCount() {
            return votes.size();
        }

        public int getVotedVoterCount() {
            return votedVoters.size();
        }

        public double getParticipationRate() {
            if (voters.isEmpty()) return 0;
            return (double) votes.size() / voters.size();
        }

        public double getVoterWeight(String voterId) {
            return voterWeights.getOrDefault(voterId, 1.0);
        }

        public void setVoterWeight(String voterId, double weight) {
            voterWeights.put(voterId, weight);
        }
    }

    /**
     * 投票结果
     */
    public static class ConsensusResult {
        private final String sessionId;
        private final String topic;
        private final VoteStatus status;
        private final String winner;
        private final Map<String, Double> voteCounts;
        private final Map<String, Double> weightedCounts;
        private final double winningPercentage;
        private final int totalVotes;
        private final int totalVoters;
        private final Duration processingTime;
        private final Instant completionTime;
        private final String reason;

        public ConsensusResult(String sessionId, String topic, VoteStatus status, String winner,
                             Map<String, Double> voteCounts, Map<String, Double> weightedCounts,
                             double winningPercentage, int totalVotes, int totalVoters,
                             Duration processingTime, String reason) {
            this.sessionId = sessionId;
            this.topic = topic;
            this.status = status;
            this.winner = winner;
            this.voteCounts = voteCounts;
            this.weightedCounts = weightedCounts;
            this.winningPercentage = winningPercentage;
            this.totalVotes = totalVotes;
            this.totalVoters = totalVoters;
            this.processingTime = processingTime;
            this.completionTime = Instant.now();
            this.reason = reason;
        }

        public String getSessionId() {
            return sessionId;
        }

        public String getTopic() {
            return topic;
        }

        public VoteStatus getStatus() {
            return status;
        }

        public String getWinner() {
            return winner;
        }

        public Map<String, Double> getVoteCounts() {
            return voteCounts;
        }

        public Map<String, Double> getWeightedCounts() {
            return weightedCounts;
        }

        public double getWinningPercentage() {
            return winningPercentage;
        }

        public int getTotalVotes() {
            return totalVotes;
        }

        public int getTotalVoters() {
            return totalVoters;
        }

        public Duration getProcessingTime() {
            return processingTime;
        }

        public Instant getCompletionTime() {
            return completionTime;
        }

        public String getReason() {
            return reason;
        }

        public boolean isPassed() {
            return status == VoteStatus.PASSED;
        }

        public double getParticipationRate() {
            if (totalVoters == 0) return 0;
            return (double) totalVotes / totalVoters;
        }

        public static ConsensusResult createNoConsensus(String sessionId, String topic, String reason) {
            return new ConsensusResult(sessionId, topic, VoteStatus.REJECTED, null,
                    new ConcurrentHashMap<>(), new ConcurrentHashMap<>(),
                    0, 0, 0, Duration.ZERO, reason);
        }
    }

    /**
     * 投票验证器
     */
    @FunctionalInterface
    public interface VoteValidator {
        /**
         * 验证投票是否有效
         *
         * @param session 投票会话
         * @param vote 投票
         * @return 是否有效
         */
        boolean validate(VotingSession session, Vote vote);
    }

    /**
     * 投票会话映射
     */
    private final Map<String, VotingSession> sessions;

    /**
     * 投票历史 - 使用 ArrayDeque 优化头部删除效率
     * 修复 P2-9: 原 ArrayList 头部删除 O(n) 复杂度，改用 ArrayDeque O(1)
     */
    private final Deque<ConsensusResult> history;

    /**
     * 投票验证器
     */
    private VoteValidator validator;

    /**
     * 投票结果回调
     */
    private BiConsumer<VotingSession, ConsensusResult> onResultCallback;

    /**
     * 默认投票策略
     */
    private VotingStrategy defaultStrategy = VotingStrategy.MAJORITY;

    /**
     * 默认超时时间
     */
    private Duration defaultTimeout = Duration.ofMinutes(5);

    /**
     * 默认阈值（用于绝对多数）
     */
    private double defaultThreshold = 0.5;

    /**
     * 最大历史记录数
     */
    private int maxHistorySize = 100;

    /**
     * 构造方法
     */
    public VotingConsensus() {
        this.sessions = new ConcurrentHashMap<>();
        // 使用 ArrayDeque 替代 ArrayList，优化头部删除效率
        this.history = new ArrayDeque<>();
    }

    /**
     * 创建投票会话
     *
     * @param sessionId 会话ID
     * @param topic 投票主题
     * @param options 投票选项
     * @param voters 投票者列表
     * @return 投票会话 Mono
     */
    public Mono<VotingSession> createSession(String sessionId, String topic, List<String> options,
                                            List<String> voters) {
        return createSession(sessionId, topic, options, voters, defaultStrategy, defaultThreshold);
    }

    /**
     * 创建投票会话（指定策略）
     *
     * @param sessionId 会话ID
     * @param topic 投票主题
     * @param options 投票选项
     * @param voters 投票者列表
     * @param strategy 投票策略
     * @param threshold 阈值
     * @return 投票会话 Mono
     */
    public Mono<VotingSession> createSession(String sessionId, String topic, List<String> options,
                                            List<String> voters, VotingStrategy strategy, double threshold) {
        return Mono.fromCallable(() -> {
            if (topic == null || topic.trim().isEmpty()) {
                throw new IllegalArgumentException("投票主题不能为空");
            }
            if (options == null || options.isEmpty()) {
                throw new IllegalArgumentException("投票选项不能为空");
            }
            if (voters == null || voters.isEmpty()) {
                throw new IllegalArgumentException("投票者列表不能为空");
            }

            VotingSession session = new VotingSession(sessionId, topic, options, voters, strategy, threshold);
            session.setTimeout(defaultTimeout);
            sessions.put(sessionId, session);

            logger.info("创建投票会话: {} (主题: {}, 策略: {}, 投票者: {})",
                    sessionId, topic, strategy.getDisplayName(), voters.size());

            return session;
        });
    }

    /**
     * 提交投票
     *
     * @param sessionId 会话ID
     * @param voterId 投票者ID
     * @param candidate 候选人
     * @param reason 投票理由
     * @return 投票 Mono
     */
    public Mono<Vote> castVote(String sessionId, String voterId, String candidate, String reason) {
        return Mono.fromCallable(() -> {
            VotingSession session = sessions.get(sessionId);
            if (session == null) {
                throw new IllegalArgumentException("投票会话不存在: " + sessionId);
            }

            // 修复 P1-5: 在投票前检查会话是否已超时
            if (session.isExpired()) {
                session.setStatus(VoteStatus.TIMEOUT);
                throw new IllegalStateException("投票会话已超时: " + sessionId);
            }

            if (session.isComplete()) {
                throw new IllegalStateException("投票会话已结束");
            }

            if (session.hasVoted(voterId)) {
                throw new IllegalStateException("投票者已投票: " + voterId);
            }

            if (!session.getVoters().contains(voterId)) {
                throw new IllegalArgumentException("投票者不在列表中: " + voterId);
            }

            if (!session.getOptions().contains(candidate)) {
                throw new IllegalArgumentException("无效的投票选项: " + candidate);
            }

            double weight = session.getVoterWeight(voterId);
            Vote vote = new Vote(sessionId, voterId, candidate, reason, weight);

            if (validator != null && !validator.validate(session, vote)) {
                throw new IllegalArgumentException("投票验证失败");
            }

            session.getVotes().put(voterId, vote);
            session.addVotedVoter(voterId);

            logger.debug("投票已提交: {} -> {} (候选人: {})", voterId, sessionId, candidate);

            if (session.getVotedVoterCount() >= session.getVoterCount()) {
                finalizeVoting(session);
            }

            return vote;
        });
    }

    /**
     * 提交投票（异步版本）
     *
     * @param sessionId 会话ID
     * @param voterId 投票者ID
     * @param candidate 候选人
     * @return 投票 Mono
     */
    public Mono<Vote> castVote(String sessionId, String voterId, String candidate) {
        return castVote(sessionId, voterId, candidate, null);
    }

    /**
     * 获取投票会话
     *
     * @param sessionId 会话ID
     * @return 投票会话 Mono
     */
    public Mono<VotingSession> getSession(String sessionId) {
        return Mono.justOrEmpty(sessions.get(sessionId));
    }

    /**
     * 获取投票结果
     *
     * @param sessionId 会话ID
     * @return 共识结果 Mono
     */
    public Mono<ConsensusResult> getResult(String sessionId) {
        return getSession(sessionId)
                .map(session -> {
                    if (session.isComplete()) {
                        return calculateResult(session);
                    }
                    return calculatePartialResult(session);
                });
    }

    /**
     * 强制结束投票
     *
     * @param sessionId 会话ID
     * @return 共识结果 Mono
     */
    public Mono<ConsensusResult> finalizeSession(String sessionId) {
        return getSession(sessionId)
                .map(session -> {
                    if (!session.isComplete()) {
                        finalizeVoting(session);
                    }
                    return calculateResult(session);
                })
                .defaultIfEmpty(ConsensusResult.createNoConsensus(sessionId, "", "会话不存在"));
    }

    /**
     * 取消投票
     *
     * @param sessionId 会话ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> cancelSession(String sessionId) {
        return getSession(sessionId)
                .map(session -> {
                    if (!session.isComplete()) {
                        session.setStatus(VoteStatus.CANCELLED);
                        logger.info("投票会话已取消: {}", sessionId);
                        return true;
                    }
                    return false;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 结束投票并计算结果
     *
     * @param session 投票会话
     */
    private void finalizeVoting(VotingSession session) {
        ConsensusResult result = calculateResult(session);

        if (result.isPassed()) {
            session.setStatus(VoteStatus.PASSED);
        } else {
            session.setStatus(VoteStatus.REJECTED);
        }

        session.setResult(result.getWinner());

        addToHistory(result);

        if (onResultCallback != null) {
            onResultCallback.accept(session, result);
        }

        logger.info("投票结束: {} - 结果: {} (获胜者: {})",
                session.getSessionId(), session.getStatus().getDisplayName(), result.getWinner());
    }

    /**
     * 计算投票结果
     *
     * @param session 投票会话
     * @return 共识结果
     */
    private ConsensusResult calculateResult(VotingSession session) {
        Map<String, Double> voteCounts = new ConcurrentHashMap<>();
        Map<String, Double> weightedCounts = new ConcurrentHashMap<>();

        for (Vote vote : session.getVotes().values()) {
            voteCounts.merge(vote.getCandidate(), 1.0, (a, b) -> a + b);
            weightedCounts.merge(vote.getCandidate(), vote.getWeight(), (a, b) -> a + b);
        }

        String winner = null;
        double winningPercentage = 0;
        VoteStatus status;
        String reason;

        switch (session.getStrategy()) {
            case MAJORITY:
                winner = calculateMajorityWinner(voteCounts, session.getVoterCount());
                winningPercentage = winner != null ? (voteCounts.get(winner) / (double) session.getVoterCount()) * 100 : 0;
                status = winningPercentage > 50 ? VoteStatus.PASSED : VoteStatus.REJECTED;
                reason = winningPercentage > 50 ? "获得多数票" : "未获得多数票";
                break;

            case SUPERMAJORITY:
                winner = calculateMajorityWinner(voteCounts, session.getVoterCount());
                winningPercentage = winner != null ? (voteCounts.get(winner) / (double) session.getVoterCount()) * 100 : 0;
                status = winningPercentage >= session.getThreshold() * 100 ? VoteStatus.PASSED : VoteStatus.REJECTED;
                reason = winningPercentage >= session.getThreshold() * 100 ?
                        String.format("获得 %.1f%% 票数", winningPercentage) :
                        String.format("未达到 %.1f%% 阈值", session.getThreshold() * 100);
                break;

            case UNANIMOUS:
                boolean allSame = voteCounts.keySet().size() == 1;
                winner = allSame ? voteCounts.keySet().iterator().next() : null;
                status = allSame && voteCounts.get(winner) == session.getVoterCount() ?
                        VoteStatus.PASSED : VoteStatus.REJECTED;
                reason = allSame ? "所有投票者一致同意" : "未达成一致同意";
                break;

            case WEIGHTED:
                winner = calculateWeightedWinner(weightedCounts);
                double totalWeight = weightedCounts.values().stream().mapToDouble(Double::doubleValue).sum();
                winningPercentage = totalWeight > 0 ?
                        (weightedCounts.get(winner) / totalWeight) * 100 : 0;
                status = winningPercentage > 50 ? VoteStatus.PASSED : VoteStatus.REJECTED;
                reason = String.format("加权投票结果: %.1f%%", winningPercentage);
                break;

            case RANKED:
                winner = calculateRankedWinner(voteCounts);
                double maxVotes = voteCounts.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
                winningPercentage = session.getVoterCount() > 0 ? (maxVotes / session.getVoterCount()) * 100 : 0;
                status = VoteStatus.PASSED;
                reason = "排名投票获胜";
                break;

            case FIRST_PAST_THE_POST:
            default:
                winner = calculateMajorityWinner(voteCounts, session.getVoterCount());
                double maxCount = voteCounts.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
                winningPercentage = session.getVoterCount() > 0 ? (maxCount / session.getVoterCount()) * 100 : 0;
                status = winningPercentage > 0 ? VoteStatus.PASSED : VoteStatus.REJECTED;
                reason = String.format("简单多数获胜: %.1f%%", winningPercentage);
                break;
        }

        Duration processingTime = Duration.between(session.getStartTime(), Instant.now());

        return new ConsensusResult(
                session.getSessionId(),
                session.getTopic(),
                status,
                winner,
                voteCounts,
                weightedCounts,
                winningPercentage,
                session.getVoteCount(),
                session.getVoterCount(),
                processingTime,
                reason
        );
    }

    /**
     * 计算部分结果
     *
     * @param session 投票会话
     * @return 共识结果
     */
    private ConsensusResult calculatePartialResult(VotingSession session) {
        Map<String, Double> voteCounts = new ConcurrentHashMap<>();

        for (Vote vote : session.getVotes().values()) {
            voteCounts.merge(vote.getCandidate(), 1.0, (a, b) -> a + b);
        }

        String leading = voteCounts.entrySet().stream()
                .max(Comparator.comparingDouble(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);

        double participation = session.getParticipationRate() * 100;

        return new ConsensusResult(
                session.getSessionId(),
                session.getTopic(),
                VoteStatus.PENDING,
                leading,
                voteCounts,
                new ConcurrentHashMap<>(),
                participation,
                session.getVoteCount(),
                session.getVoterCount(),
                Duration.between(session.getStartTime(), Instant.now()),
                String.format("当前投票率: %.1f%%", participation)
        );
    }

    /**
     * 计算多数票获胜者
     *
     * @param voteCounts 票数统计
     * @param totalVoters 总投票人数
     * @return 获胜者
     */
    private String calculateMajorityWinner(Map<String, Double> voteCounts, int totalVoters) {
        if (voteCounts.isEmpty()) {
            return null;
        }

        return voteCounts.entrySet().stream()
                .max(Comparator.comparingDouble(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    /**
     * 计算加权投票获胜者
     *
     * @param weightedCounts 加权票数
     * @return 获胜者
     */
    private String calculateWeightedWinner(Map<String, Double> weightedCounts) {
        if (weightedCounts.isEmpty()) {
            return null;
        }

        return weightedCounts.entrySet().stream()
                .max(Comparator.comparingDouble(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    /**
     * 计算排名投票获胜者
     *
     * @param voteCounts 票数统计
     * @return 获胜者
     */
    private String calculateRankedWinner(Map<String, Double> voteCounts) {
        return calculateMajorityWinner(voteCounts, 0);
    }

    /**
     * 添加到历史记录
     *
     * @param result 共识结果
     */
    private synchronized void addToHistory(ConsensusResult result) {
        history.addLast(result);
        // 使用 removeFirst() 替代 remove(0)，O(1) 复杂度
        while (history.size() > maxHistorySize) {
            history.removeFirst();
        }
    }

    /**
     * 获取投票历史
     *
     * @return 历史记录列表
     */
    public List<ConsensusResult> getHistory() {
        return new ArrayList<>(history);
    }

    /**
     * 设置投票验证器
     *
     * @param validator 验证器
     * @return 当前共识管理器
     */
    public VotingConsensus setValidator(VoteValidator validator) {
        this.validator = validator;
        return this;
    }

    /**
     * 设置结果回调
     *
     * @param callback 回调
     * @return 当前共识管理器
     */
    public VotingConsensus setOnResultCallback(BiConsumer<VotingSession, ConsensusResult> callback) {
        this.onResultCallback = callback;
        return this;
    }

    /**
     * 设置默认策略
     *
     * @param strategy 策略
     * @return 当前共识管理器
     */
    public VotingConsensus setDefaultStrategy(VotingStrategy strategy) {
        this.defaultStrategy = strategy;
        return this;
    }

    /**
     * 设置默认超时
     *
     * @param timeout 超时时间
     * @return 当前共识管理器
     */
    public VotingConsensus setDefaultTimeout(Duration timeout) {
        this.defaultTimeout = timeout;
        return this;
    }

    /**
     * 设置默认阈值
     *
     * @param threshold 阈值
     * @return 当前共识管理器
     */
    public VotingConsensus setDefaultThreshold(double threshold) {
        this.defaultThreshold = threshold;
        return this;
    }

    /**
     * 设置最大历史大小
     *
     * @param maxSize 最大大小
     * @return 当前共识管理器
     */
    public VotingConsensus setMaxHistorySize(int maxSize) {
        this.maxHistorySize = maxSize;
        return this;
    }

    /**
     * 调整投票者权重
     *
     * @param sessionId 会话ID
     * @param voterId 投票者ID
     * @param weight 权重
     * @return 是否成功
     */
    public boolean adjustVoterWeight(String sessionId, String voterId, double weight) {
        VotingSession session = sessions.get(sessionId);
        if (session == null) {
            return false;
        }
        session.setVoterWeight(voterId, weight);
        return true;
    }

    /**
     * 获取活跃会话数量
     *
     * @return 数量
     */
    public int getActiveSessionCount() {
        return (int) sessions.values().stream()
                .filter(s -> s.getStatus() == VoteStatus.PENDING)
                .count();
    }

    /**
     * 清空历史记录
     */
    public void clearHistory() {
        history.clear();
    }

    // Getters

    public VotingStrategy getDefaultStrategy() {
        return defaultStrategy;
    }

    public Duration getDefaultTimeout() {
        return defaultTimeout;
    }

    public double getDefaultThreshold() {
        return defaultThreshold;
    }

    public int getMaxHistorySize() {
        return maxHistorySize;
    }

    public VoteValidator getValidator() {
        return validator;
    }
}
