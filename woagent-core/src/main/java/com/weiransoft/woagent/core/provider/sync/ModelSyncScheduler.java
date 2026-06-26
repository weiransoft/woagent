package com.weiransoft.woagent.core.provider.sync;

import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.repository.ProviderJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * 模型同步定时任务
 * 定期同步供应商和模型信息到数据库
 */
@Component
@Profile("!cli")
public class ModelSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(ModelSyncScheduler.class);

    private final ModelSyncService modelSyncService;
    private final ProviderJpaRepository providerRepository;
    private final ModelProviderManager providerManager;

    /**
     * 同步间隔（分钟）
     */
    private static final int SYNC_INTERVAL_MINUTES = 60;

    /**
     * 健康检查间隔（分钟）
     */
    private static final int HEALTH_CHECK_INTERVAL_MINUTES = 5;

    /**
     * 构造方法
     * @param modelSyncService 模型同步服务
     * @param providerRepository 供应商 Repository
     * @param providerManager 模型供应商管理器
     */
    public ModelSyncScheduler(ModelSyncService modelSyncService,
                           ProviderJpaRepository providerRepository,
                           ModelProviderManager providerManager) {
        this.modelSyncService = modelSyncService;
        this.providerRepository = providerRepository;
        this.providerManager = providerManager;
    }

    /**
     * 定时同步所有供应商的模型信息
     * 每小时执行一次
     */
    @Scheduled(fixedRate = SYNC_INTERVAL_MINUTES * 60 * 1000, initialDelay = 10000)
    public void scheduledSyncAllModels() {
        log.info("开始定时同步所有供应商的模型信息");
        
        try {
            modelSyncService.syncAllModels()
                    .doOnSuccess(result -> {
                        log.info("定时同步完成：成功 {} 个供应商，失败 {} 个供应商，总模型数 {}",
                                result.getSuccessCount(), result.getFailureCount(), result.getTotalModels());
                    })
                    .doOnError(error -> {
                        log.error("定时同步失败: {}", error.getMessage(), error);
                    })
                    .block();
        } catch (Exception e) {
            log.error("定时同步异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 定时同步需要更新的供应商
     * 每小时执行一次
     */
    @Scheduled(fixedRate = SYNC_INTERVAL_MINUTES * 60 * 1000, initialDelay = 30000)
    public void scheduledSyncNeedUpdateProviders() {
        log.info("开始定时同步需要更新的供应商");
        
        try {
            LocalDateTime threshold = LocalDateTime.now().minusMinutes(SYNC_INTERVAL_MINUTES);
            
            providerRepository.findProvidersNeedSync(threshold)
                    .forEach(providerEntity -> {
                        String providerName = providerEntity.getProviderName();
                        log.info("同步供应商: {}", providerName);
                        
                        modelSyncService.syncProviderModels(providerName)
                                .doOnSuccess(result -> {
                                    log.info("供应商 {} 同步完成：总模型数 {}",
                                            providerName, result.getTotalModels());
                                })
                                .doOnError(error -> {
                                    log.error("供应商 {} 同步失败: {}", providerName, error.getMessage(), error);
                                })
                                .block();
                    });
        } catch (Exception e) {
            log.error("定时同步需要更新的供应商异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 定时健康检查
     * 每 5 分钟执行一次
     */
    @Scheduled(fixedRate = HEALTH_CHECK_INTERVAL_MINUTES * 60 * 1000, initialDelay = 20000)
    public void scheduledHealthCheck() {
        log.info("开始定时健康检查");
        
        try {
            LocalDateTime threshold = LocalDateTime.now().minusMinutes(HEALTH_CHECK_INTERVAL_MINUTES);
            
            providerRepository.findProvidersNeedHealthCheck(threshold)
                    .forEach(providerEntity -> {
                        String providerName = providerEntity.getProviderName();
                        log.info("健康检查供应商: {}", providerName);
                        
                        providerManager.getProvider(providerName)
                                .switchIfEmpty(Mono.error(new IllegalArgumentException("供应商不存在: " + providerName)))
                                .flatMap(provider -> provider.healthCheck())
                                .doOnSuccess(healthy -> {
                                    log.info("供应商 {} 健康检查结果: {}", providerName, healthy);
                                    
                                    // 更新数据库中的健康状态
                                    providerRepository.updateHealthStatus(
                                            providerName,
                                            healthy,
                                            LocalDateTime.now()
                                    );
                                })
                                .doOnError(error -> {
                                    log.error("供应商 {} 健康检查失败: {}", providerName, error.getMessage(), error);
                                    
                                    // 更新为不健康状态
                                    providerRepository.updateHealthStatus(
                                            providerName,
                                            false,
                                            LocalDateTime.now()
                                    );
                                })
                                .block();
                    });
        } catch (Exception e) {
            log.error("定时健康检查异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 手动触发同步
     * 用于测试和紧急同步
     * @return 同步结果
     */
    public Mono<ModelSyncService.SyncResult> manualSync() {
        log.info("手动触发同步");
        return modelSyncService.syncAllModels();
    }

    /**
     * 手动触发指定供应商的同步
     * 用于测试和紧急同步
     * @param providerName 供应商名称
     * @return 同步结果
     */
    public Mono<ModelSyncService.SyncResult> manualSyncProvider(String providerName) {
        log.info("手动触发供应商 {} 的同步", providerName);
        return modelSyncService.syncProviderModels(providerName);
    }
}
