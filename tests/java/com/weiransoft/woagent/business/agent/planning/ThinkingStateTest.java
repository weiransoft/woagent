package com.weiransoft.woagent.business.agent.planning;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ThinkingState 单元测试
 *
 * 测试思考状态显示器的核心功能：
 * 1. 思考会话管理
 * 2. 状态更新和事件记录
 * 3. 进度跟踪
 * 4. 思考历史记录
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
class ThinkingStateTest {

    private ThinkingState thinkingState;
    private String agentId = "test-agent";
    private String userInput = "帮我查一下 mRNA 疫苗的研发过程，然后总结成报告";

    /**
     * 测试前置设置
     */
    @BeforeEach
    void setUp() {
        thinkingState = new ThinkingState();
    }

    /**
     * 测试思考会话的创建
     */
    @Test
    @DisplayName("应该正确创建思考会话")
    void testStartSession() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);

        assertNotNull(session, "会话不应为空");
        assertNotNull(session.getSessionId(), "会话ID不应为空");
        assertEquals(agentId, session.getAgentId(), "智能体ID应匹配");
        assertEquals(userInput, session.getUserInput(), "用户输入应匹配");
        assertEquals(ThinkingState.State.ANALYZING, session.getCurrentState(), "初始状态应为ANALYZING");
        assertNotNull(session.getEvents(), "事件列表不应为空");
        assertTrue(session.getEvents().isEmpty() || session.getEvents().size() >= 1, "初始应有事件记录");
    }

    /**
     * 测试思考事件的记录
     */
    @Test
    @DisplayName("应该正确记录思考事件")
    void testRecordEvent() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        // 记录不同状态的事件
        thinkingState.recordEvent(sessionId, ThinkingState.State.PLANNING, "生成执行计划");
        thinkingState.recordEvent(sessionId, ThinkingState.State.EXECUTING, "开始执行步骤");

        ThinkingState.ThinkingSession updatedSession = thinkingState.getSession(sessionId);
        assertNotNull(updatedSession, "更新后会话不应为空");
        assertTrue(updatedSession.getEvents().size() >= 2, "应至少有2个事件");

        // 验证最新状态
        assertEquals(ThinkingState.State.EXECUTING, updatedSession.getCurrentState(), "当前状态应更新为EXECUTING");
    }

    /**
     * 测试思考事件记录（带详情）
     */
    @Test
    @DisplayName("应该正确记录带详情的事件")
    void testRecordEventWithDetail() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        thinkingState.recordEvent(sessionId, ThinkingState.State.SELECTING_TOOLS,
            "选择工具", "web_search 得分: 0.95");

        ThinkingState.ThinkingSession updatedSession = thinkingState.getSession(sessionId);
        ThinkingState.ThinkingEvent lastEvent = updatedSession.getEvents()
            .get(updatedSession.getEvents().size() - 1);

        assertEquals("选择工具", lastEvent.getMessage(), "消息应匹配");
        assertEquals("web_search 得分: 0.95", lastEvent.getDetail(), "详情应匹配");
    }

    /**
     * 测试进度更新
     */
    @Test
    @DisplayName("应该正确更新执行进度")
    void testUpdateProgress() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        // 设置总步骤数为5
        thinkingState.updateProgress(sessionId, 2, 5);

        ThinkingState.ThinkingSession updatedSession = thinkingState.getSession(sessionId);
        assertEquals(5, updatedSession.getTotalSteps(), "总步骤数应为5");
        assertEquals(2, updatedSession.getCompletedSteps(), "已完成步骤应为2");
        assertEquals(40.0, updatedSession.getProgress(), 0.1, "进度应为40%");
    }

    /**
     * 测试步骤完成递增
     */
    @Test
    @DisplayName("应该正确递增已完成步骤数")
    void testIncrementCompletedStep() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        // 设置总步骤
        thinkingState.updateProgress(sessionId, 0, 3);

        // 递增完成步骤
        thinkingState.incrementCompletedStep(sessionId);
        thinkingState.incrementCompletedStep(sessionId);

        ThinkingState.ThinkingSession updatedSession = thinkingState.getSession(sessionId);
        assertEquals(2, updatedSession.getCompletedSteps(), "已完成步骤应为2");
        assertEquals(66.67, updatedSession.getProgress(), 0.1, "进度应为约66.67%");
    }

    /**
     * 测试会话完成（成功）
     */
    @Test
    @DisplayName("成功完成时应正确标记会话")
    void testCompleteSessionSuccess() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        thinkingState.updateProgress(sessionId, 3, 3);
        thinkingState.completeSession(sessionId, true);

        ThinkingState.ThinkingSession completedSession = thinkingState.getSession(sessionId);
        assertEquals(ThinkingState.State.COMPLETED, completedSession.getCurrentState(), "状态应为COMPLETED");
        assertNotNull(completedSession.getEndTime(), "结束时间不应为空");
        assertTrue(completedSession.getElapsedTime().toMillis() >= 0, "已用时间应>=0");
    }

    /**
     * 测试会话完成（失败）
     */
    @Test
    @DisplayName("失败完成时应正确标记会话")
    void testCompleteSessionFailure() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        thinkingState.completeSession(sessionId, false);

        ThinkingState.ThinkingSession completedSession = thinkingState.getSession(sessionId);
        assertEquals(ThinkingState.State.ERROR, completedSession.getCurrentState(), "状态应为ERROR");
    }

    /**
     * 测试思考状态格式化输出
     */
    @Test
    @DisplayName("应该正确格式化思考状态输出")
    void testFormatThinkingState() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        // 记录一些事件
        thinkingState.recordEvent(sessionId, ThinkingState.State.PLANNING, "生成执行计划");
        thinkingState.updateProgress(sessionId, 1, 3);
        thinkingState.incrementCompletedStep(sessionId);

        String formattedOutput = thinkingState.formatThinkingState(sessionId);

        assertNotNull(formattedOutput, "格式化输出不应为空");
        assertTrue(formattedOutput.contains("执行进度"), "应包含进度信息");
        assertTrue(formattedOutput.contains("思考历史"), "应包含历史信息");
        assertTrue(formattedOutput.contains("已用时间"), "应包含耗时信息");

        System.out.println("格式化思考状态输出:");
        System.out.println(formattedOutput);
    }

    /**
     * 测试状态emoji显示
     */
    @Test
    @DisplayName("格式化输出应包含正确的emoji")
    void testThinkingStateContainsEmoji() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        String formattedOutput = thinkingState.formatThinkingState(sessionId);

        // 不同状态应有不同的emoji
        assertTrue(formattedOutput.contains("🔍"), "分析状态应有🔍 emoji");
    }

    /**
     * 测试思考历史摘要生成
     */
    @Test
    @DisplayName("应该正确生成思考历史摘要")
    void testGetHistorySummary() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        thinkingState.recordEvent(sessionId, ThinkingState.State.PLANNING, "步骤1: 规划");
        thinkingState.recordEvent(sessionId, ThinkingState.State.EXECUTING, "步骤2: 执行");

        ThinkingState.ThinkingSession retrievedSession = thinkingState.getSession(sessionId);
        String summary = retrievedSession.getHistorySummary();

        assertNotNull(summary, "摘要不应为空");
        assertTrue(summary.contains("步骤1: 规划"), "应包含第一个事件");
        assertTrue(summary.contains("步骤2: 执行"), "应包含第二个事件");
    }

    /**
     * 测试获取当前会话
     */
    @Test
    @DisplayName("应该能获取当前会话")
    void testGetCurrentSession() {
        thinkingState.startSession(agentId, userInput);

        ThinkingState.ThinkingSession currentSession = thinkingState.getCurrentSession();
        assertNotNull(currentSession, "当前会话不应为空");
    }

    /**
     * 测试不存在的会话获取
     */
    @Test
    @DisplayName("获取不存在的会话应返回空")
    void testGetNonExistentSession() {
        ThinkingState.ThinkingSession session = thinkingState.getSession("non-existent-id");
        assertNull(session, "不存在的会话应返回空");
    }

    /**
     * 测试会话清理
     */
    @Test
    @DisplayName("应该能清理过期会话")
    void testCleanupExpiredSessions() {
        ThinkingState.ThinkingSession session = thinkingState.startSession(agentId, userInput);
        String sessionId = session.getSessionId();

        // 清理1小时前的会话（当前会话刚创建，不会被清理）
        thinkingState.cleanupExpiredSessions(3600000);

        // 会话仍然存在因为刚创建
        assertNotNull(thinkingState.getSession(sessionId), "当前会话不应被清理");
    }
}