package com.weiransoft.woagent.core.observability;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * 可观测性观察者接口
 * 定义观察者的核心方法，用于记录事件和指标
 *
 * 根据可观测性模块 PRD，观察者支持：
 * - 事件记录：记录系统运行中的各种事件
 * - 指标记录：记录系统运行的各种指标
 * - 缓冲区刷新：将缓冲区数据写入后端
 * - 名称获取：获取观察者名称
 */
public interface Observer extends Serializable {

    /**
     * 记录事件
     * 将系统事件记录到后端存储
     *
     * @param event 观察者事件
     */
    void recordEvent(ObserverEvent event);

    /**
     * 记录指标
     * 将系统指标记录到后端存储
     *
     * @param metric 观察者指标
     */
    void recordMetric(ObserverMetric metric);

    /**
     * 刷新缓冲区
     * 将缓冲区中的数据写入后端存储
     */
    void flush();

    /**
     * 获取观察者名称
     *
     * @return 观察者名称
     */
    String name();

    /**
     * 初始化观察者
     * 在观察者创建后调用，用于初始化资源
     *
     * @param config 配置信息
     */
    default void initialize(Map<String, Object> config) {
    }

    /**
     * 关闭观察者
     * 在观察者销毁前调用，用于释放资源
     */
    default void shutdown() {
    }

    /**
     * 检查观察者是否可用
     *
     * @return 是否可用
     */
    default boolean isAvailable() {
        return true;
    }
}
