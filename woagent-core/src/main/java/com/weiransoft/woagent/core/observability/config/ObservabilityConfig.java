package com.weiransoft.woagent.core.observability.config;

import com.weiransoft.woagent.core.observability.AlertManager;
import com.weiransoft.woagent.core.observability.ObserverFactory;
import com.weiransoft.woagent.core.observability.trace.SQLiteTraceStore;
import com.weiransoft.woagent.core.observability.trace.TraceManager;
import com.weiransoft.woagent.core.observability.trace.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 可观测性模块配置类
 * 用于配置可观测性相关的 Bean
 * 
 * 修复：
 * 1. 添加 @EnableScheduling 启用定时任务
 * 2. 注册 AlertManager 为 Spring Bean
 */
@Configuration
@EnableScheduling
public class ObservabilityConfig {

    private static final Logger logger = LoggerFactory.getLogger(ObservabilityConfig.class);

    /**
     * SQLite 数据库路径，默认使用用户目录下的 WoAgent_traces.db
     */
    @Value("${observability.trace.sqlite.path:${user.dir}/WoAgent_traces.db}")
    private String sqlitePath;

    /**
     * 创建观察者工厂 Bean
     * @return 观察者工厂实例
     */
    @Bean
    public ObserverFactory observerFactory() {
        return new ObserverFactory();
    }

    /**
     * 创建追踪存储 Bean
     * 使用 SQLite 持久化存储
     * @return 追踪存储实例
     */
    @Bean
    public TraceStore traceStore() {
        logger.info("初始化 SQLite TraceStore，路径：{}", sqlitePath);
        return new SQLiteTraceStore(sqlitePath);
    }

    /**
     * 创建追踪管理器 Bean
     * @param traceStore 追踪存储
     * @return 追踪管理器实例
     */
    @Bean
    public TraceManager traceManager(TraceStore traceStore) {
        return new TraceManager(traceStore);
    }

    /**
     * 创建告警管理器 Bean
     * 修复：将 AlertManager 注册为 Spring Bean，支持定时调度告警规则评估
     * 
     * @return 告警管理器实例
     */
    @Bean
    public AlertManager alertManager() {
        logger.info("初始化 AlertManager，启用定时告警规则评估");
        return new AlertManager();
    }
}
