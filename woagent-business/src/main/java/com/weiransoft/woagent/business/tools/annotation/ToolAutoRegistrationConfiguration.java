package com.weiransoft.woagent.business.tools.annotation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 工具自动注册配置类
 * 在应用启动时初始化工具自动注册器
 */
@Component
public class ToolAutoRegistrationConfiguration implements ApplicationListener<ContextRefreshedEvent> {

    private static final Logger logger = LoggerFactory.getLogger(ToolAutoRegistrationConfiguration.class);

    /**
     * 工具自动注册器
     */
    private final ToolAutoRegistrar toolAutoRegistrar;

    /**
     * 构造方法，通过构造器注入依赖
     * @param toolAutoRegistrar 工具自动注册器
     */
    public ToolAutoRegistrationConfiguration(ToolAutoRegistrar toolAutoRegistrar) {
        this.toolAutoRegistrar = toolAutoRegistrar;
    }

    /**
     * 应用上下文刷新事件监听器
     * @param event 上下文刷新事件
     */
    @Override
    @EventListener(ContextRefreshedEvent.class)
    public void onApplicationEvent(ContextRefreshedEvent event) {
        logger.info("应用上下文刷新，开始自动注册工具");
        
        try {
            // 注册所有工具
            toolAutoRegistrar.registerAllTools();
            logger.info("工具自动注册完成");
        } catch (Exception e) {
            logger.error("工具自动注册失败: {}", e.getMessage(), e);
        }
    }
}
