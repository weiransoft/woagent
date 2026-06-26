package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.soul.BossProfile;
import com.weiransoft.woagent.core.soul.BossProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Map;

/**
 * BOSS 画像控制器（响应式）
 * 提供 BOSS 画像的查询和管理接口
 * 所有方法返回 Mono<Response<T>>，阻塞操作运行在 boundedElastic 调度器上
 */
@RestController
@RequestMapping("/api/boss")
public class BossProfileController {

    private static final Logger logger = LoggerFactory.getLogger(BossProfileController.class);

    private final BossProfileService bossProfileService;

    /**
     * 构造函数
     *
     * @param bossProfileService BOSS 画像服务
     */
    public BossProfileController(BossProfileService bossProfileService) {
        this.bossProfileService = bossProfileService;
    }

    /**
     * 获取当前用户的 BOSS 画像
     *
     * @param userId 用户ID（从请求参数获取，实际应从认证信息获取）
     * @return BOSS 画像
     */
    @GetMapping("/profile")
    public Mono<Response<BossProfile>> getBossProfile(@RequestParam String userId) {
        return Mono.fromCallable(() -> {
            logger.info("获取 BOSS 画像: userId={}", userId);
            BossProfile profile = bossProfileService.getBossProfile(userId);
            return Response.success(profile);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 检查用户是否有 BOSS 画像
     *
     * @param userId 用户ID
     * @return 是否有画像
     */
    @GetMapping("/profile/exists")
    public Mono<Response<Map<String, Boolean>>> hasBossProfile(@RequestParam String userId) {
        return Mono.fromCallable(() -> {
            logger.info("检查 BOSS 画像是否存在: userId={}", userId);
            boolean exists = bossProfileService.hasBossProfile(userId);
            return Response.success(Map.of("exists", exists));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 创建或更新 BOSS 画像
     *
     * @param userId 用户ID
     * @param profile BOSS 画像DTO
     * @return 更新后的 BOSS 画像
     */
    @PostMapping("/profile")
    public Mono<Response<BossProfile>> saveBossProfile(
            @RequestParam String userId,
            @RequestBody BossProfile profile) {
        return Mono.fromCallable(() -> {
            logger.info("保存 BOSS 画像: userId={}", userId);
            BossProfile savedProfile = bossProfileService.saveBossProfile(userId, profile);
            return Response.success(savedProfile, "BOSS 画像保存成功");
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新 BOSS 画像
     *
     * @param userId 用户ID
     * @param profile BOSS 画像DTO
     * @return 更新后的 BOSS 画像
     */
    @PutMapping("/profile")
    public Mono<Response<BossProfile>> updateBossProfile(
            @RequestParam String userId,
            @RequestBody BossProfile profile) {
        return Mono.fromCallable(() -> {
            logger.info("更新 BOSS 画像: userId={}", userId);
            try {
                BossProfile updatedProfile = bossProfileService.updateBossProfile(userId, profile);
                return Response.<BossProfile>success(updatedProfile, "BOSS 画像更新成功");
            } catch (IllegalArgumentException e) {
                logger.error("更新 BOSS 画像失败: {}", e.getMessage());
                return Response.<BossProfile>error(e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 删除 BOSS 画像（软删除）
     *
     * @param userId 用户ID
     * @return 删除结果
     */
    @DeleteMapping("/profile")
    public Mono<Response<Map<String, Boolean>>> deleteBossProfile(@RequestParam String userId) {
        return Mono.fromCallable(() -> {
            logger.info("删除 BOSS 画像: userId={}", userId);
            boolean success = bossProfileService.deleteBossProfile(userId);
            if (success) {
                return Response.<Map<String, Boolean>>success(Map.of("success", true), "BOSS 画像删除成功");
            } else {
                return Response.<Map<String, Boolean>>error("BOSS 画像不存在或删除失败");
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取 BOSS 画像的系统提示词
     *
     * @param userId 用户ID
     * @return 系统提示词
     */
    @GetMapping("/profile/prompt")
    public Mono<Response<Map<String, String>>> getSystemPrompt(@RequestParam String userId) {
        return Mono.fromCallable(() -> {
            logger.info("获取 BOSS 画像系统提示词: userId={}", userId);
            String prompt = bossProfileService.generateSystemPrompt(userId);
            return Response.success(Map.of("prompt", prompt));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * BOSS 画像更新请求
     */
    public static class BossProfileUpdateRequest {
        private String name;
        private String decisionStyle;
        private java.util.List<String> communicationPreferences;
        private java.util.List<String> workHabits;
        private java.util.Map<String, Integer> taskPriorities;
        private java.util.Map<String, Long> responseTimeExpectations;
        private java.util.List<String> forbiddenTopics;
        private String preferredLanguageStyle;
        private boolean active;

        // Getters and Setters
        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDecisionStyle() {
            return decisionStyle;
        }

        public void setDecisionStyle(String decisionStyle) {
            this.decisionStyle = decisionStyle;
        }

        public java.util.List<String> getCommunicationPreferences() {
            return communicationPreferences;
        }

        public void setCommunicationPreferences(java.util.List<String> communicationPreferences) {
            this.communicationPreferences = communicationPreferences;
        }

        public java.util.List<String> getWorkHabits() {
            return workHabits;
        }

        public void setWorkHabits(java.util.List<String> workHabits) {
            this.workHabits = workHabits;
        }

        public java.util.Map<String, Integer> getTaskPriorities() {
            return taskPriorities;
        }

        public void setTaskPriorities(java.util.Map<String, Integer> taskPriorities) {
            this.taskPriorities = taskPriorities;
        }

        public java.util.Map<String, Long> getResponseTimeExpectations() {
            return responseTimeExpectations;
        }

        public void setResponseTimeExpectations(java.util.Map<String, Long> responseTimeExpectations) {
            this.responseTimeExpectations = responseTimeExpectations;
        }

        public java.util.List<String> getForbiddenTopics() {
            return forbiddenTopics;
        }

        public void setForbiddenTopics(java.util.List<String> forbiddenTopics) {
            this.forbiddenTopics = forbiddenTopics;
        }

        public String getPreferredLanguageStyle() {
            return preferredLanguageStyle;
        }

        public void setPreferredLanguageStyle(String preferredLanguageStyle) {
            this.preferredLanguageStyle = preferredLanguageStyle;
        }

        public boolean isActive() {
            return active;
        }

        public void setActive(boolean active) {
            this.active = active;
        }
    }
}