package com.weiransoft.woagent.business.assistant;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;

/**
 * 基于LLM的智能助手
 * 能够理解用户意图，分解任务，调用工具，协作完成复杂任务
 */
public class LLMAssistant {

    private static final Logger logger = LoggerFactory.getLogger(LLMAssistant.class);

    /**
     * 助手名称
     */
    private final String name;

    /**
     * 助手描述
     */
    private final String description;

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * 执行历史
     */
    private final List<ExecutionHistory> executionHistory;

    /**
     * 构造方法
     */
    public LLMAssistant(String name, String description, ToolExecutor toolExecutor) {
        this.name = name;
        this.description = description;
        this.toolExecutor = toolExecutor;
        this.executionHistory = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 处理用户请求
     * 
     * @param userRequest 用户请求
     * @return 处理结果
     */
    public Mono<String> processRequest(String userRequest) {
        logger.info("处理用户请求: {}", userRequest);
        
        return Mono.fromCallable(() -> {
            // 简单的意图识别 - 基于关键词
            String intent = recognizeIntent(userRequest);
            logger.info("识别到的意图: {}", intent);
            
            // 简单的任务分解
            List<SubTask> subTasks = decomposeTask(userRequest, intent);
            logger.info("分解为 {} 个子任务", subTasks.size());
            
            // 执行任务
            List<ExecutionResult> results = executeTasks(subTasks);
            
            // 生成响应
            String response = generateResponse(results);
            
            // 记录执行历史
            executionHistory.add(new ExecutionHistory(userRequest, intent, subTasks, results, response));
            
            return response;
        });
    }

    /**
     * 识别意图
     */
    private String recognizeIntent(String userRequest) {
        if (userRequest.contains("创建") && userRequest.contains("团队")) {
            return "CREATE_TEAM";
        } else if (userRequest.contains("创建") && userRequest.contains("工作流")) {
            return "CREATE_WORKFLOW";
        } else if (userRequest.contains("执行") || userRequest.contains("完成")) {
            return "EXECUTE_TASK";
        } else if (userRequest.contains("分析")) {
            return "ANALYZE";
        }
        return "GENERAL";
    }

    /**
     * 分解任务
     */
    private List<SubTask> decomposeTask(String userRequest, String intent) {
        List<SubTask> subTasks = new ArrayList<>();
        
        switch (intent) {
            case "CREATE_TEAM":
                SubTask research = new SubTask();
                research.setName("调研团队需求");
                research.setDescription("分析并确定团队需要的角色和能力");
                research.setType("RESEARCH");
                subTasks.add(research);
                
                SubTask config = new SubTask();
                config.setName("配置团队成员");
                config.setDescription("根据需求配置团队成员");
                config.setType("COORDINATION");
                config.getDependencies().add(research.getId());
                subTasks.add(config);
                break;
                
            case "CREATE_WORKFLOW":
                SubTask design = new SubTask();
                design.setName("设计工作流");
                design.setDescription("设计和规划工作流");
                design.setType("RESEARCH");
                subTasks.add(design);
                
                SubTask implement = new SubTask();
                implement.setName("实现工作流");
                implement.setDescription("实现工作流逻辑");
                implement.setType("DEVELOPMENT");
                implement.getDependencies().add(design.getId());
                subTasks.add(implement);
                break;
                
            default:
                SubTask execute = new SubTask();
                execute.setName("执行任务");
                execute.setDescription(userRequest);
                execute.setType("EXECUTION");
                subTasks.add(execute);
        }
        
        return subTasks;
    }

    /**
     * 执行任务列表
     */
    private List<ExecutionResult> executeTasks(List<SubTask> subTasks) {
        List<ExecutionResult> results = new ArrayList<>();
        
        for (SubTask task : subTasks) {
            try {
                logger.info("执行子任务: {}", task.getDescription());
                
                // 选择合适的工具
                String toolName = selectTool(task);
                logger.info("选择工具: {}", toolName);
                
                // 准备工具参数
                Map<String, Object> parameters = prepareToolParameters(task);
                
                // 执行工具
                ToolResult toolResult = toolExecutor.execute(toolName, parameters).block();
                
                // 记录结果
                ExecutionResult result = new ExecutionResult(task, toolName, toolResult);
                results.add(result);
                
                logger.info("工具执行完成: {}", toolResult.isSuccess());
                
            } catch (Exception e) {
                logger.error("执行子任务失败: {}", e.getMessage());
                ExecutionResult result = new ExecutionResult(task, "", e.getMessage());
                results.add(result);
            }
        }
        
        return results;
    }

    /**
     * 选择工具
     */
    private String selectTool(SubTask task) {
        String type = task.getType();
        
        switch (type) {
            case "RESEARCH":
                return "analyze_requirements";
            case "DEVELOPMENT":
                return "create_workflow";
            case "COORDINATION":
                return "create_swarm";
            default:
                return "execute_task";
        }
    }

    /**
     * 准备工具参数
     */
    private Map<String, Object> prepareToolParameters(SubTask task) {
        Map<String, Object> params = new HashMap<>();
        params.put("task_id", task.getId());
        params.put("task_name", task.getName());
        params.put("task_description", task.getDescription());
        return params;
    }

    /**
     * 生成响应
     */
    private String generateResponse(List<ExecutionResult> results) {
        StringBuilder response = new StringBuilder();
        response.append("任务执行完成。\n\n");
        
        for (ExecutionResult result : results) {
            response.append("- ").append(result.getTask().getName());
            if (result.isSuccess()) {
                response.append(" ✅\n");
            } else {
                response.append(" ❌\n");
                response.append("  原因: ").append(result.getErrorMessage()).append("\n");
            }
        }
        
        return response.toString();
    }

    /**
     * 获取执行历史
     */
    public List<ExecutionHistory> getExecutionHistory() {
        return new ArrayList<>(executionHistory);
    }

    /**
     * 清理执行历史
     */
    public void clearHistory() {
        executionHistory.clear();
    }

    // ========== 内部类 ==========

    /**
     * 子任务
     */
    public static class SubTask {
        private String id = UUID.randomUUID().toString();
        private String name;
        private String description;
        private String type;
        private List<String> dependencies = new ArrayList<>();

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public List<String> getDependencies() { return dependencies; }
        public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
    }

    /**
     * 执行结果
     */
    public static class ExecutionResult {
        private final SubTask task;
        private final String toolName;
        private final ToolResult toolResult;
        private final String errorMessage;
        private final long executionTime;

        public ExecutionResult(SubTask task, String toolName, ToolResult toolResult) {
            this.task = task;
            this.toolName = toolName;
            this.toolResult = toolResult;
            this.errorMessage = null;
            this.executionTime = System.currentTimeMillis();
        }

        public ExecutionResult(SubTask task, String toolName, String errorMessage) {
            this.task = task;
            this.toolName = toolName;
            this.toolResult = null;
            this.errorMessage = errorMessage;
            this.executionTime = System.currentTimeMillis();
        }

        public SubTask getTask() { return task; }
        public String getToolName() { return toolName; }
        public ToolResult getToolResult() { return toolResult; }
        public String getErrorMessage() { return errorMessage; }
        public long getExecutionTime() { return executionTime; }
        public boolean isSuccess() { return errorMessage == null && toolResult != null && toolResult.isSuccess(); }
    }

    /**
     * 执行历史
     */
    public static class ExecutionHistory {
        private final String userRequest;
        private final String intent;
        private final List<SubTask> subTasks;
        private final List<ExecutionResult> results;
        private final String response;
        private final long timestamp;

        public ExecutionHistory(String userRequest, String intent, List<SubTask> subTasks, 
                                  List<ExecutionResult> results, String response) {
            this.userRequest = userRequest;
            this.intent = intent;
            this.subTasks = subTasks;
            this.results = results;
            this.response = response;
            this.timestamp = System.currentTimeMillis();
        }

        public String getUserRequest() { return userRequest; }
        public String getIntent() { return intent; }
        public List<SubTask> getSubTasks() { return subTasks; }
        public List<ExecutionResult> getResults() { return results; }
        public String getResponse() { return response; }
        public long getTimestamp() { return timestamp; }
    }
}
