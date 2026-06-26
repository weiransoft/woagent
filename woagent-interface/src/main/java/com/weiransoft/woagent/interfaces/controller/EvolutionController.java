package com.weiransoft.woagent.interfaces.controller;

import com.weiransoft.woagent.business.evolution.EvolutionService;
import com.weiransoft.woagent.core.evolution.EvolutionEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 进化系统 REST API 控制器
 *
 * @author WoAgent Team
 * @version 1.0
 */
@RestController
@RequestMapping("/api/evolution")
public class EvolutionController {

    private static final Logger logger = LoggerFactory.getLogger(EvolutionController.class);

    private final EvolutionService evolutionService;

    @Autowired
    public EvolutionController(EvolutionService evolutionService) {
        this.evolutionService = evolutionService;
    }

    /**
     * 启动进化
     *
     * POST /api/evolution/{agentId}/evolve
     */
    @PostMapping("/{agentId}/evolve")
    public Mono<ResponseEntity<EvolutionEngine.EvolutionResult>> evolve(
            @PathVariable String agentId,
            @RequestBody(required = false) EvolutionEngine.EvolutionConfig config) {

        logger.info("API: 启动进化 - agentId={}", agentId);

        if (config == null) {
            config = evolutionService.createDefaultConfig();
        }

        return evolutionService.startEvolution(agentId, config)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("进化失败: agentId={}", agentId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取进化统计
     *
     * GET /api/evolution/{agentId}/statistics
     */
    @GetMapping("/{agentId}/statistics")
    public Mono<ResponseEntity<EvolutionEngine.EvolutionStatistics>> getStatistics(
            @PathVariable String agentId) {

        logger.info("API: 获取进化统计 - agentId={}", agentId);

        return evolutionService.getEvolutionStatistics(agentId)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    logger.error("获取统计失败: agentId={}", agentId, e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }
}
