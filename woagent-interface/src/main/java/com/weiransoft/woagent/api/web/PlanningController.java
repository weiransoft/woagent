package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.swarm.planning.LLMDrivenPlanningService;
import com.weiransoft.woagent.business.swarm.planning.LLMDrivenPlanningService.LLMTaskDecomposition;
import com.weiransoft.woagent.business.swarm.planning.LLMDrivenPlanningService.PlanningContext;
import com.weiransoft.woagent.common.models.Response;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/planning")
public class PlanningController {

    private static final Logger logger = LoggerFactory.getLogger(PlanningController.class);

    private final LLMDrivenPlanningService planningService;

    public PlanningController(LLMDrivenPlanningService planningService) {
        this.planningService = planningService;
    }

    @PostMapping("/decompose")
    public Mono<Response<LLMTaskDecomposition>> decomposeTask(
            @Valid @RequestBody DecomposeRequest request) {
        // 参数校验
        if (request == null) {
            return Mono.just(Response.error("请求体不能为空"));
        }
        
        String taskDescription = request.getTaskDescription();
        if (taskDescription == null || taskDescription.trim().isEmpty()) {
            return Mono.just(Response.error("任务描述不能为空"));
        }
        
        // 限制任务描述长度，防止 DoS
        if (taskDescription.length() > 5000) {
            return Mono.just(Response.error("任务描述过长，最大支持5000字符"));
        }
        
        logger.info("任务分解请求: {}", taskDescription);

        PlanningContext context = new PlanningContext();
        if (request.getConstraints() != null) {
            // 限制约束条件长度
            String constraints = request.getConstraints();
            if (constraints.length() > 2000) {
                constraints = constraints.substring(0, 2000);
            }
            context.setConstraints(constraints);
        }
        if (request.getTimeLimit() != null) {
            context.setTimeLimit(request.getTimeLimit());
        }

        return planningService.decomposeTask(taskDescription, context)
                .map(Response::success)
                .onErrorResume(e -> {
                    logger.error("任务分解失败", e);
                    return Mono.just(Response.error("任务分解失败: " + e.getMessage()));
                })
                .defaultIfEmpty(Response.error("任务分解失败：服务未返回结果"));
    }

    public static class DecomposeRequest {
        private String taskDescription;
        private String constraints;
        private String timeLimit;

        public String getTaskDescription() { return taskDescription; }
        public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
        public String getConstraints() { return constraints; }
        public void setConstraints(String constraints) { this.constraints = constraints; }
        public String getTimeLimit() { return timeLimit; }
        public void setTimeLimit(String timeLimit) { this.timeLimit = timeLimit; }
    }
}
