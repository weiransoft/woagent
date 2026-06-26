package com.weiransoft.woagent.core.observability.aspect;

import com.weiransoft.woagent.core.observability.Observer;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.ObserverFactory;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 方法可观测性切面
 * 实现 @Observe 注解的切面逻辑，支持 SpEL 表达式解析
 * 
 * 修复：
 * 1. 集成 Spring Expression Language (SpEL)
 * 2. 支持 #paramName 语法动态解析方法参数
 */
@Aspect
@Component("methodObservabilityAspect")
public class MethodObservabilityAspect {

    private static final Logger logger = LoggerFactory.getLogger(MethodObservabilityAspect.class);

    private final Observer observer;
    private final TraceContextManager traceContextManager;

    /**
     * SpEL 表达式解析器
     */
    private final ExpressionParser spelParser;

    /**
     * 参数名发现器，用于获取方法参数名称
     */
    private final ParameterNameDiscoverer parameterNameDiscoverer;

    public MethodObservabilityAspect(ObserverFactory observerFactory, TraceContextManager traceContextManager) {
        this.observer = observerFactory.createDefaultObserver();
        this.traceContextManager = traceContextManager;
        this.spelParser = new SpelExpressionParser();
        this.parameterNameDiscoverer = new DefaultParameterNameDiscoverer();
        logger.info("MethodObservabilityAspect initialized with TraceContextManager and SpEL support");
    }

    @Around("@annotation(observe)")
    public Object observe(ProceedingJoinPoint joinPoint, Observe observe) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String[] paramNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();

        Map<String, Object> paramMap = buildParamMap(paramNames, args);
        Instant startTime = Instant.now();

        // 获取或生成 TraceID，并设置到上下文中
        String traceId = traceContextManager.getTraceId();
        String spanId = traceContextManager.beginSpan(method.getName());

        try {
            recordStartEvent(observe, method, paramMap, traceId, spanId, joinPoint);
            Object result = joinPoint.proceed();
            recordSuccessEvent(observe, method, paramMap, result, startTime, traceId, spanId, joinPoint);
            return result;
        } catch (Throwable throwable) {
            if (observe.recordException()) {
                recordErrorEvent(observe, method, paramMap, throwable, startTime, traceId, spanId, joinPoint);
            }
            throw throwable;
        } finally {
            traceContextManager.endSpan();
        }
    }

    private Map<String, Object> buildParamMap(String[] paramNames, Object[] args) {
        Map<String, Object> paramMap = new HashMap<>();
        if (paramNames != null && args != null) {
            for (int i = 0; i < paramNames.length && i < args.length; i++) {
                paramMap.put(paramNames[i], args[i]);
            }
        }
        return paramMap;
    }

    private void recordStartEvent(Observe observe, Method method, Map<String, Object> paramMap,
                                  String traceId, String spanId, ProceedingJoinPoint joinPoint) {
        ObserverEvent event = buildEvent(observe, method, paramMap, traceId, spanId, joinPoint);
        if (event != null) {
            observer.recordEvent(event);
            logger.debug("Recorded start event: {} (traceId={}, spanId={})", event.getEventType(), traceId, spanId);
        }
    }

    private void recordSuccessEvent(Observe observe, Method method, 
                                    Map<String, Object> paramMap, Object result, Instant startTime,
                                    String traceId, String spanId, ProceedingJoinPoint joinPoint) {
        ObserverEvent event = buildEvent(observe, method, paramMap, traceId, spanId, joinPoint);
        if (event != null) {
            if (observe.recordDuration()) {
                long durationMs = Duration.between(startTime, Instant.now()).toMillis();
                event.setDurationMs(durationMs);
            }
            if (observe.recordReturnValue() && result != null) {
                Map<String, Object> metadata = event.getMetadata();
                if (metadata == null) {
                    metadata = new HashMap<>();
                }
                metadata.put("returnValue", result);
                event.setMetadata(metadata);
            }
            observer.recordEvent(event);
            logger.debug("Recorded success event: {} (traceId={}, spanId={})", event.getEventType(), traceId, spanId);
        }
    }

    private void recordErrorEvent(Observe observe, Method method, 
                                  Map<String, Object> paramMap, Throwable throwable, Instant startTime,
                                  String traceId, String spanId, ProceedingJoinPoint joinPoint) {
        ObserverEvent event = new ObserverEvent(
                observe.eventType(),
                buildMessage(observe, method, paramMap, joinPoint),
                getSource(observe, method)
        );
        event.setTraceId(traceId);
        event.setSpanId(spanId);
        event.setError(throwable.getMessage());
        if (observe.recordDuration()) {
            long durationMs = Duration.between(startTime, Instant.now()).toMillis();
            event.setDurationMs(durationMs);
        }
        extractContextIds(event, observe, paramMap);
        observer.recordEvent(event);
        logger.error("Recorded error event: {} (traceId={}, spanId={})", throwable.getMessage(), traceId, spanId);
    }

    private ObserverEvent buildEvent(Observe observe, Method method, Map<String, Object> paramMap,
                                     String traceId, String spanId, ProceedingJoinPoint joinPoint) {
        ObserverEvent event = new ObserverEvent(
                observe.eventType(),
                buildMessage(observe, method, paramMap, joinPoint),
                getSource(observe, method)
        );

        event.setTraceId(traceId);
        event.setSpanId(spanId);

        if (observe.recordParameters()) {
            Map<String, Object> metadata = new HashMap<>(paramMap);
            event.setMetadata(metadata);
        }

        extractContextIds(event, observe, paramMap);
        return event;
    }

    /**
     * 构建事件消息
     * 修复：支持 SpEL 表达式解析，允许使用 #paramName 引用方法参数
     * 
     * SpEL 使用示例：
     * - message = "执行工具: #toolName" -> 解析为 "执行工具: myTool"
     * - message = "处理任务 #taskId, 提供者: #provider" -> 动态替换参数值
     * - message = "用户 #userId 的请求" -> 替换 userId 参数值
     * 
     * @param observe Observe 注解
     * @param method 目标方法
     * @param paramMap 参数映射
     * @param joinPoint 连接点
     * @return 解析后的消息字符串
     */
    private String buildMessage(Observe observe, Method method, Map<String, Object> paramMap,
                                ProceedingJoinPoint joinPoint) {
        String message = observe.message();
        if (message.isEmpty()) {
            return method.getName();
        }

        // 检查消息中是否包含 SpEL 表达式（以 # 开头的变量引用）
        if (message.contains("#")) {
            try {
                // 构建 SpEL 评估上下文
                EvaluationContext context = buildSpelContext(method, joinPoint, paramMap);
                // 解析 SpEL 表达式中的 #paramName 引用
                String resolved = resolveSpelExpressions(message, context);
                logger.debug("SpEL 消息解析: '{}' -> '{}'", message, resolved);
                return resolved;
            } catch (Exception e) {
                logger.warn("SpEL 消息解析失败，使用原始消息: {} - {}", message, e.getMessage());
                return message;
            }
        }

        return message;
    }

    /**
     * 构建 SpEL 评估上下文
     * 将方法参数注册到 SpEL 上下文中，支持 #paramName 引用
     * 
     * @param method 目标方法
     * @param joinPoint 连接点
     * @param paramMap 参数映射
     * @return SpEL 评估上下文
     */
    private EvaluationContext buildSpelContext(Method method, ProceedingJoinPoint joinPoint,
                                              Map<String, Object> paramMap) {
        MethodBasedEvaluationContext context = new MethodBasedEvaluationContext(
                joinPoint.getTarget(),
                method,
                joinPoint.getArgs(),
                parameterNameDiscoverer
        );

        // 将参数名和值注册到上下文中
        for (Map.Entry<String, Object> entry : paramMap.entrySet()) {
            context.setVariable(entry.getKey(), entry.getValue());
        }

        return context;
    }

    /**
     * 解析消息中的 SpEL 表达式
     * 将 #paramName 替换为实际的参数值
     * 
     * @param message 包含 SpEL 表达式的消息
     * @param context SpEL 评估上下文
     * @return 解析后的消息
     */
    private String resolveSpelExpressions(String message, EvaluationContext context) {
        // 使用正则匹配 #variableName 模式并逐一替换
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("#(\\w+)");
        java.util.regex.Matcher matcher = pattern.matcher(message);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String variableName = matcher.group(1);
            try {
                // 从上下文中获取变量值
                Object value = spelParser.parseExpression("#" + variableName).getValue(context);
                String replacement = (value != null) ? value.toString() : "null";
                // 转义替换字符串中的特殊字符
                replacement = java.util.regex.Matcher.quoteReplacement(replacement);
                matcher.appendReplacement(sb, replacement);
            } catch (Exception e) {
                logger.debug("SpEL 变量解析失败: #{} - {}", variableName, e.getMessage());
                // 保留原始表达式
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(matcher.group(0)));
            }
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    private String getSource(Observe observe, Method method) {
        String source = observe.source();
        if (source.isEmpty()) {
            return method.getDeclaringClass().getSimpleName();
        }
        return source;
    }

    private void extractContextIds(ObserverEvent event, Observe observe, Map<String, Object> paramMap) {
        String agentId = extractId(observe.agentIdParam(), "agentId", paramMap);
        if (agentId != null) {
            event.setAgentId(agentId);
        }

        String sessionId = extractId(observe.sessionIdParam(), "sessionId", paramMap);
        if (sessionId != null) {
            event.setSessionId(sessionId);
        }

        String taskId = extractId(observe.taskIdParam(), "taskId", paramMap);
        if (taskId != null) {
            event.setTaskId(taskId);
        }

        String provider = extractId(observe.providerParam(), "provider", paramMap);
        if (provider != null) {
            event.setProvider(provider);
        }

        String model = extractId(observe.modelParam(), "model", paramMap);
        if (model != null) {
            event.setModel(model);
        }
    }

    private String extractId(String paramName, String defaultName, Map<String, Object> paramMap) {
        String name = paramName.isEmpty() ? defaultName : paramName;
        Object value = paramMap.get(name);
        if (value instanceof String) {
            return (String) value;
        }
        return null;
    }
}
