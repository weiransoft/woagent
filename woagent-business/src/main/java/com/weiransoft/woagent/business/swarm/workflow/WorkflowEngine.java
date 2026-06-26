package com.weiransoft.woagent.business.swarm.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流引擎
 * 管理工作流的创建、执行和状态
 * 
 * 根据智能代理集群模块 PRD，WorkflowEngine 负责：
 * - 创建和管理工作流
 * - 执行阶段转换
 * - 管理交付物
 * - 支持审批流程
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证工作流映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component("swarmWorkflowEngine")
public class WorkflowEngine {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowEngine.class);

    /**
     * 工作流存储
     */
    private final Map<String, Workflow> workflows;

    /**
     * 阶段存储
     */
    private final Map<String, WorkflowPhase> phases;

    /**
     * 交付物存储
     */
    private final Map<String, Deliverable> deliverables;

    /**
     * 阶段转换历史
     */
    private final List<PhaseTransition> transitions;

    /**
     * 构造方法
     */
    public WorkflowEngine() {
        this.workflows = new ConcurrentHashMap<>();
        this.phases = new ConcurrentHashMap<>();
        this.deliverables = new ConcurrentHashMap<>();
        this.transitions = new ArrayList<>();
    }

    /**
     * 创建工作流
     * 
     * @param name 工作流名称
     * @param description 工作流描述
     * @param phaseDefinitions 阶段定义列表
     * @return 工作流 Mono
     */
    public Mono<Workflow> createWorkflow(String name, String description, 
                                          List<PhaseDefinition> phaseDefinitions) {
        return Mono.fromCallable(() -> {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("工作流名称不能为空");
            }

            Workflow workflow = new Workflow(name, description);

            // 添加阶段
            int order = 0;
            for (PhaseDefinition def : phaseDefinitions) {
                WorkflowPhase phase = new WorkflowPhase(
                        workflow.getWorkflowId(),
                        def.getName(),
                        def.getDescription(),
                        order++
                );

                // 设置依赖
                for (String depId : def.getDependencies()) {
                    phase.addDependency(depId);
                }

                // 设置是否需要审批
                if (def.isRequiresApproval()) {
                    phase.requireApproval();
                }

                // 分配智能体
                for (String agentId : def.getAssignedAgents()) {
                    phase.assignAgent(agentId);
                }

                workflow.addPhase(phase);
                phases.put(phase.getPhaseId(), phase);
            }

            workflows.put(workflow.getWorkflowId(), workflow);

            logger.info("创建工作流: {} ({} 个阶段)", name, phaseDefinitions.size());
            return workflow;
        });
    }

    /**
     * 启动工作流
     * 
     * @param workflowId 工作流 ID
     * @return 阶段转换 Mono
     */
    public Mono<PhaseTransition> startWorkflow(String workflowId) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                throw new IllegalArgumentException("工作流不存在: " + workflowId);
            }

            if (!workflow.start()) {
                throw new IllegalStateException("无法启动工作流: " + workflowId);
            }

            WorkflowPhase currentPhase = workflow.getCurrentPhase();
            PhaseTransition transition = PhaseTransition.started(
                    workflowId,
                    null,
                    currentPhase != null ? currentPhase.getName() : null
            );

            transitions.add(transition);

            logger.info("启动工作流: {} (当前阶段: {})", 
                    workflow.getName(), 
                    currentPhase != null ? currentPhase.getName() : "无");

            return transition;
        });
    }

    /**
     * 推进到下一阶段
     * 
     * @param workflowId 工作流 ID
     * @param deliverableList 交付物列表
     * @return 阶段转换 Mono
     */
    public Mono<PhaseTransition> advancePhase(String workflowId, List<Deliverable> deliverableList) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                throw new IllegalArgumentException("工作流不存在: " + workflowId);
            }

            WorkflowPhase currentPhase = workflow.getCurrentPhase();
            if (currentPhase == null) {
                throw new IllegalStateException("没有当前阶段");
            }

            String previousPhaseName = currentPhase.getName();

            // 检查是否可以推进
            if (!currentPhase.canAdvance()) {
                throw new IllegalStateException("当前阶段未完成，无法推进");
            }

            // 添加交付物
            for (Deliverable deliverable : deliverableList) {
                currentPhase.addDeliverable(deliverable);
                deliverables.put(deliverable.getDeliverableId(), deliverable);
            }

            // 推进阶段
            boolean hasMore = workflow.advancePhase();
            WorkflowPhase nextPhase = workflow.getCurrentPhase();

            PhaseTransition transition;
            if (hasMore && nextPhase != null) {
                transition = PhaseTransition.advanced(
                        workflowId,
                        previousPhaseName,
                        nextPhase.getName()
                );
                logger.info("推进阶段: {} -> {} (工作流: {})", 
                        previousPhaseName, nextPhase.getName(), workflow.getName());
            } else {
                transition = PhaseTransition.completed(workflowId, previousPhaseName);
                logger.info("完成工作流: {}", workflow.getName());
            }

            transitions.add(transition);
            return transition;
        });
    }

    /**
     * 检查阶段完成状态
     * 
     * @param workflowId 工作流 ID
     * @param completedTasks 已完成任务集合
     * @param completedDocuments 已完成文档集合
     * @param completedReviews 已完成评审集合
     * @param completedConsensus 已完成共识集合
     * @param currentMetrics 当前指标
     * @return 完成状态 Mono
     */
    public Mono<CompletionStatus> checkPhaseCompletion(String workflowId,
                                                        Set<String> completedTasks,
                                                        Set<String> completedDocuments,
                                                        Set<String> completedReviews,
                                                        Set<String> completedConsensus,
                                                        Map<String, Double> currentMetrics) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                throw new IllegalArgumentException("工作流不存在: " + workflowId);
            }

            WorkflowPhase currentPhase = workflow.getCurrentPhase();
            if (currentPhase == null) {
                return CompletionStatus.notFound();
            }

            // 计算完成百分比
            double taskCompletion = calculateCompletion(currentPhase.getTasks(), completedTasks);
            double documentCompletion = calculateCompletion(
                    extractDocumentTasks(currentPhase), completedDocuments);
            double reviewCompletion = calculateCompletion(
                    extractReviewTasks(currentPhase), completedReviews);
            double consensusCompletion = calculateCompletion(
                    extractConsensusTasks(currentPhase), completedConsensus);

            // 检查指标
            boolean metricsMet = checkMetrics(currentPhase, currentMetrics);

            // 判断是否可以推进
            boolean canAdvance = taskCompletion >= 100.0 &&
                    documentCompletion >= 100.0 &&
                    reviewCompletion >= 100.0 &&
                    consensusCompletion >= 100.0 &&
                    metricsMet &&
                    currentPhase.canAdvance();

            return new CompletionStatus(
                    currentPhase.getPhaseId(),
                    taskCompletion,
                    documentCompletion,
                    reviewCompletion,
                    consensusCompletion,
                    metricsMet,
                    canAdvance
            );
        });
    }

    /**
     * 暂停工作流
     * 
     * @param workflowId 工作流 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> pauseWorkflow(String workflowId) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                return false;
            }

            boolean result = workflow.pause();
            if (result) {
                logger.info("暂停工作流: {}", workflow.getName());
            }
            return result;
        });
    }

    /**
     * 恢复工作流
     * 
     * @param workflowId 工作流 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> resumeWorkflow(String workflowId) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                return false;
            }

            boolean result = workflow.resume();
            if (result) {
                logger.info("恢复工作流: {}", workflow.getName());
            }
            return result;
        });
    }

    /**
     * 取消工作流
     * 
     * @param workflowId 工作流 ID
     * @param reason 取消原因
     * @return 是否成功 Mono
     */
    public Mono<Boolean> cancelWorkflow(String workflowId, String reason) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                return false;
            }

            boolean result = workflow.cancel(reason);
            if (result) {
                logger.info("取消工作流: {} (原因: {})", workflow.getName(), reason);
            }
            return result;
        });
    }

    /**
     * 获取工作流状态报告
     * 
     * @param workflowId 工作流 ID
     * @return 状态报告 Mono，如果工作流不存在则返回 Mono.empty()
     */
    public Mono<WorkflowStatusReport> getWorkflowStatus(String workflowId) {
        return Mono.fromCallable(() -> {
            Workflow workflow = workflows.get(workflowId);
            if (workflow == null) {
                logger.warn("工作流不存在: {}", workflowId);
                return null;
            }

            WorkflowStatusReport report = new WorkflowStatusReport();
            report.setWorkflowId(workflowId);
            report.setName(workflow.getName());
            report.setDescription(workflow.getDescription());
            report.setStatus(workflow.getStatus());
            report.setProgress(workflow.getProgress());
            report.setCurrentPhaseIndex(workflow.getCurrentPhaseIndex());
            report.setCreatedAt(workflow.getCreatedAt());
            report.setStartedAt(workflow.getStartedAt());
            report.setCompletedAt(workflow.getCompletedAt());
            report.setDurationMs(workflow.getDurationMs());

            // 添加阶段状态
            List<PhaseStatusInfo> phaseStatuses = new ArrayList<>();
            for (WorkflowPhase phase : workflow.getPhases()) {
                PhaseStatusInfo info = new PhaseStatusInfo();
                info.setPhaseId(phase.getPhaseId());
                info.setName(phase.getName());
                info.setStatus(phase.getStatus());
                info.setTaskProgress(phase.getTaskProgress());
                info.setRequiresApproval(phase.isRequiresApproval());
                info.setApprovalStatus(phase.getApprovalStatus());
                phaseStatuses.add(info);
            }
            report.setPhases(phaseStatuses);

            return report;
        }).flatMap(report -> {
            if (report == null) {
                return Mono.empty();
            }
            return Mono.just(report);
        });
    }

    /**
     * 请求阶段审批
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @param requester 请求者
     * @param message 审批消息
     * @return 是否成功 Mono
     */
    public Mono<Boolean> requestPhaseApproval(String workflowId, String phaseId,
                                               String requester, String message) {
        return Mono.fromCallable(() -> {
            WorkflowPhase phase = phases.get(phaseId);
            if (phase == null) {
                return false;
            }

            if (!phase.isRequiresApproval()) {
                return false;
            }

            phase.setMetadata("approvalRequester", requester);
            phase.setMetadata("approvalMessage", message);
            phase.setMetadata("approvalRequestedAt", Instant.now());

            logger.info("请求阶段审批: {} (阶段: {})", requester, phase.getName());
            return true;
        });
    }

    /**
     * 提供审批决定
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @param approver 审批者
     * @param approved 是否批准
     * @param comment 审批意见
     * @return 是否成功 Mono
     */
    public Mono<Boolean> provideApproval(String workflowId, String phaseId,
                                          String approver, boolean approved, String comment) {
        return Mono.fromCallable(() -> {
            WorkflowPhase phase = phases.get(phaseId);
            if (phase == null) {
                return false;
            }

            if (approved) {
                phase.approve();
                logger.info("审批通过: {} (阶段: {})", approver, phase.getName());
            } else {
                phase.reject(comment);
                logger.info("审批拒绝: {} (阶段: {}, 原因: {})", approver, phase.getName(), comment);
            }

            phase.setMetadata("approver", approver);
            phase.setMetadata("approvalComment", comment);
            phase.setMetadata("approvalDecidedAt", Instant.now());

            return true;
        });
    }

    /**
     * 获取工作流
     * 
     * @param workflowId 工作流 ID
     * @return 工作流 Mono
     */
    public Mono<Workflow> getWorkflow(String workflowId) {
        return Mono.justOrEmpty(workflows.get(workflowId));
    }

    /**
     * 获取所有工作流
     * 
     * @return 工作流列表 Flux
     */
    public Flux<Workflow> getAllWorkflows() {
        return Flux.fromIterable(workflows.values());
    }

    /**
     * 获取阶段
     * 
     * @param phaseId 阶段 ID
     * @return 阶段 Mono
     */
    public Mono<WorkflowPhase> getPhase(String phaseId) {
        return Mono.justOrEmpty(phases.get(phaseId));
    }

    /**
     * 获取工作流数量
     * 
     * @return 工作流数量
     */
    public int getWorkflowCount() {
        return workflows.size();
    }

    /**
     * 计算完成百分比
     */
    private double calculateCompletion(List<String> required, Set<String> completed) {
        if (required == null || required.isEmpty()) {
            return 100.0;
        }
        long completedCount = required.stream()
                .filter(completed::contains)
                .count();
        return (double) completedCount / required.size() * 100;
    }

    /**
     * 提取文档任务
     */
    private List<String> extractDocumentTasks(WorkflowPhase phase) {
        // 从阶段元数据中提取文档任务
        @SuppressWarnings("unchecked")
        List<String> docs = (List<String>) phase.getMetadata("documentTasks");
        return docs != null ? docs : Collections.emptyList();
    }

    /**
     * 提取评审任务
     */
    private List<String> extractReviewTasks(WorkflowPhase phase) {
        @SuppressWarnings("unchecked")
        List<String> reviews = (List<String>) phase.getMetadata("reviewTasks");
        return reviews != null ? reviews : Collections.emptyList();
    }

    /**
     * 提取共识任务
     */
    private List<String> extractConsensusTasks(WorkflowPhase phase) {
        @SuppressWarnings("unchecked")
        List<String> consensus = (List<String>) phase.getMetadata("consensusTasks");
        return consensus != null ? consensus : Collections.emptyList();
    }

    /**
     * 检查指标是否满足
     */
    private boolean checkMetrics(WorkflowPhase phase, Map<String, Double> currentMetrics) {
        @SuppressWarnings("unchecked")
        Map<String, Double> requiredMetrics = (Map<String, Double>) phase.getMetadata("requiredMetrics");
        if (requiredMetrics == null || requiredMetrics.isEmpty()) {
            return true;
        }

        for (Map.Entry<String, Double> entry : requiredMetrics.entrySet()) {
            Double current = currentMetrics.get(entry.getKey());
            if (current == null || current < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 阶段定义类
     */
    public static class PhaseDefinition {
        private String name;
        private String description;
        private List<String> dependencies = new ArrayList<>();
        private List<String> assignedAgents = new ArrayList<>();
        private boolean requiresApproval = false;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public List<String> getDependencies() { return dependencies; }
        public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
        public List<String> getAssignedAgents() { return assignedAgents; }
        public void setAssignedAgents(List<String> assignedAgents) { this.assignedAgents = assignedAgents; }
        public boolean isRequiresApproval() { return requiresApproval; }
        public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }
    }

    /**
     * 阶段转换类
     */
    public static class PhaseTransition {
        private final String workflowId;
        private final String fromPhase;
        private final String toPhase;
        private final TransitionType type;
        private final Instant timestamp;

        public enum TransitionType {
            STARTED, ADVANCED, COMPLETED, PAUSED, RESUMED, CANCELLED
        }

        private PhaseTransition(String workflowId, String fromPhase, String toPhase, TransitionType type) {
            this.workflowId = workflowId;
            this.fromPhase = fromPhase;
            this.toPhase = toPhase;
            this.type = type;
            this.timestamp = Instant.now();
        }

        public static PhaseTransition started(String workflowId, String fromPhase, String toPhase) {
            return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.STARTED);
        }

        public static PhaseTransition advanced(String workflowId, String fromPhase, String toPhase) {
            return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.ADVANCED);
        }

        public static PhaseTransition completed(String workflowId, String fromPhase) {
            return new PhaseTransition(workflowId, fromPhase, null, TransitionType.COMPLETED);
        }

        public String getWorkflowId() { return workflowId; }
        public String getFromPhase() { return fromPhase; }
        public String getToPhase() { return toPhase; }
        public TransitionType getType() { return type; }
        public Instant getTimestamp() { return timestamp; }
    }

    /**
     * 完成状态类
     */
    public static class CompletionStatus {
        private final String phaseId;
        private final double taskCompletion;
        private final double documentCompletion;
        private final double reviewCompletion;
        private final double consensusCompletion;
        private final boolean metricsMet;
        private final boolean canAdvance;

        public CompletionStatus(String phaseId, double taskCompletion, double documentCompletion,
                                double reviewCompletion, double consensusCompletion,
                                boolean metricsMet, boolean canAdvance) {
            this.phaseId = phaseId;
            this.taskCompletion = taskCompletion;
            this.documentCompletion = documentCompletion;
            this.reviewCompletion = reviewCompletion;
            this.consensusCompletion = consensusCompletion;
            this.metricsMet = metricsMet;
            this.canAdvance = canAdvance;
        }

        public static CompletionStatus notFound() {
            return new CompletionStatus(null, 0, 0, 0, 0, false, false);
        }

        public String getPhaseId() { return phaseId; }
        public double getTaskCompletion() { return taskCompletion; }
        public double getDocumentCompletion() { return documentCompletion; }
        public double getReviewCompletion() { return reviewCompletion; }
        public double getConsensusCompletion() { return consensusCompletion; }
        public boolean isMetricsMet() { return metricsMet; }
        public boolean isCanAdvance() { return canAdvance; }
    }

    /**
     * 工作流状态报告类
     */
    public static class WorkflowStatusReport {
        private String workflowId;
        private String name;
        private String description;
        private Workflow.WorkflowStatus status;
        private double progress;
        private int currentPhaseIndex;
        private Instant createdAt;
        private Instant startedAt;
        private Instant completedAt;
        private long durationMs;
        private List<PhaseStatusInfo> phases;

        // Getters and Setters
        public String getWorkflowId() { return workflowId; }
        public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Workflow.WorkflowStatus getStatus() { return status; }
        public void setStatus(Workflow.WorkflowStatus status) { this.status = status; }
        public double getProgress() { return progress; }
        public void setProgress(double progress) { this.progress = progress; }
        public int getCurrentPhaseIndex() { return currentPhaseIndex; }
        public void setCurrentPhaseIndex(int currentPhaseIndex) { this.currentPhaseIndex = currentPhaseIndex; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getStartedAt() { return startedAt; }
        public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
        public Instant getCompletedAt() { return completedAt; }
        public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
        public long getDurationMs() { return durationMs; }
        public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
        public List<PhaseStatusInfo> getPhases() { return phases; }
        public void setPhases(List<PhaseStatusInfo> phases) { this.phases = phases; }
    }

    /**
     * 阶段状态信息类
     */
    public static class PhaseStatusInfo {
        private String phaseId;
        private String name;
        private WorkflowPhase.PhaseStatus status;
        private double taskProgress;
        private boolean requiresApproval;
        private WorkflowPhase.ApprovalStatus approvalStatus;

        // Getters and Setters
        public String getPhaseId() { return phaseId; }
        public void setPhaseId(String phaseId) { this.phaseId = phaseId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public WorkflowPhase.PhaseStatus getStatus() { return status; }
        public void setStatus(WorkflowPhase.PhaseStatus status) { this.status = status; }
        public double getTaskProgress() { return taskProgress; }
        public void setTaskProgress(double taskProgress) { this.taskProgress = taskProgress; }
        public boolean isRequiresApproval() { return requiresApproval; }
        public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }
        public WorkflowPhase.ApprovalStatus getApprovalStatus() { return approvalStatus; }
        public void setApprovalStatus(WorkflowPhase.ApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
    }
}
