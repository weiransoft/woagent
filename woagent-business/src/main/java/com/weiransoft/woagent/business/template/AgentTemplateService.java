package com.weiransoft.woagent.business.template;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import com.weiransoft.woagent.core.repository.AgentTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 智能体模板服务
 *
 * 提供智能体模板的查询、创建、更新、删除等管理功能
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Service
public class AgentTemplateService {

    private static final Logger logger = LoggerFactory.getLogger(AgentTemplateService.class);

    /**
     * 智能体模板仓库
     */
    private final AgentTemplateRepository templateRepository;

    /**
     * JSON 对象映射器
     */
    private final ObjectMapper objectMapper;

    /**
     * 构造函数
     * @param templateRepository 智能体模板仓库
     * @param objectMapper JSON 对象映射器
     */
    public AgentTemplateService(AgentTemplateRepository templateRepository, ObjectMapper objectMapper) {
        this.templateRepository = templateRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 获取所有已启用的模板
     * @return 模板列表
     */
    public Flux<AgentTemplateEntity> getAllEnabledTemplates() {
        return Flux.fromIterable(templateRepository.findByStatus(true));
    }

    /**
     * 根据类型获取模板
     * @param type 模板类型
     * @return 模板列表
     */
    public Flux<AgentTemplateEntity> getTemplatesByType(String type) {
        return Flux.fromIterable(templateRepository.findByTypeAndStatus(type, true));
    }

    /**
     * 根据分类获取模板
     * @param category 模板分类
     * @return 模板列表
     */
    public Flux<AgentTemplateEntity> getTemplatesByCategory(String category) {
        return Flux.fromIterable(templateRepository.findByCategoryAndStatus(category, true));
    }

    /**
     * 获取内置模板
     * @return 内置模板列表
     */
    public Flux<AgentTemplateEntity> getBuiltinTemplates() {
        return Flux.fromIterable(templateRepository.findByIsBuiltinAndStatus(true, true));
    }

    /**
     * 获取所有分类
     * @return 分类列表
     */
    public Flux<String> getAllCategories() {
        return Flux.fromIterable(templateRepository.findByStatus(true))
                .map(AgentTemplateEntity::getCategory)
                .filter(category -> category != null && !category.isEmpty())
                .distinct();
    }

    /**
     * 根据ID获取模板
     * @param id 模板ID
     * @return 模板
     */
    public Mono<AgentTemplateEntity> getTemplateById(String id) {
        return Mono.justOrEmpty(templateRepository.findById(id));
    }

    /**
     * 根据角色名称获取模板
     * @param role 角色名称
     * @return 模板
     */
    public Mono<AgentTemplateEntity> getTemplateByRole(String role) {
        return Mono.justOrEmpty(templateRepository.findByRole(role));
    }

    /**
     * 搜索模板
     * @param keyword 关键词
     * @return 匹配的模板列表
     */
    public Flux<AgentTemplateEntity> searchTemplates(String keyword) {
        return Flux.fromIterable(templateRepository.searchByKeyword(keyword));
    }

    /**
     * 获取热门模板
     * @param limit 返回数量
     * @return 热门模板列表
     */
    public Flux<AgentTemplateEntity> getPopularTemplates(int limit) {
        return Flux.fromIterable(templateRepository.findTopByUsageCount(limit));
    }

    /**
     * 获取高分模板
     * @param limit 返回数量
     * @return 高分模板列表
     */
    public Flux<AgentTemplateEntity> getTopRatedTemplates(int limit) {
        return Flux.fromIterable(templateRepository.findTopByRating(limit));
    }

    /**
     * 创建自定义模板
     * @param template 模板信息
     * @return 创建的模板
     */
    @Transactional
    public Mono<AgentTemplateEntity> createTemplate(AgentTemplateEntity template) {
        return Mono.fromCallable(() -> {
            logger.info("创建自定义智能体模板: {}", template.getName());

            template.setIsBuiltin(false);
            template.setStatus(true);
            template.setUsageCount(0);
            template.setCreatedAt(Instant.now());

            AgentTemplateEntity saved = templateRepository.save(template);
            logger.info("成功创建智能体模板: {}, ID: {}", saved.getName(), saved.getId());
            return saved;
        });
    }

    /**
     * 更新模板
     * @param id 模板ID
     * @param template 更新的模板信息
     * @return 更新后的模板
     */
    @Transactional
    public Mono<AgentTemplateEntity> updateTemplate(String id, AgentTemplateEntity template) {
        return Mono.fromCallable(() -> {
            logger.info("更新智能体模板: {}", id);

            AgentTemplateEntity existing = templateRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("模板不存在: " + id));

            if (existing.getIsBuiltin()) {
                throw new RuntimeException("内置模板不可修改");
            }

            existing.setName(template.getName());
            existing.setDescription(template.getDescription());
            existing.setCapabilities(template.getCapabilities());
            existing.setSystemPrompt(template.getSystemPrompt());
            existing.setAvailableTools(template.getAvailableTools());
            existing.setConstraints(template.getConstraints());
            existing.setWorkflow(template.getWorkflow());
            existing.setDeliverables(template.getDeliverables());
            existing.setSuccessCriteria(template.getSuccessCriteria());
            existing.setCommunicationStyle(template.getCommunicationStyle());
            existing.setPersonality(template.getPersonality());
            existing.setTags(template.getTags());
            existing.setStatus(template.getStatus());
            existing.setUpdatedAt(Instant.now());

            AgentTemplateEntity saved = templateRepository.save(existing);
            logger.info("成功更新智能体模板: {}", saved.getId());
            return saved;
        });
    }

    /**
     * 删除模板
     * @param id 模板ID
     * @return 删除结果
     */
    @Transactional
    public Mono<Void> deleteTemplate(String id) {
        return Mono.fromRunnable(() -> {
            logger.info("删除智能体模板: {}", id);

            AgentTemplateEntity existing = templateRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("模板不存在: " + id));

            if (existing.getIsBuiltin()) {
                throw new RuntimeException("内置模板不可删除");
            }

            templateRepository.deleteById(id);
            logger.info("成功删除智能体模板: {}", id);
        });
    }

    /**
     * 增加模板使用次数
     * @param id 模板ID
     */
    @Transactional
    public void incrementUsageCount(String id) {
        templateRepository.findById(id).ifPresent(template -> {
            template.setUsageCount(template.getUsageCount() + 1);
            templateRepository.save(template);
        });
    }

    /**
     * 更新模板评分
     * @param id 模板ID
     * @param rating 新评分
     */
    @Transactional
    public void updateRating(String id, double rating) {
        templateRepository.findById(id).ifPresent(template -> {
            Double currentRating = template.getRating();
            Integer usageCount = template.getUsageCount();

            if (currentRating == null || usageCount == null || usageCount == 0) {
                template.setRating(rating);
            } else {
                double newRating = (currentRating * usageCount + rating) / (usageCount + 1);
                template.setRating(newRating);
            }

            templateRepository.save(template);
        });
    }

    /**
     * 批量导入模板
     * @param templates 模板列表
     * @return 导入结果
     */
    @Transactional
    public Mono<Integer> batchImportTemplates(List<AgentTemplateEntity> templates) {
        return Mono.fromCallable(() -> {
            logger.info("批量导入 {} 个智能体模板", templates.size());

            int importedCount = 0;
            for (AgentTemplateEntity template : templates) {
                try {
                    if (!templateRepository.existsByTypeAndRole(template.getType(), template.getRole())) {
                        template.setCreatedAt(Instant.now());
                        templateRepository.save(template);
                        importedCount++;
                    } else {
                        logger.debug("模板已存在，跳过: {} - {}", template.getType(), template.getRole());
                    }
                } catch (Exception e) {
                    logger.error("导入模板失败: {} - {}", template.getType(), template.getRole(), e);
                }
            }

            logger.info("成功导入 {} 个智能体模板", importedCount);
            return importedCount;
        });
    }

    /**
     * 解析 JSON 数组字段
     * @param jsonField JSON 字符串
     * @return 列表
     */
    public List<String> parseJsonArray(String jsonField) {
        if (jsonField == null || jsonField.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(jsonField, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析 JSON 数组失败: {}", jsonField, e);
            return new ArrayList<>();
        }
    }

    /**
     * 将列表转换为 JSON 数组
     * @param list 列表
     * @return JSON 字符串
     */
    public String toJsonArray(List<String> list) {
        if (list == null || list.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            logger.error("转换为 JSON 数组失败", e);
            return "[]";
        }
    }

    /**
     * 获取模板统计信息
     * @return 统计信息
     */
    public Map<String, Object> getTemplateStats() {
        List<AgentTemplateEntity> allTemplates = templateRepository.findAll();
        List<AgentTemplateEntity> enabledTemplates = templateRepository.findByStatus(true);

        Map<String, Long> categoryCount = enabledTemplates.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getCategory() != null ? t.getCategory() : "uncategorized",
                        Collectors.counting()
                ));

        return Map.of(
                "total", (long) allTemplates.size(),
                "enabled", (long) enabledTemplates.size(),
                "builtin", enabledTemplates.stream().filter(AgentTemplateEntity::getIsBuiltin).count(),
                "custom", enabledTemplates.stream().filter(t -> !t.getIsBuiltin()).count(),
                "categoryCount", categoryCount
        );
    }
}
