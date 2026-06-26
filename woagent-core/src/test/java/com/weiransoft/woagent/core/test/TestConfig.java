package com.weiransoft.woagent.core.test;

import com.weiransoft.woagent.core.observability.trace.InMemoryTraceStore;
import com.weiransoft.woagent.core.observability.trace.TraceStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import java.util.Map;

/**
 * 测试环境配置
 * 为测试环境提供必要的 bean 配置
 */
@Configuration
@Profile("test")
public class TestConfig {

    /**
     * 创建内存版 TraceStore 用于测试
     */
    @Bean
    @Primary
    public TraceStore traceStore() {
        return new InMemoryTraceStore();
    }
}
