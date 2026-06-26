package com.weiransoft.woagent.core.observability.trace;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/**
 * 可观测性切面
 * 基于 TraceManager 实现 AOP 风格的方法追踪
 *
 * 功能特性：
 * - 方法执行时间追踪
 * - 调用链追踪
 * - 参数和返回值记录
 * - 异常追踪
 * - 性能指标收集
 *
 * 使用示例：
 * ```java
 * @Autowired
 * private ObservabilityAspect observabilityAspect;
 *
 * // 自动追踪所有 @Traced 方法
 * @Traced(operationName = "processOrder")
 * public Order processOrder(OrderRequest request) { ... }
 * ```
 */
@Aspect
@Component("traceObservabilityAspect")
public class ObservabilityAspect {

    private static final Logger log = LoggerFactory.getLogger(ObservabilityAspect.class);

    private final TraceManager traceManager;

    public ObservabilityAspect(TraceManager traceManager) {
        this.traceManager = traceManager;
    }

    @Pointcut("@annotation(Traced) || execution(* com.weiransoft.woagent..*.*(..))")
    public void traceableMethod() {}

    @Around("traceableMethod() && @annotation(traced)")
    public Object traceMethod(ProceedingJoinPoint joinPoint, Traced traced) throws Throwable {
        String operationName = traced.operationName().isEmpty()
                ? joinPoint.getSignature().toShortString()
                : traced.operationName();

        Map<String, Object> attributes = new HashMap<>();
        attributes.put("class", joinPoint.getTarget().getClass().getSimpleName());
        attributes.put("method", joinPoint.getSignature().getName());
        attributes.put("args.count", joinPoint.getArgs().length);

        // 记录方法参数（限制大小）
        if (traced.recordArgs() && joinPoint.getArgs().length > 0) {
            StringBuilder argsBuilder = new StringBuilder();
            for (int i = 0; i < Math.min(joinPoint.getArgs().length, 5); i++) {
                Object arg = joinPoint.getArgs()[i];
                if (arg != null) {
                    String argStr = arg.toString();
                    if (argStr.length() > 100) {
                        argStr = argStr.substring(0, 100) + "...";
                    }
                    argsBuilder.append("arg").append(i).append("=").append(argStr).append("; ");
                }
            }
            if (argsBuilder.length() > 0) {
                attributes.put("args.summary", argsBuilder.toString());
            }
        }

        long startTime = System.nanoTime();
        TraceData trace = null;

        try {
            // 开始追踪
            trace = traceManager.startTrace(operationName, attributes).block();

            // 执行方法
            Object result = joinPoint.proceed();

            // 记录执行时间
            long duration = System.nanoTime() - startTime;
            double durationMs = duration / 1_000_000.0;

            if (trace != null) {
                trace.setAttribute("duration_ms", durationMs);
                trace.setAttribute("status", "SUCCESS");
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.COMPLETED).block();
            }

            if (traced.recordMetrics()) {
                recordMetrics(operationName, durationMs, true, null);
            }

            log.debug("方法追踪完成: {} 耗时: {}ms", operationName, String.format("%.2f", durationMs));

            return result;

        } catch (Throwable ex) {
            long duration = System.nanoTime() - startTime;
            double durationMs = duration / 1_000_000.0;

            if (trace != null) {
                trace.setAttribute("duration_ms", durationMs);
                trace.setAttribute("status", "ERROR");
                trace.setAttribute("error.type", ex.getClass().getSimpleName());
                trace.setAttribute("error.message", ex.getMessage() != null ? ex.getMessage() : "null");
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.FAILED).block();
            }

            if (traced.recordMetrics()) {
                recordMetrics(operationName, durationMs, false, ex.getClass().getSimpleName());
            }

            log.warn("方法追踪异常: {} 耗时: {}ms 错误: {}",
                    operationName, String.format("%.2f", durationMs), ex.getClass().getSimpleName());

            throw ex;
        }
    }

    @Around("execution(* com.weiransoft.woagent..*.agent(..))")
    public Object traceAgentMethod(ProceedingJoinPoint joinPoint) throws Throwable {
        String operationName = "Agent." + joinPoint.getSignature().getName();
        long startTime = System.nanoTime();

        TraceData trace = traceManager.startTrace(operationName).block();

        try {
            Object result = joinPoint.proceed();

            long duration = System.nanoTime() - startTime;
            if (trace != null) {
                trace.setAttribute("duration_ms", duration / 1_000_000.0);
                trace.setAttribute("component", "agent");
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.COMPLETED).block();
            }

            return result;
        } catch (Throwable ex) {
            long duration = System.nanoTime() - startTime;
            if (trace != null) {
                trace.setAttribute("duration_ms", duration / 1_000_000.0);
                trace.setAttribute("error", ex.getClass().getSimpleName());
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.FAILED).block();
            }
            throw ex;
        }
    }

    @Around("execution(* com.weiransoft.woagent..*.swarm(..))")
    public Object traceSwarmMethod(ProceedingJoinPoint joinPoint) throws Throwable {
        String operationName = "Swarm." + joinPoint.getSignature().getName();
        long startTime = System.nanoTime();

        TraceData trace = traceManager.startTrace(operationName).block();

        try {
            Object result = joinPoint.proceed();

            long duration = System.nanoTime() - startTime;
            if (trace != null) {
                trace.setAttribute("duration_ms", duration / 1_000_000.0);
                trace.setAttribute("component", "swarm");
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.COMPLETED).block();
            }

            return result;
        } catch (Throwable ex) {
            long duration = System.nanoTime() - startTime;
            if (trace != null) {
                trace.setAttribute("duration_ms", duration / 1_000_000.0);
                trace.setAttribute("error", ex.getClass().getSimpleName());
                traceManager.endTrace(trace.getTraceId(), TraceData.TraceStatus.FAILED).block();
            }
            throw ex;
        }
    }

    private void recordMetrics(String operationName, double durationMs, boolean success, String errorType) {
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("operation", operationName);
        metrics.put("duration_ms", durationMs);
        metrics.put("success", success);
        metrics.put("timestamp", Instant.now().toString());
        if (errorType != null) {
            metrics.put("error_type", errorType);
        }

        log.debug("性能指标: {}", metrics);
    }
}