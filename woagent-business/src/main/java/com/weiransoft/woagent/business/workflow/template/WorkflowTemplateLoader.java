package com.weiransoft.woagent.business.workflow.template;

import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/**
 * 工作流模板加载器
 * 从 YAML 配置文件中加载工作流模板
 */
@Component
public class WorkflowTemplateLoader {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowTemplateLoader.class);
    private static final String TEMPLATE_LOCATION = "classpath:workflow-templates/*.yaml";

    private final Map<String, WorkflowTemplate> templates = new HashMap<>();

    /**
     * 加载工作流模板
     */
    public void loadTemplates() {
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(TEMPLATE_LOCATION);

            for (Resource resource : resources) {
                try (InputStream inputStream = resource.getInputStream()) {
                    WorkflowTemplate template = loadTemplate(inputStream);
                    if (template != null) {
                        templates.put(template.getTemplateId(), template);
                        logger.info("加载工作流模板: {}", template.getName());
                    }
                }
            }

            logger.info("工作流模板加载完成，共加载 {} 个模板", templates.size());
        } catch (IOException e) {
            logger.error("加载工作流模板失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 从输入流加载工作流模板
     * @param inputStream 输入流
     * @return 工作流模板
     */
    private WorkflowTemplate loadTemplate(InputStream inputStream) {
        try {
            // 使用 YAML 解析器解析配置文件
            // 使用 SnakeYAML 解析 YAML 文件
            org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
            Map<String, Object> yamlMap = yaml.load(inputStream);

            String templateId = (String) yamlMap.get("templateId");
            String name = (String) yamlMap.get("name");
            String description = (String) yamlMap.get("description");
            String startNodeId = (String) yamlMap.get("startNodeId");

            if (templateId == null || name == null) {
                logger.error("工作流模板配置不完整");
                return null;
            }

            // 构建工作流模板
            return new YamlWorkflowTemplate(templateId, name, description, startNodeId, yamlMap);
        } catch (Exception e) {
            logger.error("解析工作流模板失败: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 获取工作流模板
     * @param templateId 模板ID
     * @return 工作流模板
     */
    public WorkflowTemplate getTemplate(String templateId) {
        return templates.get(templateId);
    }

    /**
     * 获取所有工作流模板
     * @return 工作流模板列表
     */
    public List<WorkflowTemplate> getAllTemplates() {
        return new ArrayList<>(templates.values());
    }

    /**
     * YAML 工作流模板实现
     */
    private static class YamlWorkflowTemplate implements WorkflowTemplate {

        private final String templateId;
        private final String name;
        private final String description;
        private final String startNodeId;
        private final Map<String, Object> yamlMap;

        public YamlWorkflowTemplate(String templateId, String name, String description, String startNodeId, Map<String, Object> yamlMap) {
            this.templateId = templateId;
            this.name = name;
            this.description = description;
            this.startNodeId = startNodeId;
            this.yamlMap = yamlMap;
        }

        @Override
        public String getTemplateId() {
            return templateId;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDescription() {
            return description;
        }

        @Override
        public Workflow createWorkflow(Map<String, Object> config) {
            Workflow workflow = new Workflow(templateId, name, description);

            // 从配置中加载节点
            Object nodesObj = yamlMap.get("nodes");
            if (nodesObj != null) {
                if (nodesObj instanceof Map) {
                    Map<?, ?> nodesMap = (Map<?, ?>) nodesObj;
                    for (Object key : nodesMap.keySet()) {
                        String nodeId = key.toString();
                        Object nodeConfigObj = nodesMap.get(key);
                        if (nodeConfigObj instanceof Map) {
                            Map<?, ?> nodeConfigMap = (Map<?, ?>) nodeConfigObj;
                            
                            String nodeType = nodeConfigMap.get("type") != null ? nodeConfigMap.get("type").toString() : null;
                            String nodeName = nodeConfigMap.get("name") != null ? nodeConfigMap.get("name").toString() : null;
                            String nodeDescription = nodeConfigMap.get("description") != null ? nodeConfigMap.get("description").toString() : null;
                            
                            WorkflowNode node = createNode(nodeId, nodeType, nodeName, nodeDescription, nodeConfigMap);
                            if (node != null) {
                                workflow.addNode(nodeId, node);
                            }
                        }
                    }
                }
            }

            // 加载边
            Object edgesObj = yamlMap.get("edges");
            if (edgesObj != null) {
                if (edgesObj instanceof Map) {
                    Map<?, ?> edgesMap = (Map<?, ?>) edgesObj;
                    for (Object key : edgesMap.keySet()) {
                        String fromNodeId = key.toString();
                        Object toNodeObj = edgesMap.get(key);
                        if (toNodeObj != null) {
                            String toNodeId = toNodeObj.toString();
                            workflow.addEdge(fromNodeId, toNodeId);
                        }
                    }
                }
            }

            // 设置开始节点
            workflow.setStartNodeId(startNodeId);

            return workflow;
        }

        /**
         * 创建工作流节点
         */
        private WorkflowNode createNode(String nodeId, String nodeType, String nodeName, String nodeDescription, Map<?, ?> nodeConfig) {
            WorkflowNode node = new WorkflowNode(nodeId, nodeName, nodeDescription);
            
            // 设置节点属性
            if (nodeConfig.containsKey("properties")) {
                Object propertiesObj = nodeConfig.get("properties");
                if (propertiesObj instanceof Map) {
                    Map<?, ?> properties = (Map<?, ?>) propertiesObj;
                    for (Object key : properties.keySet()) {
                        node.setProperty(key.toString(), properties.get(key));
                    }
                }
            }
            
            // 设置节点参数
            if (nodeConfig.containsKey("parameters")) {
                Object parametersObj = nodeConfig.get("parameters");
                if (parametersObj instanceof Map) {
                    Map<?, ?> parameters = (Map<?, ?>) parametersObj;
                    for (Object key : parameters.keySet()) {
                        node.setParameter(key.toString(), parameters.get(key));
                    }
                }
            }
            
            return node;
        }
    }
}
