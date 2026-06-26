package com.weiransoft.woagent.business.cybernetics;

import java.util.Objects;

/**
 * 异常检测上下文
 *
 * 提供异常模式检测所需的上下文信息，
 * 包含任务标识、超时次数、错误率、内存趋势和执行时长等指标。
 *
 * 该上下文由调用方构建并传入 GuardService.detectAnomalies() 方法，
 * 用于检测重复超时、错误集中等异常模式。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class AnomalyContext {

    /**
     * 任务ID
     * 标识被监控的任务，用于关联告警和追踪
     */
    private String taskId;

    /**
     * 超时次数
     * 任务执行过程中累计超时的次数，
     * 当超时次数 >= 3 时触发 repeated_timeout 异常模式
     */
    private int timeoutCount;

    /**
     * 错误率
     * 任务执行过程中的错误比例（0.0 ~ 1.0），
     * 当错误率 > 0.3 时触发 error_concentration 异常模式
     */
    private double errorRate;

    /**
     * 内存趋势
     * 内存使用增长趋势（0.0 ~ 1.0），
     * 正值表示内存使用增长，负值表示内存使用下降，
     * 当趋势 > 0.1 时可能触发内存泄漏告警
     */
    private double memoryTrend;

    /**
     * 执行时长（毫秒）
     * 任务从开始到当前的执行时长
     */
    private long executionDuration;

    /**
     * 默认构造函数
     */
    public AnomalyContext() {
    }

    /**
     * 全参数构造函数
     *
     * @param taskId           任务ID
     * @param timeoutCount     超时次数
     * @param errorRate        错误率（0.0 ~ 1.0）
     * @param memoryTrend      内存趋势（0.0 ~ 1.0）
     * @param executionDuration 执行时长（毫秒）
     */
    public AnomalyContext(String taskId,
                          int timeoutCount,
                          double errorRate,
                          double memoryTrend,
                          long executionDuration) {
        this.taskId = taskId;
        this.timeoutCount = timeoutCount;
        this.errorRate = errorRate;
        this.memoryTrend = memoryTrend;
        this.executionDuration = executionDuration;
    }

    /**
     * 获取任务ID
     *
     * @return 任务ID
     */
    public String getTaskId() {
        return taskId;
    }

    /**
     * 设置任务ID
     *
     * @param taskId 任务ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    /**
     * 获取超时次数
     *
     * @return 超时次数
     */
    public int getTimeoutCount() {
        return timeoutCount;
    }

    /**
     * 设置超时次数
     *
     * @param timeoutCount 超时次数
     */
    public void setTimeoutCount(int timeoutCount) {
        this.timeoutCount = timeoutCount;
    }

    /**
     * 获取错误率
     *
     * @return 错误率（0.0 ~ 1.0）
     */
    public double getErrorRate() {
        return errorRate;
    }

    /**
     * 设置错误率
     *
     * @param errorRate 错误率（0.0 ~ 1.0）
     */
    public void setErrorRate(double errorRate) {
        this.errorRate = errorRate;
    }

    /**
     * 获取内存趋势
     *
     * @return 内存趋势（0.0 ~ 1.0）
     */
    public double getMemoryTrend() {
        return memoryTrend;
    }

    /**
     * 设置内存趋势
     *
     * @param memoryTrend 内存趋势（0.0 ~ 1.0）
     */
    public void setMemoryTrend(double memoryTrend) {
        this.memoryTrend = memoryTrend;
    }

    /**
     * 获取执行时长
     *
     * @return 执行时长（毫秒）
     */
    public long getExecutionDuration() {
        return executionDuration;
    }

    /**
     * 设置执行时长
     *
     * @param executionDuration 执行时长（毫秒）
     */
    public void setExecutionDuration(long executionDuration) {
        this.executionDuration = executionDuration;
    }

    /**
     * 判断是否存在重复超时风险
     * 超时次数 >= 3 时认为存在重复超时风险
     *
     * @return 如果存在重复超时风险则返回 true
     */
    public boolean hasRepeatedTimeout() {
        return timeoutCount >= 3;
    }

    /**
     * 判断是否存在错误集中风险
     * 错误率 > 0.3 时认为存在错误集中风险
     *
     * @return 如果存在错误集中风险则返回 true
     */
    public boolean hasErrorConcentration() {
        return errorRate > 0.3;
    }

    /**
     * 判断是否存在内存泄漏风险
     * 内存趋势 > 0.1 时认为可能存在内存泄漏
     *
     * @return 如果存在内存泄漏风险则返回 true
     */
    public boolean hasMemoryLeakRisk() {
        return memoryTrend > 0.1;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        AnomalyContext that = (AnomalyContext) o;
        return timeoutCount == that.timeoutCount
                && Double.compare(that.errorRate, errorRate) == 0
                && Double.compare(that.memoryTrend, memoryTrend) == 0
                && executionDuration == that.executionDuration
                && Objects.equals(taskId, that.taskId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, timeoutCount, errorRate, memoryTrend, executionDuration);
    }

    @Override
    public String toString() {
        return "AnomalyContext{" +
                "taskId='" + taskId + '\'' +
                ", timeoutCount=" + timeoutCount +
                ", errorRate=" + errorRate +
                ", memoryTrend=" + memoryTrend +
                ", executionDuration=" + executionDuration +
                '}';
    }
}
