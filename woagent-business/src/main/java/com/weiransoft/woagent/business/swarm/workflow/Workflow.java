package com.weiransoft.woagent.business.swarm.workflow;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流定义
 * 表示一个完整的工作流程
 * 
 * 根据智能代理集群模块 PRD，Workflow 用于：
 * - 定义多阶段智能体协作流程
 * - 管理阶段依赖关系
 * - 追踪交付物
 * - 支持审批流程
 */
public class Workflow {

    /**
     * 工作流 ID
     */
    private final String workflowId;

    /**
     * 工作流名称
     */
    private final String name;

    /**
     * 工作流描述
     */
    private final String description;

    /**
     * 工作流状态
     */
    private WorkflowStatus status;

    /**
     * 阶段列表
     */
    private final List<WorkflowPhase> phases;

    /**
     * 当前阶段索引
     */
    private int currentPhaseIndex;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 开始时间
     */
    private Instant startedAt;

    /**
     * 结束时间
     */
    private Instant completedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 工作流状态枚举
     */
    public enum WorkflowStatus {
        PENDING("待启动", "工作流已创建，等待启动"),
        RUNNING("运行中", "工作流正在执行"),
        PAUSED("已暂停", "工作流已暂停"),
        COMPLETED("已完成", "工作流已完成"),
        FAILED("失败", "工作流执行失败"),
        CANCELLED("已取消", "工作流已取消");

        private final String displayName;
        private final String description;

        WorkflowStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        /**
         * 检查是否为终态
         */
        public boolean isTerminal() {
            return this == COMPLETED || this == FAILED || this == CANCELLED;
        }
    }

    /**
     * 构造方法
     * 
     * @param name 工作流名称
     * @param description 工作流描述
     */
    public Workflow(String name, String description) {
        this.workflowId = UUID.randomUUID().toString();
        this.name = name;
        this.description = description;
        this.status = WorkflowStatus.PENDING;
        this.phases = new ArrayList<>();
        this.currentPhaseIndex = -1;
        this.createdAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 构造方法（带 ID）
     * 
     * @param workflowId 工作流 ID
     * @param name 工作流名称
     * @param description 工作流描述
     */
    public Workflow(String workflowId, String name, String description) {
        this.workflowId = workflowId;
        this.name = name;
        this.description = description;
        this.status = WorkflowStatus.PENDING;
        this.phases = new ArrayList<>();
        this.currentPhaseIndex = -1;
        this.createdAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建工作流（静态工厂方法）
     * 
     * @param name 工作流名称
     * @param description 工作流描述
     * @return 工作流实例
     */
    public static Workflow create(String name, String description) {
        return new Workflow(name, description);
    }

    /**
     * 添加阶段
     * 
     * @param phase 阶段
     */
    public void addPhase(WorkflowPhase phase) {
        if (status != WorkflowStatus.PENDING) {
            throw new IllegalStateException("只能在待启动状态添加阶段");
        }
        phases.add(phase);
    }

    /**
     * 启动工作流
     * 
     * @return 是否成功
     */
    public boolean start() {
        if (status != WorkflowStatus.PENDING) {
            return false;
        }
        if (phases.isEmpty()) {
            return false;
        }

        status = WorkflowStatus.RUNNING;
        startedAt = Instant.now();
        currentPhaseIndex = 0;

        // 启动第一个阶段
        phases.get(0).start();

        return true;
    }

    /**
     * 暂停工作流
     * 
     * @return 是否成功
     */
    public boolean pause() {
        if (status != WorkflowStatus.RUNNING) {
            return false;
        }

        status = WorkflowStatus.PAUSED;

        // 暂停当前阶段
        WorkflowPhase currentPhase = getCurrentPhase();
        if (currentPhase != null) {
            currentPhase.pause();
        }

        return true;
    }

    /**
     * 恢复工作流
     * 
     * @return 是否成功
     */
    public boolean resume() {
        if (status != WorkflowStatus.PAUSED) {
            return false;
        }

        status = WorkflowStatus.RUNNING;

        // 恢复当前阶段
        WorkflowPhase currentPhase = getCurrentPhase();
        if (currentPhase != null) {
            currentPhase.resume();
        }

        return true;
    }

    /**
     * 取消工作流
     * 
     * @param reason 取消原因
     * @return 是否成功
     */
    public boolean cancel(String reason) {
        if (status.isTerminal()) {
            return false;
        }

        status = WorkflowStatus.CANCELLED;
        completedAt = Instant.now();

        // 取消所有未完成的阶段
        for (WorkflowPhase phase : phases) {
            if (!phase.getStatus().isTerminal()) {
                phase.cancel();
            }
        }

        metadata.put("cancelReason", reason);

        return true;
    }

    /**
     * 完成工作流
     */
    public void complete() {
        status = WorkflowStatus.COMPLETED;
        completedAt = Instant.now();
    }

    /**
     * 标记失败
     * 
     * @param error 错误信息
     */
    public void fail(String error) {
        status = WorkflowStatus.FAILED;
        completedAt = Instant.now();
        metadata.put("error", error);
    }

    /**
     * 推进到下一阶段
     * 
     * @return 是否成功推进（false 表示已完成所有阶段）
     */
    public boolean advancePhase() {
        if (status != WorkflowStatus.RUNNING) {
            return false;
        }

        // 完成当前阶段
        WorkflowPhase currentPhase = getCurrentPhase();
        if (currentPhase != null) {
            currentPhase.complete();
        }

        // 检查是否还有下一阶段
        if (currentPhaseIndex >= phases.size() - 1) {
            complete();
            return false;
        }

        // 推进到下一阶段
        currentPhaseIndex++;
        WorkflowPhase nextPhase = getCurrentPhase();
        if (nextPhase != null) {
            nextPhase.start();
        }

        return true;
    }

    /**
     * 获取当前阶段
     * 
     * @return 当前阶段，如果工作流未启动或已完成返回 null
     */
    public WorkflowPhase getCurrentPhase() {
        if (currentPhaseIndex < 0 || currentPhaseIndex >= phases.size()) {
            return null;
        }
        return phases.get(currentPhaseIndex);
    }

    /**
     * 获取当前阶段 ID
     * 
     * @return 当前阶段 ID
     */
    public String getCurrentPhaseId() {
        WorkflowPhase phase = getCurrentPhase();
        return phase != null ? phase.getPhaseId() : null;
    }

    /**
     * 获取阶段
     * 
     * @param phaseId 阶段 ID
     * @return 阶段
     */
    public WorkflowPhase getPhase(String phaseId) {
        return phases.stream()
                .filter(p -> p.getPhaseId().equals(phaseId))
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取进度百分比
     * 
     * @return 进度百分比（0-100）
     */
    public double getProgress() {
        if (phases.isEmpty()) {
            return 0;
        }
        if (status == WorkflowStatus.PENDING) {
            return 0;
        }
        if (status.isTerminal()) {
            return 100;
        }

        int completedPhases = 0;
        for (WorkflowPhase phase : phases) {
            if (phase.getStatus() == WorkflowPhase.PhaseStatus.COMPLETED) {
                completedPhases++;
            }
        }

        return (double) completedPhases / phases.size() * 100;
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * 检查是否已完成
     * 
     * @return 是否已完成
     */
    public boolean isCompleted() {
        return status == WorkflowStatus.COMPLETED;
    }

    /**
     * 检查是否失败
     * 
     * @return 是否失败
     */
    public boolean isFailed() {
        return status == WorkflowStatus.FAILED;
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

    public String getWorkflowId() {
        return workflowId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public WorkflowStatus getStatus() {
        return status;
    }

    public List<WorkflowPhase> getPhases() {
        return phases;
    }

    public int getCurrentPhaseIndex() {
        return currentPhaseIndex;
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
}
