package com.weiransoft.woagent.business.workflow.template;

import com.weiransoft.woagent.business.workflow.Workflow;

import java.util.Map;

/**
 * 工作流模板接口
 * 定义工作流模板的基本方法
 */
public interface WorkflowTemplate {

    /**
     * 获取模板ID
     * @return 模板ID
     */
    String getTemplateId();

    /**
     * 获取模板名称
     * @return 模板名称
     */
    String getName();

    /**
     * 获取模板描述
     * @return 模板描述
     */
    String getDescription();

    /**
     * 创建工作流
     * @param config 配置参数
     * @return 创建的工作流
     */
    Workflow createWorkflow(Map<String, Object> config);
}
