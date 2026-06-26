package com.weiransoft.woagent.api.e2e;

import com.weiransoft.woagent.business.swarm.ConsensusManager;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentStatus;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Swarm 协作端到端测试
 * 跨模块验证 Swarm 团队协作的完整流程
 * 
 * 测试覆盖：
 * - Swarm 团队创建 -> 添加成员 -> 任务分配 -> 协作执行
 * - 共识投票端到端流程：提案 -> 投票 -> 统计 -> 决策
 * - Swarm 生命周期管理
 * - 多角色协作场景
 * 
 * @author woagent
 */
@SpringBootTest(
    classes = E2ETestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@DisplayName("Swarm 协作端到端测试")
class SwarmCollaborationE2ETest {

    private static final Logger logger = LoggerFactory.getLogger(SwarmCollaborationE2ETest.class);

    /**
     * SwarmManager 用于管理 Swarm 群组
     */
    @Autowired
    private SwarmManager swarmManager;

    /**
     * ConsensusManager 用于共识投票
     */
    @Autowired
    private ConsensusManager consensusManager;

    /**
     * AgentManager 用于管理 Agent 实例
     */
    @Autowired
    private AgentManager agentManager;

    /**
     * 测试 Agent ID 列表，用于清理
     */
    private final List<String> testAgentIds = new ArrayList<>();

    /**
     * 测试 Swarm ID 列表，用于清理
     */
    private final List<String> testSwarmIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        logger.info("========== Swarm 协作 E2E 测试初始化 ==========");
        testAgentIds.clear();
        testSwarmIds.clear();
    }

    @AfterEach
    void tearDown() {
        // 清理所有注册的测试 Agent
        for (String agentId : testAgentIds) {
            try {
                agentManager.unregisterAgent(agentId).block();
            } catch (Exception e) {
                logger.warn("清理 Agent 失败: {}", agentId, e);
            }
        }
        testAgentIds.clear();

        // 清理所有创建的 Swarm
        for (String swarmId : testSwarmIds) {
            try {
                swarmManager.removeSwarm(swarmId).block();
            } catch (Exception e) {
                logger.warn("清理 Swarm 失败: {}", swarmId, e);
            }
        }
        testSwarmIds.clear();

        logger.info("========== Swarm 协作 E2E 测试清理完成 ==========");
    }

    // ==================== Swarm 团队创建与成员管理测试 ====================

    /**
     * 测试 Swarm 团队创建 -> 添加成员 -> 任务分配 -> 协作执行完整流程
     * 
     * 场景：创建一个开发团队 Swarm，添加架构师、开发者、测试者，
     * 分配子任务给各成员，完成协作执行
     * 验证：Swarm 创建正确，成员添加成功，子代理任务分配和执行正确
     */
    @Test
    @DisplayName("Swarm 团队协作 - 创建、成员管理、任务分配与执行")
    void swarmTeamCollaboration_shouldCompleteEndToEnd() {
        // 阶段 1：创建 Swarm 团队
        String swarmId = "team-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        Swarm swarm = swarmManager.createSwarm(swarmId, "开发团队", "负责用户模块开发的团队").block();
        assertNotNull(swarm, "Swarm 应创建成功");
        assertEquals("开发团队", swarm.getName(), "团队名称应一致");
        assertEquals("负责用户模块开发的团队", swarm.getDescription(), "团队描述应一致");
        assertTrue(swarm.getCreatedAt() > 0, "创建时间应大于0");

        // 阶段 2：添加团队成员
        // 添加架构师
        Boolean addedArchitect = swarmManager.addAgentToSwarm(swarmId, "agent-architect", "ARCHITECT").block();
        assertTrue(addedArchitect, "架构师应添加成功");

        // 添加开发者
        Boolean addedDeveloper = swarmManager.addAgentToSwarm(swarmId, "agent-developer", "DEVELOPER").block();
        assertTrue(addedDeveloper, "开发者应添加成功");

        // 添加测试者
        Boolean addedTester = swarmManager.addAgentToSwarm(swarmId, "agent-tester", "TESTER").block();
        assertTrue(addedTester, "测试者应添加成功");

        // 添加运维者
        Boolean addedOps = swarmManager.addAgentToSwarm(swarmId, "agent-ops", "OPS").block();
        assertTrue(addedOps, "运维者应添加成功");

        // 验证成员
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(updatedSwarm, "Swarm 应存在");
        assertEquals(4, updatedSwarm.getAgentCount(), "团队应有4个成员");
        assertTrue(updatedSwarm.hasAgent("agent-architect"), "应包含架构师");
        assertTrue(updatedSwarm.hasAgent("agent-developer"), "应包含开发者");
        assertTrue(updatedSwarm.hasAgent("agent-tester"), "应包含测试者");
        assertTrue(updatedSwarm.hasAgent("agent-ops"), "应包含运维者");

        // 验证成员角色
        assertEquals("ARCHITECT", updatedSwarm.getAgentRole("agent-architect"), "架构师角色应正确");
        assertEquals("DEVELOPER", updatedSwarm.getAgentRole("agent-developer"), "开发者角色应正确");
        assertEquals("TESTER", updatedSwarm.getAgentRole("agent-tester"), "测试者角色应正确");
        assertEquals("OPS", updatedSwarm.getAgentRole("agent-ops"), "运维者角色应正确");

        // 阶段 3：任务分配 - 为每个成员创建子代理
        // 架构师：系统设计任务
        String architectRunId = swarmManager.spawn("架构师", "设计用户模块架构", null).block();
        assertNotNull(architectRunId, "架构师子代理应创建成功");

        // 开发者：编码实现任务
        String developerRunId = swarmManager.spawn("开发者", "实现用户模块代码", null).block();
        assertNotNull(developerRunId, "开发者子代理应创建成功");

        // 测试者：测试任务
        String testerRunId = swarmManager.spawn("测试者", "执行用户模块测试", null).block();
        assertNotNull(testerRunId, "测试者子代理应创建成功");

        // 阶段 4：启动所有子代理
        assertTrue(swarmManager.startRun(architectRunId).block(), "架构师任务应启动");
        assertTrue(swarmManager.startRun(developerRunId).block(), "开发者任务应启动");
        assertTrue(swarmManager.startRun(testerRunId).block(), "测试者任务应启动");

        // 验证运行中数量
        assertEquals(3, swarmManager.getRunningCount(), "应有3个运行中的子代理");

        // 阶段 5：完成所有子代理
        assertTrue(swarmManager.completeRun(architectRunId, "架构设计完成：微服务架构，4个模块").block());
        assertTrue(swarmManager.completeRun(developerRunId, "代码实现完成：用户CRUD接口已实现").block());
        assertTrue(swarmManager.completeRun(testerRunId, "测试完成：所有用例通过，覆盖率85%").block());

        // 验证所有子代理已完成
        assertEquals(0, swarmManager.getRunningCount(), "所有子代理完成后，运行中数量应为0");

        SubagentRun architectRun = swarmManager.get(architectRunId).block();
        assertEquals(SubagentRun.RunStatus.COMPLETED, architectRun.getStatus(), "架构师任务应已完成");
        assertTrue(architectRun.getOutput().contains("微服务架构"), "架构师输出应包含关键信息");

        SubagentRun developerRun = swarmManager.get(developerRunId).block();
        assertEquals(SubagentRun.RunStatus.COMPLETED, developerRun.getStatus(), "开发者任务应已完成");
        assertTrue(developerRun.getOutput().contains("CRUD"), "开发者输出应包含关键信息");

        SubagentRun testerRun = swarmManager.get(testerRunId).block();
        assertEquals(SubagentRun.RunStatus.COMPLETED, testerRun.getStatus(), "测试者任务应已完成");
        assertTrue(testerRun.getOutput().contains("85%"), "测试者输出应包含关键信息");

        logger.info("Swarm 团队协作 E2E 测试通过");
    }

    /**
     * 测试 Swarm 成员移除和重新添加
     * 
     * 场景：添加成员 -> 移除成员 -> 重新添加
     * 验证：成员管理操作正确，Swarm 状态一致
     */
    @Test
    @DisplayName("Swarm 成员管理 - 添加、移除、重新添加")
    void swarmMemberManagement_shouldWorkCorrectly() {
        String swarmId = "member-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        swarmManager.createSwarm(swarmId, "成员管理团队", "测试成员管理").block();

        // 添加成员
        swarmManager.addAgentToSwarm(swarmId, "agent-1", "DEVELOPER").block();
        swarmManager.addAgentToSwarm(swarmId, "agent-2", "TESTER").block();
        swarmManager.addAgentToSwarm(swarmId, "agent-3", "OPS").block();

        Swarm swarm = swarmManager.getSwarm(swarmId).block();
        assertEquals(3, swarm.getAgentCount(), "应有3个成员");

        // 移除成员
        Boolean removed = swarmManager.removeAgentFromSwarm(swarmId, "agent-2").block();
        assertTrue(removed, "移除成员应成功");

        swarm = swarmManager.getSwarm(swarmId).block();
        assertEquals(2, swarm.getAgentCount(), "移除后应有2个成员");
        assertFalse(swarm.hasAgent("agent-2"), "agent-2 应已被移除");
        assertTrue(swarm.hasAgent("agent-1"), "agent-1 应仍在团队中");
        assertTrue(swarm.hasAgent("agent-3"), "agent-3 应仍在团队中");

        // 重新添加成员
        Boolean reAdded = swarmManager.addAgentToSwarm(swarmId, "agent-2", "SENIOR_TESTER").block();
        assertTrue(reAdded, "重新添加成员应成功");

        swarm = swarmManager.getSwarm(swarmId).block();
        assertEquals(3, swarm.getAgentCount(), "重新添加后应有3个成员");
        assertEquals("SENIOR_TESTER", swarm.getAgentRole("agent-2"), "重新添加的角色应更新");

        logger.info("Swarm 成员管理 E2E 测试通过");
    }

    /**
     * 测试 Swarm 属性和元数据管理
     * 
     * 场景：为 Swarm 设置各种属性
     * 验证：属性读写正确
     */
    @Test
    @DisplayName("Swarm 属性管理 - 设置和读取属性")
    void swarmAttributeManagement_shouldWork() {
        String swarmId = "attr-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        Swarm swarm = swarmManager.createSwarm(swarmId, "属性管理团队", "测试属性管理").block();
        assertNotNull(swarm);

        // 设置属性
        swarm.setAttribute("projectName", "用户管理系统");
        swarm.setAttribute("sprint", "Sprint-3");
        swarm.setAttribute("priority", "HIGH");
        swarm.setAttribute("deadline", "2026-07-15");

        // 验证属性
        assertEquals("用户管理系统", swarm.getAttribute("projectName"), "项目名称应正确");
        assertEquals("Sprint-3", swarm.getAttribute("sprint"), "迭代版本应正确");
        assertEquals("HIGH", swarm.getAttribute("priority"), "优先级应正确");
        assertEquals("2026-07-15", swarm.getAttribute("deadline"), "截止日期应正确");

        // 设置 MetaAgent ID
        swarm.setMetaAgentId("meta-agent-001");
        assertEquals("meta-agent-001", swarm.getMetaAgentId(), "MetaAgent ID 应正确");
        assertTrue(swarm.hasMetaAgent(), "应有 MetaAgent");

        // 获取所有属性
        Map<String, Object> allAttrs = swarm.getAttributes();
        assertTrue(allAttrs.size() >= 5, "属性总数应至少5个");

        // 删除属性
        swarm.removeAttribute("deadline");
        assertNull(swarm.getAttribute("deadline"), "deadline 属性应已被删除");

        logger.info("Swarm 属性管理 E2E 测试通过");
    }

    // ==================== 共识投票端到端测试 ====================

    /**
     * 测试共识投票端到端流程：提案 -> 投票 -> 统计 -> 决策
     * 
     * 场景：团队发起提案，多个成员投票，统计结果，做出决策
     * 验证：投票流程完整，统计正确，决策结果符合预期
     */
    @Test
    @DisplayName("共识投票端到端 - 提案、投票、统计、决策")
    void consensusVotingEndToEnd_shouldCompleteSuccessfully() {
        // 阶段 1：创建提案
        String teamId = "team-consensus-" + System.currentTimeMillis();
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "采用微服务架构方案",
                "建议将系统从单体架构迁移到微服务架构，提高系统的可扩展性和可维护性",
                "首席架构师",
                teamId
        ).block();

        assertNotNull(proposal, "提案应创建成功");
        assertEquals("采用微服务架构方案", proposal.getTitle(), "提案标题应一致");
        assertEquals(ConsensusManager.ProposalStatus.PENDING, proposal.getStatus(), "提案初始状态应为 PENDING");
        assertEquals(teamId, proposal.getTeamId(), "团队 ID 应一致");

        // 阶段 2：开始投票
        Boolean votingStarted = consensusManager.startVoting(proposal.getProposalId()).block();
        assertTrue(votingStarted, "投票应成功开始");

        // 验证提案状态变为 VOTING
        ConsensusManager.Proposal votingProposal = consensusManager.getProposal(proposal.getProposalId()).block();
        assertEquals(ConsensusManager.ProposalStatus.VOTING, votingProposal.getStatus(), "投票后状态应为 VOTING");
        assertNotNull(votingProposal.getVotingStartedAt(), "投票开始时间不应为空");

        // 阶段 3：团队成员投票 - 模拟5人投票
        // 3票同意，1票反对，1票弃权
        consensusManager.vote(proposal.getProposalId(), "member-1", "ARCHITECT",
                ConsensusManager.VoteOption.AGREE, "微服务架构能提高系统可扩展性", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "member-2", "DEVELOPER",
                ConsensusManager.VoteOption.AGREE, "微服务便于团队并行开发", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "member-3", "OPS",
                ConsensusManager.VoteOption.AGREE, "微服务便于独立部署和运维", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "member-4", "MANAGER",
                ConsensusManager.VoteOption.DISAGREE, "迁移成本太高，当前阶段不建议", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "member-5", "TESTER",
                ConsensusManager.VoteOption.ABSTAIN, "没有足够信息做判断", 1.0).block();

        // 阶段 4：获取投票统计
        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        assertNotNull(stats, "投票统计不应为空");
        assertEquals(5, stats.getTotalVotes(), "总投票数应为5");
        assertEquals(3.0, stats.getAgreeWeight(), 0.01, "同意票权重应为3");
        assertEquals(1.0, stats.getDisagreeWeight(), 0.01, "反对票权重应为1");
        assertEquals(1.0, stats.getAbstainWeight(), 0.01, "弃权票权重应为1");

        // 阶段 5：结束投票并获取决策结果
        String result = consensusManager.endVoting(proposal.getProposalId()).block();
        assertNotNull(result, "决策结果不应为空");

        // 同意率 = 3/5 = 60% > 50% 阈值，应通过
        assertEquals("通过", result, "同意率超过50%，提案应通过");

        // 验证提案完成状态
        ConsensusManager.Proposal completedProposal = consensusManager.getProposal(proposal.getProposalId()).block();
        assertEquals(ConsensusManager.ProposalStatus.COMPLETED, completedProposal.getStatus(), "完成后状态应为 COMPLETED");
        assertNotNull(completedProposal.getVotingEndedAt(), "投票结束时间不应为空");

        logger.info("共识投票端到端测试通过: 结果={}", result);
    }

    /**
     * 测试共识投票被否决的场景
     * 
     * 场景：提案被多数成员反对
     * 验证：否决结果正确
     */
    @Test
    @DisplayName("共识投票否决 - 提案被多数反对")
    void consensusVotingRejected_shouldBeDenied() {
        String teamId = "team-reject-" + System.currentTimeMillis();
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "立即上线未测试功能",
                "建议立即上线未经充分测试的新功能",
                "急进开发者",
                teamId
        ).block();
        assertNotNull(proposal);

        consensusManager.startVoting(proposal.getProposalId()).block();

        // 1票同意，4票反对
        consensusManager.vote(proposal.getProposalId(), "voter-1", "DEVELOPER",
                ConsensusManager.VoteOption.AGREE, "功能已经完成，可以上线", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "voter-2", "TESTER",
                ConsensusManager.VoteOption.DISAGREE, "未经过充分测试，存在风险", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "voter-3", "OPS",
                ConsensusManager.VoteOption.DISAGREE, "未经测试的代码可能导致线上故障", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "voter-4", "MANAGER",
                ConsensusManager.VoteOption.DISAGREE, "质量标准未达标，不能上线", 1.0).block();

        consensusManager.vote(proposal.getProposalId(), "voter-5", "SECURITY",
                ConsensusManager.VoteOption.DISAGREE, "存在安全风险，需要安全审查", 1.0).block();

        String result = consensusManager.endVoting(proposal.getProposalId()).block();
        assertEquals("否决", result, "同意率仅20%，提案应被否决");

        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        assertEquals(5, stats.getTotalVotes(), "总投票数应为5");
        assertEquals(1.0, stats.getAgreeWeight(), 0.01, "同意票应为1");
        assertEquals(4.0, stats.getDisagreeWeight(), 0.01, "反对票应为4");

        logger.info("共识投票否决测试通过: 结果={}", result);
    }

    /**
     * 测试加权投票场景
     * 
     * 场景：不同角色的投票者具有不同权重
     * 验证：加权统计正确，决策结果符合权重逻辑
     */
    @Test
    @DisplayName("共识加权投票 - 不同权重投票")
    void consensusWeightedVoting_shouldCalculateCorrectly() {
        String teamId = "team-weighted-" + System.currentTimeMillis();
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "技术选型：使用 Rust 重写核心模块",
                "建议将核心计算模块用 Rust 重写以提高性能",
                "技术负责人",
                teamId
        ).block();
        assertNotNull(proposal);

        // 设置更高的同意阈值（70%）
        proposal.setAgreementThreshold(0.7);
        consensusManager.startVoting(proposal.getProposalId()).block();

        // 技术负责人权重 3.0，同意
        consensusManager.vote(proposal.getProposalId(), "tech-lead", "TECH_LEAD",
                ConsensusManager.VoteOption.AGREE, "Rust 性能优秀，适合核心模块", 3.0).block();

        // 高级开发者权重 2.0，同意
        consensusManager.vote(proposal.getProposalId(), "senior-dev", "SENIOR_DEV",
                ConsensusManager.VoteOption.AGREE, "Rust 生态系统日益成熟", 2.0).block();

        // 普通开发者权重 1.0，反对
        consensusManager.vote(proposal.getProposalId(), "junior-dev", "JUNIOR_DEV",
                ConsensusManager.VoteOption.DISAGREE, "团队对 Rust 不熟悉，学习成本高", 1.0).block();

        // 经理权重 2.0，反对
        consensusManager.vote(proposal.getProposalId(), "manager", "MANAGER",
                ConsensusManager.VoteOption.DISAGREE, "招聘 Rust 开发者困难", 2.0).block();

        // 结束投票
        String result = consensusManager.endVoting(proposal.getProposalId()).block();

        // 加权计算：同意权重 = 3.0 + 2.0 = 5.0，总权重 = 5.0 + 1.0 + 2.0 = 8.0
        // 同意率 = 5.0/8.0 = 62.5% < 70% 阈值，应否决
        assertEquals("否决", result, "加权同意率62.5% < 70%阈值，应否决");

        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        assertEquals(5.0, stats.getAgreeWeight(), 0.01, "加权同意票应为5.0");
        assertEquals(3.0, stats.getDisagreeWeight(), 0.01, "加权反对票应为3.0");

        logger.info("加权投票测试通过: 结果={}, 同意权重={}, 反对权重={}",
                result, stats.getAgreeWeight(), stats.getDisagreeWeight());
    }

    /**
     * 测试提案取消场景
     * 
     * 场景：创建提案后取消
     * 验证：提案状态正确变更为已取消
     */
    @Test
    @DisplayName("共识投票取消 - 提案取消流程")
    void consensusProposalCancellation_shouldWork() {
        String teamId = "team-cancel-" + System.currentTimeMillis();
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "过时的提案", "这个提案已经不需要了", "proposer", teamId).block();
        assertNotNull(proposal);

        // 取消提案
        Boolean cancelled = consensusManager.cancelProposal(proposal.getProposalId()).block();
        assertTrue(cancelled, "取消提案应成功");

        // 验证状态
        ConsensusManager.Proposal cancelledProposal = consensusManager.getProposal(proposal.getProposalId()).block();
        assertEquals(ConsensusManager.ProposalStatus.CANCELLED, cancelledProposal.getStatus(), "状态应为 CANCELLED");

        // 已取消的提案不能开始投票
        Boolean startResult = consensusManager.startVoting(proposal.getProposalId()).block();
        assertFalse(startResult, "已取消的提案不能开始投票");

        logger.info("提案取消 E2E 测试通过");
    }

    /**
     * 测试提案查询功能
     * 
     * 场景：创建多个提案，按团队查询
     * 验证：查询结果正确，过滤条件生效
     */
    @Test
    @DisplayName("提案查询 - 按团队查询和过滤")
    void proposalQuery_shouldFilterCorrectly() {
        String teamA = "team-A-" + System.currentTimeMillis();
        String teamB = "team-B-" + System.currentTimeMillis();

        // 团队 A 创建2个提案
        ConsensusManager.Proposal proposalA1 = consensusManager.createProposal(
                "A队提案1", "团队A的第一个提案", "proposer", teamA).block();
        ConsensusManager.Proposal proposalA2 = consensusManager.createProposal(
                "A队提案2", "团队A的第二个提案", "proposer", teamA).block();

        // 团队 B 创建1个提案
        ConsensusManager.Proposal proposalB1 = consensusManager.createProposal(
                "B队提案1", "团队B的第一个提案", "proposer", teamB).block();

        // 开始投票（让提案可见）
        consensusManager.startVoting(proposalA1.getProposalId()).block();

        // 查询团队A的提案
        List<ConsensusManager.Proposal> teamAProposals = consensusManager.getTeamProposals(teamA)
                .collectList().block();
        assertNotNull(teamAProposals, "团队A的提案列表不应为空");
        assertEquals(2, teamAProposals.size(), "团队A应有2个提案");

        // 查询团队B的提案
        List<ConsensusManager.Proposal> teamBProposals = consensusManager.getTeamProposals(teamB)
                .collectList().block();
        assertEquals(1, teamBProposals.size(), "团队B应有1个提案");

        // 查询待投票的提案
        List<ConsensusManager.Proposal> pendingProposals = consensusManager.getPendingProposals(teamA)
                .collectList().block();
        assertEquals(2, pendingProposals.size(), "团队A应有2个待投票提案");

        // 结束其中一个提案的投票
        consensusManager.vote(proposalA1.getProposalId(), "voter", "member",
                ConsensusManager.VoteOption.AGREE, "同意", 1.0).block();
        consensusManager.endVoting(proposalA1.getProposalId()).block();

        // 再次查询待投票提案
        List<ConsensusManager.Proposal> remainingPending = consensusManager.getPendingProposals(teamA)
                .collectList().block();
        assertEquals(1, remainingPending.size(), "团队A应有1个待投票提案");
        assertEquals(proposalA2.getProposalId(), remainingPending.get(0).getProposalId(), "剩余提案应为A2");

        logger.info("提案查询 E2E 测试通过");
    }

    // ==================== Swarm 生命周期管理测试 ====================

    /**
     * 测试 Swarm 完整生命周期：创建 -> 更新 -> 删除
     * 
     * 场景：创建 Swarm，更新，最后删除
     * 验证：生命周期各阶段状态正确
     */
    @Test
    @DisplayName("Swarm 生命周期 - 创建、更新、删除")
    void swarmLifecycle_shouldWorkCorrectly() {
        // 创建
        String swarmId = "lifecycle-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        Swarm swarm = swarmManager.createSwarm(swarmId, "生命周期团队", "测试生命周期").block();
        assertNotNull(swarm);

        // 验证存在
        Boolean exists = swarmManager.exists(swarmId).block();
        assertTrue(exists, "Swarm 应存在");

        // 添加成员
        swarmManager.addAgentToSwarm(swarmId, "lifecycle-agent", "MEMBER").block();

        // 更新 Swarm
        Swarm toUpdate = swarmManager.getSwarm(swarmId).block();
        toUpdate.setAttribute("updated", true);
        toUpdate.setAttribute("version", "2.0");
        Boolean updated = swarmManager.updateSwarm(toUpdate).block();
        assertTrue(updated, "Swarm 更新应成功");

        // 验证更新
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertEquals(true, updatedSwarm.getAttribute("updated"), "更新属性应生效");
        assertEquals("2.0", updatedSwarm.getAttribute("version"), "版本属性应生效");

        // 删除 Swarm
        Boolean removed = swarmManager.removeSwarm(swarmId).block();
        assertTrue(removed, "Swarm 删除应成功");

        // 验证已删除
        Boolean stillExists = swarmManager.exists(swarmId).block();
        assertFalse(stillExists, "删除后 Swarm 不应存在");

        // 尝试获取已删除的 Swarm
        Swarm deletedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNull(deletedSwarm, "删除后获取 Swarm 应为 null");

        logger.info("Swarm 生命周期 E2E 测试通过");
    }

    /**
     * 测试获取所有 Swarm 列表
     * 
     * 场景：创建多个 Swarm，获取列表
     * 验证：列表包含所有创建的 Swarm
     */
    @Test
    @DisplayName("Swarm 列表查询 - 获取所有 Swarm")
    void swarmListQuery_shouldReturnAllSwarms() {
        // 创建多个 Swarm
        String swarmId1 = "list-swarm-1-" + System.currentTimeMillis();
        String swarmId2 = "list-swarm-2-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId1);
        testSwarmIds.add(swarmId2);

        swarmManager.createSwarm(swarmId1, "列表团队1", "测试列表1").block();
        swarmManager.createSwarm(swarmId2, "列表团队2", "测试列表2").block();

        // 获取所有 Swarm（Map 形式）
        Map<String, Swarm> allSwarms = swarmManager.getAllSwarms().block();
        assertNotNull(allSwarms, "所有 Swarm 映射不应为空");
        assertTrue(allSwarms.size() >= 2, "应至少有2个 Swarm");

        // 获取所有 Swarm（列表形式）
        List<Swarm> swarmList = swarmManager.getAllSwarmsAsList().collectList().block();
        assertNotNull(swarmList, "Swarm 列表不应为空");
        assertTrue(swarmList.size() >= 2, "列表应至少包含2个 Swarm");

        // 验证列表中包含创建的 Swarm
        boolean found1 = swarmList.stream().anyMatch(s -> s.getSwarmId().equals(swarmId1));
        boolean found2 = swarmList.stream().anyMatch(s -> s.getSwarmId().equals(swarmId2));
        assertTrue(found1, "列表应包含团队1");
        assertTrue(found2, "列表应包含团队2");

        logger.info("Swarm 列表查询 E2E 测试通过");
    }

    /**
     * 测试 Swarm 群聊消息协作
     * 
     * 场景：多个成员在 Swarm 中发送消息，验证消息历史
     * 验证：消息发送和检索正确，清空聊天记录功能正常
     */
    @Test
    @DisplayName("Swarm 群聊消息 - 发送、检索、清空")
    void swarmChatMessages_shouldWorkEndToEnd() {
        String swarmId = "chat-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        Swarm swarm = swarmManager.createSwarm(swarmId, "聊天团队", "测试群聊").block();
        assertNotNull(swarm);

        // 发送消息
        String msg1Id = swarm.sendMessage("user-1", "张三", "大家好，开始今天的站会", "LEADER");
        String msg2Id = swarm.sendMessage("user-2", "李四", "昨天完成了用户模块开发", "DEVELOPER");
        String msg3Id = swarm.sendMessage("user-3", "王五", "测试发现2个bug，已提交", "TESTER");
        String msg4Id = swarm.sendMessage("user-1", "张三", "好的，今天继续推进", "LEADER");
        String msg5Id = swarm.sendMessage("user-2", "李四", "收到，今天完成订单模块", "DEVELOPER");

        assertNotNull(msg1Id, "消息1 ID 不应为空");
        assertNotNull(msg2Id, "消息2 ID 不应为空");
        assertNotNull(msg3Id, "消息3 ID 不应为空");
        assertNotNull(msg4Id, "消息4 ID 不应为空");
        assertNotNull(msg5Id, "消息5 ID 不应为空");

        // 验证消息数量
        assertEquals(5, swarm.getChatMessageCount(), "应有5条消息");

        // 获取聊天历史
        List<com.weiransoft.woagent.business.swarm.ChatMessage> history = swarm.getChatHistory();
        assertEquals(5, history.size(), "聊天历史应有5条消息");

        // 验证每条消息的完整性
        for (com.weiransoft.woagent.business.swarm.ChatMessage msg : history) {
            assertNotNull(msg.getMessageId(), "消息 ID 不应为空");
            assertNotNull(msg.getSenderId(), "发送者 ID 不应为空");
            assertNotNull(msg.getSenderName(), "发送者名称不应为空");
            assertNotNull(msg.getContent(), "消息内容不应为空");
            assertNotNull(msg.getTimestamp(), "时间戳不应为空");
            assertNotNull(msg.getAgentRole(), "角色不应为空");
        }

        // 清空聊天记录
        swarm.clearChatHistory();
        assertEquals(0, swarm.getChatMessageCount(), "清空后消息数量应为0");
        assertEquals(0, swarm.getChatHistory().size(), "清空后聊天历史应为空");

        // 清空后仍可发送消息
        String newMsgId = swarm.sendMessage("user-1", "张三", "新消息", "LEADER");
        assertNotNull(newMsgId, "清空后仍可发送消息");
        assertEquals(1, swarm.getChatMessageCount(), "清空后发送消息，数量应为1");

        logger.info("Swarm 群聊消息 E2E 测试通过");
    }

    /**
     * 测试 Swarm 中 TaskAgent 的管理
     * 
     * 场景：在 Swarm 中设置 MetaAgent，获取 TaskAgent 列表
     * 验证：MetaAgent 和 TaskAgent 管理正确
     */
    @Test
    @DisplayName("Swarm MetaAgent 和 TaskAgent 管理")
    void swarmMetaAgentAndTaskAgents_shouldWork() {
        String swarmId = "meta-swarm-" + System.currentTimeMillis();
        testSwarmIds.add(swarmId);

        Swarm swarm = swarmManager.createSwarm(swarmId, "Meta团队", "测试MetaAgent").block();
        assertNotNull(swarm);

        // 添加成员
        swarmManager.addAgentToSwarm(swarmId, "meta-agent", "META").block();
        swarmManager.addAgentToSwarm(swarmId, "worker-1", "WORKER").block();
        swarmManager.addAgentToSwarm(swarmId, "worker-2", "WORKER").block();
        swarmManager.addAgentToSwarm(swarmId, "worker-3", "WORKER").block();

        // 设置 MetaAgent
        swarm.setMetaAgentId("meta-agent");
        assertTrue(swarm.hasMetaAgent(), "应有 MetaAgent");
        assertEquals("meta-agent", swarm.getMetaAgentId(), "MetaAgent ID 应正确");

        // 获取 TaskAgent 列表（排除 MetaAgent）
        List<String> taskAgentIds = swarm.getTaskAgentIds();
        assertEquals(3, taskAgentIds.size(), "应有3个 TaskAgent");
        assertFalse(taskAgentIds.contains("meta-agent"), "TaskAgent 列表不应包含 MetaAgent");
        assertTrue(taskAgentIds.contains("worker-1"), "应包含 worker-1");
        assertTrue(taskAgentIds.contains("worker-2"), "应包含 worker-2");
        assertTrue(taskAgentIds.contains("worker-3"), "应包含 worker-3");

        // 获取 TaskAgent 及角色映射
        Map<String, String> taskAgents = swarm.getTaskAgents();
        assertEquals(3, taskAgents.size(), "TaskAgent 映射应有3个");
        assertFalse(taskAgents.containsKey("meta-agent"), "不应包含 MetaAgent");
        assertEquals("WORKER", taskAgents.get("worker-1"), "worker-1 角色应为 WORKER");

        logger.info("Swarm MetaAgent 和 TaskAgent 管理 E2E 测试通过");
    }
}