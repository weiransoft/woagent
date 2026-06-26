package com.weiransoft.woagent.business;

import com.weiransoft.woagent.business.config.BusinessTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.concurrent.TimeUnit;

/**
 * 业务层集成测试基类
 * 
 * 特点：
 * 1. 使用 CleanTestApplication，不进行自动组件扫描
 * 2. 使用 BusinessTestConfiguration，提供必要的 Stub Bean
 * 3. 不启动 Web 环境 (NONE)
 * 4. 适用于纯业务逻辑测试 (Service, Component)
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = IntegrationTestConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
    "spring.main.allow-bean-definition-overriding=true",
    "woagent.teams.enabled=true",
    "woagent.evolution.enabled=true",
    "woagent.mqtt.enabled=false",
    "woagent.security.enabled=false",
    "woagent.approval.enabled=true",
    "woagent.observability.enabled=true"
})
@Import(BusinessTestConfiguration.class)
@ActiveProfiles("test")
public abstract class AbstractBusinessIntegrationTest {

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    @BeforeEach
    public void setUp() {
        logger.info("========== 开始测试: {} ==========", getClass().getSimpleName());
    }

    @AfterEach
    public void tearDown() {
        logger.info("========== 结束测试: {} ==========", getClass().getSimpleName());
    }

    protected void waitFor(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("等待被中断", e);
        }
    }

    // ========== 断言辅助方法 (复制自 BaseIntegrationTest) ==========

    protected void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    protected void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }

    protected void assertNotNull(Object object, String message) {
        if (object == null) {
            throw new AssertionError(message);
        }
    }

    protected void assertNull(Object object, String message) {
        if (object != null) {
            throw new AssertionError(message);
        }
    }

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
