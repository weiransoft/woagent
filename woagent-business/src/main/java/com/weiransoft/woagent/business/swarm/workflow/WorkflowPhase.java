package com.weiransoft.woagent.business.swarm.workflow;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流阶段
 * 表示工作流中的一个阶段
 * 
 * 根据智能代理集群模块 PRD，WorkflowPhase 用于：
 * - 定义阶段任务和交付物
 * - 管理阶段依赖
 * - 追踪阶段状态
 */
public class WorkflowPhase {

    /**
     * 阶段 ID
     */
    private final String phaseId;

    /**
     * 所属工作流 ID
     */
    private final String workflowId;

    /**
     * 阶段名称
     */
    private final String name;

    /**
     * 阶段描述
     */
    private final String description;

    /**
     * 阶段顺序
     */
    private final int order;

    /**
     * 阶段状态
     */
    private PhaseStatus status;

    /**
     * 分配的智能体列表
     */
    private final List<String> assignedAgents;

    /**
     * 任务列表
     */
    private final List<String> tasks;

    /**
     * 已完成任务集合
     */
    private final Set<String> completedTasks;

    /**
     * 交付物列表
     */
    private final List<Deliverable> deliverables;

    /**
     * 依赖阶段 ID 列表
     */
    private final List<String> dependencies;

    /**
     * 是否需要审批
     */
    private boolean requiresApproval;

    /**
     * 审批状态
     */
    private ApprovalStatus approvalStatus;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 开始时间
     */
    private Instant startedAt;

    /**
     * 完成时间
     */
    private Instant completedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 阶段状态枚举
     */
    public enum PhaseStatus {
        PENDING("待开始", "阶段等待开始"),
        RUNNING("进行中", "阶段正在执行"),
        PAUSED("已暂停", "阶段已暂停"),
        COMPLETED("已完成", "阶段已完成"),
        FAILED("失败", "阶段执行失败"),
        CANCELLED("已取消", "阶段已取消");

        private final String displayName;
        private final String description;

        PhaseStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public boolean isTerminal() {
            return this == COMPLETED || this == FAILED || this == CANCELLED;
        }
    }

    /**
     * 审批状态枚举
     */
    public enum ApprovalStatus {
        NOT_REQUIRED("无需审批", "此阶段不需要审批"),
        PENDING("待审批", "等待审批"),
        APPROVED("已批准", "审批已通过"),
        REJECTED("已拒绝", "审批已拒绝");

        private final String displayName;
        private final String description;

        ApprovalStatus(String displayName, String description) {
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
     * 构造方法
     * 
     * @param workflowId 所属工作流 ID
     * @param name 阶段名称
     * @param description 阶段描述
     * @param order 阶段顺序
     */
    public WorkflowPhase(String workflowId, String name, String description, int order) {
        this.phaseId = UUID.randomUUID().toString();
        this.workflowId = workflowId;
        this.name = name;
        this.description = description;
        this.order = order;
        this.status = PhaseStatus.PENDING;
        this.assignedAgents = new ArrayList<>();
        this.tasks = new ArrayList<>();
        this.completedTasks = new HashSet<>();
        this.deliverables = new ArrayList<>();
        this.dependencies = new ArrayList<>();
        this.requiresApproval = false;
        this.approvalStatus = ApprovalStatus.NOT_REQUIRED;
        this.createdAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建阶段（静态工厂方法）
     * 
     * @param workflowId 所属工作流 ID
     * @param name 阶段名称
     * @param description 阶段描述
     * @param order 阶段顺序
     * @return 阶段实例
     */
    public static WorkflowPhase create(String workflowId, String name, String description, int order) {
        return new WorkflowPhase(workflowId, name, description, order);
    }

    /**
     * 启动阶段
     */
    public void start() {
        if (status != PhaseStatus.PENDING && status != PhaseStatus.PAUSED) {
            return;
        }
        status = PhaseStatus.RUNNING;
        startedAt = Instant.now();
    }

    /**
     * 暂停阶段
     */
    public void pause() {
        if (status != PhaseStatus.RUNNING) {
            return;
        }
        status = PhaseStatus.PAUSED;
    }

    /**
     * 恢复阶段
     */
    public void resume() {
        if (status != PhaseStatus.PAUSED) {
            return;
        }
        status = PhaseStatus.RUNNING;
    }

    /**
     * 完成阶段
     */
    public void complete() {
        status = PhaseStatus.COMPLETED;
        completedAt = Instant.now();
    }

    /**
     * 完成阶段（带交付物）
     * 
     * @param deliverables 交付物列表
     */
    public void complete(List<Deliverable> deliverables) {
        this.deliverables.addAll(deliverables);
        complete();
    }

    /**
     * 取消阶段
     */
    public void cancel() {
        status = PhaseStatus.CANCELLED;
        completedAt = Instant.now();
    }

    /**
     * 标记失败
     * 
     * @param error 错误信息
     */
    public void fail(String error) {
        status = PhaseStatus.FAILED;
        completedAt = Instant.now();
        metadata.put("error", error);
    }

    /**
     * 分配智能体
     * 
     * @param agentId 智能体 ID
     */
    public void assignAgent(String agentId) {
        if (!assignedAgents.contains(agentId)) {
            assignedAgents.add(agentId);
        }
    }

    /**
     * 移除智能体
     * 
     * @param agentId 智能体 ID
     */
    public void removeAgent(String agentId) {
        assignedAgents.remove(agentId);
    }

    /**
     * 添加任务
     * 
     * @param taskId 任务 ID
     */
    public void addTask(String taskId) {
        if (!tasks.contains(taskId)) {
            tasks.add(taskId);
        }
    }

    /**
     * 完成任务
     * 
     * @param taskId 任务 ID
     */
    public void completeTask(String taskId) {
        completedTasks.add(taskId);
    }

    /**
     * 检查任务是否完成
     * 
     * @param taskId 任务 ID
     * @return 是否完成
     */
    public boolean isTaskCompleted(String taskId) {
        return completedTasks.contains(taskId);
    }

    /**
     * 添加依赖
     * 
     * @param phaseId 依赖阶段 ID
     */
    public void addDependency(String phaseId) {
        if (!dependencies.contains(phaseId)) {
            dependencies.add(phaseId);
        }
    }

    /**
     * 添加交付物
     * 
     * @param deliverable 交付物
     */
    public void addDeliverable(Deliverable deliverable) {
        deliverables.add(deliverable);
    }

    /**
     * 设置需要审批
     */
    public void requireApproval() {
        this.requiresApproval = true;
        this.approvalStatus = ApprovalStatus.PENDING;
    }

    /**
     * 批准
     */
    public void approve() {
        if (requiresApproval && approvalStatus == ApprovalStatus.PENDING) {
            approvalStatus = ApprovalStatus.APPROVED;
        }
    }

    /**
     * 拒绝
     * 
     * @param reason 拒绝原因
     */
    public void reject(String reason) {
        if (requiresApproval && approvalStatus == ApprovalStatus.PENDING) {
            approvalStatus = ApprovalStatus.REJECTED;
            metadata.put("rejectionReason", reason);
        }
    }

    /**
     * 检查是否可以推进
     * 
     * @return 是否可以推进
     */
    public boolean canAdvance() {
        // 检查所有任务是否完成
        if (!completedTasks.containsAll(tasks)) {
            return false;
        }

        // 检查审批状态
        if (requiresApproval && approvalStatus != ApprovalStatus.APPROVED) {
            return false;
        }

        return true;
    }

    /**
     * 获取任务完成进度
     * 
     * @return 完成进度（0-100）
     */
    public double getTaskProgress() {
        if (tasks.isEmpty()) {
            return 100;
        }
        return (double) completedTasks.size() / tasks.size() * 100;
    }

    /**
     * 获取执行时长（毫秒）
     * 
     * @return 执行时长
     */
    public long getDurationMs() {
        if (startedAt == null) {
            return 0;
        }
        Instant end = completedAt != null ? completedAt : Instant.now();
        return end.toEpochMilli() - startedAt.toEpochMilli();
    }

    // Getters

    public String getPhaseId() {
        return phaseId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getOrder() {
        return order;
    }

    public PhaseStatus getStatus() {
        return status;
    }

    public List<String> getAssignedAgents() {
        return assignedAgents;
    }

    public List<String> getTasks() {
        return tasks;
    }

    public Set<String> getCompletedTasks() {
        return completedTasks;
    }

    public List<Deliverable> getDeliverables() {
        return deliverables;
    }

    public List<String> getDependencies() {
        return dependencies;
    }

    public boolean isRequiresApproval() {
        return requiresApproval;
    }

    public ApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }
}
