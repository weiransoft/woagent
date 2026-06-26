package com.weiransoft.woagent.business.cybernetics.loop;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Cybernetics 闭环 Hook 执行结果
 *
 * Hook 通过 HookOutcome 向 HookChain 报告：
 * <ul>
 *   <li>是否成功</li>
 *   <li>是否中断主循环（abort）</li>
 *   <li>中断原因</li>
 *   <li>附加数据（供后续 Hook 或调用方使用）</li>
 *   <li>执行耗时</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
public class HookOutcome {

    /** 是否成功（false 不一定 abort） */
    private final boolean success;

    /** 是否中断主循环 */
    private final boolean abort;

    /** 中断原因（abort=true 时必填） */
    private final String abortReason;

    /** 附加数据 */
    private final Map<String, Object> data;

    /** 执行耗时（毫秒） */
    private final long durationMs;

    /** 异常（执行失败时携带） */
    private final Throwable error;

    private HookOutcome(boolean success, boolean abort, String abortReason,
                        Map<String, Object> data, long durationMs, Throwable error) {
        this.success = success;
        this.abort = abort;
        this.abortReason = abortReason;
        this.data = data != null ? Collections.unmodifiableMap(data) : Collections.emptyMap();
        this.durationMs = durationMs;
        this.error = error;
    }

    /**
     * 继续（成功）
     */
    public static HookOutcome continueOk() {
        return new HookOutcome(true, false, null, null, 0L, null);
    }

    /**
     * 继续（带数据）
     */
    public static HookOutcome continueWith(Map<String, Object> data) {
        return new HookOutcome(true, false, null, data, 0L, null);
    }

    /**
     * 继续（无副作用的快速返回）
     */
    public static HookOutcome skip() {
        return new HookOutcome(true, false, null, null, 0L, null);
    }

    /**
     * 中断主循环
     */
    public static HookOutcome abort(String reason) {
        return new HookOutcome(false, true, reason, null, 0L, null);
    }

    /**
     * 失败但不中断（失败隔离）
     */
    public static HookOutcome failure(Throwable error) {
        return new HookOutcome(false, false, null, null, 0L, error);
    }

    /**
     * 失败但不中断（带原因）
     */
    public static HookOutcome failure(String reason) {
        return new HookOutcome(false, false, reason, null, 0L, null);
    }

    /**
     * 构造带耗时的结果
     */
    public HookOutcome withDuration(long durationMs) {
        return new HookOutcome(success, abort, abortReason, data, durationMs, error);
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean isAbort() {
        return abort;
    }

    public String getAbortReason() {
        return abortReason;
    }

    public Map<String, Object> getData() {
        return data;
    }

    @SuppressWarnings("unchecked")
    public <T> T getData(String key) {
        return (T) data.get(key);
    }

    public long getDurationMs() {
        return durationMs;
    }

    public Throwable getError() {
        return error;
    }

    @Override
    public String toString() {
        return "HookOutcome{" +
                "success=" + success +
                ", abort=" + abort +
                ", abortReason='" + abortReason + '\'' +
                ", durationMs=" + durationMs +
                (error != null ? ", error=" + error.getMessage() : "") +
                '}';
    }

    /**
     * 创建一个 Builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * HookOutcome 构建器
     */
    public static class Builder {
        private boolean success = true;
        private boolean abort = false;
        private String abortReason;
        private final Map<String, Object> data = new HashMap<>();
        private long durationMs;
        private Throwable error;

        public Builder success(boolean success) {
            this.success = success;
            return this;
        }

        public Builder abort(String reason) {
            this.abort = true;
            this.abortReason = reason;
            return this;
        }

        public Builder data(String key, Object value) {
            this.data.put(key, value);
            return this;
        }

        public Builder durationMs(long durationMs) {
            this.durationMs = durationMs;
            return this;
        }

        public Builder error(Throwable error) {
            this.error = error;
            this.success = false;
            return this;
        }

        public HookOutcome build() {
            return new HookOutcome(success, abort, abortReason, data, durationMs, error);
        }
    }
}
