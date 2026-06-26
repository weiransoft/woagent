package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.skill.ClawHubClient;
import com.weiransoft.woagent.business.skill.SkillExecutionResult;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.skill.SkillManager;
import com.weiransoft.woagent.common.models.Response;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 技能管理控制器
 * 提供技能的搜索、安装、卸载、启用、禁用等功能的 REST API
 * 与 WoAgent-desktop 的 Skill API 保持兼容
 */
@RestController
@RequestMapping("/api/skills")
public class SkillController {

    private final SkillManager skillManager;
    private final SkillExecutor skillExecutor;

    /**
     * 构造方法
     * @param skillManager 技能管理器
     * @param skillExecutor 技能执行器
     */
    public SkillController(SkillManager skillManager, SkillExecutor skillExecutor) {
        this.skillManager = skillManager;
        this.skillExecutor = skillExecutor;
    }

    /**
     * 搜索技能
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 搜索结果
     */
    @GetMapping("/search")
    public Mono<Response<ClawHubClient.SkillSearchResult>> searchSkills(
            @RequestParam String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false, defaultValue = "10") int limit,
            @RequestParam(required = false, defaultValue = "0") int offset) {
        
        ClawHubClient.SkillSearchOptions options = new ClawHubClient.SkillSearchOptions();
        options.setCategory(category);
        options.setTags(tags);
        options.setLimit(limit);
        options.setOffset(offset);
        
        return skillManager.searchSkills(query, options)
                .map(Response::success);
    }

    /**
     * 列出技能
     * @param options 列表选项
     * @return 技能列表
     */
    @GetMapping
    public Mono<Response<ClawHubClient.SkillSearchResult>> listSkills(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false, defaultValue = "20") int limit,
            @RequestParam(required = false, defaultValue = "0") int offset) {
        
        ClawHubClient.SkillListOptions options = new ClawHubClient.SkillListOptions();
        options.setCategory(category);
        options.setSortBy(sortBy);
        options.setLimit(limit);
        options.setOffset(offset);
        
        return skillManager.listSkills(options)
                .map(Response::success);
    }

    /**
     * 获取本地已安装的 Skills
     * @return 本地技能列表
     */
    @GetMapping("/local")
    public Mono<Response<List<SkillManager.InstalledSkill>>> getLocalSkills() {
        return skillManager.getLocalInstalledSkills()
                .map(Response::success);
    }

    /**
     * 获取技能详情
     * @param skillId 技能 ID
     * @return 技能详情
     */
    @GetMapping("/{skillId}")
    public Mono<Response<ClawHubClient.SkillInfo>> getSkill(@PathVariable String skillId) {
        return skillManager.getSkillInfo(skillId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Skill not found: " + skillId)));
    }

    /**
     * 安装技能
     * @param request 安装请求
     * @return 安装结果
     */
    @PostMapping("/install")
    public Mono<Response<SkillManager.InstalledSkill>> installSkill(@RequestBody InstallSkillRequest request) {
        return skillManager.installSkill(request.getSkillId(), request.getVersion(), request.getUserId())
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("Failed to install skill: " + e.getMessage())));
    }

    /**
     * 卸载技能
     * @param skillId 技能 ID
     * @return 卸载结果
     */
    @DeleteMapping("/{skillId}/uninstall")
    public Mono<Response<Void>> uninstallSkill(@PathVariable String skillId) {
        return skillManager.uninstallSkill(skillId)
                .then(Mono.just(Response.<Void>success()))
                .onErrorResume(e -> Mono.just(Response.error("Failed to uninstall skill: " + e.getMessage())));
    }

    /**
     * 启用技能
     * @param skillId 技能 ID
     * @return 启用结果
     */
    @PostMapping("/{skillId}/enable")
    public Mono<Response<Void>> enableSkill(@PathVariable String skillId) {
        return skillManager.enableSkill(skillId)
                .then(Mono.just(Response.<Void>success()))
                .onErrorResume(e -> Mono.just(Response.error("Failed to enable skill: " + e.getMessage())));
    }

    /**
     * 禁用技能
     * @param skillId 技能 ID
     * @return 禁用结果
     */
    @PostMapping("/{skillId}/disable")
    public Mono<Response<Void>> disableSkill(@PathVariable String skillId) {
        return skillManager.disableSkill(skillId)
                .then(Mono.just(Response.<Void>success()))
                .onErrorResume(e -> Mono.just(Response.error("Failed to disable skill: " + e.getMessage())));
    }

    /**
     * 更新技能
     * @param skillId 技能 ID
     * @param request 更新请求
     * @return 更新结果
     */
    @PostMapping("/{skillId}/update")
    public Mono<Response<SkillManager.InstalledSkill>> updateSkill(
            @PathVariable String skillId,
            @RequestBody(required = false) UpdateSkillRequest request) {
        String userId = request != null ? request.getUserId() : "system";
        return skillManager.updateSkill(skillId, userId)
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("Failed to update skill: " + e.getMessage())));
    }

    /**
     * 获取技能统计信息
     * @return 统计信息
     */
    @GetMapping("/stats")
    public Mono<Response<SkillManager.SkillStats>> getSkillStats() {
        return skillManager.getSkillStats()
                .map(Response::success);
    }

    /**
     * 获取已安装的技能列表
     * @return 已安装技能列表
     */
    @GetMapping("/installed")
    public Mono<Response<List<SkillManager.InstalledSkill>>> getInstalledSkills() {
        return skillManager.getInstalledSkills()
                .map(Response::success);
    }

    /**
     * 推荐技能
     * @param context 上下文（可选）
     * @param currentSkills 当前已安装的技能列表（可选）
     * @return 推荐的技能列表
     */
    @GetMapping("/recommend")
    public Mono<Response<List<ClawHubClient.SkillInfo>>> recommendSkills(
            @RequestParam(required = false) String context,
            @RequestParam(required = false) List<String> currentSkills) {
        return skillManager.recommendSkills(context, currentSkills)
                .map(Response::success);
    }

    /**
     * 执行技能
     * @param request 执行技能请求
     * @return 执行结果
     */
    @PostMapping("/execute")
    public Mono<Response<SkillExecutionResult>> executeSkill(
            @RequestBody ExecuteSkillRequest request) {
        return skillManager.executeSkill(request.getSkillName(), request.getArguments())
                .map(result -> {
                    if (result.isSuccess()) {
                        return Response.success(result);
                    } else {
                        return Response.error(result.getError());
                    }
                });
    }

    /**
     * 获取 Skill 完整文档内容
     * @param name Skill 名称
     * @return SKILL.md 原文
     */
    @GetMapping("/content")
    public Mono<Response<String>> getSkillContent(@RequestParam String name) {
        return skillManager.getSkillContent(name)
                .map(Response::success)
                .defaultIfEmpty(Response.error("Skill not found: " + name));
    }

    /**
     * 执行技能请求
     */
    public static class ExecuteSkillRequest {
        private String skillName;
        private String skillId;
        private Map<String, Object> arguments;

        public String getSkillName() { return skillName; }
        public void setSkillName(String skillName) { this.skillName = skillName; }
        public String getSkillId() { return skillId; }
        public void setSkillId(String skillId) { this.skillId = skillId; }
        public Map<String, Object> getArguments() { return arguments; }
        public void setArguments(Map<String, Object> arguments) { this.arguments = arguments; }
    }

    /**
     * 安装技能请求
     */
    public static class InstallSkillRequest {
        private String skillId;
        private String version;
        private String userId;

        public String getSkillId() { return skillId; }
        public void setSkillId(String skillId) { this.skillId = skillId; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getUserId() { return userId != null ? userId : "system"; }
        public void setUserId(String userId) { this.userId = userId; }
    }

    /**
     * 更新技能请求
     */
    public static class UpdateSkillRequest {
        private String userId;

        public String getUserId() { return userId != null ? userId : "system"; }
        public void setUserId(String userId) { this.userId = userId; }
    }
}
