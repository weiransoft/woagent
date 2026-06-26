package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

/**
 * 场景控制器
 * 提供场景检测和适配功能
 */
@RestController
@RequestMapping("/api/v1/scene")
public class SceneController {

    /**
     * 检测场景
     * @param context 上下文数据
     * @return 场景检测结果
     */
    @PostMapping("/detect")
    public Mono<Response<Map<String, Object>>> detectScene(@RequestBody Map<String, Object> context) {
        // 暂时返回空响应，等待场景检测功能实现
        return Mono.just(Response.success(new HashMap<>()));
    }

    /**
     * 适配场景人格
     * @param sceneType 场景类型
     * @param soulId 灵魂ID
     * @return 适配结果
     */
    @PostMapping("/adapt")
    public Mono<Response<Map<String, Object>>> adaptPersonality(
            @RequestParam String sceneType,
            @RequestParam String soulId) {
        // 暂时返回空响应，等待场景适配功能实现
        return Mono.just(Response.success(new HashMap<>()));
    }
}
