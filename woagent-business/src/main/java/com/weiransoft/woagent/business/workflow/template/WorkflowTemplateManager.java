package com.weiransoft.woagent.business.workflow.template;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 工作流模板管理器
 * 管理和获取工作流模板
 */
@Component
public class WorkflowTemplateManager {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowTemplateManager.class);

    private final Map<String, WorkflowTemplate> templates = new HashMap<>();

    private final WorkflowTemplateLoader templateLoader;

    /**
     * 构造方法，通过构造器注入依赖
     * @param templateLoader 工作流模板加载器
     */
    public WorkflowTemplateManager(WorkflowTemplateLoader templateLoader) {
        this.templateLoader = templateLoader;
    }

    /**
     * 初始化方法，加载工作流模板
     */
    @PostConstruct
    public void init() {
        templateLoader.loadTemplates();
        List<WorkflowTemplate> loadedTemplates = templateLoader.getAllTemplates();
        loadedTemplates.forEach(template -> {
            templates.put(template.getTemplateId(), template);
        });
        logger.info("工作流模板初始化完成，共加载 {} 个模板", templates.size());
    }

    /**
     * 获取工作流模板
     * @param templateId 模板ID
     * @return 工作流模板的 Optional 包装
     */
    public Optional<WorkflowTemplate> getTemplate(String templateId) {
        return Optional.ofNullable(templates.get(templateId));
    }

    /**
     * 获取所有工作流模板
     * @return 工作流模板列表
     */
    public List<WorkflowTemplate> getAllTemplates() {
        return templates.values().stream().toList();
    }

    /**
     * 创建工作流
     * @param templateId 模板ID
     * @param config 配置参数
     * @return 创建的工作流
     * @throws IllegalArgumentException 当模板不存在时抛出
     */
    public com.weiransoft.woagent.business.workflow.Workflow createWorkflow(String templateId, Map<String, Object> config) {
        WorkflowTemplate template = templates.get(templateId);
        if (template == null) {
            logger.error("工作流模板不存在: {}", templateId);
            throw new IllegalArgumentException("工作流模板不存在: " + templateId);
        }
        logger.debug("使用模板 {} 创建工作流", templateId);
        return template.createWorkflow(config);
    }
}
