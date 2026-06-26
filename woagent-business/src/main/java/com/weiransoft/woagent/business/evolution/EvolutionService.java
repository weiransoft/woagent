package com.weiransoft.woagent.business.evolution;

import com.weiransoft.woagent.core.evolution.EvolutionEngine;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

/**
 * 进化服务
 *
 * 提供进化系统的业务逻辑层
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Service
public class EvolutionService {

    private static final Logger logger = LoggerFactory.getLogger(EvolutionService.class);

    private final EvolutionEngine evolutionEngine;

    @Autowired
    public EvolutionService(EvolutionEngine evolutionEngine) {
        this.evolutionEngine = evolutionEngine;
        logger.info("EvolutionService 初始化完成");
    }

    /**
     * 启动进化
     *
     * @param agentId Agent ID
     * @param config 进化配置
     * @return 进化结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "启动进化: agentId=#agentId",
            recordParameters = true,
            recordDuration = true,
            source = "evolution-service"
    )
    public Mono<EvolutionEngine.EvolutionResult> startEvolution(
            String agentId,
            EvolutionEngine.EvolutionConfig config) {

        logger.info("启动进化: agentId={}", agentId);
        return evolutionEngine.evolve(agentId, config);
    }

    /**
     * 获取进化统计
     *
     * @param agentId Agent ID
     * @return 进化统计
     */
    public Mono<EvolutionEngine.EvolutionStatistics> getEvolutionStatistics(String agentId) {
        return evolutionEngine.getStatistics(agentId);
    }

    /**
     * 创建默认进化配置
     *
     * @return 默认配置
     */
    public EvolutionEngine.EvolutionConfig createDefaultConfig() {
        EvolutionEngine.EvolutionConfig config = new EvolutionEngine.EvolutionConfig();
        config.setParentCount(10);
        config.setMutationRate(0.1);

        Map<String, Object> criteria = new HashMap<>();
        criteria.put("performance", 0.4);
        criteria.put("diversity", 0.3);
        criteria.put("novelty", 0.3);
        config.setEvaluationCriteria(criteria);

        return config;
    }
}
