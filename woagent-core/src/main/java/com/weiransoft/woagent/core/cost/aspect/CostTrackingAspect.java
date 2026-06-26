package com.weiransoft.woagent.core.cost.aspect;

import com.weiransoft.woagent.core.cost.annotation.TrackCost;
import com.weiransoft.woagent.core.cost.model.*;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.cost.service.TokenCounter;
import com.weiransoft.woagent.core.connector.ConnectorResponse;
import com.weiransoft.woagent.core.provider.ModelProvider;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 成本跟踪切面
 * 使用 AOP 自动跟踪 API 调用的成本
 */
@Aspect
@Component
public class CostTrackingAspect {
    
    private static final Logger logger = LoggerFactory.getLogger(CostTrackingAspect.class);
    
    private final CostTracker costTracker;
    private final Map<String, ModelProvider> providerMap;
    private final TokenCounter tokenCounter;

    /**
     * 构造函数，通过构造器注入依赖
     * @param costTracker 成本跟踪器
     * @param providerMap 供应商映射
     * @param tokenCounter Token计数器
     */
    public CostTrackingAspect(CostTracker costTracker, 
                               Map<String, ModelProvider> providerMap,
                               TokenCounter tokenCounter) {
        this.costTracker = costTracker;
        this.providerMap = providerMap;
        this.tokenCounter = tokenCounter;
    }

    /**
     * 环绕通知：拦截标记了 @TrackCost 的方法
     */
    @Around("@annotation(trackCost)")
    public Object trackCost(ProceedingJoinPoint joinPoint, TrackCost trackCost) throws Throwable {
        // 检查成本跟踪是否启用
        if (!costTracker.isEnabled()) {
            return joinPoint.proceed();
        }
        
        // 获取方法签名
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String[] paramNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();
        
        // 创建成本上下文
        CostContext context = createCostContext(joinPoint, trackCost, paramNames, args);
        
        // 检查预算
        if (trackCost.checkBudget()) {
            BudgetCheckResult budgetResult = checkBudget(context);
            
            if (budgetResult.isExceeded()) {
                handleBudgetExceeded(budgetResult, context);
                return createErrorResponse(budgetResult.getWarningMessage());
            }
            
            if (budgetResult.isWarning()) {
                logger.warn("Budget warning: {}", budgetResult.getWarningMessage());
            }
        }
        
        // 记录请求时间
        LocalDateTime requestTime = LocalDateTime.now();
        
        try {
            // 执行目标方法
            Object result = joinPoint.proceed();
            
            // 处理响应式返回
            if (result instanceof Mono) {
                return handleReactiveResponse((Mono<?>) result, context, requestTime);
            } else {
                // 处理同步返回
                handleSyncResponse(result, context, requestTime);
                return result;
            }
        } catch (Exception e) {
            // 记录失败
            handleFailure(e, context, requestTime);
            throw e;
        }
    }
    
    /**
     * 创建成本上下文
     */
    private CostContext createCostContext(ProceedingJoinPoint joinPoint, TrackCost trackCost, String[] paramNames, Object[] args) {
        CostContext context = new CostContext();
        
        // 从注解或参数中获取供应商名称
        String providerName = trackCost.providerName();
        if (providerName.isEmpty()) {
            // 尝试从目标对象中获取
            Object target = joinPoint.getTarget();
            if (target instanceof ModelProvider) {
                providerName = ((ModelProvider) target).getProviderName();
            } else {
                // 尝试从参数中获取
                for (int i = 0; i < paramNames.length; i++) {
                    if ("providerName".equals(paramNames[i]) && args[i] instanceof String) {
                        providerName = (String) args[i];
                        break;
                    }
                }
            }
        }
        context.setProviderName(providerName);
        
        // 从参数中获取模型名称
        String modelNameParam = trackCost.modelNameParam();
        for (int i = 0; i < paramNames.length; i++) {
            if (modelNameParam.equals(paramNames[i]) && args[i] instanceof String) {
                context.setModelName((String) args[i]);
                break;
            }
        }
        
        // 生成会话 ID
        context.setSessionId(generateSessionId());
        
        // 存储参数映射
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i < paramNames.length; i++) {
            params.put(paramNames[i], args[i]);
        }
        context.setParams(params);
        
        return context;
    }
    
    /**
     * 检查预算
     */
    private BudgetCheckResult checkBudget(CostContext context) {
        // 估算 token 数量（这里简化处理，实际应该根据输入内容估算）
        int estimatedInputTokens = estimateInputTokens(context);
        int estimatedOutputTokens = estimateOutputTokens(context);
        
        return costTracker.checkBudget(
            context.getProviderName(),
            context.getModelName(),
            estimatedInputTokens,
            estimatedOutputTokens
        );
    }
    
    /**
     * 处理预算超出
     */
    private void handleBudgetExceeded(BudgetCheckResult budgetResult, CostContext context) {
        logger.error("Budget exceeded: {}", budgetResult.getWarningMessage());
        
        // 如果启用了自动切换供应商
        if (budgetResult.shouldSwitchProvider()) {
            String suggestedProvider = budgetResult.getSuggestedProvider();
            if (suggestedProvider != null) {
                logger.info("Switching to fallback provider: {}", suggestedProvider);
                costTracker.setCurrentProvider(suggestedProvider);
            }
        }
    }
    
    /**
     * 处理响应式响应
     */
    private Mono<?> handleReactiveResponse(Mono<?> response, CostContext context, LocalDateTime requestTime) {
        return response
            .doOnSuccess(result -> {
                if (result instanceof ConnectorResponse) {
                    ConnectorResponse connectorResponse = (ConnectorResponse) result;
                    handleConnectorResponse(connectorResponse, context, requestTime);
                }
            })
            .doOnError(error -> handleFailure(error, context, requestTime));
    }
    
    /**
     * 处理同步响应
     */
    private void handleSyncResponse(Object result, CostContext context, LocalDateTime requestTime) {
        if (result instanceof ConnectorResponse) {
            ConnectorResponse connectorResponse = (ConnectorResponse) result;
            handleConnectorResponse(connectorResponse, context, requestTime);
        }
    }
    
    /**
     * 处理 Connector 响应
     */
    private void handleConnectorResponse(ConnectorResponse response, CostContext context, LocalDateTime requestTime) {
        // 创建成本记录
        CostRecord record = createCostRecord(context, requestTime);
        
        // 从响应中提取 token 使用情况
        if (response.getMetadata() != null) {
            Map<String, Object> metadata = response.getMetadata();
            
            if (metadata.containsKey("inputTokens")) {
                record.setInputTokens(((Number) metadata.get("inputTokens")).intValue());
            }
            if (metadata.containsKey("outputTokens")) {
                record.setOutputTokens(((Number) metadata.get("outputTokens")).intValue());
            }
            if (metadata.containsKey("totalTokens")) {
                record.setTotalTokens(((Number) metadata.get("totalTokens")).intValue());
            }
        }
        
        // 如果响应中没有 token 信息，使用估算值
        if (record.getInputTokens() == null) {
            record.setInputTokens(estimateInputTokens(context));
        }
        if (record.getOutputTokens() == null) {
            record.setOutputTokens(estimateOutputTokens(context));
        }
        
        // 计算成本
        calculateCost(record);
        
        // 设置响应时间
        record.setResponseTime(LocalDateTime.now());
        
        // 记录使用情况
        boolean success = costTracker.recordUsage(record);
        
        if (success) {
            logger.debug("Cost recorded: provider={}, model={}, cost={}", 
                record.getProviderName(), 
                record.getModelName(), 
                record.getTotalCost());
        }
    }
    
    /**
     * 处理失败
     */
    private void handleFailure(Throwable error, CostContext context, LocalDateTime requestTime) {
        // 创建成本记录
        CostRecord record = createCostRecord(context, requestTime);
        
        // 标记为失败
        record.setSuccess(false);
        record.setErrorMessage(error.getMessage());
        
        // 使用估算的 token 数量
        record.setInputTokens(estimateInputTokens(context));
        record.setOutputTokens(0); // 失败时没有输出
        
        // 计算成本（仅计算输入成本）
        calculateInputCost(record);
        
        // 设置响应时间
        record.setResponseTime(LocalDateTime.now());
        
        // 记录使用情况
        costTracker.recordUsage(record);
        
        logger.error("Cost tracking failed: {}", error.getMessage());
    }
    
    /**
     * 创建成本记录
     */
    private CostRecord createCostRecord(CostContext context, LocalDateTime requestTime) {
        CostRecord record = new CostRecord();
        record.setId(UUID.randomUUID().toString());
        record.setSessionId(context.getSessionId());
        record.setProviderName(context.getProviderName());
        record.setModelName(context.getModelName());
        record.setRequestTime(requestTime);
        record.setSuccess(true);
        
        // 获取供应商定价
        ProviderPricing pricing = costTracker.getProviderPricing(context.getProviderName());
        if (pricing != null) {
            record.setBillingMode(pricing.getBillingMode());
            record.setCurrency(pricing.getCurrency());
            
            ModelPricing modelPricing = pricing.getModelPricing(context.getModelName());
            if (modelPricing != null) {
                record.setInputTokenPrice(modelPricing.getInputTokenPrice());
                record.setOutputTokenPrice(modelPricing.getOutputTokenPrice());
            }
        }
        
        return record;
    }
    
    /**
     * 计算成本
     */
    private void calculateCost(CostRecord record) {
        ProviderPricing pricing = costTracker.getProviderPricing(record.getProviderName());
        if (pricing == null) {
            return;
        }
        
        BigDecimal cost = pricing.calculateCost(
            record.getModelName(),
            record.getInputTokens() != null ? record.getInputTokens() : 0,
            record.getOutputTokens() != null ? record.getOutputTokens() : 0
        );
        
        record.setTotalCost(cost);
        
        // 分别计算输入和输出成本
        ModelPricing modelPricing = pricing.getModelPricing(record.getModelName());
        if (modelPricing != null) {
            if (record.getInputTokens() != null) {
                record.setInputCost(modelPricing.calculateInputCost(record.getInputTokens()));
            }
            if (record.getOutputTokens() != null) {
                record.setOutputCost(modelPricing.calculateOutputCost(record.getOutputTokens()));
            }
        }
    }
    
    /**
     * 计算输入成本
     */
    private void calculateInputCost(CostRecord record) {
        ProviderPricing pricing = costTracker.getProviderPricing(record.getProviderName());
        if (pricing == null) {
            return;
        }
        
        ModelPricing modelPricing = pricing.getModelPricing(record.getModelName());
        if (modelPricing != null && record.getInputTokens() != null) {
            record.setInputCost(modelPricing.calculateInputCost(record.getInputTokens()));
            record.setTotalCost(record.getInputCost());
        }
    }
    
    /**
     * 估算输入 token 数量
     * 
     * 使用 TokenCounter 服务进行精确的 token 计数
     * 
     * @param context 成本上下文
     * @return 输入 token 数量
     */
    private int estimateInputTokens(CostContext context) {
        Object input = context.getParams().get("input");
        if (input instanceof String) {
            return tokenCounter.countInputTokens((String) input, context.getModelName());
        }
        
        logger.debug("无法从参数中提取输入文本，使用默认估算值: context={}", context);
        return 100;
    }
    
    /**
     * 估算输出 token 数量
     * 
     * 注意：输出 token 的估算是不准确的，建议在实际响应后使用真实的 token 数量
     * 这里提供一个保守的估算值用于预算检查
     * 
     * @param context 成本上下文
     * @return 输出 token 数量
     */
    private int estimateOutputTokens(CostContext context) {
        Object input = context.getParams().get("input");
        if (input instanceof String) {
            String inputText = (String) input;
            // 基于输入长度估算输出长度，使用保守的估算策略
            // 假设输出长度约为输入长度的 50%，但不超过 1000 个字符
            int estimatedOutputLength = Math.min(inputText.length() / 2, 1000);
            String estimatedOutput = inputText.substring(0, Math.min(estimatedOutputLength, inputText.length()));
            
            int outputTokens = tokenCounter.countOutputTokens(estimatedOutput, context.getModelName());
            logger.debug("输出 token 估算: model={}, estimatedOutputLength={}, estimatedTokens={}", 
                context.getModelName(), estimatedOutputLength, outputTokens);
            
            return outputTokens;
        }
        
        logger.debug("无法从参数中提取输入文本，使用默认输出 token 估算值: context={}", context);
        return 200;
    }
    
    /**
     * 生成会话 ID
     */
    private String generateSessionId() {
        return UUID.randomUUID().toString();
    }
    
    /**
     * 创建错误响应
     */
    private Object createErrorResponse(String message) {
        // 返回一个错误响应
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("error", true);
        errorResponse.put("message", message);
        return errorResponse;
    }
    
    /**
     * 成本上下文
     * 内部类，用于存储成本跟踪的上下文信息
     */
    private static class CostContext {
        private String sessionId;
        private String providerName;
        private String modelName;
        private Map<String, Object> params;
        
        public String getSessionId() {
            return sessionId;
        }
        
        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }
        
        public String getProviderName() {
            return providerName;
        }
        
        public void setProviderName(String providerName) {
            this.providerName = providerName;
        }
        
        public String getModelName() {
            return modelName;
        }
        
        public void setModelName(String modelName) {
            this.modelName = modelName;
        }
        
        public Map<String, Object> getParams() {
            return params;
        }
        
        public void setParams(Map<String, Object> params) {
            this.params = params;
        }
    }
}
