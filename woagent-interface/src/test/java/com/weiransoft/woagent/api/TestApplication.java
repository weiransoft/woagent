package com.weiransoft.woagent.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;

/**
 * 测试应用配置类
 * 为 @WebFluxTest 提供 @SpringBootConfiguration 注解
 * 放在 com.weiransoft.woagent.api 包下，作为所有子包测试的父级配置
 * 
 * 启用自动配置但排除安全相关的自动配置，
 * 让 @WebFluxTest 仅加载指定的 Controller 和 WebFlux 基础设施
 * 
 * @author woagent
 */
@SpringBootConfiguration
@EnableAutoConfiguration(exclude = {ReactiveSecurityAutoConfiguration.class})
public class TestApplication {
    public static void main(String[] args) {
        SpringApplication.run(TestApplication.class, args);
    }
}