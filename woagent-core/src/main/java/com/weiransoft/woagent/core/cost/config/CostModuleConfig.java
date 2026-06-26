package com.weiransoft.woagent.core.cost.config;

import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;
import com.weiransoft.woagent.core.cost.model.BudgetConfig;
import com.weiransoft.woagent.core.cost.model.ModelPricing;
import com.weiransoft.woagent.core.cost.model.ProviderPricing;
import com.weiransoft.woagent.core.cost.service.CostMetricsService;
import com.weiransoft.woagent.core.cost.service.CostStorage;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Configuration
@ConditionalOnProperty(name = "WoAgent.cost.enabled", havingValue = "true", matchIfMissing = true)
public class CostModuleConfig {

    @Value("${WoAgent.cost.enabled:true}")
    private boolean enabled;

    @Value("${WoAgent.cost.default-currency:USD}")
    private String defaultCurrency;

    @Value("${WoAgent.cost.budget.currency:USD}")
    private String budgetCurrency;

    @Value("${WoAgent.cost.budget.daily-limit:10.0}")
    private double dailyLimit;

    @Value("${WoAgent.cost.budget.monthly-limit:300.0}")
    private double monthlyLimit;

    @Value("${WoAgent.cost.budget.warning-threshold:80.0}")
    private double warningThreshold;

    @Value("${WoAgent.cost.budget.allow-override:false}")
    private boolean allowOverride;

    @Value("${WoAgent.cost.budget.auto-switch-provider:true}")
    private boolean autoSwitchProvider;

    @Value("${WoAgent.cost.budget.fallback-providers:anthropic,google}")
    private String[] fallbackProviders;

    @Bean
    public CostTracker costTracker(CostStorage costStorage, com.weiransoft.woagent.core.cache.CacheService cacheService, CostMetricsService costMetricsService) {
        CostTracker tracker = new CostTracker(costStorage, cacheService);
        
        tracker.setEnabled(enabled);
        tracker.setDefaultCurrency(Currency.fromCode(defaultCurrency));
        tracker.setCostMetricsService(costMetricsService);
        
        BudgetConfig budgetConfig = createBudgetConfig();
        tracker.setBudgetConfig(budgetConfig);
        
        registerDefaultProviderPricing(tracker);
        
        return tracker;
    }

    private BudgetConfig createBudgetConfig() {
        BudgetConfig config = new BudgetConfig();
        config.setCurrency(Currency.fromCode(budgetCurrency));
        config.setDailyLimit(BigDecimal.valueOf(dailyLimit));
        config.setMonthlyLimit(BigDecimal.valueOf(monthlyLimit));
        config.setWarningThreshold(warningThreshold);
        config.setAllowOverride(allowOverride);
        config.setAutoSwitchProvider(autoSwitchProvider);
        config.setFallbackProviders(Arrays.asList(fallbackProviders));
        return config;
    }

    private void registerDefaultProviderPricing(CostTracker tracker) {
        ProviderPricing openaiPricing = createOpenAIPricing();
        tracker.registerProviderPricing(openaiPricing);

        ProviderPricing anthropicPricing = createAnthropicPricing();
        tracker.registerProviderPricing(anthropicPricing);

        ProviderPricing googlePricing = createGooglePricing();
        tracker.registerProviderPricing(googlePricing);

        ProviderPricing glmPricing = createGLMPricing();
        tracker.registerProviderPricing(glmPricing);

        ProviderPricing kimiPricing = createKimiPricing();
        tracker.registerProviderPricing(kimiPricing);

        ProviderPricing minimaxPricing = createMiniMaxPricing();
        tracker.registerProviderPricing(minimaxPricing);

        ProviderPricing ollamaPricing = createOllamaPricing();
        tracker.registerProviderPricing(ollamaPricing);
    }

    private ProviderPricing createOpenAIPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("openai");
        pricing.setEnabled(true);
        pricing.setPriority(1);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.USD);
        pricing.setInputTokenPrice(new BigDecimal("0.0015"));
        pricing.setOutputTokenPrice(new BigDecimal("0.002"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing gpt4 = new ModelPricing();
        gpt4.setInputTokenPrice(new BigDecimal("0.03"));
        gpt4.setOutputTokenPrice(new BigDecimal("0.06"));
        modelPricingMap.put("gpt-4", gpt4);

        ModelPricing gpt4o = new ModelPricing();
        gpt4o.setInputTokenPrice(new BigDecimal("0.005"));
        gpt4o.setOutputTokenPrice(new BigDecimal("0.015"));
        modelPricingMap.put("gpt-4o", gpt4o);

        ModelPricing gpt4Turbo = new ModelPricing();
        gpt4Turbo.setInputTokenPrice(new BigDecimal("0.01"));
        gpt4Turbo.setOutputTokenPrice(new BigDecimal("0.03"));
        modelPricingMap.put("gpt-4-turbo", gpt4Turbo);

        ModelPricing gpt35Turbo = new ModelPricing();
        gpt35Turbo.setInputTokenPrice(new BigDecimal("0.0015"));
        gpt35Turbo.setOutputTokenPrice(new BigDecimal("0.002"));
        modelPricingMap.put("gpt-3.5-turbo", gpt35Turbo);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createAnthropicPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("anthropic");
        pricing.setEnabled(true);
        pricing.setPriority(2);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.USD);
        pricing.setInputTokenPrice(new BigDecimal("0.0008"));
        pricing.setOutputTokenPrice(new BigDecimal("0.0024"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing claude3Opus = new ModelPricing();
        claude3Opus.setInputTokenPrice(new BigDecimal("0.015"));
        claude3Opus.setOutputTokenPrice(new BigDecimal("0.075"));
        modelPricingMap.put("claude-3-opus", claude3Opus);

        ModelPricing claude3Sonnet = new ModelPricing();
        claude3Sonnet.setInputTokenPrice(new BigDecimal("0.003"));
        claude3Sonnet.setOutputTokenPrice(new BigDecimal("0.015"));
        modelPricingMap.put("claude-3-sonnet", claude3Sonnet);

        ModelPricing claude3Haiku = new ModelPricing();
        claude3Haiku.setInputTokenPrice(new BigDecimal("0.00025"));
        claude3Haiku.setOutputTokenPrice(new BigDecimal("0.00125"));
        modelPricingMap.put("claude-3-haiku", claude3Haiku);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createGooglePricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("google");
        pricing.setEnabled(true);
        pricing.setPriority(3);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.USD);
        pricing.setInputTokenPrice(new BigDecimal("0.0005"));
        pricing.setOutputTokenPrice(new BigDecimal("0.0015"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing geminiPro = new ModelPricing();
        geminiPro.setInputTokenPrice(new BigDecimal("0.0005"));
        geminiPro.setOutputTokenPrice(new BigDecimal("0.0015"));
        modelPricingMap.put("gemini-pro", geminiPro);

        ModelPricing geminiUltra = new ModelPricing();
        geminiUltra.setInputTokenPrice(new BigDecimal("0.0015"));
        geminiUltra.setOutputTokenPrice(new BigDecimal("0.0045"));
        modelPricingMap.put("gemini-ultra", geminiUltra);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createGLMPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("glm");
        pricing.setEnabled(true);
        pricing.setPriority(4);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.CNY);
        pricing.setInputTokenPrice(new BigDecimal("0.001"));
        pricing.setOutputTokenPrice(new BigDecimal("0.001"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing glm4 = new ModelPricing();
        glm4.setInputTokenPrice(new BigDecimal("0.01"));
        glm4.setOutputTokenPrice(new BigDecimal("0.01"));
        modelPricingMap.put("glm-4", glm4);

        ModelPricing glm3Turbo = new ModelPricing();
        glm3Turbo.setInputTokenPrice(new BigDecimal("0.0005"));
        glm3Turbo.setOutputTokenPrice(new BigDecimal("0.0005"));
        modelPricingMap.put("glm-3-turbo", glm3Turbo);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createKimiPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("kimi");
        pricing.setEnabled(true);
        pricing.setPriority(5);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.CNY);
        pricing.setInputTokenPrice(new BigDecimal("0.0012"));
        pricing.setOutputTokenPrice(new BigDecimal("0.0012"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing kimiMoonshot = new ModelPricing();
        kimiMoonshot.setInputTokenPrice(new BigDecimal("0.012"));
        kimiMoonshot.setOutputTokenPrice(new BigDecimal("0.012"));
        modelPricingMap.put("kimi-moonshot", kimiMoonshot);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createMiniMaxPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("minimax");
        pricing.setEnabled(true);
        pricing.setPriority(6);
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.CNY);
        pricing.setInputTokenPrice(new BigDecimal("0.0008"));
        pricing.setOutputTokenPrice(new BigDecimal("0.0008"));

        Map<String, ModelPricing> modelPricingMap = new HashMap<>();
        
        ModelPricing abab65 = new ModelPricing();
        abab65.setInputTokenPrice(new BigDecimal("0.008"));
        abab65.setOutputTokenPrice(new BigDecimal("0.008"));
        modelPricingMap.put("abab-6.5", abab65);

        pricing.setModelPricing(modelPricingMap);
        return pricing;
    }

    private ProviderPricing createOllamaPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("ollama");
        pricing.setEnabled(true);
        pricing.setPriority(7);
        pricing.setBillingMode(BillingMode.REQUEST_BASED);
        pricing.setCurrency(Currency.USD);
        pricing.setRequestPrice(BigDecimal.ZERO);

        return pricing;
    }
}
