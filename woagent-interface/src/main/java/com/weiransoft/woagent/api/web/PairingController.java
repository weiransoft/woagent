package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.security.PairingGuard;
import com.weiransoft.woagent.core.security.PairingGuardConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.HashMap;
import java.util.Map;

/**
 * 配对控制器（响应式）
 * 处理配对相关的请求
 * 参考 zeroclaw 的配对逻辑实现
 * 所有方法返回 Mono<ResponseEntity<T>>，阻塞操作运行在 boundedElastic 调度器上
 */
@RestController
@RequestMapping("/api/pair")
public class PairingController {

    private static final Logger logger = LoggerFactory.getLogger(PairingController.class);

    private final PairingGuard pairingGuard;
    private final PairingGuardConfig pairingGuardConfig;

    /**
     * 构造方法
     * 
     * @param pairingGuard 配对守卫
     * @param pairingGuardConfig 配对守卫配置
     */
    public PairingController(
            PairingGuard pairingGuard,
            PairingGuardConfig pairingGuardConfig) {
        this.pairingGuard = pairingGuard;
        this.pairingGuardConfig = pairingGuardConfig;
    }

    /**
     * 配对
     *
     * @param pairingCode 配对码
     * @return 配对结果
     */
    @PostMapping
    public Mono<ResponseEntity<Map<String, Object>>> pair(@RequestHeader("X-Pairing-Code") String pairingCode) {
        return Mono.fromCallable(() -> {
            logger.info("接收到配对请求: code={}", pairingCode);

            Map<String, Object> result = new HashMap<>();

            // 尝试配对
            PairingGuard.PairingResult pairingResult = pairingGuard.tryPair(pairingCode);

            if (pairingResult.isSuccess()) {
                // 配对成功
                String token = pairingResult.getToken();
                
                // 保存 token 到数据库
                pairingGuardConfig.saveTokens(pairingGuard);

                result.put("success", true);
                result.put("message", "配对成功");
                result.put("paired", true);
                result.put("token", token);
                return ResponseEntity.ok(result);
            } else if (pairingResult.isLocked()) {
                // 锁定
                result.put("success", false);
                result.put("message", "配对尝试次数过多，请稍后再试");
                result.put("paired", false);
                result.put("lockoutSeconds", pairingResult.getLockoutSeconds());
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(result);
            } else {
                // 配对失败
                result.put("success", false);
                result.put("message", "无效的配对码");
                result.put("paired", false);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
            }
        }).subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(e -> {
            logger.error("配对错误: {}", e.getMessage());
            Map<String, Object> errorResult = new HashMap<>();
            errorResult.put("success", false);
            errorResult.put("message", "配对错误: " + e.getMessage());
            errorResult.put("paired", false);
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResult));
        });
    }


    /**
     * 验证 token
     *
     * @param token token
     * @return 验证结果
     */
    @PostMapping("/validate")
    public Mono<ResponseEntity<Map<String, Object>>> validateToken(@RequestHeader("Authorization") String token) {
        return Mono.fromCallable(() -> {
            logger.debug("接收到 token 验证请求");

            Map<String, Object> result = new HashMap<>();

            // 移除 "Bearer " 前缀
            String cleanToken = token;
            if (cleanToken.startsWith("Bearer ")) {
                cleanToken = cleanToken.substring(7);
            }

            boolean valid = pairingGuard.isAuthenticated(cleanToken);
            result.put("success", true);
            result.put("valid", valid);
            return ResponseEntity.ok(result);
        }).subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(e -> {
            logger.error("token 验证错误：{}", e.getMessage());
            Map<String, Object> errorResult = new HashMap<>();
            errorResult.put("success", false);
            errorResult.put("message", "token 验证错误：" + e.getMessage());
            errorResult.put("valid", false);
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResult));
        });
    }

    /**
     * 检查配对状态
     *
     * @return 配对状态
     */
    @GetMapping("/status")
    public Mono<ResponseEntity<Map<String, Object>>> getPairingStatus() {
        return Mono.fromCallable(() -> {
            logger.debug("接收到配对状态检查请求");

            Map<String, Object> result = new HashMap<>();

            // 检查是否有已配对的 token
            boolean isPaired = pairingGuard.isPaired();
            result.put("success", true);
            result.put("paired", isPaired);
            return ResponseEntity.ok(result);
        }).subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(e -> {
            logger.error("配对状态检查错误：{}", e.getMessage());
            Map<String, Object> errorResult = new HashMap<>();
            errorResult.put("success", false);
            errorResult.put("message", "配对状态检查错误：" + e.getMessage());
            errorResult.put("paired", false);
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResult));
        });
    }
}