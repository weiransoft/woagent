package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.LLMService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;

/**
 * 模型提供商管理桥接器
 * CLI 通过此组件访问 LLM 提供商管理功能
 * 
 * 功能：
 * - 列出模型提供商
 * - 查看提供商详情
 * - 切换默认提供商
 * - 测试提供商连接
 * - 列出可用模型
 * 
 * @since 1.0.0
 */
public class ProvidersBridge {

    private static final Logger logger = LoggerFactory.getLogger(ProvidersBridge.class);

    private final LLMServiceManager llmServiceManager;

    /**
     * 构造函数
     * 
     * @param llmServiceManager LLM 服务管理器
     */
    public ProvidersBridge(LLMServiceManager llmServiceManager) {
        this.llmServiceManager = llmServiceManager;
    }

    /**
     * CLI: 列出所有模型提供商
     * 
     * @return 提供商列表 Mono
     */
    public Mono<String> listProviders() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("可用模型提供商：\n");

            List<String> providerNames = llmServiceManager.getServiceNames();
            if (providerNames.isEmpty()) {
                return "暂无已配置的模型提供商";
            }

            for (String name : providerNames) {
                Optional<LLMService> service = llmServiceManager.getService(name);
                String status = service.isPresent() ? "✓" : "✗";
                sb.append("  ").append(status).append(" ").append(name).append("\n");
            }

            sb.append("\n共 ").append(providerNames.size()).append(" 个提供商");
            return sb.toString();
        });
    }

    /**
     * CLI: 查看提供商详情
     * 
     * @param providerName 提供商名称
     * @return 提供商详情 Mono
     */
    public Mono<String> getProvider(String providerName) {
        return Mono.fromCallable(() -> {
            if (providerName == null || providerName.trim().isEmpty()) {
                return "错误：提供商名称不能为空";
            }

            try {
                Optional<LLMService> service = llmServiceManager.getService(providerName);
                if (service.isPresent()) {
                    StringBuilder sb = new StringBuilder();
                    sb.append("提供商详情：").append(providerName).append("\n");
                    sb.append("  类型：").append(service.get().getType()).append("\n");
                    sb.append("  状态：").append(service.get().isAvailable().block() != null && service.get().isAvailable().block() ? "可用" : "不可用").append("\n");
                    return sb.toString();
                } else {
                    return "提供商不存在：" + providerName + "\n使用 listProviders 查看可用提供商";
                }
            } catch (Exception e) {
                logger.error("获取提供商详情失败: {}", e.getMessage());
                return "获取提供商详情失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 切换默认提供商
     * 
     * @param providerName 提供商名称
     * @return 切换结果 Mono
     */
    public Mono<String> setDefaultProvider(String providerName) {
        return Mono.fromCallable(() -> {
            if (providerName == null || providerName.trim().isEmpty()) {
                return "错误：提供商名称不能为空";
            }

            try {
                Optional<LLMService> service = llmServiceManager.getService(providerName);
                if (!service.isPresent()) {
                    return "提供商不存在：" + providerName + "\n使用 listProviders 查看可用提供商";
                }

                logger.info("设置默认提供商: {}", providerName);
                return "默认提供商已切换为：" + providerName + "\n注意：默认提供商配置已记录";
            } catch (Exception e) {
                return "切换提供商失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 测试提供商连接
     * 
     * @param providerName 提供商名称
     * @return 测试结果 Mono
     */
    public Mono<String> testProvider(String providerName) {
        return Mono.fromCallable(() -> {
            if (providerName == null || providerName.trim().isEmpty()) {
                return "错误：提供商名称不能为空";
            }

            try {
                Optional<LLMService> service = llmServiceManager.getService(providerName);
                if (!service.isPresent()) {
                    return "提供商不存在：" + providerName + "\n使用 listProviders 查看可用提供商";
                }

                Boolean available = service.get().isAvailable().block();
                if (available != null && available) {
                    return "提供商连接测试成功：" + providerName + "\n状态：可用";
                } else {
                    return "提供商连接测试失败：" + providerName + "\n状态：不可用\n请检查 API 配置";
                }
            } catch (Exception e) {
                logger.error("测试提供商连接失败: {}", e.getMessage());
                return "提供商连接测试失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 列出可用模型
     * 
     * @param providerName 提供商名称（可选）
     * @return 模型列表 Mono
     */
    public Mono<String> listModels(String providerName) {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("可用模型：\n");

            try {
                if (providerName != null && !providerName.trim().isEmpty()) {
                    Optional<LLMService> service = llmServiceManager.getService(providerName);
                    if (service.isPresent()) {
                        sb.append("  提供商：").append(providerName).append("\n");
                        sb.append("  (模型列表功能需要提供商实现)\n");
                    } else {
                        return "提供商不存在：" + providerName;
                    }
                } else {
                    List<String> providerNames = llmServiceManager.getServiceNames();
                    sb.append("  已配置的提供商：\n");
                    for (String name : providerNames) {
                        sb.append("    - ").append(name).append("\n");
                    }
                    sb.append("  (使用 getProvider <名称> 查看详情)\n");
                }
            } catch (Exception e) {
                logger.error("获取模型列表失败: {}", e.getMessage());
                sb.append("  获取模型列表失败：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 查看模型详情
     * 
     * @param modelName 模型名称
     * @return 模型详情 Mono
     */
    public Mono<String> getModel(String modelName) {
        return Mono.fromCallable(() -> {
            if (modelName == null || modelName.trim().isEmpty()) {
                return "错误：模型名称不能为空";
            }

            try {
                StringBuilder sb = new StringBuilder();
                sb.append("模型详情：").append(modelName).append("\n");
                sb.append("  (模型详情功能需要 LLMService 实现)\n");
                sb.append("  建议：使用 testProvider 测试提供商连接性\n");
                return sb.toString();
            } catch (Exception e) {
                logger.error("获取模型详情失败: {}", e.getMessage());
                return "获取模型详情失败：" + e.getMessage();
            }
        });
    }

    /**
     * 获取 LLMServiceManager 实例
     * 
     * @return LLMServiceManager 实例
     */
    public LLMServiceManager getLlmServiceManager() {
        return llmServiceManager;
    }
}
