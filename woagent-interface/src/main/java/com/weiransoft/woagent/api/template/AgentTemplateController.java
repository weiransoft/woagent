package com.weiransoft.woagent.api.template;

import com.weiransoft.woagent.business.template.AgentTemplateService;
import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 智能体模板 REST API 控制器
 *
 * 提供智能体模板的查询、创建、更新、删除等 RESTful API
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/api/v1/templates")
public class AgentTemplateController {

    private static final Logger logger = LoggerFactory.getLogger(AgentTemplateController.class);

    /**
     * 智能体模板服务
     */
    private final AgentTemplateService templateService;

    /**
     * 构造函数
     * @param templateService 智能体模板服务
     */
    public AgentTemplateController(AgentTemplateService templateService) {
        this.templateService = templateService;
    }

    /**
     * 获取所有已启用的模板
     * @return 模板列表
     */
    @GetMapping
    public Flux<AgentTemplateEntity> getAllTemplates() {
        logger.info("获取所有已启用的模板");
        return templateService.getAllEnabledTemplates();
    }

    /**
     * 根据ID获取模板
     * @param id 模板ID
     * @return 模板
     */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<AgentTemplateEntity>> getTemplateById(@PathVariable String id) {
        logger.info("获取模板详情: {}", id);
        return templateService.getTemplateById(id)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * 根据类型获取模板
     * @param type 模板类型
     * @return 模板列表
     */
    @GetMapping("/type/{type}")
    public Flux<AgentTemplateEntity> getTemplatesByType(@PathVariable String type) {
        logger.info("根据类型获取模板: {}", type);
        return templateService.getTemplatesByType(type);
    }

    /**
     * 根据分类获取模板
     * @param category 模板分类
     * @return 模板列表
     */
    @GetMapping("/category/{category}")
    public Flux<AgentTemplateEntity> getTemplatesByCategory(@PathVariable String category) {
        logger.info("根据分类获取模板: {}", category);
        return templateService.getTemplatesByCategory(category);
    }

    /**
     * 获取内置模板
     * @return 内置模板列表
     */
    @GetMapping("/builtin")
    public Flux<AgentTemplateEntity> getBuiltinTemplates() {
        logger.info("获取内置模板");
        return templateService.getBuiltinTemplates();
    }

    /**
     * 获取所有分类
     * @return 分类列表
     */
    @GetMapping("/categories")
    public Flux<String> getAllCategories() {
        logger.info("获取所有分类");
        return templateService.getAllCategories();
    }

    /**
     * 搜索模板
     * @param keyword 关键词
     * @return 匹配的模板列表
     */
    @GetMapping("/search")
    public Flux<AgentTemplateEntity> searchTemplates(@RequestParam String keyword) {
        logger.info("搜索模板: {}", keyword);
        return templateService.searchTemplates(keyword);
    }

    /**
     * 获取热门模板
     * @param limit 返回数量
     * @return 热门模板列表
     */
    @GetMapping("/popular")
    public Flux<AgentTemplateEntity> getPopularTemplates(@RequestParam(defaultValue = "10") int limit) {
        logger.info("获取热门模板: limit={}", limit);
        return templateService.getPopularTemplates(limit);
    }

    /**
     * 获取高分模板
     * @param limit 返回数量
     * @return 高分模板列表
     */
    @GetMapping("/top-rated")
    public Flux<AgentTemplateEntity> getTopRatedTemplates(@RequestParam(defaultValue = "10") int limit) {
        logger.info("获取高分模板: limit={}", limit);
        return templateService.getTopRatedTemplates(limit);
    }

    /**
     * 根据角色名称获取模板
     * @param role 角色名称
     * @return 模板
     */
    @GetMapping("/role/{role}")
    public Mono<ResponseEntity<AgentTemplateEntity>> getTemplateByRole(@PathVariable String role) {
        logger.info("根据角色获取模板: {}", role);
        return templateService.getTemplateByRole(role)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * 创建自定义模板
     * @param template 模板信息
     * @return 创建的模板
     */
    @PostMapping
    public Mono<ResponseEntity<AgentTemplateEntity>> createTemplate(@RequestBody AgentTemplateEntity template) {
        logger.info("创建自定义模板: {}", template.getName());
        return templateService.createTemplate(template)
                .map(ResponseEntity::ok);
    }

    /**
     * 更新模板
     * @param id 模板ID
     * @param template 更新的模板信息
     * @return 更新后的模板
     */
    @PutMapping("/{id}")
    public Mono<ResponseEntity<AgentTemplateEntity>> updateTemplate(
            @PathVariable String id,
            @RequestBody AgentTemplateEntity template) {
        logger.info("更新模板: {}", id);
        return templateService.updateTemplate(id, template)
                .map(ResponseEntity::ok);
    }

    /**
     * 删除模板
     * @param id 模板ID
     * @return 删除结果
     */
    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> deleteTemplate(@PathVariable String id) {
        logger.info("删除模板: {}", id);
        return templateService.deleteTemplate(id)
                .then(Mono.just(ResponseEntity.ok().<Void>build()))
                .onErrorResume(e -> Mono.just(ResponseEntity.badRequest().build()));
    }

    /**
     * 获取模板统计信息
     * @return 统计信息
     */
    @GetMapping("/stats")
    public Mono<Map<String, Object>> getTemplateStats() {
        logger.info("获取模板统计信息");
        return Mono.just(templateService.getTemplateStats());
    }

    /**
     * 批量导入模板
     * @param templates 模板列表
     * @return 导入结果
     */
    @PostMapping("/batch-import")
    public Mono<ResponseEntity<Map<String, Object>>> batchImportTemplates(@RequestBody List<AgentTemplateEntity> templates) {
        logger.info("批量导入模板: {} 个", templates.size());
        return templateService.batchImportTemplates(templates)
                .map(count -> ResponseEntity.ok(Map.of(
                        "imported", count,
                        "total", templates.size()
                )));
    }

    /**
     * 增加模板使用次数
     * @param id 模板ID
     * @return 更新结果
     */
    @PostMapping("/{id}/use")
    public Mono<ResponseEntity<Void>> incrementUsageCount(@PathVariable String id) {
        logger.debug("增加模板使用次数: {}", id);
        templateService.incrementUsageCount(id);
        return Mono.just(ResponseEntity.ok().build());
    }

    /**
     * 更新模板评分
     * @param id 模板ID
     * @param rating 评分
     * @return 更新结果
     */
    @PostMapping("/{id}/rating")
    public Mono<ResponseEntity<Void>> updateRating(
            @PathVariable String id,
            @RequestParam double rating) {
        logger.debug("更新模板评分: {} - {}", id, rating);
        templateService.updateRating(id, rating);
        return Mono.just(ResponseEntity.ok().build());
    }
}
