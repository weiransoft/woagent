package com.weiransoft.woagent.core.jpa;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * 响应式JPA配置
 * 启用切面和配置相关的Bean
 */
@Configuration
@EnableAspectJAutoProxy
public class ReactiveJpaConfig {

    /**
     * 创建ReactiveJpaExecutor Bean
     * @return ReactiveJpaExecutor实例
     */
    @Bean
    public ReactiveJpaExecutor reactiveJpaExecutor() {
        return new ReactiveJpaExecutor();
    }

    /**
     * 创建ReactiveJpaOperationAspect Bean
     * @return ReactiveJpaOperationAspect实例
     */
    @Bean
    public ReactiveJpaOperationAspect reactiveJpaOperationAspect() {
        return new ReactiveJpaOperationAspect();
    }
}
