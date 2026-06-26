package com.weiransoft.woagent.api.aspect;

import com.weiransoft.woagent.common.models.Response;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

/**
 * API 安全管控切面
 * 实现统一的 API 安全管控机制
 */
@Aspect
@Component
public class ApiSecurityAspect {

    private static final Logger logger = LoggerFactory.getLogger(ApiSecurityAspect.class);

    /**
     * 定义切入点，匹配所有 API 控制器方法
     */
    @Pointcut("within(com.weiransoft.woagent.api.web..*)")
    public void apiController() {
    }

    /**
     * 环绕通知，处理 API 安全管控
     * @param joinPoint 连接点
     * @return 处理结果
     * @throws Throwable 异常
     */
    @Around("apiController()")
    public Object aroundApiMethod(ProceedingJoinPoint joinPoint) throws Throwable {
        String methodName = joinPoint.getSignature().getName();
        String className = joinPoint.getTarget().getClass().getName();
        Instant startTime = Instant.now();

        logger.debug("API 请求开始: {}.{}()", className, methodName);

        try {
            // 执行目标方法
            Object result = joinPoint.proceed();

            // 处理响应式结果
            if (result instanceof Mono) {
                return ((Mono<?>) result)
                        .doOnSuccess(response -> {
                            long duration = Duration.between(startTime, Instant.now()).toMillis();
                            logger.debug("API 请求成功: {}.{}() 耗时 {}ms", className, methodName, duration);
                        })
                        .doOnError(error -> {
                            long duration = Duration.between(startTime, Instant.now()).toMillis();
                            logger.error("API 请求失败: {}.{}() 耗时 {}ms, 错误: {}", 
                                    className, methodName, duration, error.getMessage());
                        });
            }

            long duration = Duration.between(startTime, Instant.now()).toMillis();
            logger.debug("API 请求成功: {}.{}() 耗时 {}ms", className, methodName, duration);
            return result;

        } catch (Exception e) {
            long duration = Duration.between(startTime, Instant.now()).toMillis();
            logger.error("API 请求异常: {}.{}() 耗时 {}ms, 错误: {}", 
                    className, methodName, duration, e.getMessage());
            
            // 返回统一的错误响应
            return Mono.just(Response.error("API 请求失败: " + e.getMessage()));
        }
    }
}
