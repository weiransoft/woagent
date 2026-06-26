package com.weiransoft.woagent.core.test;

import com.weiransoft.woagent.core.TestApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.concurrent.TimeUnit;

/**
 * 核心模块集成测试基类
 * 
 * 特点：
 * 1. 使用 TestApplication
 * 2. 自动配置 SQLite 数据库 (通过 application-test.yaml)
 * 3. 不启动 Web 环境 (NONE)
 * 4. 适用于纯业务逻辑测试 (Service, Component)
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
public abstract class AbstractCoreIntegrationTest {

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
}
