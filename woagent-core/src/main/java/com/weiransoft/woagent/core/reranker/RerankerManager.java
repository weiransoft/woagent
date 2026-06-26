package com.weiransoft.woagent.core.reranker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 重排序服务管理器
 * 负责管理多个重排序服务实例，支持服务选择和故障转移
 */
@Component
public class RerankerManager {

    private static final Logger log = LoggerFactory.getLogger(RerankerManager.class);

    /**
     * 默认重排序服务类型
     */
    private static final String DEFAULT_RERANKER_TYPE = "qwen3";

    /**
     * 重排序服务映射
     */
    private final Map<String, RerankerService> rerankerServices;

    /**
     * 当前活跃的服务类型
     */
    private String activeServiceType;

    /**
     * Qwen3 重排序服务
     */
    private final Qwen3RerankerService qwen3RerankerService;

    /**
     * 构造函数，通过构造器注入依赖
     * @param qwen3RerankerService Qwen3重排序服务
     */
    public RerankerManager(Qwen3RerankerService qwen3RerankerService) {
        this.rerankerServices = new ConcurrentHashMap<>();
        this.activeServiceType = DEFAULT_RERANKER_TYPE;
        this.qwen3RerankerService = qwen3RerankerService;
    }

    /**
     * 初始化
     */
    @PostConstruct
    public void init() {
        log.info("初始化重排序服务管理器");
        
        // 注册默认的 Qwen3 重排序服务
        registerRerankerService("qwen3", qwen3RerankerService);
        
        log.info("重排序服务初始化完成，活跃服务: {}", activeServiceType);
    }

    /**
     * 注册重排序服务
     * @param type 服务类型
     * @param service 服务实例
     */
    public void registerRerankerService(String type, RerankerService service) {
        rerankerServices.put(type, service);
        log.info("注册重排序服务: {}", type);
    }

    /**
     * 获取当前活跃的重排序服务
     * @return 重排序服务
     */
    public RerankerService getActiveReranker() {
        RerankerService service = rerankerServices.get(activeServiceType);
        if (service == null) {
            log.warn("未找到活跃的重排序服务: {}，使用默认服务", activeServiceType);
            service = rerankerServices.get(DEFAULT_RERANKER_TYPE);
        }
        return service;
    }

    /**
     * 设置活跃的重排序服务
     * @param type 服务类型
     */
    public void setActiveService(String type) {
        if (rerankerServices.containsKey(type)) {
            this.activeServiceType = type;
            log.info("切换活跃重排序服务: {}", type);
        } else {
            log.warn("未找到重排序服务: {}，保持当前服务: {}", type, activeServiceType);
        }
    }

    /**
     * 执行重排序
     * @param query 查询文本
     * @param documents 待排序的文档列表
     * @return 重排序结果
     */
    public List<RerankerService.RerankResult> rerank(String query, List<String> documents) {
        return getActiveReranker().rerank(query, documents);
    }

    /**
     * 执行重排序（带选项）
     * @param query 查询文本
     * @param documents 待排序的文档列表
     * @param options 重排序选项
     * @return 重排序结果
     */
    public List<RerankerService.RerankResult> rerank(String query, List<String> documents, 
                                                       RerankerService.RerankOptions options) {
        return getActiveReranker().rerank(query, documents, options);
    }

    /**
     * 执行重排序（指定服务类型）
     * @param type 服务类型
     * @param query 查询文本
     * @param documents 待排序的文档列表
     * @return 重排序结果
     */
    public List<RerankerService.RerankResult> rerank(String type, String query, List<String> documents) {
        RerankerService service = rerankerServices.get(type);
        if (service == null) {
            log.warn("未找到重排序服务: {}，使用默认服务", type);
            service = getActiveReranker();
        }
        return service.rerank(query, documents);
    }

    /**
     * 获取所有可用的重排序服务
     * @return 服务映射
     */
    public Map<String, RerankerService> getAvailableServices() {
        return rerankerServices;
    }

    /**
     * 获取当前活跃服务类型
     * @return 服务类型
     */
    public String getActiveServiceType() {
        return activeServiceType;
    }

    /**
     * 检查指定服务是否可用
     * @param type 服务类型
     * @return 是否可用
     */
    public boolean isServiceAvailable(String type) {
        RerankerService service = rerankerServices.get(type);
        return service != null && service.isAvailable();
    }

    /**
     * 健康检查所有服务
     */
    public void healthCheckAll() {
        rerankerServices.forEach((type, service) -> {
            boolean healthy = service.healthCheck();
            log.info("重排序服务健康检查: {} - {}", type, healthy ? "正常" : "异常");
        });
    }

    /**
     * 获取服务统计信息
     * @return 统计信息
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new ConcurrentHashMap<>();
        stats.put("activeService", activeServiceType);
        stats.put("availableServices", rerankerServices.keySet());
        
        rerankerServices.forEach((type, service) -> {
            if (service instanceof Qwen3RerankerService) {
                Qwen3RerankerService qwen3Service = (Qwen3RerankerService) service;
                stats.put(type + "_stats", qwen3Service.getCacheStats());
            }
        });
        
        return stats;
    }
}
