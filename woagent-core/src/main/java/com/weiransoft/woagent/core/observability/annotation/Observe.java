package com.weiransoft.woagent.core.observability.annotation;

import com.weiransoft.woagent.core.observability.ObserverEvent;

import java.lang.annotation.*;

/**
 * 可观测性注解
 * 标记需要进行可观测性记录的方法，自动记录事件和指标
 * 
 * 使用示例：
 * &lt;pre&gt;
 * &#64;Observe(eventType = ObserverEvent.EventType.TOOL_CALL_START, 
 *          message = "执行工具调用",
 *          recordDuration = true)
 * public Result executeTool(String toolName, Map&lt;String, Object&gt; params) {
 *     // 方法实现
 * }
 * &lt;/pre&gt;
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Observe {

    /**
     * 事件类型
     * 指定该方法执行时记录的事件类型
     */
    ObserverEvent.EventType eventType() default ObserverEvent.EventType.INFO;

    /**
     * 事件消息
     * 指定记录的事件消息，支持 SpEL 表达式
     * 例如："执行工具: #toolName"
     */
    String message() default "";

    /**
     * 是否记录方法执行时长
     * 如果为 true，会在方法执行完成后记录持续时间
     */
    boolean recordDuration() default true;

    /**
     * 是否记录方法参数
     * 如果为 true，会将方法参数作为事件元数据记录
     */
    boolean recordParameters() default true;

    /**
     * 是否记录返回值
     * 如果为 true，会将返回值作为事件元数据记录
     */
    boolean recordReturnValue() default false;

    /**
     * 是否记录异常
     * 如果为 true，方法抛出异常时会记录错误事件
     */
    boolean recordException() default true;

    /**
     * 事件源
     * 指定事件的来源标识
     */
    String source() default "";

    /**
     * 代理 ID 参数名
     * 指定方法参数中包含代理 ID 的参数名
     * 如果为空，会自动查找名为 agentId 的参数
     */
    String agentIdParam() default "";

    /**
     * 会话 ID 参数名
     * 指定方法参数中包含会话 ID 的参数名
     * 如果为空，会自动查找名为 sessionId 的参数
     */
    String sessionIdParam() default "";

    /**
     * 任务 ID 参数名
     * 指定方法参数中包含任务 ID 的参数名
     * 如果为空，会自动查找名为 taskId 的参数
     */
    String taskIdParam() default "";

    /**
     * 提供者名称参数名
     * 指定方法参数中包含提供者名称的参数名
     */
    String providerParam() default "";

    /**
     * 模型名称参数名
     * 指定方法参数中包含模型名称的参数名
     */
    String modelParam() default "";
}
