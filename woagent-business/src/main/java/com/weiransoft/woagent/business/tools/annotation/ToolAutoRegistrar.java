package com.weiransoft.woagent.business.tools.annotation;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 工具自动注册器
 * 扫描带有 @RegisterTool 注解的工具类并自动注册到工具注册表
 * 
 * 设计说明：
 * - 使用 ApplicationReadyEvent 统一触发注册，避免 BeanPostProcessor 中的重复注册风险
 * - 添加注册状态跟踪，确保每个工具只注册一次
 * - 支持手动触发重新注册
 */
@Component
public class ToolAutoRegistrar implements ApplicationContextAware {

    private static final Logger logger = LoggerFactory.getLogger(ToolAutoRegistrar.class);

    /**
     * 应用上下文
     */
    private ApplicationContext applicationContext;

    /**
     * 工具注册表
     */
    private final ToolRegistry toolRegistry;

    /**
     * 已注册工具名称集合，用于防止重复注册
     */
    private final Set<String> registeredToolNames;

    /**
     * 注册状态标志
     */
    private volatile boolean registrationCompleted = false;

    /**
     * 构造方法
     * @param toolRegistry 工具注册表
     */
    public ToolAutoRegistrar(ToolRegistry toolRegistry) {
        this.toolRegistry = toolRegistry;
        this.registeredToolNames = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    /**
     * 应用启动完成后统一触发工具注册
     * 使用 ApplicationReadyEvent 确保所有 Bean 都已初始化完成
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (registrationCompleted) {
            logger.debug("工具注册已完成，跳过重复注册");
            return;
        }
        
        registerAllTools();
        registrationCompleted = true;
    }

    /**
     * 注册单个工具
     * 
     * @param tool 工具实例
     * @param annotation 注册注解
     * @return 是否注册成功
     */
    private boolean registerTool(Tool tool, RegisterTool annotation) {
        String toolName = tool.getName();
        
        // 检查是否已在本次启动中注册过
        if (registeredToolNames.contains(toolName)) {
            logger.debug("工具已在本次启动中注册，跳过: {}", toolName);
            return false;
        }
        
        // 检查工具是否已存在于注册表中
        if (toolRegistry.exists(toolName).block()) {
            logger.debug("工具已存在于注册表中，跳过: {}", toolName);
            registeredToolNames.add(toolName);
            return false;
        }

        logger.info("自动注册工具: {} (类别: {}, 版本: {})", 
                toolName, 
                annotation.category(), 
                annotation.version());

        try {
            // 注册工具到注册表
            Boolean success = toolRegistry.register(tool).block();
            if (Boolean.TRUE.equals(success)) {
                registeredToolNames.add(toolName);
                logger.info("工具注册成功: {}", toolName);
                return true;
            } else {
                logger.warn("工具注册返回失败: {}", toolName);
                return false;
            }
        } catch (Exception e) {
            logger.error("工具注册失败: {}，错误: {}", toolName, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 扫描并注册所有带 @RegisterTool 注解的工具
     * 该方法可在应用启动时自动调用，也可手动触发
     */
    public void registerAllTools() {
        logger.info("开始扫描并注册所有带 @RegisterTool 注解的工具");

        try {
            // 获取所有实现了 Tool 接口的 bean
            Map<String, Tool> toolBeans = applicationContext.getBeansOfType(Tool.class);
            
            // 过滤出带有 @RegisterTool 注解的工具
            List<Tool> toolsToRegister = toolBeans.values().stream()
                    .filter(tool -> AnnotationUtils.findAnnotation(tool.getClass(), RegisterTool.class) != null)
                    .collect(Collectors.toList());

            logger.info("发现 {} 个带有 @RegisterTool 注解的工具", toolsToRegister.size());

            // 统计注册结果
            int successCount = 0;
            int skipCount = 0;
            int failCount = 0;

            // 注册工具
            for (Tool tool : toolsToRegister) {
                RegisterTool annotation = AnnotationUtils.findAnnotation(tool.getClass(), RegisterTool.class);
                if (annotation != null) {
                    String toolName = tool.getName();
                    
                    // 跳过已注册的工具
                    if (registeredToolNames.contains(toolName)) {
                        skipCount++;
                        continue;
                    }
                    
                    boolean success = registerTool(tool, annotation);
                    if (success) {
                        successCount++;
                    } else {
                        failCount++;
                    }
                }
            }

            logger.info("工具自动注册完成: 成功={}, 跳过={}, 失败={}", 
                    successCount, skipCount, failCount);
        } catch (Exception e) {
            logger.error("扫描和注册工具失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取已注册工具数量
     * 
     * @return 已注册工具数量
     */
    public int getRegisteredToolCount() {
        return registeredToolNames.size();
    }

    /**
     * 检查注册是否已完成
     * 
     * @return 注册是否已完成
     */
    public boolean isRegistrationCompleted() {
        return registrationCompleted;
    }

    /**
     * 重置注册状态（仅用于测试）
     */
    public void resetRegistrationState() {
        registeredToolNames.clear();
        registrationCompleted = false;
        logger.info("工具注册状态已重置");
    }
}
