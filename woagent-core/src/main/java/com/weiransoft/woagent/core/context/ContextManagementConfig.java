package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.context.backend.ContextBackend;
import com.weiransoft.woagent.core.context.backend.ContextBackendFactory;
import com.weiransoft.woagent.core.context.backend.SqliteContextBackend;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 上下文管理配置类
 * 配置双层上下文管理所需的所有 Spring Bean
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Configuration
public class ContextManagementConfig {

    /**
     * 配置 SQLite 上下文后端
     * 
     * @param jdbcTemplate 数据库模板
     * @return SQLite 后端实例
     */
    @Bean
    public SqliteContextBackend sqliteContextBackend(JdbcTemplate jdbcTemplate) {
        SqliteContextBackend backend = new SqliteContextBackend();
        // 通过反射设置 jdbcTemplate，因为字段是私有的
        try {
            java.lang.reflect.Field field = SqliteContextBackend.class.getDeclaredField("jdbcTemplate");
            field.setAccessible(true);
            field.set(backend, jdbcTemplate);
        } catch (Exception e) {
            throw new RuntimeException("设置 jdbcTemplate 失败", e);
        }
        return backend;
    }

    /**
     * 配置上下文后端工厂
     * 
     * @param backends 所有可用的后端
     * @return 后端工厂实例
     */
    @Bean
    public ContextBackendFactory contextBackendFactory() {
        ContextBackendFactory factory = new ContextBackendFactory();
        factory.init();
        return factory;
    }

    /**
     * 配置上下文过滤器
     * 
     * @return 上下文过滤器实例
     */
    @Bean
    public ContextFilter contextFilter() {
        return new ContextFilter();
    }

    /**
     * 配置上下文同步器
     * 
     * @return 上下文同步器实例
     */
    @Bean
    public ContextSynchronizer contextSynchronizer() {
        return new ContextSynchronizer();
    }

    /**
     * 配置性能监控器
     * 
     * @return 性能监控器实例
     */
    @Bean
    public ContextMetricsCollector contextMetricsCollector() {
        return new ContextMetricsCollector();
    }

    /**
     * 配置双层上下文管理器
     * 
     * @param contextSynchronizer 上下文同步器
     * @param contextFilter 上下文过滤器
     * @return 双层上下文管理器实例
     */
    @Bean
    public DualLayerContextManager dualLayerContextManager(
            ContextSynchronizer contextSynchronizer,
            ContextFilter contextFilter) {
        return new DualLayerContextManager(contextSynchronizer, contextFilter);
    }
}
