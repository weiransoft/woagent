package com.weiransoft.woagent.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.concurrent.TimeUnit;

import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;

/**
 * 通用集成测试基类
 * 提供通用的测试配置和工具方法
 * 
 * 所有集成测试类都应该继承此基类，以获得：
 * - Spring Boot 测试环境自动配置
 * - WebTestClient 支持 (用于 WebFlux 测试)
 * - JSON 处理工具
 * - WireMock 支持 (用于 Mock 外部 HTTP 服务)
 * - 测试前后的生命周期管理
 * - 通用的测试工具方法
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(
    classes = com.weiransoft.woagent.common.TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.main.lazy-initialization=true"
)
@AutoConfigureWebTestClient
@AutoConfigureWireMock(port = 0)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    @Autowired(required = false)
    protected WebTestClient webTestClient;

    @Autowired
    protected ObjectMapper objectMapper;

    /**
     * 测试开始前的初始化
     */
    @BeforeEach
    public void setUp() {
        logger.info("========== 开始测试: {} ==========", getClass().getSimpleName());
    }

    /**
     * 测试结束后的清理
     */
    @AfterEach
    public void tearDown() {
        logger.info("========== 结束测试: {} ==========", getClass().getSimpleName());
    }

    /**
     * 等待异步操作完成
     * 
     * @param millis 等待毫秒数
     */
    protected void waitFor(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("等待被中断", e);
        }
    }

    /**
     * 断言条件为真，否则抛出 AssertionError
     * 
     * @param condition 条件
     * @param message 错误消息
     */
    protected void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /**
     * 断言条件为假，否则抛出 AssertionError
     * 
     * @param condition 条件
     * @param message 错误消息
     */
    protected void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }

    /**
     * 断言对象不为空
     * 
     * @param object 对象
     * @param message 错误消息
     */
    protected void assertNotNull(Object object, String message) {
        if (object == null) {
            throw new AssertionError(message);
        }
    }

    /**
     * 断言对象为空
     * 
     * @param object 对象
     * @param message 错误消息
     */
    protected void assertNull(Object object, String message) {
        if (object != null) {
            throw new AssertionError(message);
        }
    }

    /**
     * 断言两个对象相等
     * 
     * @param expected 期望值
     * @param actual 实际值
     * @param message 错误消息
     */
    protected void assertEquals(Object expected, Object actual, String message) {
        if (expected == null && actual == null) {
            return;
        }
        if (expected != null && expected.equals(actual)) {
            return;
        }
        throw new AssertionError(message + " - 期望: " + expected + ", 实际: " + actual);
    }
}
