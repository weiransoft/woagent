package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity.TemplateType;
import com.weiransoft.woagent.core.prompt.AgentPromptManager;
import com.weiransoft.woagent.common.models.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.*;

/**
 * Agent Prompt 管理 Controller（响应式）
 * 
 * 提供以下功能：
 * 1. 获取/保存/更新/删除 Prompt 模板
 * 2. 根据角色目标生成 Prompt
 * 3. 根据任务需求编制 Prompt
 * 4. 搜索和统计
 * 所有方法返回 Mono<ResponseEntity<T>>，阻塞操作运行在 boundedElastic 调度器上
 */
@RestController
@RequestMapping("/api/prompts")
public class PromptController {

    private static final Logger log = LoggerFactory.getLogger(PromptController.class);

    private final AgentPromptManager promptManager;

    public PromptController(AgentPromptManager promptManager) {
        this.promptManager = promptManager;
        log.info("PromptController 初始化完成");
    }

    /**
     * 获取角色的激活 Prompt 模板
     *
     * @param roleType 角色类型
     * @return Prompt 模板
     */
    @GetMapping("/active/{roleType}")
    public Mono<ResponseEntity<Response<AgentPromptTemplateEntity>>> getActiveTemplate(
            @PathVariable String roleType) {
        return Mono.fromCallable(() -> {
            log.info("获取激活 Prompt 模板：roleType={}", roleType);

            AgentPromptTemplateEntity template = promptManager.getActiveTemplate(roleType);

            if (template == null) {
                return ResponseEntity.ok(Response.<AgentPromptTemplateEntity>error("PROMPT_NOT_FOUND", "角色未找到激活的 Prompt 模板"));
            }

            return ResponseEntity.ok(Response.success(template));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取角色的所有 Prompt 模板
     *
     * @param roleType 角色类型
     * @return 模板列表
     */
    @GetMapping("/all/{roleType}")
    public Mono<ResponseEntity<Response<List<AgentPromptTemplateEntity>>>> getAllTemplates(
            @PathVariable String roleType) {
        return Mono.fromCallable(() -> {
            log.info("获取所有 Prompt 模板：roleType={}", roleType);

            List<AgentPromptTemplateEntity> templates = promptManager.getAllTemplates(roleType);

            return ResponseEntity.ok(Response.success(templates));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据角色目标生成 Prompt
     *
     * @param request 请求参数
     * @return 生成的 Prompt
     */
    @PostMapping("/generate/from-role")
    public Mono<ResponseEntity<Response<Map<String, Object>>>> generateFromRole(
            @RequestBody GenerateFromRoleRequest request) {
        return Mono.fromCallable(() -> {
            log.info("根据角色目标生成 Prompt: roleType={}", request.getRoleType());

            String prompt = promptManager.generatePromptFromRoleGoal(
                request.getRoleType(),
                request.getRoleGoal(),
                request.getCapabilities()
            );

            Map<String, Object> result = new HashMap<>();
            result.put("prompt", prompt);
            result.put("roleType", request.getRoleType());
            result.put("length", prompt.length());

            return ResponseEntity.ok(Response.success(result));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据任务需求编制 Prompt
     *
     * @param request 请求参数
     * @return 编制好的 Prompt
     */
    @PostMapping("/compile/for-task")
    public Mono<ResponseEntity<Response<Map<String, Object>>>> compileForTask(
            @RequestBody CompileForTaskRequest request) {
        return Mono.fromCallable(() -> {
            log.info("为任务编制 Prompt: roleType={}, taskRequirement={}", 
                     request.getRoleType(), request.getTaskRequirement());

            String prompt = promptManager.compilePromptForTask(
                request.getRoleType(),
                request.getTaskRequirement(),
                request.getCustomCapabilities(),
                request.getExamples()
            );

            Map<String, Object> result = new HashMap<>();
            result.put("prompt", prompt);
            result.put("roleType", request.getRoleType());
            result.put("length", prompt.length());

            return ResponseEntity.ok(Response.success(result));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 保存新的 Prompt 模板
     *
     * @param request 请求参数
     * @return 保存的模板
     */
    @PostMapping("/save")
    public Mono<ResponseEntity<Response<AgentPromptTemplateEntity>>> saveTemplate(
            @RequestBody SaveTemplateRequest request) {
        return Mono.fromCallable(() -> {
            log.info("保存 Prompt 模板：roleType={}, version={}", 
                     request.getRoleType(), request.getVersion());

            AgentPromptTemplateEntity template = promptManager.saveTemplate(
                request.getRoleType(),
                request.getRoleGoal(),
                request.getTemplateContent(),
                request.getVersion(),
                request.getCreatedBy()
            );

            return ResponseEntity.ok(Response.success(template));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 保存动态生成的 Prompt 模板
     *
     * @param request 请求参数
     * @return 保存的模板
     */
    @PostMapping("/save/dynamic")
    public Mono<ResponseEntity<Response<AgentPromptTemplateEntity>>> saveDynamicTemplate(
            @RequestBody SaveDynamicTemplateRequest request) {
        return Mono.fromCallable(() -> {
            log.info("保存动态 Prompt 模板：roleType={}, taskRequirement={}", 
                     request.getRoleType(), request.getTaskRequirement());

            AgentPromptTemplateEntity template = promptManager.saveDynamicTemplate(
                request.getRoleType(),
                request.getRoleGoal(),
                request.getTaskRequirement(),
                request.getTemplateContent(),
                request.getCreatedBy()
            );

            return ResponseEntity.ok(Response.success(template));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新模板内容
     *
     * @param templateId 模板 ID
     * @param request 请求参数
     * @return 更新后的模板
     */
    @PutMapping("/{templateId}")
    public Mono<ResponseEntity<Response<AgentPromptTemplateEntity>>> updateTemplate(
            @PathVariable String templateId,
            @RequestBody UpdateTemplateRequest request) {
        return Mono.fromCallable(() -> {
            log.info("更新 Prompt 模板：templateId={}, updatedBy={}", 
                     templateId, request.getUpdatedBy());

            AgentPromptTemplateEntity template = promptManager.updateTemplate(
                templateId,
                request.getNewContent(),
                request.getUpdatedBy()
            );

            return ResponseEntity.ok(Response.success(template));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 删除模板（逻辑删除）
     *
     * @param templateId 模板 ID
     * @return 操作结果
     */
    @DeleteMapping("/{templateId}")
    public Mono<ResponseEntity<Response<Void>>> deleteTemplate(
            @PathVariable String templateId) {
        return Mono.fromCallable(() -> {
            log.info("删除 Prompt 模板：templateId={}", templateId);

            promptManager.deleteTemplate(templateId);

            return ResponseEntity.ok(Response.<Void>success(null));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 搜索模板
     *
     * @param roleType 角色类型（可选）
     * @param templateType 模板类型（可选）
     * @param isActive 是否激活（可选）
     * @return 模板列表
     */
    @GetMapping("/search")
    public Mono<ResponseEntity<Response<List<AgentPromptTemplateEntity>>>> searchTemplates(
            @RequestParam(required = false) String roleType,
            @RequestParam(required = false) TemplateType templateType,
            @RequestParam(required = false) Boolean isActive) {
        return Mono.fromCallable(() -> {
            log.info("搜索 Prompt 模板：roleType={}, templateType={}, isActive={}", 
                     roleType, templateType, isActive);

            List<AgentPromptTemplateEntity> templates = promptManager.searchTemplates(
                roleType, templateType, isActive
            );

            return ResponseEntity.ok(Response.success(templates));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据任务需求查找模板
     *
     * @param taskRequirement 任务需求
     * @return 模板列表
     */
    @GetMapping("/by-task")
    public Mono<ResponseEntity<Response<List<AgentPromptTemplateEntity>>>> findByTaskRequirement(
            @RequestParam String taskRequirement) {
        return Mono.fromCallable(() -> {
            log.info("根据任务需求查找模板：taskRequirement={}", taskRequirement);

            List<AgentPromptTemplateEntity> templates = 
                promptManager.findTemplatesByTaskRequirement(taskRequirement);

            return ResponseEntity.ok(Response.success(templates));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取所有角色类型
     *
     * @return 角色类型列表
     */
    @GetMapping("/roles")
    public Mono<ResponseEntity<Response<List<String>>>> getAllRoleTypes() {
        return Mono.fromCallable(() -> {
            log.info("获取所有角色类型");

            List<String> roleTypes = promptManager.getAllRoleTypes();

            return ResponseEntity.ok(Response.success(roleTypes));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取统计信息
     *
     * @return 统计信息
     */
    @GetMapping("/statistics")
    public Mono<ResponseEntity<Response<Map<String, Object>>>> getStatistics() {
        return Mono.fromCallable(() -> {
            log.info("获取统计信息");

            Map<String, Object> stats = promptManager.getStatistics();

            return ResponseEntity.ok(Response.success(stats));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ==================== 请求 DTO ====================

    /**
     * 根据角色目标生成 Prompt 请求
     */
    public static class GenerateFromRoleRequest {
        private String roleType;
        private String roleGoal;
        private List<String> capabilities;

        public String getRoleType() { return roleType; }
        public void setRoleType(String roleType) { this.roleType = roleType; }
        public String getRoleGoal() { return roleGoal; }
        public void setRoleGoal(String roleGoal) { this.roleGoal = roleGoal; }
        public List<String> getCapabilities() { return capabilities; }
        public void setCapabilities(List<String> capabilities) { this.capabilities = capabilities; }
    }

    /**
     * 根据任务需求编制 Prompt 请求
     */
    public static class CompileForTaskRequest {
        private String roleType;
        private String taskRequirement;
        private List<String> customCapabilities;
        private Map<String, String> examples;

        public String getRoleType() { return roleType; }
        public void setRoleType(String roleType) { this.roleType = roleType; }
        public String getTaskRequirement() { return taskRequirement; }
        public void setTaskRequirement(String taskRequirement) { this.taskRequirement = taskRequirement; }
        public List<String> getCustomCapabilities() { return customCapabilities; }
        public void setCustomCapabilities(List<String> customCapabilities) { this.customCapabilities = customCapabilities; }
        public Map<String, String> getExamples() { return examples; }
        public void setExamples(Map<String, String> examples) { this.examples = examples; }
    }

    /**
     * 保存 Prompt 模板请求
     */
    public static class SaveTemplateRequest {
        private String roleType;
        private String roleGoal;
        private String templateContent;
        private String version;
        private String createdBy;

        public String getRoleType() { return roleType; }
        public void setRoleType(String roleType) { this.roleType = roleType; }
        public String getRoleGoal() { return roleGoal; }
        public void setRoleGoal(String roleGoal) { this.roleGoal = roleGoal; }
        public String getTemplateContent() { return templateContent; }
        public void setTemplateContent(String templateContent) { this.templateContent = templateContent; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getCreatedBy() { return createdBy; }
        public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    }

    /**
     * 保存动态 Prompt 模板请求
     */
    public static class SaveDynamicTemplateRequest {
        private String roleType;
        private String roleGoal;
        private String taskRequirement;
        private String templateContent;
        private String createdBy;

        public String getRoleType() { return roleType; }
        public void setRoleType(String roleType) { this.roleType = roleType; }
        public String getRoleGoal() { return roleGoal; }
        public void setRoleGoal(String roleGoal) { this.roleGoal = roleGoal; }
        public String getTaskRequirement() { return taskRequirement; }
        public void setTaskRequirement(String taskRequirement) { this.taskRequirement = taskRequirement; }
        public String getTemplateContent() { return templateContent; }
        public void setTemplateContent(String templateContent) { this.templateContent = templateContent; }
        public String getCreatedBy() { return createdBy; }
        public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    }

    /**
     * 更新 Prompt 模板请求
     */
    public static class UpdateTemplateRequest {
        private String newContent;
        private String updatedBy;

        public String getNewContent() { return newContent; }
        public void setNewContent(String newContent) { this.newContent = newContent; }
        public String getUpdatedBy() { return updatedBy; }
        public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    }
}