package com.weiransoft.woagent.core.cost.service;

import com.weiransoft.woagent.core.cost.config.LLMBudgetConfigManager;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * LLM 预算管理服务
 * 
 * 功能：
 * 1. 自动包装所有已注册的 LLM 服务为预算感知服务
 * 2. 提供统一的预算检查接口
 * 3. 支持动态启用/禁用预算管理
 * 
 * @author WoAgent
 * @version 1.0
 */
@Component
public class LLMBudgetService {
    
    private static final Logger logger = LoggerFactory.getLogger(LLMBudgetService.class);
    
    /**
     * LLM 服务管理器
     */
    private final LLMServiceManager llmServiceManager;
    
    /**
     * 预算管理器
     */
    private final LLMBudgetManager budgetManager;
    
    /**
     * 预算配置管理器
     */
    private final LLMBudgetConfigManager budgetConfigManager;
    
    /**
     * 已包装的预算感知服务列表
     */
    private final List<BudgetAwareLLMService> wrappedServices;
    
    /**
     * 是否启用预算管理
     */
    private boolean budgetEnabled;
    
    /**
     * 构造函数
     */
    public LLMBudgetService(LLMServiceManager llmServiceManager,
                           LLMBudgetManager budgetManager,
                           LLMBudgetConfigManager budgetConfigManager) {
        this.llmServiceManager = llmServiceManager;
        this.budgetManager = budgetManager;
        this.budgetConfigManager = budgetConfigManager;
        this.wrappedServices = new ArrayList<>();
        this.budgetEnabled = true;
        
        logger.info("LLM 预算管理服务初始化完成");
    }
    
    /**
     * 初始化：包装所有已注册的 LLM 服务
     */
    @PostConstruct
    public void init() {
        logger.info("开始包装 LLM 服务...");
        
        // 获取所有已注册的服务
        List<String> serviceNames = llmServiceManager.getServiceNames();
        
        for (String serviceName : serviceNames) {
            Optional<LLMService> serviceOpt = llmServiceManager.getService(serviceName);
            if (serviceOpt.isPresent()) {
                LLMService service = serviceOpt.get();
                
                // 提取供应商名称（从服务名称中）
                String providerName = extractProviderName(serviceName, service);
                
                // 包装为预算感知服务
                BudgetAwareLLMService wrappedService = new BudgetAwareLLMService(
                    service, budgetManager, providerName);
                
                wrappedServices.add(wrappedService);
                logger.info("包装 LLM 服务：{} -> {} (provider={})", 
                    serviceName, wrappedService.getName(), providerName);
            }
        }
        
        logger.info("LLM 服务包装完成，共包装 {} 个服务", wrappedServices.size());
    }
    
    /**
     * 从服务名称中提取供应商名称
     */
    private String extractProviderName(String serviceName, LLMService service) {
        // 尝试从服务名称中提取
        if (serviceName.contains("aliyun")) {
            return "aliyun";
        } else if (serviceName.contains("openai")) {
            return "openai";
        } else if (serviceName.contains("moka")) {
            return "moka";
        } else if (serviceName.contains("ollama")) {
            return "ollama";
        }
        
        // 默认使用服务类型
        return service.getType().name().toLowerCase();
    }
    
    /**
     * 获取预算感知的 LLM 服务
     * 
     * @param serviceName 服务名称
     * @return 预算感知服务，如果不存在则返回空
     */
    public Optional<BudgetAwareLLMService> getBudgetAwareService(String serviceName) {
        return wrappedServices.stream()
            .filter(s -> s.getName().contains(serviceName))
            .findFirst();
    }
    
    /**
     * 获取所有预算感知服务
     * 
     * @return 预算感知服务列表
     */
    public List<BudgetAwareLLMService> getAllBudgetAwareServices() {
        return new ArrayList<>(wrappedServices);
    }
    
    /**
     * 启用预算管理
     */
    public void enableBudget() {
        this.budgetEnabled = true;
        budgetConfigManager.setEnabled(true);
        logger.info("预算管理已启用");
    }
    
    /**
     * 禁用预算管理
     */
    public void disableBudget() {
        this.budgetEnabled = false;
        budgetConfigManager.setEnabled(false);
        logger.info("预算管理已禁用");
    }
    
    /**
     * 检查预算管理是否启用
     * 
     * @return 是否启用
     */
    public boolean isBudgetEnabled() {
        return budgetEnabled;
    }
    
    /**
     * 获取预算管理器
     * 
     * @return 预算管理器
     */
    public LLMBudgetManager getBudgetManager() {
        return budgetManager;
    }
    
    /**
     * 获取预算配置管理器
     * 
     * @return 预算配置管理器
     */
    public LLMBudgetConfigManager getBudgetConfigManager() {
        return budgetConfigManager;
    }
    
    /**
     * 获取预算健康状态
     * 
     * @return 健康状态报告
     */
    public String getBudgetHealthStatus() {
        return budgetManager.getHealthStatus();
    }
    
    /**
     * 获取当日预算使用率
     * 
     * @return 使用率百分比
     */
    public double getDailyBudgetUsage() {
        return budgetManager.getDailyBudgetUsage();
    }
    
    /**
     * 获取当日调用次数使用率
     * 
     * @return 使用率百分比
     */
    public double getDailyCallLimitUsage() {
        return budgetManager.getDailyCallLimitUsage();
    }
}
