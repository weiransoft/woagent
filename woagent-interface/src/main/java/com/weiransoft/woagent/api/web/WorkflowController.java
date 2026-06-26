package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.workflow.WorkflowNode;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowExecution;
import com.weiransoft.woagent.business.workflow.WorkflowManager;
import com.weiransoft.woagent.business.workflow.WorkflowExecutionResult;
import com.weiransoft.woagent.core.security.RequirePermission;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 工作流控制器
 *
 * 安全控制:
 * - 写操作 (create/update/delete/execute) 需要 workflow:write 权限
 * - 读操作需要 workflow:read 权限
 */
@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

    private final WorkflowManager workflowManager;
    private final WorkflowTemplateManager workflowTemplateManager;

    /**
     * 构造方法
     * @param workflowManager 工作流管理器
     * @param workflowTemplateManager 工作流模板管理器
     */
    public WorkflowController(WorkflowManager workflowManager, WorkflowTemplateManager workflowTemplateManager) {
        this.workflowManager = workflowManager;
        this.workflowTemplateManager = workflowTemplateManager;
    }

    /**
     * 获取所有工作流
     * @return 工作流映射
     */
    @GetMapping
    @RequirePermission("workflow:read")
    public Mono<Response<Map<String, Workflow>>> getAllWorkflows() {
        return workflowManager.getAllWorkflows()
                .map(Response::success);
    }

    /**
     * 获取工作流
     * @param workflowId 工作流ID
     * @return 工作流
     */
    @GetMapping("/{workflowId}")
    @RequirePermission("workflow:read")
    public Mono<Response<Workflow>> getWorkflow(@PathVariable String workflowId) {
        return workflowManager.getWorkflow(workflowId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }

    /**
     * 创建工作流
     * @param workflowId 工作流ID
     * @param name 工作流名称
     * @param description 工作流描述
     * @return 工作流
     */
    @PostMapping
    @RequirePermission("workflow:write")
    public Mono<Response<Workflow>> createWorkflow(
            @RequestParam String workflowId,
            @RequestParam String name,
            @RequestParam(required = false) String description) {
        return workflowManager.createWorkflow(workflowId, name, description)
                .map(Response::success);
    }

    /**
     * 从模板创建工作流
     * @param templateId 模板ID
     * @param workflowId 工作流ID
     * @param config 配置参数
     * @return 创建的工作流
     */
    @PostMapping("/from-template")
    @RequirePermission("workflow:write")
    public Mono<Response<Workflow>> createWorkflowFromTemplate(
            @RequestParam String templateId,
            @RequestParam String workflowId,
            @RequestBody(required = false) Map<String, Object> config) {
        try {
            Workflow templateWorkflow = workflowTemplateManager.createWorkflow(templateId, config);
            String wfName = templateWorkflow.getName();
            String wfDesc = templateWorkflow.getDescription();
            String startNode = templateWorkflow.getStartNodeId();
            java.util.Map<String, WorkflowNode> nodes = new java.util.HashMap<>(templateWorkflow.getNodes());
            java.util.Map<String, String> edges = new java.util.HashMap<>(templateWorkflow.getEdges());

            return workflowManager.createWorkflow(workflowId, wfName, wfDesc)
                    .flatMap(created -> {
                        nodes.forEach(created::addNode);
                        edges.forEach(created::addEdge);
                        if (startNode != null) {
                            created.setStartNodeId(startNode);
                        }
                        return workflowManager.updateWorkflow(created)
                                .then(Mono.just(Response.success(created)));
                    });
        } catch (IllegalArgumentException e) {
            return Mono.just(Response.error(e.getMessage()));
        }
    }

    /**
     * 获取所有工作流模板
     * @return 工作流模板列表
     */
    @GetMapping("/templates")
    @RequirePermission("workflow:read")
    public Mono<Response<Map<String, Object>>> getAllTemplates() {
        var templates = workflowTemplateManager.getAllTemplates();
        Map<String, Object> result = new java.util.HashMap<>();
        for (var template : templates) {
            result.put(template.getTemplateId(), Map.of(
                "name", template.getName(),
                "description", template.getDescription()
            ));
        }
        return Mono.just(Response.success(result));
    }

    /**
     * 更新工作流
     * @param workflowId 工作流ID
     * @param name 工作流名称
     * @param description 工作流描述
     * @return 工作流
     */
    @PutMapping("/{workflowId}")
    @RequirePermission("workflow:write")
    public Mono<Response<Workflow>> updateWorkflow(
            @PathVariable String workflowId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description) {
        return workflowManager.getWorkflow(workflowId)
                .flatMap(existingWorkflow -> {
                    String newName = name != null ? name : existingWorkflow.getName();
                    String newDescription = description != null ? description : existingWorkflow.getDescription();
                    Workflow updatedWorkflow = new Workflow(workflowId, newName, newDescription);
                    return workflowManager.updateWorkflow(updatedWorkflow)
                            .then(Mono.just(Response.success(updatedWorkflow)));
                })
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }

    /**
     * 删除工作流
     * @param workflowId 工作流ID
     * @return 是否成功
     */
    @DeleteMapping("/{workflowId}")
    @RequirePermission("workflow:write")
    public Mono<Response<Boolean>> deleteWorkflow(@PathVariable String workflowId) {
        return workflowManager.removeWorkflow(workflowId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }

    /**
     * 执行工作流
     * @param workflowId 工作流ID
     * @param context 执行上下文
     * @return 执行结果
     */
    @PostMapping("/{workflowId}/execute")
    @RequirePermission("workflow:write")
    public Mono<Response<WorkflowExecution>> executeWorkflow(
            @PathVariable String workflowId,
            @RequestBody Map<String, Object> context) {
        return workflowManager.executeWorkflow(workflowId, context)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }

    /**
     * 停止工作流
     * @param executionId 执行ID
     * @return 是否成功
     */
    @PostMapping("/stop")
    @RequirePermission("workflow:write")
    public Mono<Response<Boolean>> stopWorkflow(
            @RequestParam String executionId) {
        return workflowManager.stopWorkflow(executionId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Execution not found: " + executionId)));
    }

    /**
     * 添加工作流节点
     * @param workflowId 工作流ID
     * @param nodeId 节点ID
     * @param node 节点
     * @return 工作流
     */
    @PostMapping("/{workflowId}/nodes/{nodeId}")
    @RequirePermission("workflow:write")
    public Mono<Response<Workflow>> addWorkflowNode(
            @PathVariable String workflowId,
            @PathVariable String nodeId,
            @RequestBody WorkflowNode node) {
        return workflowManager.getWorkflow(workflowId)
                .flatMap(workflow -> {
                    workflow.addNode(nodeId, node);
                    return workflowManager.updateWorkflow(workflow)
                            .then(Mono.just(Response.success(workflow)));
                })
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }

    /**
     * 添加工作流边
     * @param workflowId 工作流ID
     * @param fromNodeId 起始节点ID
     * @param toNodeId 目标节点ID
     * @return 工作流
     */
    @PostMapping("/{workflowId}/edges")
    @RequirePermission("workflow:write")
    public Mono<Response<Workflow>> addWorkflowEdge(
            @PathVariable String workflowId,
            @RequestParam String fromNodeId,
            @RequestParam String toNodeId) {
        return workflowManager.getWorkflow(workflowId)
                .flatMap(workflow -> {
                    workflow.addEdge(fromNodeId, toNodeId);
                    return workflowManager.updateWorkflow(workflow)
                            .then(Mono.just(Response.success(workflow)));
                })
                .switchIfEmpty(Mono.just(Response.error("Workflow not found: " + workflowId)));
    }
}
