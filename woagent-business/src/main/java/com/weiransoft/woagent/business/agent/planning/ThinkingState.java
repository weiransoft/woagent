package com.weiransoft.woagent.business.agent.planning;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 思考状态显示器
 * 提供智能体思考过程的实时状态显示
 *
 * 核心功能：
 * 1. 思考阶段跟踪 - 跟踪智能体的思考阶段
 * 2. 状态消息展示 - 展示思考过程中的状态消息
 * 3. 进度显示 - 显示当前任务的执行进度
 * 4. 思考历史记录 - 记录思考过程便于回顾
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
@Component
public class ThinkingState {

    private static final Logger log = LoggerFactory.getLogger(ThinkingState.class);

    /**
     * 思考状态枚举
     */
    public enum State {
        /**
         * 空闲状态 - 智能体待命
         */
        IDLE("待命中", "智能体空闲，等待用户输入"),

        /**
         * 分析状态 - 分析用户输入
         */
        ANALYZING("分析中", "正在分析用户输入，理解任务需求"),

        /**
         * 规划状态 - 生成执行计划
         */
        PLANNING("规划中", "正在生成执行计划，分解任务步骤"),

        /**
         * 工具选择状态 - 选择合适的工具
         */
        SELECTING_TOOLS("选择工具", "正在评估并选择最合适的工具"),

        /**
         * 执行状态 - 执行任务
         */
        EXECUTING("执行中", "正在执行任务步骤"),

        /**
         * 协作状态 - 与团队协作
         */
        COLLABORATING("协作中", "正在与团队成员沟通协作"),

        /**
         * 完成状态 - 任务完成
         */
        COMPLETED("已完成", "任务执行完成，正在生成回复"),

        /**
         * 错误状态 - 发生错误
         */
        ERROR("错误", "执行过程中发生错误");

        private final String displayName;
        private final String description;

        State(String displayName, String description) {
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
     * 思考事件
     */
    public static class ThinkingEvent {
        private Instant timestamp;
        private State state;
        private String message;
        private String detail;
        private Map<String, Object> metadata;

        public ThinkingEvent() {
            this.timestamp = Instant.now();
            this.metadata = new HashMap<>();
        }

        public ThinkingEvent(State state, String message) {
            this();
            this.state = state;
            this.message = message;
        }

        public ThinkingEvent(State state, String message, String detail) {
            this(state, message);
            this.detail = detail;
        }

        // Getters and Setters
        public Instant getTimestamp() { return timestamp; }
        public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
        public State getState() { return state; }
        public void setState(State state) { this.state = state; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

        public String toDisplayString() {
            StringBuilder sb = new StringBuilder();
            sb.append("[").append(state.getDisplayName()).append("] ");
            sb.append(message);
            if (detail != null && !detail.isEmpty()) {
                sb.append(" - ").append(detail);
            }
            return sb.toString();
        }
    }

    /**
     * 思考会话
     */
    public static class ThinkingSession {
        private String sessionId;
        private String agentId;
        private String userInput;
        private State currentState;
        private List<ThinkingEvent> events;
        private Instant startTime;
        private Instant endTime;
        private int totalSteps;
        private AtomicInteger completedSteps;

        public ThinkingSession() {
            this.sessionId = UUID.randomUUID().toString();
            this.events = new ArrayList<>();
            this.completedSteps = new AtomicInteger(0);
            this.startTime = Instant.now();
        }

        // Getters and Setters
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        public String getAgentId() { return agentId; }
        public void setAgentId(String agentId) { this.agentId = agentId; }
        public String getUserInput() { return userInput; }
        public void setUserInput(String userInput) { this.userInput = userInput; }
        public State getCurrentState() { return currentState; }
        public void setCurrentState(State currentState) { this.currentState = currentState; }
        public List<ThinkingEvent> getEvents() { return events; }
        public void setEvents(List<ThinkingEvent> events) { this.events = events; }
        public Instant getStartTime() { return startTime; }
        public void setStartTime(Instant startTime) { this.startTime = startTime; }
        public Instant getEndTime() { return endTime; }
        public void setEndTime(Instant endTime) { this.endTime = endTime; }
        public int getTotalSteps() { return totalSteps; }
        public void setTotalSteps(int totalSteps) { this.totalSteps = totalSteps; }
        public int getCompletedSteps() { return completedSteps.get(); }
        public void incrementCompletedSteps() { this.completedSteps.incrementAndGet(); }

        /**
         * 获取执行进度百分比
         */
        public double getProgress() {
            if (totalSteps == 0) {
                return currentState == State.COMPLETED ? 100.0 : 0.0;
            }
            return (completedSteps.get() * 100.0) / totalSteps;
        }

        /**
         * 获取已用时间
         */
        public Duration getElapsedTime() {
            Instant end = endTime != null ? endTime : Instant.now();
            return Duration.between(startTime, end);
        }

        /**
         * 获取思考历史摘要
         */
        public String getHistorySummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("思考过程摘要:\n");

            for (ThinkingEvent event : events) {
                sb.append(String.format("[%s] %s: %s",
                    event.getTimestamp().toString().substring(11, 19), // 只显示时间部分
                    event.getState().getDisplayName(),
                    event.getMessage()));
                if (event.getDetail() != null) {
                    sb.append(" - ").append(event.getDetail());
                }
                sb.append("\n");
            }

            return sb.toString();
        }
    }

    /**
     * 当前会话持有器（使用ThreadLocal保证线程安全）
     */
    private final Map<String, ThinkingSession> sessions;

    /**
     * 全局会话ID
     */
    private static final String DEFAULT_SESSION_ID = "default";

    /**
     * 构造方法
     */
    public ThinkingState() {
        this.sessions = new ConcurrentHashMap<>();
    }

    /**
     * 开始新的思考会话
     *
     * @param agentId 智能体ID
     * @param userInput 用户输入
     * @return 思考会话
     */
    public ThinkingSession startSession(String agentId, String userInput) {
        ThinkingSession session = new ThinkingSession();
        session.setAgentId(agentId);
        session.setUserInput(userInput);
        session.setCurrentState(State.IDLE);

        sessions.put(session.getSessionId(), session);
        log.debug("开始思考会话: {}", session.getSessionId());

        // 记录初始状态
        recordEvent(session.getSessionId(), State.ANALYZING, "开始分析用户输入");

        return session;
    }

    /**
     * 获取当前会话
     *
     * @return 当前思考会话
     */
    public ThinkingSession getCurrentSession() {
        return sessions.get(DEFAULT_SESSION_ID);
    }

    /**
     * 获取指定会话
     *
     * @param sessionId 会话ID
     * @return 思考会话
     */
    public ThinkingSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    /**
     * 记录思考事件
     *
     * @param sessionId 会话ID
     * @param state 当前状态
     * @param message 状态消息
     */
    public void recordEvent(String sessionId, State state, String message) {
        ThinkingSession session = sessions.get(sessionId);
        if (session == null) {
            log.warn("思考会话不存在: {}", sessionId);
            return;
        }

        ThinkingEvent event = new ThinkingEvent(state, message);
        session.getEvents().add(event);
        session.setCurrentState(state);

        log.debug("记录思考事件: {} - [{}] {}",
            sessionId, state.getDisplayName(), message);
    }

    /**
     * 记录思考事件（带详情）
     *
     * @param sessionId 会话ID
     * @param state 当前状态
     * @param message 状态消息
     * @param detail 详细信息
     */
    public void recordEvent(String sessionId, State state, String message, String detail) {
        ThinkingSession session = sessions.get(sessionId);
        if (session == null) {
            log.warn("思考会话不存在: {}", sessionId);
            return;
        }

        ThinkingEvent event = new ThinkingEvent(state, message, detail);
        session.getEvents().add(event);
        session.setCurrentState(state);

        log.debug("记录思考事件: {} - [{}] {} - {}",
            sessionId, state.getDisplayName(), message, detail);
    }

    /**
     * 更新状态
     *
     * @param sessionId 会话ID
     * @param state 新状态
     */
    public void updateState(String sessionId, State state) {
        ThinkingSession session = sessions.get(sessionId);
        if (session != null) {
            session.setCurrentState(state);
        }
    }

    /**
     * 更新进度
     *
     * @param sessionId 会话ID
     * @param completedSteps 已完成步骤数
     * @param totalSteps 总步骤数
     */
    public void updateProgress(String sessionId, int completedSteps, int totalSteps) {
        ThinkingSession session = sessions.get(sessionId);
        if (session != null) {
            session.setTotalSteps(totalSteps);
            session.setCurrentState(State.EXECUTING);
            recordEvent(sessionId, State.EXECUTING,
                String.format("执行步骤 %d/%d", completedSteps, totalSteps),
                String.format("进度: %.1f%%", (completedSteps * 100.0) / totalSteps));
        }
    }

    /**
     * 增加已完成步骤
     *
     * @param sessionId 会话ID
     */
    public void incrementCompletedStep(String sessionId) {
        ThinkingSession session = sessions.get(sessionId);
        if (session != null) {
            session.incrementCompletedSteps();
            if (session.getTotalSteps() > 0) {
                double progress = (session.getCompletedSteps() * 100.0) / session.getTotalSteps();
                recordEvent(sessionId, State.EXECUTING,
                    String.format("完成步骤 %d/%d", session.getCompletedSteps(), session.getTotalSteps()),
                    String.format("进度: %.1f%%", progress));
            }
        }
    }

    /**
     * 标记会话完成
     *
     * @param sessionId 会话ID
     * @param success 是否成功完成
     */
    public void completeSession(String sessionId, boolean success) {
        ThinkingSession session = sessions.get(sessionId);
        if (session != null) {
            session.setEndTime(Instant.now());
            if (success) {
                session.setCurrentState(State.COMPLETED);
                recordEvent(sessionId, State.COMPLETED,
                    "任务执行完成",
                    String.format("总耗时: %dms", session.getElapsedTime().toMillis()));
            } else {
                session.setCurrentState(State.ERROR);
                recordEvent(sessionId, State.ERROR, "任务执行失败");
            }

            log.info("思考会话完成: {} - 耗时: {}ms",
                sessionId, session.getElapsedTime().toMillis());
        }
    }

    /**
     * 格式化显示思考状态
     *
     * @param sessionId 会话ID
     * @return 格式化的状态字符串
     */
    public String formatThinkingState(String sessionId) {
        ThinkingSession session = sessions.get(sessionId);
        if (session == null) {
            return "无活动的思考会话";
        }

        StringBuilder sb = new StringBuilder();
        State state = session.getCurrentState();

        // 状态标题
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        sb.append(String.format("  %s %s\n", getStateEmoji(state), state.getDisplayName()));
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");

        // 用户输入
        if (session.getUserInput() != null && !session.getUserInput().isEmpty()) {
            sb.append("📝 用户请求:\n");
            sb.append(String.format("   %s\n\n", truncate(session.getUserInput(), 50)));
        }

        // 进度信息
        if (session.getTotalSteps() > 0) {
            sb.append("📊 执行进度:\n");
            sb.append(String.format("   %d/%d 步骤完成\n", session.getCompletedSteps(), session.getTotalSteps()));

            // 进度条
            double progress = session.getProgress();
            int barLength = 20;
            int filled = (int) (progress / 100 * barLength);
            sb.append("   [");
            for (int i = 0; i < barLength; i++) {
                if (i < filled) {
                    sb.append("█");
                } else {
                    sb.append("░");
                }
            }
            sb.append("] ");
            sb.append(String.format("%.1f%%\n\n", progress));
        }

        // 当前活动
        if (!session.getEvents().isEmpty()) {
            ThinkingEvent lastEvent = session.getEvents().get(session.getEvents().size() - 1);
            sb.append("🔄 当前活动:\n");
            sb.append(String.format("   %s\n", lastEvent.toDisplayString()));
        }

        // 最近事件
        if (session.getEvents().size() > 1) {
            sb.append("\n📜 思考历史 (最近3项):\n");
            int start = Math.max(0, session.getEvents().size() - 3);
            for (int i = start; i < session.getEvents().size(); i++) {
                ThinkingEvent event = session.getEvents().get(i);
                sb.append(String.format("   %d. %s\n", i + 1, event.toDisplayString()));
            }
        }

        // 耗时
        Duration elapsed = session.getElapsedTime();
        sb.append(String.format("\n⏱️ 已用时间: %dms\n", elapsed.toMillis()));

        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        return sb.toString();
    }

    /**
     * 获取状态的emoji表示
     */
    private String getStateEmoji(State state) {
        switch (state) {
            case IDLE: return "💤";
            case ANALYZING: return "🔍";
            case PLANNING: return "📋";
            case SELECTING_TOOLS: return "🔧";
            case EXECUTING: return "⚙️";
            case COLLABORATING: return "👥";
            case COMPLETED: return "✅";
            case ERROR: return "❌";
            default: return "❓";
        }
    }

    /**
     * 截断字符串
     */
    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }

    /**
     * 清理过期会话
     *
     * @param maxAge 最大存活时间（毫秒）
     */
    public void cleanupExpiredSessions(long maxAge) {
        Instant cutoff = Instant.now().minus(Duration.ofMillis(maxAge));
        sessions.entrySet().removeIf(entry -> {
            ThinkingSession session = entry.getValue();
            return session.getEndTime() != null && session.getEndTime().isBefore(cutoff);
        });
    }
}