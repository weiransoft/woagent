package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 工作流服务桥接
 * 集成 WorkflowEngine 和 WorkflowTemplateManager
 *
 * @since 1.0.0
 */
public class WorkflowBridge {

    private final WorkflowEngine workflowEngine;
    private final WorkflowTemplateManager templateManager;

    /**
     * 构造函数
     *
     * @param workflowEngine 工作流引擎
     * @param templateManager 工作流模板管理器
     */
    public WorkflowBridge(WorkflowEngine workflowEngine, WorkflowTemplateManager templateManager) {
        this.workflowEngine = workflowEngine;
        this.templateManager = templateManager;
    }

    /**
     * 默认构造函数（用于无 Spring 环境）
     */
    public WorkflowBridge() {
        this.workflowEngine = null;
        this.templateManager = null;
    }

    /**
     * CLI: 获取可用工作流模板列表
     *
     * @return 工作流模板列表信息
     */
    public Mono<String> listWorkflows() {
        if (templateManager == null) {
            return Mono.just("工作流功能暂时不可用：未配置工作流引擎");
        }

        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("可用工作流模板：\n");

            List<?> templates = templateManager.getAllTemplates();
            if (templates != null && !templates.isEmpty()) {
                for (Object template : templates) {
                    sb.append("  - ").append(template.toString()).append("\n");
                }
            } else {
                sb.append("  (无模板)");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 获取工作流模板详情
     *
     * @param templateName 模板名称
     * @return 工作流模板信息
     */
    public Mono<String> getWorkflow(String templateName) {
        if (templateManager == null) {
            return Mono.just("工作流功能暂时不可用：未配置工作流引擎");
        }

        return Mono.fromCallable(() -> {
            if (templateName == null || templateName.trim().isEmpty()) {
                return "错误：模板名称不能为空";
            }

            Object template = templateManager.getTemplate(templateName).orElse(null);
            if (template == null) {
                return "未找到工作流模板: " + templateName;
            }

            return "工作流模板: " + templateName + "\n详情: " + template.toString();
        });
    }

    /**
     * CLI: 启动工作流
     *
     * @param templateName 工作流模板名称
     * @return 启动结果
     */
    public Mono<String> startWorkflow(String templateName) {
        if (workflowEngine == null || templateManager == null) {
            return Mono.just("工作流功能暂时不可用：未配置工作流引擎");
        }

        return Mono.fromCallable(() -> {
            if (templateName == null || templateName.trim().isEmpty()) {
                return "错误：模板名称不能为空";
            }

            try {
                Object template = templateManager.getTemplate(templateName).orElse(null);
                if (template == null) {
                    return "未找到工作流模板: " + templateName;
                }

                if (template instanceof Workflow) {
                    Workflow workflow = (Workflow) template;
                    Object execution = workflowEngine.startWorkflow(workflow, Map.of("source", "cli")).block();

                    if (execution != null) {
                        return "工作流启动成功！执行ID: " + execution.toString();
                    } else {
                        return "工作流启动失败";
                    }
                } else {
                    return "工作流模板类型不支持";
                }
            } catch (Exception e) {
                return "启动工作流失败: " + e.getMessage();
            }
        });
    }

    /**
     * CLI: 删除工作流模板
     * 
     * @param templateName 工作流模板名称
     * @return 删除结果
     */
    public Mono<String> deleteWorkflow(String templateName) {
        if (templateManager == null) {
            return Mono.just("工作流功能暂时不可用：未配置工作流引擎");
        }

        return Mono.fromCallable(() -> {
            if (templateName == null || templateName.trim().isEmpty()) {
                return "错误：模板名称不能为空";
            }

            try {
                // 检查模板是否存在
                Object template = templateManager.getTemplate(templateName).orElse(null);
                if (template == null) {
                    return "未找到工作流模板：" + templateName;
                }

                // 注意：WorkflowTemplateManager 可能没有直接的删除方法
                // 这里返回提示信息
                return "工作流模板删除功能暂未实现，请联系管理员手动删除：" + templateName;
            } catch (Exception e) {
                return "删除工作流失败：" + e.getMessage();
            }
        });
    }

    /**
     * 获取 WorkflowEngine 实例
     *
     * @return WorkflowEngine 实例
     */
    public WorkflowEngine getWorkflowEngine() {
        return workflowEngine;
    }

    /**
     * 获取 WorkflowTemplateManager 实例
     *
     * @return WorkflowTemplateManager 实例
     */
    public WorkflowTemplateManager getTemplateManager() {
        return templateManager;
    }
}