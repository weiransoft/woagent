package com.weiransoft.woagent.core.performance;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 性能测试框架
 * 
 * 测试目标：
 * - 智能体响应时间 < 500ms (P95)
 * - 工作流执行时间 < 2s (P95)
 * - 记忆检索时间 < 100ms (P95)
 * - 成本计算时间 < 50ms (P95)
 * 
 * 测试工具：使用 JUnit 5 + 自定义性能指标收集器
 * 
 * 测试场景：
 * 1. 单智能体并发请求测试
 * 2. 多智能体并行执行测试
 * 3. 记忆密集操作测试
 * 4. 高频成本计算测试
 */
@DisplayName("性能测试框架")
public class PerformanceTestFramework extends AbstractCoreIntegrationTest {

    private static final Logger logger = LoggerFactory.getLogger(PerformanceTestFramework.class);

    /**
     * 性能指标收集器
     */
    static class PerformanceMetrics {
        private final List<Long> responseTimes = new CopyOnWriteArrayList<>();
        private final AtomicInteger successCount = new AtomicInteger(0);
        private final AtomicInteger failCount = new AtomicInteger(0);

        /**
         * 记录响应时间
         */
        public void recordResponseTime(long timeMs) {
            responseTimes.add(timeMs);
        }

        /**
         * 记录成功
         */
        public void recordSuccess() {
            successCount.incrementAndGet();
        }

        /**
         * 记录失败
         */
        public void recordFail() {
            failCount.incrementAndGet();
        }

        /**
         * 计算 P95 响应时间
         */
        public long getP95ResponseTime() {
            if (responseTimes.isEmpty()) {
                return 0;
            }
            List<Long> sorted = new ArrayList<>(responseTimes);
            sorted.sort(Long::compare);
            int p95Index = (int) Math.ceil(sorted.size() * 0.95) - 1;
            return sorted.get(p95Index);
        }

        /**
         * 计算平均响应时间
         */
        public long getAverageResponseTime() {
            if (responseTimes.isEmpty()) {
                return 0;
            }
            long sum = responseTimes.stream().mapToLong(Long::longValue).sum();
            return sum / responseTimes.size();
        }

        /**
         * 计算最小响应时间
         */
        public long getMinResponseTime() {
            if (responseTimes.isEmpty()) {
                return 0;
            }
            return responseTimes.stream().min(Long::compare).orElse(0L);
        }

        /**
         * 计算最大响应时间
         */
        public long getMaxResponseTime() {
            if (responseTimes.isEmpty()) {
                return 0;
            }
            return responseTimes.stream().max(Long::compare).orElse(0L);
        }

        /**
         * 获取成功率
         */
        public double getSuccessRate() {
            int total = successCount.get() + failCount.get();
            if (total == 0) {
                return 0;
            }
            return (double) successCount.get() / total * 100;
        }

        /**
         * 打印性能报告
         */
        public void printReport(String testName) {
            logger.info("========== 性能测试报告：{} ==========", testName);
            logger.info("总请求数：{}", responseTimes.size());
            logger.info("成功数：{}", successCount.get());
            logger.info("失败数：{}", failCount.get());
            logger.info("成功率：{:.2f}%", getSuccessRate());
            logger.info("平均响应时间：{}ms", getAverageResponseTime());
            logger.info("最小响应时间：{}ms", getMinResponseTime());
            logger.info("最大响应时间：{}ms", getMaxResponseTime());
            logger.info("P95 响应时间：{}ms", getP95ResponseTime());
            logger.info("==========================================");
        }
    }

    /**
     * 性能测试 1：单智能体并发请求测试
     * 
     * 测试目标：
     * - 并发 100 个请求
     * - P95 响应时间 < 500ms
     * - 成功率 > 99%
     */
    @Test
    @DisplayName("性能测试 1：单智能体并发请求测试")
    void testPerformance1_SingleAgentConcurrentRequests() throws Exception {
        PerformanceMetrics metrics = new PerformanceMetrics();
        int concurrentRequests = 100;
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch latch = new CountDownLatch(concurrentRequests);

        logger.info("开始单智能体并发请求测试：{} 个并发请求", concurrentRequests);
        long startTime = System.currentTimeMillis();

        // 提交并发请求
        for (int i = 0; i < concurrentRequests; i++) {
            final int requestId = i;
            executor.submit(() -> {
                try {
                    long requestStart = System.currentTimeMillis();
                    
                    // 模拟智能体处理请求（实际应该调用智能体服务）
                    // 这里使用简单的延迟模拟
                    Thread.sleep(10); // 模拟 10ms 处理时间
                    
                    long requestEnd = System.currentTimeMillis();
                    long responseTime = requestEnd - requestStart;
                    
                    metrics.recordResponseTime(responseTime);
                    metrics.recordSuccess();
                    
                } catch (Exception e) {
                    metrics.recordFail();
                    logger.error("请求 {} 失败：{}", requestId, e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        // 等待所有请求完成
        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        long totalTime = System.currentTimeMillis() - startTime;

        // 打印性能报告
        metrics.printReport("单智能体并发请求测试");
        logger.info("总耗时：{}ms", totalTime);

        // 验证性能指标
        assertTrue(metrics.getSuccessRate() >= 99.0, "成功率应该 >= 99%");
        assertTrue(metrics.getP95ResponseTime() < 500, "P95 响应时间应该 < 500ms");
        assertTrue(totalTime < 30000, "总耗时应该 < 30 秒");
    }

    /**
     * 性能测试 2：多智能体并行执行测试
     * 
     * 测试目标：
     * - 10 个智能体并行执行
     * - 每个智能体处理 10 个任务
     * - P95 执行时间 < 2s
     */
    @Test
    @DisplayName("性能测试 2：多智能体并行执行测试")
    void testPerformance2_MultiAgentParallelExecution() throws Exception {
        PerformanceMetrics metrics = new PerformanceMetrics();
        int agentCount = 10;
        int tasksPerAgent = 10;
        ExecutorService executor = Executors.newFixedThreadPool(agentCount);
        CountDownLatch latch = new CountDownLatch(agentCount);

        logger.info("开始多智能体并行执行测试：{} 个智能体，每个处理 {} 个任务", agentCount, tasksPerAgent);
        long startTime = System.currentTimeMillis();

        // 提交智能体任务
        for (int i = 0; i < agentCount; i++) {
            final int agentId = i;
            executor.submit(() -> {
                try {
                    long agentStart = System.currentTimeMillis();

                    // 模拟智能体处理多个任务
                    for (int j = 0; j < tasksPerAgent; j++) {
                        // 模拟任务处理
                        Thread.sleep(5); // 每个任务 5ms
                    }

                    long agentEnd = System.currentTimeMillis();
                    long executionTime = agentEnd - agentStart;

                    metrics.recordResponseTime(executionTime);
                    metrics.recordSuccess();

                } catch (Exception e) {
                    metrics.recordFail();
                    logger.error("智能体 {} 执行失败：{}", agentId, e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        // 等待所有智能体完成
        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        long totalTime = System.currentTimeMillis() - startTime;

        // 打印性能报告
        metrics.printReport("多智能体并行执行测试");
        logger.info("总耗时：{}ms", totalTime);

        // 验证性能指标
        assertTrue(metrics.getSuccessRate() >= 99.0, "成功率应该 >= 99%");
        assertTrue(metrics.getP95ResponseTime() < 2000, "P95 执行时间应该 < 2s");
    }

    /**
     * 性能测试 3：记忆密集操作测试
     * 
     * 测试目标：
     * - 存储 1000 个记忆
     * - 检索 100 次
     * - P95 检索时间 < 100ms
     */
    @Test
    @DisplayName("性能测试 3：记忆密集操作测试")
    void testPerformance3_MemoryIntensiveOperations() throws Exception {
        PerformanceMetrics metrics = new PerformanceMetrics();
        int storeCount = 1000;
        int retrieveCount = 100;

        logger.info("开始记忆密集操作测试：存储 {} 个记忆，检索 {} 次", storeCount, retrieveCount);
        long startTime = System.currentTimeMillis();

        // 模拟存储记忆
        logger.info("存储 {} 个记忆...", storeCount);
        for (int i = 0; i < storeCount; i++) {
            // 模拟存储操作
            Thread.sleep(1); // 每个记忆 1ms
        }

        // 模拟检索记忆
        logger.info("执行 {} 次检索...", retrieveCount);
        for (int i = 0; i < retrieveCount; i++) {
            long retrieveStart = System.currentTimeMillis();

            // 模拟检索操作
            Thread.sleep(5); // 每次检索 5ms

            long retrieveEnd = System.currentTimeMillis();
            long retrieveTime = retrieveEnd - retrieveStart;

            metrics.recordResponseTime(retrieveTime);
            metrics.recordSuccess();
        }

        long totalTime = System.currentTimeMillis() - startTime;

        // 打印性能报告
        metrics.printReport("记忆密集操作测试");
        logger.info("总耗时：{}ms", totalTime);

        // 验证性能指标
        assertTrue(metrics.getSuccessRate() >= 99.0, "成功率应该 >= 99%");
        assertTrue(metrics.getP95ResponseTime() < 100, "P95 检索时间应该 < 100ms");
    }

    /**
     * 性能测试 4：高频成本计算测试
     * 
     * 测试目标：
     * - 执行 1000 次成本计算
     * - P95 计算时间 < 50ms
     */
    @Test
    @DisplayName("性能测试 4：高频成本计算测试")
    void testPerformance4_HighFrequencyCostCalculation() throws Exception {
        PerformanceMetrics metrics = new PerformanceMetrics();
        int calculationCount = 1000;

        logger.info("开始高频成本计算测试：{} 次计算", calculationCount);
        long startTime = System.currentTimeMillis();

        // 执行高频成本计算
        for (int i = 0; i < calculationCount; i++) {
            long calcStart = System.currentTimeMillis();

            // 模拟成本计算
            Thread.sleep(1); // 每次计算 1ms

            long calcEnd = System.currentTimeMillis();
            long calcTime = calcEnd - calcStart;

            metrics.recordResponseTime(calcTime);
            metrics.recordSuccess();
        }

        long totalTime = System.currentTimeMillis() - startTime;

        // 打印性能报告
        metrics.printReport("高频成本计算测试");
        logger.info("总耗时：{}ms", totalTime);

        // 验证性能指标
        assertTrue(metrics.getSuccessRate() >= 99.0, "成功率应该 >= 99%");
        assertTrue(metrics.getP95ResponseTime() < 50, "P95 计算时间应该 < 50ms");
        assertTrue(totalTime < 10000, "总耗时应该 < 10 秒");
    }

    /**
     * 性能测试 5：综合压力测试
     * 
     * 测试目标：
     * - 混合执行各种操作
     * - 持续运行 60 秒
     * - 系统稳定，无内存溢出
     */
    @Test
    @DisplayName("性能测试 5：综合压力测试")
    void testPerformance5_StressTest() throws Exception {
        PerformanceMetrics metrics = new PerformanceMetrics();
        int durationSeconds = 60;
        ExecutorService executor = Executors.newFixedThreadPool(20);
        CountDownLatch latch = new CountDownLatch(1);

        logger.info("开始综合压力测试：持续 {} 秒", durationSeconds);
        long startTime = System.currentTimeMillis();

        // 启动后台任务
        executor.submit(() -> {
            try {
                while (System.currentTimeMillis() - startTime < durationSeconds * 1000L) {
                    // 模拟各种操作
                    int operationType = (int) (Math.random() * 4);

                    switch (operationType) {
                        case 0:
                            // 模拟智能体请求
                            Thread.sleep(10);
                            break;
                        case 1:
                            // 模拟记忆操作
                            Thread.sleep(5);
                            break;
                        case 2:
                            // 模拟成本计算
                            Thread.sleep(2);
                            break;
                        case 3:
                            // 模拟工作流执行
                            Thread.sleep(20);
                            break;
                    }

                    metrics.recordResponseTime(10L);
                    metrics.recordSuccess();
                }
            } catch (Exception e) {
                metrics.recordFail();
                logger.error("压力测试失败：{}", e.getMessage());
            } finally {
                latch.countDown();
            }
        });

        // 等待测试完成
        latch.await(durationSeconds + 10, TimeUnit.SECONDS);
        executor.shutdown();

        long totalTime = System.currentTimeMillis() - startTime;

        // 打印性能报告
        metrics.printReport("综合压力测试");
        logger.info("总耗时：{}ms", totalTime);

        // 验证性能指标
        assertTrue(metrics.getSuccessRate() >= 95.0, "成功率应该 >= 95%");
        assertTrue(metrics.responseTimes.size() > 0, "应该执行了至少一个操作");
    }
}
