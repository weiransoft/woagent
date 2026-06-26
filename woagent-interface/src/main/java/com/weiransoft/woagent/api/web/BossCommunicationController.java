package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.boss.BossApprovalService;
import com.weiransoft.woagent.business.boss.BossQuestionService;
import com.weiransoft.woagent.business.boss.BossFeedbackService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

/**
 * BOSS 通信控制器
 * 提供 BOSS 与 Agent 通信的 REST API
 *
 * @author Architect
 * @since 2026-04-03
 */
@RestController
@RequestMapping("/api/boss/communication")
@CrossOrigin(origins = "*")
public class BossCommunicationController {

    @Autowired
    private BossApprovalService approvalService;

    @Autowired
    private BossQuestionService questionService;

    @Autowired
    private BossFeedbackService feedbackService;

    // ==================== 批准相关 API ====================

    /**
     * 获取待批准列表
     */
    @GetMapping("/approvals/pending")
    public Mono<ResponseEntity<List<BossApprovalService.ApprovalRequest>>> getPendingApprovals() {
        return Mono.fromCallable(() -> approvalService.getPendingApprovals())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取所有批准请求
     */
    @GetMapping("/approvals")
    public Mono<ResponseEntity<List<BossApprovalService.ApprovalRequest>>> getAllApprovals() {
        return Mono.fromCallable(() -> approvalService.getAllApprovals())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取批准请求详情
     */
    @GetMapping("/approvals/{requestId}")
    public Mono<ResponseEntity<BossApprovalService.ApprovalRequest>> getApprovalRequest(
        @PathVariable String requestId
    ) {
        return Mono.fromCallable(() -> approvalService.getApprovalRequest(requestId))
                .subscribeOn(Schedulers.boundedElastic())
                .map(request -> request != null 
                    ? ResponseEntity.ok(request) 
                    : ResponseEntity.notFound().build());
    }

    /**
     * 批准/拒绝请求
     */
    @PostMapping("/approvals/{requestId}")
    public Mono<ResponseEntity<Map<String, Object>>> provideApproval(
        @PathVariable String requestId,
        @RequestBody ApprovalDecision decision
    ) {
        return Mono.fromRunnable(() -> approvalService.provideApproval(
                requestId,
                decision.isApproved(),
                decision.getReason(),
                decision.getFeedback()
            ))
            .subscribeOn(Schedulers.boundedElastic())
            .then(Mono.just(ResponseEntity.ok(Map.of(
                "success", true,
                "message", decision.isApproved() ? "已批准" : "已拒绝"
            ))));
    }

    /**
     * 取消批准请求
     */
    @DeleteMapping("/approvals/{requestId}")
    public Mono<ResponseEntity<Map<String, Object>>> cancelApproval(@PathVariable String requestId) {
        return Mono.fromRunnable(() -> approvalService.cancelApproval(requestId))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "已取消"
                ))));
    }

    /**
     * 获取批准统计
     */
    @GetMapping("/approvals/stats")
    public Mono<ResponseEntity<BossApprovalService.ApprovalStats>> getApprovalStats() {
        return Mono.fromCallable(() -> approvalService.getStats())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    // ==================== 问题相关 API ====================

    /**
     * 获取待回答问题列表
     */
    @GetMapping("/questions/pending")
    public Mono<ResponseEntity<List<BossQuestionService.Question>>> getPendingQuestions() {
        return Mono.fromCallable(() -> questionService.getPendingQuestions())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取所有问题
     */
    @GetMapping("/questions")
    public Mono<ResponseEntity<List<BossQuestionService.Question>>> getAllQuestions() {
        return Mono.fromCallable(() -> questionService.getAllQuestions())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取问题详情
     */
    @GetMapping("/questions/{questionId}")
    public Mono<ResponseEntity<BossQuestionService.Question>> getQuestion(@PathVariable String questionId) {
        return Mono.fromCallable(() -> questionService.getQuestion(questionId))
                .subscribeOn(Schedulers.boundedElastic())
                .map(question -> question != null
                    ? ResponseEntity.ok(question)
                    : ResponseEntity.notFound().build());
    }

    /**
     * 回答问题
     */
    @PostMapping("/questions/{questionId}/answer")
    public Mono<ResponseEntity<Map<String, Object>>> answerQuestion(
        @PathVariable String questionId,
        @RequestBody BossQuestionService.Answer answer
    ) {
        return Mono.fromRunnable(() -> questionService.provideAnswer(questionId, answer))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "已回答"
                ))));
    }

    /**
     * 取消问题
     */
    @DeleteMapping("/questions/{questionId}")
    public Mono<ResponseEntity<Map<String, Object>>> cancelQuestion(@PathVariable String questionId) {
        return Mono.fromRunnable(() -> questionService.cancelQuestion(questionId))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "已取消"
                ))));
    }

    /**
     * 获取问题统计
     */
    @GetMapping("/questions/stats")
    public Mono<ResponseEntity<BossQuestionService.QuestionStats>> getQuestionStats() {
        return Mono.fromCallable(() -> questionService.getStats())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取响应时间分布
     */
    @GetMapping("/questions/response-time-distribution")
    public Mono<ResponseEntity<Map<String, Long>>> getQuestionResponseTimeDistribution() {
        return Mono.fromCallable(() -> questionService.getResponseTimeDistribution())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    // ==================== 反馈相关 API ====================

    /**
     * 获取反馈历史
     */
    @GetMapping("/feedback/history")
    public Mono<ResponseEntity<List<BossFeedbackService.Feedback>>> getFeedbackHistory(
        @RequestParam(required = false) String agentId,
        @RequestParam(required = false) String taskId,
        @RequestParam(required = false) String reportType
    ) {
        return Mono.fromCallable(() -> 
            feedbackService.queryFeedback(agentId, taskId, reportType)
        )
        .subscribeOn(Schedulers.boundedElastic())
        .map(ResponseEntity::ok);
    }

    /**
     * 获取未读反馈
     */
    @GetMapping("/feedback/unread")
    public Mono<ResponseEntity<List<BossFeedbackService.Feedback>>> getUnreadFeedback() {
        return Mono.fromCallable(() -> feedbackService.getUnreadFeedback())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取未读反馈数量
     */
    @GetMapping("/feedback/unread/count")
    public Mono<ResponseEntity<Map<String, Integer>>> getUnreadCount() {
        return Mono.fromCallable(() -> Map.of("count", feedbackService.getUnreadCount()))
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    /**
     * 获取反馈详情
     */
    @GetMapping("/feedback/{feedbackId}")
    public Mono<ResponseEntity<BossFeedbackService.Feedback>> getFeedback(@PathVariable String feedbackId) {
        return Mono.fromCallable(() -> feedbackService.getFeedback(feedbackId))
                .subscribeOn(Schedulers.boundedElastic())
                .map(feedback -> feedback != null
                    ? ResponseEntity.ok(feedback)
                    : ResponseEntity.notFound().build());
    }

    /**
     * 标记反馈为已读
     */
    @PostMapping("/feedback/{feedbackId}/acknowledge")
    public Mono<ResponseEntity<Map<String, Object>>> acknowledgeFeedback(@PathVariable String feedbackId) {
        return Mono.fromRunnable(() -> feedbackService.acknowledgeFeedback(feedbackId))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "已标记为已读"
                ))));
    }

    /**
     * 批量标记为已读
     */
    @PostMapping("/feedback/acknowledge-batch")
    public Mono<ResponseEntity<Map<String, Object>>> acknowledgeFeedbackBatch(
        @RequestBody List<String> feedbackIds
    ) {
        return Mono.fromRunnable(() -> feedbackService.acknowledgeFeedbackBatch(feedbackIds))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "已批量标记为已读",
                    "count", feedbackIds.size()
                ))));
    }

    /**
     * 获取反馈统计
     */
    @GetMapping("/feedback/stats")
    public Mono<ResponseEntity<BossFeedbackService.FeedbackStats>> getFeedbackStats() {
        return Mono.fromCallable(() -> feedbackService.getStats())
                .subscribeOn(Schedulers.boundedElastic())
                .map(ResponseEntity::ok);
    }

    // ==================== 综合统计 API ====================

    /**
     * 获取通信状态概览
     */
    @GetMapping("/status")
    public Mono<ResponseEntity<CommunicationStatus>> getStatus() {
        return Mono.fromCallable(() -> CommunicationStatus.builder()
            .pendingApprovals(approvalService.getPendingApprovals().size())
            .pendingQuestions(questionService.getPendingQuestions().size())
            .unreadFeedback(feedbackService.getUnreadCount())
            .build())
        .subscribeOn(Schedulers.boundedElastic())
        .map(ResponseEntity::ok);
    }

    // ==================== 数据模型 ====================

    /**
     * 批准决策
     */
    public static class ApprovalDecision {
        private boolean approved;
        private String reason;
        private String feedback;

        public boolean isApproved() {
            return approved;
        }

        public void setApproved(boolean approved) {
            this.approved = approved;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }
    }

    /**
     * 通信状态
     */
    public static class CommunicationStatus {
        private int pendingApprovals;
        private int pendingQuestions;
        private int unreadFeedback;

        public static Builder builder() {
            return new Builder();
        }

        public static class Builder {
            private final CommunicationStatus status = new CommunicationStatus();

            public Builder pendingApprovals(int count) {
                status.pendingApprovals = count;
                return this;
            }

            public Builder pendingQuestions(int count) {
                status.pendingQuestions = count;
                return this;
            }

            public Builder unreadFeedback(int count) {
                status.unreadFeedback = count;
                return this;
            }

            public CommunicationStatus build() {
                return status;
            }
        }

        public int getPendingApprovals() {
            return pendingApprovals;
        }

        public void setPendingApprovals(int pendingApprovals) {
            this.pendingApprovals = pendingApprovals;
        }

        public int getPendingQuestions() {
            return pendingQuestions;
        }

        public void setPendingQuestions(int pendingQuestions) {
            this.pendingQuestions = pendingQuestions;
        }

        public int getUnreadFeedback() {
            return unreadFeedback;
        }

        public void setUnreadFeedback(int unreadFeedback) {
            this.unreadFeedback = unreadFeedback;
        }
    }
}
