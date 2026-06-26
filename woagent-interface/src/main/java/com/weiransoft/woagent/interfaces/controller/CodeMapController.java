package com.weiransoft.woagent.interfaces.controller;

import com.weiransoft.woagent.core.codemap.CodeMapService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 代码映射 REST API 控制器
 *
 * @author WoAgent Team
 * @version 1.0
 */
@RestController
@RequestMapping("/api/codemap")
public class CodeMapController {

    private static final Logger logger = LoggerFactory.getLogger(CodeMapController.class);

    private final CodeMapService codeMapService;

    @Autowired
    public CodeMapController(CodeMapService codeMapService) {
        this.codeMapService = codeMapService;
    }

    /**
     * 生成完整代码地图
     * POST /api/codemap/generate
     */
    @PostMapping("/generate")
    public Mono<ResponseEntity<String>> generateCodeMap() {
        logger.info("API: 生成代码地图");

        return Mono.fromCallable(() -> {
            String content = codeMapService.generateFullMap();
            return ResponseEntity.ok(content);
        }).onErrorResume(e -> {
            logger.error("生成代码地图失败", e);
            return Mono.just(ResponseEntity.internalServerError().build());
        });
    }

    /**
     * 读取代码地图
     * GET /api/codemap
     */
    @GetMapping
    public Mono<ResponseEntity<String>> getCodeMap() {
        logger.info("API: 读取代码地图");

        return Mono.fromCallable(() -> {
            String content = codeMapService.readCodeMap();
            return ResponseEntity.ok(content);
        }).onErrorResume(e -> {
            logger.error("读取代码地图失败", e);
            return Mono.just(ResponseEntity.internalServerError().build());
        });
    }

    /**
     * 增量更新代码地图
     * POST /api/codemap/update
     */
    @PostMapping("/update")
    public Mono<ResponseEntity<Void>> updateCodeMap(@RequestBody List<String> changedFiles) {
        logger.info("API: 增量更新代码地图 - files={}", changedFiles.size());

        return Mono.fromRunnable(() -> {
            codeMapService.updateIncremental(changedFiles);
        }).then(Mono.just(ResponseEntity.ok().<Void>build()))
                .onErrorResume(e -> {
                    logger.error("更新代码地图失败", e);
                    return Mono.just(ResponseEntity.internalServerError().build());
                });
    }

    /**
     * 获取统计信息
     * GET /api/codemap/stats
     */
    @GetMapping("/stats")
    public Mono<ResponseEntity<Map<String, Object>>> getStats() {
        logger.info("API: 获取代码地图统计");

        return Mono.fromCallable(() -> {
            Map<String, Object> stats = codeMapService.getStats();
            return ResponseEntity.ok(stats);
        }).onErrorResume(e -> {
            logger.error("获取统计失败", e);
            return Mono.just(ResponseEntity.internalServerError().build());
        });
    }

    /**
     * 检查代码地图是否存在
     * GET /api/codemap/exists
     */
    @GetMapping("/exists")
    public Mono<ResponseEntity<Boolean>> exists() {
        logger.info("API: 检查代码地图是否存在");

        return Mono.fromCallable(() -> {
            boolean exists = codeMapService.exists();
            return ResponseEntity.ok(exists);
        });
    }

    /**
     * 清除缓存
     * POST /api/codemap/invalidate-cache
     */
    @PostMapping("/invalidate-cache")
    public Mono<ResponseEntity<Void>> invalidateCache() {
        logger.info("API: 清除代码地图缓存");

        return Mono.fromRunnable(() -> {
            codeMapService.invalidateCache();
        }).then(Mono.just(ResponseEntity.ok().<Void>build()));
    }
}
