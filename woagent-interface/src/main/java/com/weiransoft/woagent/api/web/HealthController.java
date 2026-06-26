package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 健康检查控制器（响应式）
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    /**
     * 健康检查
     * @return 健康状态（响应式 Mono 包装）
     */
    @GetMapping
    public Mono<Response<HealthStatus>> health() {
        return Mono.just(Response.success(new HealthStatus("UP", "WoAgent is running")));
    }

    /**
     * 健康状态
     */
    public static class HealthStatus {
        private final String status;
        private final String message;

        /**
     * 构造方法
     * @param status 状态
     * @param message 消息
     */
        public HealthStatus(String status, String message) {
            this.status = status;
            this.message = message;
        }

        /**
     * 获取状态
     * @return 状态
     */
        public String getStatus() {
            return status;
        }

        /**
     * 获取消息
     * @return 消息
     */
        public String getMessage() {
            return message;
        }
    }
}
