package com.weiransoft.woagent.core.observability.annotation;

import com.weiransoft.woagent.core.observability.trace.SpanData;

import java.lang.annotation.*;

/**
 * 追踪注解
 * 标记需要进行分布式追踪的方法，自动创建和管理追踪跨度
 * 
 * 使用示例：
 * &lt;pre&gt;
 * &#64;Trace(spanName = "executeTool", 
 *        spanType = SpanData.SpanType.TOOL,
 *        createNewTrace = false)
 * public Result executeTool(String toolName, Map&lt;String, Object&gt; params) {
 *     // 方法实现
 * }
 * &lt;/pre&gt;
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Trace {

    /**
     * 跨度名称
     * 指定创建的追踪跨度名称
     * 如果为空，默认使用方法名
     */
    String spanName() default "";

    /**
     * 跨度类型
     * 指定跨度的类型（AGENT、LLM、TOOL、INTERNAL 等）
     */
    SpanData.SpanType spanType() default SpanData.SpanType.INTERNAL;

    /**
     * 是否创建新的追踪
     * 如果为 true，会创建一个新的追踪根跨度
     * 如果为 false，会在当前追踪上下文中创建子跨度
     */
    boolean createNewTrace() default false;

    /**
     * 操作名称（仅在创建新追踪时使用）
     * 指定新追踪的操作名称
     */
    String operationName() default "";

    /**
     * 是否记录方法参数作为跨度属性
     * 如果为 true，会将方法参数作为跨度属性记录
     */
    boolean recordParameters() default true;

    /**
     * 是否记录返回值作为跨度属性
     * 如果为 true，会将返回值作为跨度属性记录
     */
    boolean recordReturnValue() default false;

    /**
     * 是否记录异常到跨度
     * 如果为 true，方法抛出异常时会记录错误事件到跨度
     */
    boolean recordException() default true;

    /**
     * 追踪 ID 参数名
     * 指定方法参数中包含追踪 ID 的参数名
     * 如果为空，会从当前上下文中获取
     */
    String traceIdParam() default "";

    /**
     * 父跨度 ID 参数名
     * 指定方法参数中包含父跨度 ID 的参数名
     * 如果为空，会从当前上下文中获取
     */
    String parentSpanIdParam() default "";
}
