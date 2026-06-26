package com.weiransoft.woagent.business.boss;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.boss.event.BossCommunicationEvent;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import com.weiransoft.woagent.business.swarm.comm.AgentMessageRouter;
import com.weiransoft.woagent.core.event.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * BOSS 问题管理服务
 * 管理 Agent 向 BOSS 询问问题的流程
 *
 * 核心功能：
 * 1. 接收 Agent 询问请求
 * 2. 异步等待 BOSS 回答
 * 3. 通知 Agent 回答结果
 * 4. 管理问题生命周期
 *
 * @author Architect
 * @since 2026-04-03
 */
@Service
public class BossQuestionService {

    private static final Logger logger = LoggerFactory.getLogger(BossQuestionService.class);

    // 待回答问题（使用 Caffeine Cache）
    private final Cache<String, Question> pendingQuestions;

    // 回答结果（使用 Sinks 实现响应式等待）
    private final Map<String, Sinks.One<Answer>> answerSinks;

    @Autowired
    private EventBus eventBus;

    public BossQuestionService() {
        this.pendingQuestions = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(1))
            .recordStats()
            .build();
        this.answerSinks = new ConcurrentHashMap<>();
    }

    /**
     * 等待 BOSS 回答
     *
     * @param questionId 问题ID
     * @param timeout 超时时间
     * @return 回答结果
     */
    public Mono<Answer> waitForAnswer(String questionId, Duration timeout) {
        logger.info("Agent 询问问题: questionId={}, timeout={}", questionId, timeout);

        // 创建 Sink 用于异步等待
        Sinks.One<Answer> sink = Sinks.one();
        answerSinks.put(questionId, sink);

        // 记录待回答问题
        Question question = new Question();
        question.setQuestionId(questionId);
        question.setAskedTime(Instant.now());
        question.setStatus(QuestionStatus.PENDING);
        pendingQuestions.put(questionId, question);

        // 发布事件（通知前端/监控系统）
        publishQuestionEvent(questionId);

        return sink.asMono()
            .timeout(timeout)
            .doOnError(error -> {
                logger.warn("问题回答超时: questionId={}", questionId);
                answerSinks.remove(questionId);
                Question q = pendingQuestions.getIfPresent(questionId);
                if (q != null) {
                    q.setStatus(QuestionStatus.TIMEOUT);
                }
            });
    }

    /**
     * BOSS 提供回答
     *
     * @param questionId 问题ID
     * @param answer 回答
     */
    public void provideAnswer(String questionId, Answer answer) {
        Question question = pendingQuestions.getIfPresent(questionId);
        if (question == null) {
            logger.warn("问题不存在或已过期: questionId={}", questionId);
            return;
        }

        logger.info("BOSS 提供回答: questionId={}", questionId);

        // 更新问题状态
        question.setStatus(QuestionStatus.ANSWERED);
        question.setAnsweredTime(Instant.now());
        question.setAnswer(answer.getContent());

        // 设置回答时间戳
        answer.setQuestionId(questionId);
        answer.setTimestamp(Instant.now());

        // 通知等待的 Agent
        Sinks.One<Answer> sink = answerSinks.remove(questionId);
        if (sink != null) {
            sink.tryEmitValue(answer);
        }

        // 发布事件
        publishAnswerEvent(questionId);
    }

    /**
     * 获取待回答问题列表
     *
     * @return 待回答问题列表
     */
    public List<Question> getPendingQuestions() {
        return pendingQuestions.asMap().values().stream()
            .filter(q -> q.getStatus() == QuestionStatus.PENDING)
            .sorted(Comparator.comparing(Question::getAskedTime))
            .collect(Collectors.toList());
    }

    /**
     * 获取所有问题（包括已回答）
     *
     * @return 所有问题列表
     */
    public List<Question> getAllQuestions() {
        return pendingQuestions.asMap().values().stream()
            .sorted(Comparator.comparing(Question::getAskedTime).reversed())
            .collect(Collectors.toList());
    }

    /**
     * 获取问题详情
     *
     * @param questionId 问题ID
     * @return 问题
     */
    public Question getQuestion(String questionId) {
        return pendingQuestions.getIfPresent(questionId);
    }

    /**
     * 取消问题
     *
     * @param questionId 问题ID
     */
    public void cancelQuestion(String questionId) {
        Question question = pendingQuestions.getIfPresent(questionId);
        if (question != null) {
            question.setStatus(QuestionStatus.CANCELLED);

            Sinks.One<Answer> sink = answerSinks.remove(questionId);
            if (sink != null) {
                Answer answer = new Answer();
                answer.setQuestionId(questionId);
                answer.setContent("问题已取消");
                answer.setTimestamp(Instant.now());
                sink.tryEmitValue(answer);
            }
        }
    }

    /**
     * 获取统计信息
     *
     * @return 统计信息
     */
    public QuestionStats getStats() {
        Map<String, Question> allQuestions = pendingQuestions.asMap();

        long pending = allQuestions.values().stream()
            .filter(q -> q.getStatus() == QuestionStatus.PENDING)
            .count();

        long answered = allQuestions.values().stream()
            .filter(q -> q.getStatus() == QuestionStatus.ANSWERED)
            .count();

        long timeout = allQuestions.values().stream()
            .filter(q -> q.getStatus() == QuestionStatus.TIMEOUT)
            .count();

        // 计算平均响应时间
        double avgResponseTime = allQuestions.values().stream()
            .filter(q -> q.getAnsweredTime() != null)
            .mapToLong(q -> Duration.between(q.getAskedTime(), q.getAnsweredTime()).toSeconds())
            .average()
            .orElse(0.0);

        QuestionStats stats = new QuestionStats();
        stats.setPendingCount(pending);
        stats.setAnsweredCount(answered);
        stats.setTimeoutCount(timeout);
        stats.setTotalCount(allQuestions.size());
        stats.setAvgResponseTimeSeconds(avgResponseTime);

        return stats;
    }

    /**
     * 获取响应时间分布
     *
     * @return 响应时间分布
     */
    public Map<String, Long> getResponseTimeDistribution() {
        Map<String, Question> allQuestions = pendingQuestions.asMap();

        long under1Min = allQuestions.values().stream()
            .filter(q -> q.getAnsweredTime() != null)
            .filter(q -> Duration.between(q.getAskedTime(), q.getAnsweredTime()).toSeconds() < 60)
            .count();

        long under5Min = allQuestions.values().stream()
            .filter(q -> q.getAnsweredTime() != null)
            .filter(q -> {
                long seconds = Duration.between(q.getAskedTime(), q.getAnsweredTime()).toSeconds();
                return seconds >= 60 && seconds < 300;
            })
            .count();

        long over5Min = allQuestions.values().stream()
            .filter(q -> q.getAnsweredTime() != null)
            .filter(q -> Duration.between(q.getAskedTime(), q.getAnsweredTime()).toSeconds() >= 300)
            .count();

        return Map.of(
            "under1Min", under1Min,
            "1to5Min", under5Min,
            "over5Min", over5Min
        );
    }

    /**
     * 发布问题事件
     */
    private void publishQuestionEvent(String questionId) {
        try {
            Map<String, Object> eventData = Map.of(
                "type", "QUESTION_ASKED",
                "questionId", questionId,
                "timestamp", Instant.now().toString()
            );
            BossCommunicationEvent event = new BossCommunicationEvent(
                "QUESTION_ASKED",
                "BossQuestionService",
                eventData
            );
            eventBus.publish(event);
        } catch (Exception e) {
            logger.warn("发布问题事件失败: {}", e.getMessage());
        }
    }

    /**
     * 发布回答事件
     */
    private void publishAnswerEvent(String questionId) {
        try {
            Map<String, Object> eventData = Map.of(
                "type", "QUESTION_ANSWERED",
                "questionId", questionId,
                "timestamp", Instant.now().toString()
            );
            BossCommunicationEvent event = new BossCommunicationEvent(
                "QUESTION_ANSWERED",
                "BossQuestionService",
                eventData
            );
            eventBus.publish(event);
        } catch (Exception e) {
            logger.warn("发布回答事件失败: {}", e.getMessage());
        }
    }

    // ==================== 数据模型 ====================

    /**
     * 问题
     */
    public static class Question {
        private String questionId;
        private String agentId;
        private String taskId;
        private String questionText;
        private List<String> options;
        private String context;
        private AgentMessage.MessagePriority urgency;
        private Instant askedTime;
        private Instant answeredTime;
        private QuestionStatus status;
        private String answer;

        // Getters and Setters
        public String getQuestionId() {
            return questionId;
        }

        public void setQuestionId(String questionId) {
            this.questionId = questionId;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public String getQuestionText() {
            return questionText;
        }

        public void setQuestionText(String questionText) {
            this.questionText = questionText;
        }

        public List<String> getOptions() {
            return options;
        }

        public void setOptions(List<String> options) {
            this.options = options;
        }

        public String getContext() {
            return context;
        }

        public void setContext(String context) {
            this.context = context;
        }

        public AgentMessage.MessagePriority getUrgency() {
            return urgency;
        }

        public void setUrgency(AgentMessage.MessagePriority urgency) {
            this.urgency = urgency;
        }

        public Instant getAskedTime() {
            return askedTime;
        }

        public void setAskedTime(Instant askedTime) {
            this.askedTime = askedTime;
        }

        public Instant getAnsweredTime() {
            return answeredTime;
        }

        public void setAnsweredTime(Instant answeredTime) {
            this.answeredTime = answeredTime;
        }

        public QuestionStatus getStatus() {
            return status;
        }

        public void setStatus(QuestionStatus status) {
            this.status = status;
        }

        public String getAnswer() {
            return answer;
        }

        public void setAnswer(String answer) {
            this.answer = answer;
        }
    }

    /**
     * 回答
     */
    public static class Answer {
        private String questionId;
        private String content;
        private String selectedOption;
        private String reasoning;
        private Instant timestamp;

        // Getters and Setters
        public String getQuestionId() {
            return questionId;
        }

        public void setQuestionId(String questionId) {
            this.questionId = questionId;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getSelectedOption() {
            return selectedOption;
        }

        public void setSelectedOption(String selectedOption) {
            this.selectedOption = selectedOption;
        }

        public String getReasoning() {
            return reasoning;
        }

        public void setReasoning(String reasoning) {
            this.reasoning = reasoning;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }
    }

    /**
     * 问题状态枚举
     */
    public enum QuestionStatus {
        PENDING("待回答"),
        ANSWERED("已回答"),
        TIMEOUT("超时"),
        CANCELLED("已取消");

        private final String description;

        QuestionStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 问题统计
     */
    public static class QuestionStats {
        private long pendingCount;
        private long answeredCount;
        private long timeoutCount;
        private long totalCount;
        private double avgResponseTimeSeconds;

        // Getters and Setters
        public long getPendingCount() {
            return pendingCount;
        }

        public void setPendingCount(long pendingCount) {
            this.pendingCount = pendingCount;
        }

        public long getAnsweredCount() {
            return answeredCount;
        }

        public void setAnsweredCount(long answeredCount) {
            this.answeredCount = answeredCount;
        }

        public long getTimeoutCount() {
            return timeoutCount;
        }

        public void setTimeoutCount(long timeoutCount) {
            this.timeoutCount = timeoutCount;
        }

        public long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(long totalCount) {
            this.totalCount = totalCount;
        }

        public double getAvgResponseTimeSeconds() {
            return avgResponseTimeSeconds;
        }

        public void setAvgResponseTimeSeconds(double avgResponseTimeSeconds) {
            this.avgResponseTimeSeconds = avgResponseTimeSeconds;
        }
    }
}
