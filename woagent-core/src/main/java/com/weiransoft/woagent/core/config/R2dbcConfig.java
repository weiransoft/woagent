package com.weiransoft.woagent.core.config;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * R2DBC 响应式数据库配置
 * 
 * 仅在 R2DBC 驱动和 ConnectionFactory Bean 存在时生效。
 * 测试环境中通常不配置 R2DBC 数据源，此配置不会被激活。
 * 
 * @author WoAgent Team
 * @since 2026-06-13
 */
@Configuration
@ConditionalOnClass(DatabaseClient.class)
public class R2dbcConfig {

    /**
     * R2DBC 仓库启用配置
     * 仅在 ConnectionFactory Bean 存在时激活
     */
    @Configuration
    @ConditionalOnSingleCandidate(ConnectionFactory.class)
    @EnableR2dbcRepositories(
        basePackages = "com.weiransoft.woagent.core.repository.r2dbc"
    )
    @EnableTransactionManagement
    static class R2dbcRepositoryConfiguration {
        
        /**
         * 响应式事务管理器
         */
        @Bean
        public ReactiveTransactionManager r2dbcTransactionManager(ConnectionFactory connectionFactory) {
            return new R2dbcTransactionManager(connectionFactory);
        }

        /**
         * DatabaseClient - 响应式数据库客户端
         */
        @Bean
        public DatabaseClient databaseClient(ConnectionFactory connectionFactory) {
            return DatabaseClient.create(connectionFactory);
        }
    }
}
