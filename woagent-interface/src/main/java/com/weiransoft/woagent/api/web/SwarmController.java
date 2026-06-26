package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.security.RequirePermission;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能体群组控制器
 * 根据 PRD 实现 Swarm 管理 API 端点
 * 
 * 提供以下功能：
 * - 智能体群组的 CRUD 操作
 * - 智能体加入/离开群组
 * - 群组通信
 * - 共识决策
 * - 子代理管理
 */
@RestController
@RequestMapping("/api/swarms")
public class SwarmController {

    private static final Logger logger = LoggerFactory.getLogger(SwarmController.class);

    private final com.weiransoft.woagent.business.swarm.service.SwarmService swarmService;

    /**
     * 构造方法
     * 
     * @param swarmService 智能体群组服务
     */
    public SwarmController(com.weiransoft.woagent.business.swarm.service.SwarmService swarmService) {
        this.swarmService = swarmService;
    }

    // ==================== 群组管理 API ====================

    /**
     * 获取所有智能体群组
     * 
     * @return 智能体群组列表
     */
    @GetMapping
    @RequirePermission("swarm:read")
    public Mono<Response<List<Map<String, Object>>>> getAllSwarms() {
        logger.info("获取所有智能体群组");
        return swarmService.getAllSwarms()
                .map(this::swarmToResponse)
                .collectList()
                .map(Response::success);
    }

    /**
     * 获取智能体群组详情
     * 
     * @param swarmId 群组 ID
     * @return 智能体群组信息
     */
    @GetMapping("/{swarmId}")
    @RequirePermission("swarm:read")
    public Mono<Response<Map<String, Object>>> getSwarm(@PathVariable String swarmId) {
        logger.info("获取智能体群组：{}", swarmId);
        return swarmService.getSwarm(swarmId)
                .map(this::swarmToResponse)
                .map(Response::success)
                .switchIfEmpty(
                    Mono.just(Response.error("群组不存在"))
                );
    }

    /**
     * 创建智能体群组
     * 
     * @param request 创建请求
     * @return 创建的群组信息
     */
    @PostMapping
    @RequirePermission("swarm:write")
    public Mono<Response<Map<String, Object>>> createSwarm(
            @RequestBody CreateSwarmRequest request) {
        logger.info("创建智能体群组：{}", request.getName());
        
        return swarmService.createSwarm(
                    request.getId(),
                    request.getName(),
                    request.getDescription(),
                    request.getWorkspaceId(),
                    request.getCreatedBy()
                )
                .map(this::swarmToResponse)
                .map(Response::success);
    }

    /**
     * 更新智能体群组
     * 
     * @param swarmId 群组 ID
     * @param request 更新请求
     * @return 更新结果
     */
    @PutMapping("/{swarmId}")
    @RequirePermission("swarm:write")
    public Mono<Response<Map<String, Object>>> updateSwarm(
            @PathVariable String swarmId,
            @RequestBody UpdateSwarmRequest request) {
        logger.info("更新智能体群组：{}", swarmId);
        
        return swarmService.getSwarm(swarmId)
                .flatMap(swarm -> {
                    // 更新群组信息
                    // 注意：Swarm 是不可变对象，需要重新创建
                    // 这里简化处理，只返回成功消息
                    return swarmService.updateSwarm(swarm)
                            .map(success -> {
                                if (success) {
                                    Map<String, Object> data = swarmToResponse(swarm);
                                    return Response.<Map<String, Object>>success(data);
                                } else {
                                    return Response.<Map<String, Object>>error("更新失败");
                                }
                            });
                })
                .switchIfEmpty(
                    Mono.just(Response.error("群组不存在"))
                );
    }

    /**
     * 删除智能体群组
     * 
     * @param swarmId 群组 ID
     * @return 删除结果
     */
    @DeleteMapping("/{swarmId}")
    @RequirePermission("swarm:admin")
    public Mono<Response<Boolean>> deleteSwarm(@PathVariable String swarmId) {
        logger.info("删除智能体群组：{}", swarmId);
        return swarmService.deleteSwarm(swarmId)
                .map(Response::success);
    }

    // ==================== 智能体管理 API ====================

    /**
     * 向群组添加智能体
     * 
     * @param swarmId 群组 ID
     * @param request 添加请求
     * @return 添加结果
     */
    @PostMapping("/{swarmId}/agents")
    @RequirePermission("swarm:write")
    public Mono<Response<Boolean>> addAgentToSwarm(
            @PathVariable String swarmId,
            @RequestBody AddAgentRequest request) {
        logger.info("添加智能体到群组：{} -> {} (角色：{})", 
                request.getAgentId(), swarmId, request.getRole());
        
        return swarmService.addAgentToSwarm(
                    swarmId,
                    request.getAgentId(),
                    request.getRole()
                )
                .map(Response::success);
    }

    /**
     * 从群组移除智能体
     * 
     * @param swarmId 群组 ID
     * @param agentId 智能体 ID
     * @return 移除结果
     */
    @DeleteMapping("/{swarmId}/agents/{agentId}")
    @RequirePermission("swarm:write")
    public Mono<Response<Boolean>> removeAgentFromSwarm(
            @PathVariable String swarmId,
            @PathVariable String agentId) {
        logger.info("从群组移除智能体：{} <- {}", swarmId, agentId);
        
        return swarmService.removeAgentFromSwarm(swarmId, agentId)
                .map(Response::success);
    }

    /**
     * 获取群组中的智能体列表
     * 
     * @param swarmId 群组 ID
     * @return 智能体列表
     */
    @GetMapping("/{swarmId}/agents")
    @RequirePermission("swarm:read")
    public Mono<Response<Map<String, String>>> getSwarmAgents(
            @PathVariable String swarmId) {
        logger.info("获取群组智能体：{}", swarmId);
        
        return swarmService.getSwarmAgents(swarmId)
                .map(Response::success);
    }

    // ==================== 通信 API ====================

    /**
     * 在群组中发送消息
     * 
     * @param swarmId 群组 ID
     * @param request 发送消息请求
     * @return 消息 ID
     */
    @PostMapping("/{swarmId}/messages")
    @RequirePermission("swarm:write")
    public Mono<Response<Map<String, String>>> sendMessage(
            @PathVariable String swarmId,
            @RequestBody SendMessageRequest request) {
        logger.info("群组消息：{} -> {}", swarmId, request.getSenderId());

        return swarmService.sendMessage(
                    swarmId,
                    request.getSenderId(),
                    request.getSenderName(),
                    request.getContent(),
                    request.getAgentRole()
                )
                .filter(messageId -> messageId != null)
                .map(messageId -> {
                    Map<String, String> result = new HashMap<>();
                    result.put("messageId", messageId);
                    return Response.success(result);
                })
                .switchIfEmpty(Mono.just(Response.error("发送消息失败")));
    }

    /**
     * 获取群组聊天历史
     * 
     * @param swarmId 群组 ID
     * @return 聊天历史列表
     */
    @GetMapping("/{swarmId}/messages")
    @RequirePermission("swarm:read")
    public Mono<Response<List<Map<String, Object>>>> getChatHistory(
            @PathVariable String swarmId) {
        logger.info("获取聊天历史：{}", swarmId);
        
        return swarmService.getChatHistory(swarmId)
                .map(chatHistory -> 
                    chatHistory.stream()
                            .map(msg -> {
                                Map<String, Object> map = new HashMap<>();
                                map.put("messageId", msg.getMessageId());
                                map.put("senderId", msg.getSenderId());
                                map.put("senderName", msg.getSenderName());
                                map.put("content", msg.getContent());
                                map.put("timestamp", msg.getTimestamp());
                                map.put("agentRole", msg.getAgentRole());
                                return map;
                            })
                            .collect(java.util.stream.Collectors.toList())
                )
                .map(Response::success);
    }

    // ==================== 共识决策 API ====================

    /**
     * 发起投票
     * 
     * @param swarmId 群组 ID
     * @param request 投票请求
     * @return 投票会话信息
     */
    @PostMapping("/{swarmId}/votes")
    @RequirePermission("swarm:write")
    public Mono<Response<Map<String, Object>>> proposeVote(
            @PathVariable String swarmId,
            @RequestBody ProposeVoteRequest request) {
        logger.info("发起投票：{} (群组：{})", request.getTopic(), swarmId);
        
        VotingConsensus.VotingStrategy strategy = request.getStrategy() != null 
                ? VotingConsensus.VotingStrategy.valueOf(request.getStrategy())
                : VotingConsensus.VotingStrategy.MAJORITY;
        
        return swarmService.proposeVote(
                    swarmId,
                    request.getTopic(),
                    request.getDescription(),
                    request.getOptions(),
                    strategy,
                    request.getTimeoutSeconds()
                )
                .map(session -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("sessionId", session.getSessionId());
                    result.put("topic", session.getTopic());
                    result.put("status", session.getStatus().name());
                    return Response.success(result);
                });
    }

    /**
     * 投票
     * 
     * @param sessionId 投票会话 ID
     * @param request 投票请求
     * @return 投票结果
     */
    @PostMapping("/votes/{sessionId}")
    @RequirePermission("swarm:write")
    public Mono<Response<Boolean>> castVote(
            @PathVariable String sessionId,
            @RequestBody CastVoteRequest request) {
        logger.info("投票：{} -> {} (会话：{})", 
                request.getAgentId(), request.getCandidate(), sessionId);
        
        return swarmService.castVote(
                    sessionId,
                    request.getAgentId(),
                    request.getCandidate(),
                    request.getReason(),
                    request.getWeight()
                )
                .map(Response::success);
    }

    /**
     * 获取投票结果
     * 
     * @param sessionId 投票会话 ID
     * @return 投票会话信息
     */
    @GetMapping("/votes/{sessionId}")
    @RequirePermission("swarm:read")
    public Mono<Response<Map<String, Object>>> getVoteResult(
            @PathVariable String sessionId) {
        logger.info("获取投票结果：{}", sessionId);
        
        return swarmService.getVoteResult(sessionId)
                .map(session -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("sessionId", session.getSessionId());
                    result.put("topic", session.getTopic());
                    result.put("status", session.getStatus().name());
                    result.put("voteCount", session.getVoteCount());
                    result.put("voterCount", session.getVoterCount());
                    result.put("participationRate", session.getParticipationRate());
                    return Response.success(result);
                })
                .switchIfEmpty(
                    Mono.just(Response.error("投票会话不存在"))
                );
    }

    // ==================== 子代理管理 API ====================

    /**
     * 生成子代理
     * 
     * @param request 生成请求
     * @return 运行 ID
     */
    @PostMapping("/subagents")
    @RequirePermission("swarm:write")
    public Mono<Response<Map<String, String>>> spawnSubagent(
            @RequestBody SpawnSubagentRequest request) {
        logger.info("生成子代理：{} (任务：{})", 
                request.getAgentName(), request.getTask());
        
        return swarmService.spawnSubagent(
                    request.getAgentName(),
                    request.getTask(),
                    request.getParentId()
                )
                .map(runId -> {
                    Map<String, String> result = new HashMap<>();
                    result.put("runId", runId);
                    return Response.success(result);
                });
    }

    /**
     * 获取子代理运行状态
     * 
     * @param runId 运行 ID
     * @return 子代理运行状态
     */
    @GetMapping("/subagents/{runId}")
    @RequirePermission("swarm:read")
    public Mono<Response<Map<String, Object>>> getSubagentRun(
            @PathVariable String runId) {
        logger.info("获取子代理状态：{}", runId);
        
        return swarmService.getSubagentRun(runId)
                .map(run -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("runId", run.getRunId());
                    result.put("agentName", run.getAgentName());
                    result.put("task", run.getTask());
                    result.put("status", run.getStatus().name());
                    result.put("output", run.getOutput());
                    result.put("error", run.getError());
                    return Response.success(result);
                })
                .switchIfEmpty(
                    Mono.just(Response.error("子代理运行不存在"))
                );
    }

    /**
     * 列出所有子代理运行
     * 
     * @return 子代理运行列表
     */
    @GetMapping("/subagents")
    public Flux<Response<Map<String, Object>>> listSubagentRuns() {
        logger.info("列出所有子代理运行");
        
        return swarmService.listSubagentRuns()
                .map(run -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("runId", run.getRunId());
                    result.put("agentName", run.getAgentName());
                    result.put("task", run.getTask());
                    result.put("status", run.getStatus().name());
                    return Response.success(result);
                });
    }

    /**
     * 终止子代理
     * 
     * @param runId 运行 ID
     * @return 终止结果
     */
    @DeleteMapping("/subagents/{runId}")
    public Mono<Response<Boolean>> killSubagent(@PathVariable String runId) {
        logger.info("终止子代理：{}", runId);
        
        return swarmService.killSubagent(runId)
                .map(Response::success);
    }

    // ==================== 工作流 API ====================

    /**
     * 获取工作流状态
     * 
     * @param workflowId 工作流 ID
     * @return 工作流状态
     */
    @GetMapping("/workflows/{workflowId}")
    public Mono<Response<Map<String, Object>>> getWorkflowStatus(
            @PathVariable String workflowId) {
        logger.info("获取工作流状态：{}", workflowId);
        
        return swarmService.getWorkflowStatus(workflowId)
                .map(workflow -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("workflowId", workflow.getWorkflowId());
                    result.put("name", workflow.getName());
                    result.put("status", workflow.getStatus().name());
                    result.put("progress", workflow.getProgress());
                    return Response.success(result);
                })
                .switchIfEmpty(
                    Mono.just(Response.error("工作流不存在"))
                );
    }

    // ==================== 辅助方法 ====================

    /**
     * 将 Swarm 转换为响应 Map
     */
    private Map<String, Object> swarmToResponse(Swarm swarm) {
        Map<String, Object> result = new HashMap<>();
        result.put("swarmId", swarm.getSwarmId());
        result.put("name", swarm.getName());
        result.put("description", swarm.getDescription());
        result.put("agentCount", swarm.getAgentCount());
        result.put("createdAt", swarm.getCreatedAt());
        result.put("lastModified", swarm.getLastModified());
        result.put("agents", swarm.getAgents());
        return result;
    }

    // ==================== 请求 DTO ====================

    /**
     * 创建群组请求
     */
    public static class CreateSwarmRequest {
        private String id;
        private String name;
        private String description;
        private String workspaceId;
        private String createdBy;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getWorkspaceId() { return workspaceId; }
        public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }
        public String getCreatedBy() { return createdBy; }
        public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    }

    /**
     * 更新群组请求
     */
    public static class UpdateSwarmRequest {
        private String name;
        private String description;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    /**
     * 添加智能体请求
     */
    public static class AddAgentRequest {
        private String agentId;
        private String role;

        public String getAgentId() { return agentId; }
        public void setAgentId(String agentId) { this.agentId = agentId; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }

    /**
     * 发送消息请求
     */
    public static class SendMessageRequest {
        private String senderId;
        private String senderName;
        private String content;
        private String agentRole;

        public String getSenderId() { return senderId; }
        public void setSenderId(String senderId) { this.senderId = senderId; }
        public String getSenderName() { return senderName; }
        public void setSenderName(String senderName) { this.senderName = senderName; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public String getAgentRole() { return agentRole; }
        public void setAgentRole(String agentRole) { this.agentRole = agentRole; }
    }

    /**
     * 发起投票请求
     */
    public static class ProposeVoteRequest {
        private String topic;
        private String description;
        private List<String> options;
        private String strategy;
        private Long timeoutSeconds;

        public String getTopic() { return topic; }
        public void setTopic(String topic) { this.topic = topic; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }
        public String getStrategy() { return strategy; }
        public void setStrategy(String strategy) { this.strategy = strategy; }
        public Long getTimeoutSeconds() { return timeoutSeconds; }
        public void setTimeoutSeconds(Long timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    }

    /**
     * 投票请求
     */
    public static class CastVoteRequest {
        private String agentId;
        private String candidate;
        private String reason;
        private Double weight;

        public String getAgentId() { return agentId; }
        public void setAgentId(String agentId) { this.agentId = agentId; }
        public String getCandidate() { return candidate; }
        public void setCandidate(String candidate) { this.candidate = candidate; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public Double getWeight() { return weight; }
        public void setWeight(Double weight) { this.weight = weight; }
    }

    /**
     * 生成子代理请求
     */
    public static class SpawnSubagentRequest {
        private String agentName;
        private String task;
        private String parentId;

        public String getAgentName() { return agentName; }
        public void setAgentName(String agentName) { this.agentName = agentName; }
        public String getTask() { return task; }
        public void setTask(String task) { this.task = task; }
        public String getParentId() { return parentId; }
        public void setParentId(String parentId) { this.parentId = parentId; }
    }
}
