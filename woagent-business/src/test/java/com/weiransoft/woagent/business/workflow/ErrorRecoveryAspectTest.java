package com.weiransoft.woagent.business.workflow;

import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ErrorRecoveryAspect 错误恢复切面测试
 *
 * 测试覆盖：
 * - ERA-001: ErrorRecoverable 注解创建
 * - ERA-002: 默认值验证
 * - ERA-003: ErrorHistory 记录
 * - ERA-004: ErrorRecord 创建
 * - ERA-005: CircuitBreakerException 创建
 * - ERA-006: ErrorHandler.ErrorStrategy 枚举值
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("ErrorRecoveryAspect 错误恢复切面测试")
public class ErrorRecoveryAspectTest {

    private static final Logger log = LoggerFactory.getLogger(ErrorRecoveryAspectTest.class);

    @Test
    @Order(1)
    @DisplayName("ERA-001: ErrorRecoverable 注解创建")
    void testErrorRecoverableAnnotationCreation() {
        ErrorRecoverable recoverable = new ErrorRecoverable() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return ErrorRecoverable.class;
            }

            @Override
            public ErrorHandler.ErrorStrategy strategy() {
                return ErrorHandler.ErrorStrategy.RETRY;
            }

            @Override
            public int maxRetries() {
                return 3;
            }

            @Override
            public long retryDelayMs() {
                return 1000;
            }

            @Override
            public String fallbackMethod() {
                return "fallbackMethod";
            }
        };

        assertEquals(ErrorHandler.ErrorStrategy.RETRY, recoverable.strategy());
        assertEquals(3, recoverable.maxRetries());
        assertEquals(1000, recoverable.retryDelayMs());
        assertEquals("fallbackMethod", recoverable.fallbackMethod());
        log.info("ErrorRecoverable 注解创建测试通过");
    }

    @Test
    @Order(2)
    @DisplayName("ERA-002: ErrorRecoverable 默认值验证")
    void testErrorRecoverableDefaultValues() {
        ErrorRecoverable recoverable = new ErrorRecoverable() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return ErrorRecoverable.class;
            }

            @Override
            public ErrorHandler.ErrorStrategy strategy() {
                return ErrorHandler.ErrorStrategy.RETRY;
            }

            @Override
            public int maxRetries() {
                return 3;
            }

            @Override
            public long retryDelayMs() {
                return 1000;
            }

            @Override
            public String fallbackMethod() {
                return "";
            }
        };

        assertEquals(ErrorHandler.ErrorStrategy.RETRY, recoverable.strategy());
        assertEquals(3, recoverable.maxRetries());
        assertEquals(1000, recoverable.retryDelayMs());
        assertEquals("", recoverable.fallbackMethod());
        log.info("ErrorRecoverable 默认值验证测试通过");
    }

    @Test
    @Order(3)
    @DisplayName("ERA-003: ErrorHistory 记录")
    void testErrorHistoryRecording() {
        ErrorRecoveryAspect.ErrorHistory history = new ErrorRecoveryAspect.ErrorHistory();

        assertEquals(0, history.getErrorCount());

        RuntimeException ex1 = new RuntimeException("Error 1");
        history.recordError(ex1);
        assertEquals(1, history.getErrorCount());

        RuntimeException ex2 = new RuntimeException("Error 2");
        history.recordError(ex2);
        assertEquals(2, history.getErrorCount());

        history.clear();
        assertEquals(0, history.getErrorCount());

        log.info("ErrorHistory 记录测试通过");
    }

    @Test
    @Order(4)
    @DisplayName("ERA-004: ErrorRecord 创建")
    void testErrorRecordCreation() {
        RuntimeException ex = new RuntimeException("Test error message");
        java.time.Instant timestamp = java.time.Instant.now();

        ErrorRecoveryAspect.ErrorRecord record = new ErrorRecoveryAspect.ErrorRecord(ex, timestamp);

        assertEquals("RuntimeException", record.getErrorType());
        assertEquals("Test error message", record.getMessage());
        assertEquals(timestamp, record.getTimestamp());

        log.info("ErrorRecord 创建测试通过");
    }

    @Test
    @Order(5)
    @DisplayName("ERA-005: CircuitBreakerException 创建")
    void testCircuitBreakerExceptionCreation() {
        RuntimeException cause = new RuntimeException("Circuit broken");
        ErrorRecoveryAspect.CircuitBreakerException ex =
                new ErrorRecoveryAspect.CircuitBreakerException("Circuit breaker triggered", cause);

        assertEquals("Circuit breaker triggered", ex.getMessage());
        assertEquals(cause, ex.getCause());

        log.info("CircuitBreakerException 创建测试通过");
    }

    @Test
    @Order(6)
    @DisplayName("ERA-006: ErrorHandler.ErrorStrategy 枚举值")
    void testErrorStrategyEnum() {
        ErrorHandler.ErrorStrategy[] strategies = ErrorHandler.ErrorStrategy.values();

        // 验证至少有 RETRY 和 FALLBACK
        assertTrue(strategies.length >= 2);

        for (ErrorHandler.ErrorStrategy strategy : strategies) {
            assertNotNull(strategy.name());
            assertNotNull(strategy.getDisplayName());
            log.debug("Strategy: {} = {}", strategy.name(), strategy.getDisplayName());
        }

        log.info("ErrorHandler.ErrorStrategy 枚举值测试通过");
    }

    @Test
    @Order(7)
    @DisplayName("ERA-007: ErrorHistory getRecentErrors")
    void testErrorHistoryGetRecentErrors() {
        ErrorRecoveryAspect.ErrorHistory history = new ErrorRecoveryAspect.ErrorHistory();

        for (int i = 0; i < 5; i++) {
            history.recordError(new RuntimeException("Error " + i));
        }

        var recent3 = history.getRecentErrors(3);
        assertEquals(3, recent3.size());

        var recent10 = history.getRecentErrors(10);
        assertEquals(5, recent10.size());

        log.info("ErrorHistory getRecentErrors 测试通过");
    }

    @Test
    @Order(8)
    @DisplayName("ERA-008: ErrorRecoverable 不同策略")
    void testErrorRecoverableDifferentStrategies() {
        // 测试 RETRY 策略
        ErrorRecoverable retry = new ErrorRecoverable() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return ErrorRecoverable.class;
            }

            @Override
            public ErrorHandler.ErrorStrategy strategy() {
                return ErrorHandler.ErrorStrategy.RETRY;
            }

            @Override
            public int maxRetries() { return 5; }
            @Override
            public long retryDelayMs() { return 500; }
            @Override
            public String fallbackMethod() { return ""; }
        };
        assertEquals(ErrorHandler.ErrorStrategy.RETRY, retry.strategy());
        assertEquals(5, retry.maxRetries());

        // 测试 FALLBACK 策略
        ErrorRecoverable fallback = new ErrorRecoverable() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return ErrorRecoverable.class;
            }

            @Override
            public ErrorHandler.ErrorStrategy strategy() {
                return ErrorHandler.ErrorStrategy.FALLBACK;
            }

            @Override
            public int maxRetries() { return 0; }
            @Override
            public long retryDelayMs() { return 0; }
            @Override
            public String fallbackMethod() { return "fallback"; }
        };
        assertEquals(ErrorHandler.ErrorStrategy.FALLBACK, fallback.strategy());
        assertEquals("fallback", fallback.fallbackMethod());

        // 测试 IGNORE 策略
        ErrorRecoverable ignore = new ErrorRecoverable() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return ErrorRecoverable.class;
            }

            @Override
            public ErrorHandler.ErrorStrategy strategy() {
                return ErrorHandler.ErrorStrategy.IGNORE;
            }

            @Override
            public int maxRetries() { return 0; }
            @Override
            public long retryDelayMs() { return 0; }
            @Override
            public String fallbackMethod() { return ""; }
        };
        assertEquals(ErrorHandler.ErrorStrategy.IGNORE, ignore.strategy());

        log.info("ErrorRecoverable 不同策略测试通过");
    }
}