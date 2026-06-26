package com.weiransoft.woagent.core.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * 无操作观察者
 * 不执行任何实际操作，用于禁用可观测性或作为默认观察者
 *
 * 根据可观测性模块 PRD：
 * - 当配置为 "none" 或 "noop" 时使用
 * - 不记录任何事件或指标
 * - 提供最小的性能开销
 */
public class NoopObserver implements Observer {

    private static final Logger logger = LoggerFactory.getLogger(NoopObserver.class);

    /**
     * 观察者名称
     */
    private final String name = "NoopObserver";

    /**
     * 是否可用
     */
    private boolean available = true;

    /**
     * 构造方法
     */
    public NoopObserver() {
    }

    @Override
    public void recordEvent(ObserverEvent event) {
    }

    @Override
    public void recordMetric(ObserverMetric metric) {
    }

    @Override
    public void flush() {
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void initialize(Map<String, Object> config) {
        logger.debug("NoopObserver initialized");
    }

    @Override
    public void shutdown() {
        logger.debug("NoopObserver shutdown");
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    /**
     * 设置可用状态
     */
    public void setAvailable(boolean available) {
        this.available = available;
    }
}
