package com.weiransoft.woagent.core.observability.trace;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 跟踪存储接口
 * 定义跟踪数据的存储和查询操作
 */
public interface TraceStore {

    /**
     * 存储跟踪数据
     *
     * @param trace 跟踪数据
     * @return 是否成功
     */
    Mono<Boolean> storeTrace(TraceData trace);

    /**
     * 存储单个跨度
     *
     * @param span 跨度数据
     * @return 是否成功
     */
    Mono<Boolean> storeSpan(SpanData span);

    /**
     * 根据跟踪 ID 获取跟踪数据
     *
     * @param traceId 跟踪 ID
     * @return 跟踪数据，如果不存在则返回空
     */
    Mono<TraceData> getTrace(String traceId);

    /**
     * 查询跟踪数据
     *
     * @param query 查询条件
     * @return 跟踪数据列表
     */
    Flux<TraceData> queryTraces(TraceQuery query);

    /**
     * 获取跟踪数量
     *
     * @param query 查询条件
     * @return 跟踪数量
     */
    Mono<Long> countTraces(TraceQuery query);

    /**
     * 删除跟踪数据
     *
     * @param traceId 跟踪 ID
     * @return 是否成功
     */
    Mono<Boolean> deleteTrace(String traceId);

    /**
     * 清理过期的跟踪数据
     *
     * @param daysToKeep 保留天数
     * @return 删除的数量
     */
    Mono<Long> cleanupOldTraces(int daysToKeep);

    /**
     * 获取存储名称
     *
     * @return 存储名称
     */
    String getName();

    /**
     * 初始化存储
     *
     * @param config 配置
     * @return 是否成功
     */
    default Mono<Boolean> initialize(java.util.Map<String, Object> config) {
        return Mono.just(true);
    }

    /**
     * 关闭存储
     *
     * @return 是否成功
     */
    default Mono<Boolean> shutdown() {
        return Mono.just(true);
    }
}
