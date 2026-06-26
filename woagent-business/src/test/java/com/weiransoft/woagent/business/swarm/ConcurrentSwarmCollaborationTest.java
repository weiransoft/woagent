package com.weiransoft.woagent.business.swarm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 多 Agent 并发协作测试
 * 验证 SwarmManager、ConsensusManager、ChatMessage 等核心组件
 * 在高并发场景下的线程安全性和数据一致性
 * 
 * 测试覆盖：
 * - 并发创建多个 Agent，验证 SwarmManager 的线程安全性
 * - 并发投票决策，验证 Vote/VoteStats 的并发一致性
 * - 并发消息传递，验证 ChatMessage 的并发安全性
 * - 压力测试：100 个 Agent 同时运行
 * 
 * @author woagent
 */
@DisplayName("多 Agent 并发协作测试")
class ConcurrentSwarmCollaborationTest {

    private static final Logger logger = LoggerFactory.getLogger(ConcurrentSwarmCollaborationTest.class);

    /**
     * SwarmManager 实例，用于测试线程安全性
     */
    private SwarmManager swarmManager;

    /**
     * ConsensusManager 实例，用于测试投票并发一致性
     */
    private ConsensusManager consensusManager;

    /**
     * 测试用 Swarm 实例
     */
    private Swarm testSwarm;

    /**
     * 每个测试方法执行前的初始化
     * 创建独立的 SwarmManager 和 ConsensusManager 实例，确保测试隔离
     */
    @BeforeEach
    void setUp() {
        swarmManager = new SwarmManager();
        consensusManager = new ConsensusManager();
        // 创建测试用的 Swarm 群组
        testSwarm = swarmManager.createSwarm(null, "并发测试群组", "用于并发协作测试").block();
        logger.info("========== 并发测试初始化完成 ==========");
    }

    /**
     * 每个测试方法执行后的清理
     * 释放资源，确保测试间不相互影响
     */
    @AfterEach
    void tearDown() {
        swarmManager = null;
        consensusManager = null;
        testSwarm = null;
        logger.info("========== 并发测试清理完成 ==========");
    }

    // ==================== 并发创建 Agent 测试 ====================

    /**
     * 测试并发创建多个 Agent 时 SwarmManager 的线程安全性
     * 
     * 场景：50 个线程同时向同一个 Swarm 添加 Agent
     * 验证：所有 Agent 都被正确添加，数量一致，无数据丢失
     */
    @Test
    @DisplayName("并发创建 Agent - 验证 SwarmManager 线程安全性")
    void concurrentAgentCreation_shouldBeThreadSafe() throws Exception {
        // 线程池大小
        int threadCount = 50;
        // 用于等待所有线程完成
        CountDownLatch latch = new CountDownLatch(threadCount);
        // 线程池
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        // 记录成功添加的 Agent 数量
        AtomicInteger successCount = new AtomicInteger(0);
        // 记录失败的异常
        List<Exception> exceptions = Collections.synchronizedList(new ArrayList<>());

        String swarmId = testSwarm.getSwarmId();

        // 并发向 Swarm 添加 Agent
        for (int i = 0; i < threadCount; i++) {
            final int agentIndex = i;
            executor.submit(() -> {
                try {
                    String agentId = "concurrent-agent-" + agentIndex;
                    String role = agentIndex % 3 == 0 ? "LEADER" : (agentIndex % 3 == 1 ? "DEVELOPER" : "REVIEWER");
                    Boolean result = swarmManager.addAgentToSwarm(swarmId, agentId, role).block();
                    if (Boolean.TRUE.equals(result)) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    exceptions.add(e);
                    logger.error("并发添加 Agent 失败: agentIndex={}", agentIndex, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        // 等待所有线程完成，最多等待 30 秒
        boolean completed = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有线程应在超时前完成");

        // 验证无异常
        assertTrue(exceptions.isEmpty(), "并发添加 Agent 不应有异常，实际异常数: " + exceptions.size());

        // 验证所有 Agent 都成功添加
        assertEquals(threadCount, successCount.get(), "所有 Agent 都应成功添加");

        // 验证 Swarm 中的 Agent 数量与实际一致
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(updatedSwarm, "Swarm 应存在");
        assertEquals(threadCount, updatedSwarm.getAgentCount(), "Swarm 中的 Agent 数量应与成功添加数一致");

        logger.info("并发创建 Agent 测试通过: 成功添加 {} 个 Agent", successCount.get());
    }

    /**
     * 测试并发创建 Swarm 群组时数据一致性
     * 
     * 场景：30 个线程同时创建不同的 Swarm
     * 验证：所有 Swarm 都被正确创建，总数一致
     */
    @Test
    @DisplayName("并发创建 Swarm - 验证数据一致性")
    void concurrentSwarmCreation_shouldBeConsistent() throws Exception {
        int threadCount = 30;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        List<String> createdSwarmIds = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    Swarm swarm = swarmManager.createSwarm(
                            null, "并发Swarm-" + index, "并发创建测试").block();
                    if (swarm != null) {
                        createdSwarmIds.add(swarm.getSwarmId());
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    logger.error("并发创建 Swarm 失败: index={}", index, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有线程应在超时前完成");

        assertEquals(threadCount, successCount.get(), "所有 Swarm 都应成功创建");
        // 初始有一个 testSwarm，加上新创建的
        assertEquals(threadCount + 1, swarmManager.getSwarmCount(), "Swarm 总数应正确");

        // 验证所有创建的 Swarm 都存在
        for (String swarmId : createdSwarmIds) {
            Swarm swarm = swarmManager.getSwarm(swarmId).block();
            assertNotNull(swarm, "每个创建的 Swarm 都应可获取: " + swarmId);
        }

        logger.info("并发创建 Swarm 测试通过: 成功创建 {} 个 Swarm", successCount.get());
    }

    // ==================== 并发投票决策测试 ====================

    /**
     * 测试并发投票决策时 Vote/VoteStats 的并发一致性
     * 
     * 场景：创建提案后，20 个线程同时投票
     * 验证：所有投票都被正确记录，VoteStats 统计数据一致
     */
    @Test
    @DisplayName("并发投票决策 - 验证 Vote/VoteStats 并发一致性")
    void concurrentVoting_shouldBeConsistent() throws Exception {
        // 创建提案
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "并发投票提案", "测试并发投票一致性", "proposer-1", "test-team").block();
        assertNotNull(proposal, "提案应创建成功");

        // 开始投票
        Boolean started = consensusManager.startVoting(proposal.getProposalId()).block();
        assertTrue(started, "投票应成功开始");

        int voterCount = 20;
        CountDownLatch latch = new CountDownLatch(voterCount);
        ExecutorService executor = Executors.newFixedThreadPool(voterCount);
        AtomicInteger agreeCount = new AtomicInteger(0);
        AtomicInteger disagreeCount = new AtomicInteger(0);
        AtomicInteger abstainCount = new AtomicInteger(0);

        // 并发投票
        for (int i = 0; i < voterCount; i++) {
            final int voterIndex = i;
            executor.submit(() -> {
                try {
                    // 根据索引决定投票选项：0-11 同意，12-16 反对，17-19 弃权
                    ConsensusManager.VoteOption option;
                    String reason;
                    if (voterIndex < 12) {
                        option = ConsensusManager.VoteOption.AGREE;
                        reason = "同意提案 - 投票者" + voterIndex;
                        agreeCount.incrementAndGet();
                    } else if (voterIndex < 17) {
                        option = ConsensusManager.VoteOption.DISAGREE;
                        reason = "反对提案 - 投票者" + voterIndex;
                        disagreeCount.incrementAndGet();
                    } else {
                        option = ConsensusManager.VoteOption.ABSTAIN;
                        reason = "弃权 - 投票者" + voterIndex;
                        abstainCount.incrementAndGet();
                    }

                    Boolean voted = consensusManager.vote(
                            proposal.getProposalId(),
                            "voter-" + voterIndex,
                            "member",
                            option,
                            reason,
                            1.0
                    ).block();

                    if (!Boolean.TRUE.equals(voted)) {
                        logger.warn("投票失败: voterIndex={}", voterIndex);
                    }
                } catch (Exception e) {
                    logger.error("并发投票异常: voterIndex={}", voterIndex, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有投票线程应在超时前完成");

        // 结束投票并获取结果
        String result = consensusManager.endVoting(proposal.getProposalId()).block();
        assertNotNull(result, "投票结果应不为空");

        // 验证投票统计
        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        assertNotNull(stats, "投票统计不应为空");
        assertEquals(voterCount, stats.getTotalVotes(), "投票总数应一致");

        // 验证各选项的权重
        assertEquals(agreeCount.get(), (int) stats.getAgreeWeight(), "同意票数应一致");
        assertEquals(disagreeCount.get(), (int) stats.getDisagreeWeight(), "反对票数应一致");
        assertEquals(abstainCount.get(), (int) stats.getAbstainWeight(), "弃权票数应一致");

        // 由于同意票 (12) > 总票数 (20) * 0.5，结果应为"通过"
        assertEquals("通过", result, "投票结果应为通过");

        logger.info("并发投票测试通过: 同意={}, 反对={}, 弃权={}, 结果={}",
                agreeCount.get(), disagreeCount.get(), abstainCount.get(), result);
    }

    /**
     * 测试同一投票者重复投票的防护
     * 
     * 场景：同一投票者尝试并发投票多次
     * 验证：只有第一次投票有效，后续投票被拒绝
     */
    @Test
    @DisplayName("并发重复投票防护 - 验证重复投票被拒绝")
    void concurrentDuplicateVote_shouldBeRejected() throws Exception {
        // 创建提案并开始投票
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "重复投票测试", "测试重复投票防护", "proposer-1", "test-team").block();
        assertNotNull(proposal);
        consensusManager.startVoting(proposal.getProposalId()).block();

        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectCount = new AtomicInteger(0);

        // 同一投票者尝试并发投票多次
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    Boolean voted = consensusManager.vote(
                            proposal.getProposalId(),
                            "same-voter",  // 所有线程使用相同的投票者 ID
                            "member",
                            ConsensusManager.VoteOption.AGREE,
                            "投票理由",
                            1.0
                    ).block();

                    if (Boolean.TRUE.equals(voted)) {
                        successCount.incrementAndGet();
                    } else {
                        rejectCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    rejectCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 只有一次投票应该成功
        assertEquals(1, successCount.get(), "同一投票者只有第一次投票应成功");
        assertEquals(threadCount - 1, rejectCount.get(), "其余投票应被拒绝");

        // 验证投票统计中只有一票
        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        assertNotNull(stats);
        assertEquals(1, stats.getTotalVotes(), "投票总数应为1");

        logger.info("重复投票防护测试通过: 成功={}, 拒绝={}", successCount.get(), rejectCount.get());
    }

    /**
     * 测试多个提案并发投票的场景
     * 
     * 场景：同时创建多个提案并并发进行投票
     * 验证：每个提案的投票独立正确，互不影响
     */
    @Test
    @DisplayName("多提案并发投票 - 验证提案间独立性")
    void concurrentMultiProposalVoting_shouldBeIndependent() throws Exception {
        int proposalCount = 5;
        int votersPerProposal = 10;
        List<ConsensusManager.Proposal> proposals = new ArrayList<>();

        // 创建多个提案
        for (int i = 0; i < proposalCount; i++) {
            ConsensusManager.Proposal p = consensusManager.createProposal(
                    "提案-" + i, "多提案并发测试", "proposer", "test-team").block();
            assertNotNull(p);
            consensusManager.startVoting(p.getProposalId()).block();
            proposals.add(p);
        }

        CountDownLatch latch = new CountDownLatch(proposalCount * votersPerProposal);
        ExecutorService executor = Executors.newFixedThreadPool(20);

        // 并发对每个提案投票
        for (int p = 0; p < proposalCount; p++) {
            final int proposalIndex = p;
            final ConsensusManager.Proposal targetProposal = proposals.get(proposalIndex);

            for (int v = 0; v < votersPerProposal; v++) {
                final int voterIndex = v;
                executor.submit(() -> {
                    try {
                        ConsensusManager.VoteOption option = voterIndex < 6
                                ? ConsensusManager.VoteOption.AGREE
                                : ConsensusManager.VoteOption.DISAGREE;
                        consensusManager.vote(
                                targetProposal.getProposalId(),
                                "voter-p" + proposalIndex + "-v" + voterIndex,
                                "member",
                                option,
                                "投票理由",
                                1.0
                        ).block();
                    } catch (Exception e) {
                        logger.error("多提案投票异常: proposal={}, voter={}", proposalIndex, voterIndex, e);
                    } finally {
                        latch.countDown();
                    }
                });
            }
        }

        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 验证每个提案的投票统计
        for (int i = 0; i < proposalCount; i++) {
            ConsensusManager.Proposal p = proposals.get(i);
            consensusManager.endVoting(p.getProposalId()).block();

            ConsensusManager.VoteStats stats = consensusManager.getVoteStats(p.getProposalId()).block();
            assertNotNull(stats, "提案 " + i + " 的投票统计不应为空");
            assertEquals(votersPerProposal, stats.getTotalVotes(),
                    "提案 " + i + " 的投票总数应为 " + votersPerProposal);
            assertEquals(6.0, stats.getAgreeWeight(), 0.01,
                    "提案 " + i + " 的同意票数应为6");
            assertEquals(4.0, stats.getDisagreeWeight(), 0.01,
                    "提案 " + i + " 的反对票数应为4");
        }

        logger.info("多提案并发投票测试通过: {} 个提案，每个 {} 个投票者", proposalCount, votersPerProposal);
    }

    // ==================== 并发消息传递测试 ====================

    /**
     * 测试并发消息传递时 ChatMessage 的并发安全性
     * 
     * 场景：多个线程同时向同一个 Swarm 发送消息
     * 验证：所有消息都被正确记录，消息数量一致，ChatHistory 线程安全
     */
    @Test
    @DisplayName("并发消息传递 - 验证 ChatMessage 并发安全性")
    void concurrentMessaging_shouldBeThreadSafe() throws Exception {
        int messageCount = 50;
        CountDownLatch latch = new CountDownLatch(messageCount);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        // 记录发送的消息 ID
        List<String> sentMessageIds = Collections.synchronizedList(new ArrayList<>());

        String swarmId = testSwarm.getSwarmId();

        // 并发发送消息
        for (int i = 0; i < messageCount; i++) {
            final int msgIndex = i;
            executor.submit(() -> {
                try {
                    // 获取最新的 Swarm 状态
                    Swarm swarm = swarmManager.getSwarm(swarmId).block();
                    if (swarm != null) {
                        String msgId = swarm.sendMessage(
                                "sender-" + (msgIndex % 5),
                                "发送者" + (msgIndex % 5),
                                "并发消息内容-" + msgIndex,
                                msgIndex % 3 == 0 ? "LEADER" : "MEMBER"
                        );
                        sentMessageIds.add(msgId);
                    }
                } catch (Exception e) {
                    logger.error("并发发送消息异常: msgIndex={}", msgIndex, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有消息发送线程应在超时前完成");

        // 验证消息数量
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(updatedSwarm, "Swarm 应存在");
        assertEquals(messageCount, updatedSwarm.getChatMessageCount(),
                "聊天消息数量应与发送数量一致");
        assertEquals(messageCount, sentMessageIds.size(),
                "成功发送的消息 ID 数量应与发送数量一致");

        // 验证所有消息都可以被检索
        List<ChatMessage> chatHistory = updatedSwarm.getChatHistory();
        assertEquals(messageCount, chatHistory.size(), "聊天历史记录数量应一致");

        // 验证每条消息的内容完整性
        for (ChatMessage msg : chatHistory) {
            assertNotNull(msg.getMessageId(), "消息 ID 不应为空");
            assertNotNull(msg.getSenderId(), "发送者 ID 不应为空");
            assertNotNull(msg.getContent(), "消息内容不应为空");
            assertNotNull(msg.getTimestamp(), "消息时间戳不应为空");
        }

        logger.info("并发消息传递测试通过: 成功发送 {} 条消息", messageCount);
    }

    /**
     * 测试并发读写 ChatHistory 时的线程安全性
     * 
     * 场景：同时进行消息发送和 ChatHistory 读取
     * 验证：读操作不会影响写操作，写操作不会破坏读操作的一致性
     */
    @Test
    @DisplayName("并发读写 ChatHistory - 验证读写不互相干扰")
    void concurrentReadWriteChatHistory_shouldBeSafe() throws Exception {
        int writerCount = 30;
        int readerCount = 20;
        CountDownLatch writerLatch = new CountDownLatch(writerCount);
        CountDownLatch readerLatch = new CountDownLatch(readerCount);
        ExecutorService executor = Executors.newFixedThreadPool(20);

        String swarmId = testSwarm.getSwarmId();

        // 并发写入消息
        for (int i = 0; i < writerCount; i++) {
            final int msgIndex = i;
            executor.submit(() -> {
                try {
                    Swarm swarm = swarmManager.getSwarm(swarmId).block();
                    if (swarm != null) {
                        swarm.sendMessage("writer-" + msgIndex, "写入者" + msgIndex,
                                "写入消息-" + msgIndex, "MEMBER");
                    }
                } catch (Exception e) {
                    logger.error("并发写入消息异常: msgIndex={}", msgIndex, e);
                } finally {
                    writerLatch.countDown();
                }
            });
        }

        // 并发读取 ChatHistory
        for (int i = 0; i < readerCount; i++) {
            final int readerIndex = i;
            executor.submit(() -> {
                try {
                    Swarm swarm = swarmManager.getSwarm(swarmId).block();
                    if (swarm != null) {
                        // 读取聊天记录（返回副本，线程安全）
                        List<ChatMessage> history = swarm.getChatHistory();
                        assertNotNull(history, "读取的聊天记录不应为空");
                        // 读取消息数量
                        int count = swarm.getChatMessageCount();
                        assertTrue(count >= 0, "消息数量不应为负数");
                    }
                } catch (Exception e) {
                    logger.error("并发读取消息异常: readerIndex={}", readerIndex, e);
                } finally {
                    readerLatch.countDown();
                }
            });
        }

        writerLatch.await(30, TimeUnit.SECONDS);
        readerLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 验证最终消息数量
        Swarm finalSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(finalSwarm, "Swarm 应存在");
        assertEquals(writerCount, finalSwarm.getChatMessageCount(),
                "最终消息数量应与写入数量一致");

        logger.info("并发读写 ChatHistory 测试通过: 写入={}, 读取={}", writerCount, readerCount);
    }

    // ==================== 并发子代理运行测试 ====================

    /**
     * 测试并发创建和启动子代理运行
     * 
     * 场景：30 个线程同时 spawn 子代理并启动
     * 验证：所有子代理都被正确创建，运行状态正确
     */
    @Test
    @DisplayName("并发子代理运行 - 验证 spawn 和 start 线程安全性")
    void concurrentSubagentSpawnAndStart_shouldBeThreadSafe() throws Exception {
        int agentCount = 30;
        CountDownLatch latch = new CountDownLatch(agentCount);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        List<String> runIds = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger startSuccessCount = new AtomicInteger(0);

        // 并发 spawn 子代理
        for (int i = 0; i < agentCount; i++) {
            final int agentIndex = i;
            executor.submit(() -> {
                try {
                    String runId = swarmManager.spawn(
                            "subagent-" + agentIndex,
                            "并发任务-" + agentIndex,
                            null
                    ).block();

                    if (runId != null) {
                        runIds.add(runId);
                        // 并发启动
                        Boolean started = swarmManager.startRun(runId).block();
                        if (Boolean.TRUE.equals(started)) {
                            startSuccessCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    logger.error("并发 spawn 子代理异常: agentIndex={}", agentIndex, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有子代理创建线程应在超时前完成");

        // 验证子代理数量
        assertEquals(agentCount, runIds.size(), "所有子代理都应成功创建");
        assertEquals(agentCount, startSuccessCount.get(), "所有子代理都应成功启动");

        // 验证每个子代理的状态
        for (String runId : runIds) {
            SubagentRun run = swarmManager.get(runId).block();
            assertNotNull(run, "每个子代理运行都应存在: " + runId);
            assertEquals(SubagentRun.RunStatus.RUNNING, run.getStatus(),
                    "启动后的子代理状态应为 RUNNING: " + runId);
        }

        // 验证运行中数量
        assertEquals(agentCount, swarmManager.getRunningCount(), "运行中数量应一致");

        logger.info("并发子代理运行测试通过: 成功创建并启动 {} 个子代理", agentCount);
    }

    /**
     * 测试并发完成子代理运行
     * 
     * 场景：30 个线程同时完成各自的子代理运行
     * 验证：所有子代理都被正确完成，状态一致
     */
    @Test
    @DisplayName("并发完成子代理 - 验证 complete 线程安全性")
    void concurrentSubagentComplete_shouldBeThreadSafe() throws Exception {
        int agentCount = 30;
        List<String> runIds = new ArrayList<>();

        // 先串行创建并启动子代理
        for (int i = 0; i < agentCount; i++) {
            String runId = swarmManager.spawn("agent-" + i, "任务-" + i, null).block();
            assertNotNull(runId);
            swarmManager.startRun(runId).block();
            runIds.add(runId);
        }

        CountDownLatch latch = new CountDownLatch(agentCount);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        AtomicInteger completeSuccessCount = new AtomicInteger(0);

        // 并发完成子代理
        for (int i = 0; i < agentCount; i++) {
            final int index = i;
            final String runId = runIds.get(index);
            executor.submit(() -> {
                try {
                    Boolean completed = swarmManager.completeRun(runId, "完成结果-" + index).block();
                    if (Boolean.TRUE.equals(completed)) {
                        completeSuccessCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    logger.error("并发完成子代理异常: runId={}", runId, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertEquals(agentCount, completeSuccessCount.get(), "所有子代理都应成功完成");

        // 验证所有子代理都已变为 COMPLETED 状态
        for (String runId : runIds) {
            SubagentRun run = swarmManager.get(runId).block();
            assertNotNull(run);
            assertEquals(SubagentRun.RunStatus.COMPLETED, run.getStatus(),
                    "完成后的子代理状态应为 COMPLETED: " + runId);
        }

        // 验证运行中数量为 0
        assertEquals(0, swarmManager.getRunningCount(), "所有运行完成后，运行中数量应为0");

        logger.info("并发完成子代理测试通过: 成功完成 {} 个子代理", completeSuccessCount.get());
    }

    // ==================== 压力测试 ====================

    /**
     * 压力测试：100 个 Agent 同时运行
     * 
     * 场景：100 个 Agent 同时 spawn、启动、完成
     * 验证：系统在高并发下仍能正常工作，数据一致性保持
     */
    @Test
    @DisplayName("压力测试 - 100 个 Agent 同时运行")
    void stressTest_100AgentsConcurrently() throws Exception {
        int agentCount = 100;
        CountDownLatch spawnLatch = new CountDownLatch(agentCount);
        CountDownLatch startLatch = new CountDownLatch(agentCount);
        CountDownLatch completeLatch = new CountDownLatch(agentCount);
        ExecutorService executor = Executors.newFixedThreadPool(20);
        List<String> runIds = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger spawnErrors = new AtomicInteger(0);
        AtomicInteger startErrors = new AtomicInteger(0);
        AtomicInteger completeErrors = new AtomicInteger(0);

        // 阶段 1：并发 spawn 100 个 Agent
        logger.info("压力测试阶段1: 并发 spawn {} 个 Agent", agentCount);
        for (int i = 0; i < agentCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    String runId = swarmManager.spawn(
                            "stress-agent-" + index,
                            "压力测试任务-" + index,
                            null
                    ).block();
                    if (runId != null) {
                        runIds.add(runId);
                    } else {
                        spawnErrors.incrementAndGet();
                    }
                } catch (Exception e) {
                    spawnErrors.incrementAndGet();
                    logger.error("压力测试 spawn 异常: index={}", index, e);
                } finally {
                    spawnLatch.countDown();
                }
            });
        }
        spawnLatch.await(60, TimeUnit.SECONDS);
        assertEquals(agentCount, runIds.size(), "所有 100 个 Agent 都应成功 spawn");
        assertEquals(0, spawnErrors.get(), "spawn 阶段不应有错误");

        // 阶段 2：并发启动 100 个 Agent
        logger.info("压力测试阶段2: 并发启动 {} 个 Agent", agentCount);
        for (String runId : runIds) {
            executor.submit(() -> {
                try {
                    Boolean started = swarmManager.startRun(runId).block();
                    if (!Boolean.TRUE.equals(started)) {
                        startErrors.incrementAndGet();
                    }
                } catch (Exception e) {
                    startErrors.incrementAndGet();
                    logger.error("压力测试 start 异常: runId={}", runId, e);
                } finally {
                    startLatch.countDown();
                }
            });
        }
        startLatch.await(60, TimeUnit.SECONDS);
        assertEquals(0, startErrors.get(), "start 阶段不应有错误");
        assertEquals(agentCount, swarmManager.getRunningCount(), "运行中数量应为 100");

        // 阶段 3：并发完成 100 个 Agent
        logger.info("压力测试阶段3: 并发完成 {} 个 Agent", agentCount);
        for (int i = 0; i < runIds.size(); i++) {
            final int index = i;
            final String runId = runIds.get(index);
            executor.submit(() -> {
                try {
                    Boolean completed = swarmManager.completeRun(runId, "压力测试结果-" + index).block();
                    if (!Boolean.TRUE.equals(completed)) {
                        completeErrors.incrementAndGet();
                    }
                } catch (Exception e) {
                    completeErrors.incrementAndGet();
                    logger.error("压力测试 complete 异常: runId={}", runId, e);
                } finally {
                    completeLatch.countDown();
                }
            });
        }
        completeLatch.await(60, TimeUnit.SECONDS);
        assertEquals(0, completeErrors.get(), "complete 阶段不应有错误");

        executor.shutdown();

        // 验证最终状态
        assertEquals(0, swarmManager.getRunningCount(), "所有完成后运行中数量应为0");
        assertEquals(agentCount, swarmManager.getRunCount(), "总运行数量应为 100");

        // 验证所有子代理状态为 COMPLETED
        for (String runId : runIds) {
            SubagentRun run = swarmManager.get(runId).block();
            assertNotNull(run, "每个子代理运行都应存在: " + runId);
            assertEquals(SubagentRun.RunStatus.COMPLETED, run.getStatus(),
                    "完成后的子代理状态应为 COMPLETED: " + runId);
        }

        logger.info("压力测试通过: 100 个 Agent 全部成功 spawn -> start -> complete");
    }

    /**
     * 综合压力测试：并发创建 Swarm + Agent + 消息 + 投票
     * 
     * 场景：同时进行 Swarm 创建、Agent 添加、消息发送、投票操作
     * 验证：系统在各种并发操作混合下仍能保持数据一致性
     */
    @Test
    @DisplayName("综合压力测试 - 混合并发操作")
    void stressTest_mixedConcurrentOperations() throws Exception {
        int operationCount = 60;
        CountDownLatch latch = new CountDownLatch(operationCount);
        ExecutorService executor = Executors.newFixedThreadPool(20);
        AtomicInteger swarmCreateCount = new AtomicInteger(0);
        AtomicInteger agentAddCount = new AtomicInteger(0);
        AtomicInteger messageSendCount = new AtomicInteger(0);
        AtomicInteger voteCount = new AtomicInteger(0);

        String swarmId = testSwarm.getSwarmId();

        // 创建提案用于投票
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "综合压力测试提案", "混合并发操作测试", "proposer", "test-team").block();
        assertNotNull(proposal);
        consensusManager.startVoting(proposal.getProposalId()).block();

        // 混合并发操作
        for (int i = 0; i < operationCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    int operationType = index % 4;
                    switch (operationType) {
                        case 0:
                            // 创建 Swarm
                            Swarm s = swarmManager.createSwarm(
                                    null, "混合Swarm-" + index, "混合测试").block();
                            if (s != null) swarmCreateCount.incrementAndGet();
                            break;
                        case 1:
                            // 添加 Agent
                            Boolean added = swarmManager.addAgentToSwarm(
                                    swarmId, "mixed-agent-" + index, "MEMBER").block();
                            if (Boolean.TRUE.equals(added)) agentAddCount.incrementAndGet();
                            break;
                        case 2:
                            // 发送消息
                            Swarm swarm = swarmManager.getSwarm(swarmId).block();
                            if (swarm != null) {
                                swarm.sendMessage("mixed-sender-" + index,
                                        "发送者", "混合消息-" + index, "MEMBER");
                                messageSendCount.incrementAndGet();
                            }
                            break;
                        case 3:
                            // 投票
                            Boolean voted = consensusManager.vote(
                                    proposal.getProposalId(),
                                    "mixed-voter-" + index,
                                    "member",
                                    ConsensusManager.VoteOption.AGREE,
                                    "混合投票理由",
                                    1.0
                            ).block();
                            if (Boolean.TRUE.equals(voted)) voteCount.incrementAndGet();
                            break;
                    }
                } catch (Exception e) {
                    logger.error("混合并发操作异常: index={}, type={}", index, index % 4, e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(60, TimeUnit.SECONDS);
        executor.shutdown();
        assertTrue(completed, "所有混合操作应在超时前完成");

        // 验证各操作结果
        int expectedSwarmCreates = operationCount / 4 + (operationCount % 4 > 0 ? 1 : 0);
        assertEquals(expectedSwarmCreates, swarmCreateCount.get(), "Swarm 创建数量应正确");

        logger.info("综合压力测试通过: Swarm创建={}, Agent添加={}, 消息发送={}, 投票={}",
                swarmCreateCount.get(), agentAddCount.get(), messageSendCount.get(), voteCount.get());
    }
}