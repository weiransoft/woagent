package com.weiransoft.woagent.core.observability.aspect;

import com.weiransoft.woagent.core.observability.annotation.Trace;
import com.weiransoft.woagent.core.observability.trace.SpanData;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import com.weiransoft.woagent.core.observability.trace.TraceManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * 追踪切面
 * 实现 @Trace 注解的真实追踪功能，与 TraceManager 集成创建和管理 Span
 * 
 * 核心功能：
 * 1. 自动创建 Span 并记录到 TraceManager
 * 2. 支持创建新的 Trace 或在现有 Trace 中创建子 Span
 * 3. 记录方法参数、返回值、异常等信息到 Span 属性
 * 4. 自动维护 TraceContext 的父子关系
 */
@Aspect
@Component
public class TraceAspect {

    private static final Logger logger = LoggerFactory.getLogger(TraceAspect.class);

    private final TraceManager traceManager;
    private final TraceContextManager traceContextManager;

    /**
     * 构造方法
     * @param traceManager 追踪管理器
     * @param traceContextManager 追踪上下文管理器
     */
    public TraceAspect(TraceManager traceManager, TraceContextManager traceContextManager) {
        this.traceManager = traceManager;
        this.traceContextManager = traceContextManager;
        logger.info("TraceAspect 初始化完成，已集成 TraceManager 和 TraceContextManager");
    }

    /**
     * 环绕通知：拦截 @Trace 注解标记的方法
     * 
     * 执行流程：
     * 1. 判断是否需要创建新的 Trace
     * 2. 创建 Span 并设置属性
     * 3. 执行目标方法
     * 4. 记录执行结果或异常
     * 5. 结束 Span 并清理上下文
     * 
     * @param joinPoint 连接点
     * @param trace Trace 注解
     * @return 方法执行结果
     * @throws Throwable 方法抛出的异常
     */
    @Around("@annotation(trace)")
    public Object trace(ProceedingJoinPoint joinPoint, Trace trace) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String[] paramNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();
        
        // 确定 Span 名称
        String spanName = trace.spanName().isEmpty() ? method.getName() : trace.spanName();
        
        // 判断是否需要创建新的 Trace
        boolean createNewTrace = trace.createNewTrace();
        String traceId;
        String parentSpanId = null;
        
        if (createNewTrace) {
            // 创建新的 Trace
            String operationName = trace.operationName().isEmpty() ? spanName : trace.operationName();
            traceId = traceContextManager.generateTraceId();
            traceContextManager.setTraceId(traceId);
            logger.debug("创建新的 Trace: traceId={}, operationName={}", traceId, operationName);
            
            // 异步启动 Trace（不阻塞主流程）
            traceManager.startTrace(operationName).subscribe();
        } else {
            // 在现有 Trace 中创建子 Span
            traceId = traceContextManager.getTraceId();
            parentSpanId = traceContextManager.getSpanId();
            logger.debug("在现有 Trace 中创建子 Span: traceId={}, parentSpanId={}", traceId, parentSpanId);
        }
        
        // 创建新的 Span
        String spanId = traceContextManager.beginSpan(spanName);
        
        // 异步启动 Span（不阻塞主流程）
        final String finalTraceId = traceId;
        final String finalParentSpanId = parentSpanId;
        traceManager.startSpan(traceId, finalParentSpanId, spanName, trace.spanType())
                .subscribe(span -> {
                    // 设置 Span 属性
                    span.setAttribute("method.name", method.getName());
                    span.setAttribute("class.name", method.getDeclaringClass().getSimpleName());
                    
                    // 记录方法参数
                    if (trace.recordParameters() && paramNames != null && args != null) {
                        Map<String, Object> params = new HashMap<>();
                        for (int i = 0; i < paramNames.length && i < args.length; i++) {
                            params.put(paramNames[i], args[i]);
                        }
                        span.setAttribute("method.parameters", params);
                    }
                });
        
        logger.debug("开始追踪方法: {} (traceId={}, spanId={})", method.getName(), traceId, spanId);
        
        Object result = null;
        Throwable caughtThrowable = null;
        
        try {
            // 执行目标方法
            result = joinPoint.proceed();
            
            logger.debug("方法执行成功: {} (traceId={}, spanId={})", method.getName(), traceId, spanId);
            
            // 记录返回值
            if (trace.recordReturnValue() && result != null) {
                final Object finalResult = result;
                traceManager.addSpanAttribute(spanId, "method.returnValue", finalResult)
                        .subscribe();
            }
            
            return result;
        } catch (Throwable throwable) {
            caughtThrowable = throwable;
            logger.error("方法执行异常: {} - {} (traceId={}, spanId={})", 
                    method.getName(), throwable.getMessage(), traceId, spanId);
            
            // 记录异常
            if (trace.recordException()) {
                traceManager.addSpanAttribute(spanId, "error", throwable.getMessage())
                        .subscribe();
                traceManager.addSpanAttribute(spanId, "exception.type", throwable.getClass().getName())
                        .subscribe();
            }
            
            throw throwable;
        } finally {
            // 结束 Span
            SpanData.SpanStatus spanStatus = (caughtThrowable == null) 
                    ? SpanData.SpanStatus.OK 
                    : SpanData.SpanStatus.ERROR;
            
            traceManager.endSpan(spanId, spanStatus).subscribe();
            
            // 结束当前 Span 上下文
            traceContextManager.endSpan();
            
            // 如果是新创建的 Trace，结束 Trace
            if (createNewTrace) {
                com.weiransoft.woagent.core.observability.trace.TraceData.TraceStatus traceStatus = 
                        (caughtThrowable == null) 
                                ? com.weiransoft.woagent.core.observability.trace.TraceData.TraceStatus.COMPLETED 
                                : com.weiransoft.woagent.core.observability.trace.TraceData.TraceStatus.FAILED;
                
                traceManager.endTrace(traceId, traceStatus).subscribe();
                traceContextManager.clear();
            }
            
            logger.debug("结束追踪方法: {} (traceId={}, spanId={}, status={})", 
                    method.getName(), traceId, spanId, spanStatus);
        }
    }
}
