package com.weiransoft.woagent.core.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 上下文性能监控器测试
 */
@SpringBootTest
@ActiveProfiles("test")
class ContextMetricsCollectorTest {

    @Autowired
    private ContextMetricsCollector metricsCollector;

    @BeforeEach
    void setUp() {
        metricsCollector.reset();
    }

    @Test
    @DisplayName("验证操作耗时记录")
    void testRecordOperationDuration() {
        Instant start = metricsCollector.startOperation("test_operation");
        
        // 模拟操作耗时
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        metricsCollector.endOperation("test_operation", start);
        
        // 验证平均耗时大于 0
        double avgDuration = metricsCollector.getAverageDuration("test_operation");
        assertTrue(avgDuration >= 10.0, "平均耗时应该大于等于 10ms");
    }

    @Test
    @DisplayName("验证缓存命中率统计")
    void testCacheHitRate() {
        // 记录 5 次命中
        for (int i = 0; i < 5; i++) {
            metricsCollector.recordCacheHit();
        }
        
        // 记录 5 次未命中
        for (int i = 0; i < 5; i++) {
            metricsCollector.recordCacheMiss();
        }
        
        // 验证命中率约为 50%
        double hitRate = metricsCollector.getCacheHitRate();
        assertEquals(0.5, hitRate, 0.01);
    }

    @Test
    @DisplayName("验证上下文大小记录")
    void testRecordContextSize() {
        metricsCollector.recordContextSize("global", 1024);
        metricsCollector.recordContextSize("task", 512);
        
        // 验证大小记录正确
        assertEquals(1024, metricsCollector.getContextSize("global"));
        assertEquals(512, metricsCollector.getContextSize("task"));
    }

    @Test
    @DisplayName("验证操作次数统计")
    void testOperationCount() {
        // 记录 10 次操作
        for (int i = 0; i < 10; i++) {
            Instant start = metricsCollector.startOperation("count_test");
            metricsCollector.endOperation("count_test", start);
        }
        
        // 验证操作次数
        long count = metricsCollector.getOperationCount("count_test");
        assertEquals(10, count);
    }

    @Test
    @DisplayName("验证性能报告生成")
    void testGenerateReport() {
        // 记录一些数据
        metricsCollector.recordCacheHit();
        metricsCollector.recordCacheMiss();
        metricsCollector.recordContextSize("test", 100);
        
        Instant start = metricsCollector.startOperation("report_test");
        metricsCollector.endOperation("report_test", start);
        
        // 生成报告
        String report = metricsCollector.generateReport();
        
        // 验证报告不为空且包含预期内容
        assertNotNull(report);
        assertTrue(report.contains("上下文性能监控报告"));
        assertTrue(report.contains("缓存统计"));
    }

    @Test
    @DisplayName("验证重置功能")
    void testReset() {
        // 记录一些数据
        metricsCollector.recordCacheHit();
        metricsCollector.recordContextSize("test", 100);
        
        // 重置
        metricsCollector.reset();
        
        // 验证重置后数据清空
        assertEquals(0.0, metricsCollector.getCacheHitRate());
        assertEquals(0, metricsCollector.getContextSize("test"));
    }

    @Test
    @DisplayName("验证过滤操作记录")
    void testRecordFilterOperation() {
        metricsCollector.recordFilterOperation("TECHNICAL", 1000, 500);
        
        // 验证操作被记录
        long count = metricsCollector.getOperationCount("filter_TECHNICAL");
        assertEquals(1, count);
    }

    @Test
    @DisplayName("验证同步操作记录")
    void testRecordSyncOperation() {
        metricsCollector.recordSyncOperation("task-123", 50);
        
        // 验证同步耗时被记录
        double avgDuration = metricsCollector.getAverageDuration("sync");
        assertEquals(50.0, avgDuration, 0.01);
    }

    @Test
    @DisplayName("验证持久化操作记录")
    void testRecordPersistOperation() {
        metricsCollector.recordPersistOperation("user-123", 100);
        
        // 验证持久化耗时被记录
        double avgDuration = metricsCollector.getAverageDuration("persist");
        assertEquals(100.0, avgDuration, 0.01);
    }

    @Test
    @DisplayName("验证运行时长统计")
    void testUptimeSeconds() {
        long uptime1 = metricsCollector.getUptimeSeconds();
        
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        long uptime2 = metricsCollector.getUptimeSeconds();
        
        // 验证运行时长增加
        assertTrue(uptime2 >= uptime1);
    }

    @Test
    @DisplayName("验证每秒操作数计算")
    void testOperationsPerSecond() {
        // 记录操作
        for (int i = 0; i < 5; i++) {
            Instant start = metricsCollector.startOperation("ops_test");
            metricsCollector.endOperation("ops_test", start);
        }
        
        // 计算每秒操作数
        double ops = metricsCollector.getOperationsPerSecond("ops_test");
        
        // 验证每秒操作数大于等于 0
        assertTrue(ops >= 0.0);
    }

    @Test
    @DisplayName("验证日志报告生成")
    void testLogReport() {
        // 记录一些数据
        metricsCollector.recordCacheHit();
        metricsCollector.recordCacheMiss();
        
        // 验证日志报告生成不抛出异常
        assertDoesNotThrow(() -> metricsCollector.logReport());
    }

    @Test
    @DisplayName("验证多次重置")
    void testMultipleResets() {
        // 多次重置不应该抛出异常
        assertDoesNotThrow(() -> {
            metricsCollector.reset();
            metricsCollector.reset();
            metricsCollector.reset();
        });
    }

    @Test
    @DisplayName("验证空操作名称处理")
    void testEmptyOperationName() {
        Instant start = metricsCollector.startOperation("");
        metricsCollector.endOperation("", start);
        
        // 验证不会抛出异常
        assertDoesNotThrow(() -> metricsCollector.getAverageDuration(""));
    }

    @Test
    @DisplayName("验证 null 处理")
    void testNullHandling() {
        // 验证获取不存在的操作数据
        assertEquals(0.0, metricsCollector.getAverageDuration("non_existent"));
        assertEquals(0, metricsCollector.getOperationCount("non_existent"));
        assertEquals(0, metricsCollector.getContextSize("non_existent"));
    }
}
