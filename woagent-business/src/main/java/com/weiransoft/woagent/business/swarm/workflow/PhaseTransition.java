package com.weiransoft.woagent.business.swarm.workflow;

import java.time.Instant;

/**
 * 阶段转换类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class PhaseTransition {
    private final String workflowId;
    private final String fromPhase;
    private final String toPhase;
    private final TransitionType type;
    private final Instant timestamp;

    /**
     * 转换类型枚举
     */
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

    /**
     * 创建启动转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition started(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.STARTED);
    }

    /**
     * 创建推进转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition advanced(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.ADVANCED);
    }

    /**
     * 创建完成转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition completed(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.COMPLETED);
    }

    /**
     * 创建暂停转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition paused(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.PAUSED);
    }

    /**
     * 创建恢复转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition resumed(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.RESUMED);
    }

    /**
     * 创建取消转换
     * @param workflowId 工作流 ID
     * @param fromPhase 起始阶段
     * @param toPhase 目标阶段
     * @return 阶段转换
     */
    public static PhaseTransition cancelled(String workflowId, String fromPhase, String toPhase) {
        return new PhaseTransition(workflowId, fromPhase, toPhase, TransitionType.CANCELLED);
    }

    /**
     * 获取工作流 ID
     * @return 工作流 ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 获取起始阶段
     * @return 起始阶段
     */
    public String getFromPhase() {
        return fromPhase;
    }

    /**
     * 获取目标阶段
     * @return 目标阶段
     */
    public String getToPhase() {
        return toPhase;
    }

    /**
     * 获取转换类型
     * @return 转换类型
     */
    public TransitionType getType() {
        return type;
    }

    /**
     * 获取时间戳
     * @return 时间戳
     */
    public Instant getTimestamp() {
        return timestamp;
    }
}
