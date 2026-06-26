package com.weiransoft.woagent.core.subagent;

import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.workspace.WorkspaceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.Resource;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

/**
 * 子智能体管理器
 * 负责管理复杂任务的自动拆分和并行执行
 * 
 * 核心功能：
 * 1. 任务自动分解
 * 2. 子智能体并行执行
 * 3. 结果自动合成
 * 4. 子智能体上下文隔离
 */
@Component
public class SubagentManager {

    private static final Logger log = LoggerFactory.getLogger(SubagentManager.class);

    /**
     * 最大并行子任务数
     */
    private static final int MAX_PARALLEL_SUBTASKS = 5;

    /**
     * 工作空间管理器
     */
    @Resource
    private WorkspaceManager workspaceManager;

    /**
     * 智能体管理器
     */
    @Resource
    private AgentManager agentManager;

    /**
         * 子智能体运行结果
         */
        public static class SubagentRun {
            /**
             * 运行 ID
             */
            private String id;
            
            /**
             * 任务描述
             */
            private String task;
            
            /**
             * 执行结果
             */
            private String result;
            
            /**
             * 是否成功
             */
            private boolean success;
            
            /**
             * 开始时间
             */
            private long startTime;
            
            /**
             * 结束时间
             */
            private long endTime;

            public String getId() {
                return id;
            }

            public void setId(String id) {
                this.id = id;
            }

            public String getTask() {
                return task;
            }

            public void setTask(String task) {
                this.task = task;
            }

            public String getResult() {
                return result;
            }

            public void setResult(String result) {
                this.result = result;
            }

            public boolean isSuccess() {
                return success;
            }

            public void setSuccess(boolean success) {
                this.success = success;
            }

            public long getStartTime() {
                return startTime;
            }

            public void setStartTime(long startTime) {
                this.startTime = startTime;
            }

            public long getEndTime() {
                return endTime;
            }

            public void setEndTime(long endTime) {
                this.endTime = endTime;
            }
        }

    /**
     * 执行复杂任务
     * @param mainThreadId 主线程 ID
     * @param task 任务描述
     * @return 子智能体运行结果列表
     */
    public Mono<List<SubagentRun>> executeComplexTask(String mainThreadId, String task) {
        // 使用现有的任务管理器分解任务
        return Mono.fromCallable(() -> {
            // 这里可以集成现有的任务分解功能
            // 暂时使用简单的任务拆分逻辑
            List<String> subtasks = splitTask(task);
            List<SubagentRun> results = new ArrayList<>();
            
            // 并行执行子任务
            int parallelism = Math.min(subtasks.size(), MAX_PARALLEL_SUBTASKS);
            ExecutorService executorService = Executors.newFixedThreadPool(parallelism);
            List<Future<SubagentRun>> futures = new ArrayList<>();
            
            for (int i = 0; i < subtasks.size(); i++) {
                final int index = i;
                final String subtask = subtasks.get(i);
                
                futures.add(executorService.submit(() -> {
                    return executeSubtask(mainThreadId, index, subtask);
                }));
            }
            
            // 收集结果
            for (Future<SubagentRun> future : futures) {
                try {
                    results.add(future.get());
                } catch (Exception e) {
                    log.error("获取子任务结果失败: {}", e.getMessage());
                    // 创建失败的运行结果
                    SubagentRun failedRun = new SubagentRun();
                    failedRun.setId(mainThreadId + "-sub-error");
                    failedRun.setTask("未知任务");
                    failedRun.setResult("执行失败: " + e.getMessage());
                    failedRun.setSuccess(false);
                    failedRun.setStartTime(System.currentTimeMillis());
                    failedRun.setEndTime(System.currentTimeMillis());
                    results.add(failedRun);
                }
            }
            
            executorService.shutdown();
            
            log.info("复杂任务执行完成: mainThreadId={}, 子任务数={}, 成功数={}", 
                    mainThreadId, subtasks.size(), 
                    results.stream().filter(SubagentRun::isSuccess).count());
            
            return results;
        });
    }

    /**
     * 拆分任务
     * @param task 任务描述
     * @return 子任务列表
     */
    private List<String> splitTask(String task) {
        // 这里可以集成现有的任务分解功能
        // 简单示例：根据任务内容拆分
        List<String> subtasks = new ArrayList<>();
        
        if (task.contains("研究") && task.contains("报告")) {
            subtasks.add("收集相关信息和数据");
            subtasks.add("分析收集到的信息");
            subtasks.add("撰写报告大纲");
            subtasks.add("完成报告内容");
        } else if (task.contains("代码") && task.contains("优化")) {
            subtasks.add("分析现有代码");
            subtasks.add("识别性能瓶颈");
            subtasks.add("实现优化方案");
            subtasks.add("测试优化效果");
        } else if (task.contains("设计") && task.contains("系统")) {
            subtasks.add("需求分析和整理");
            subtasks.add("系统架构设计");
            subtasks.add("详细设计文档编写");
            subtasks.add("设计方案评审和优化");
        } else {
            // 如果无法拆分，将整个任务作为一个子任务
            subtasks.add(task);
        }
        
        log.info("任务拆分完成: 原任务='{}', 子任务数={}", task, subtasks.size());
        return subtasks;
    }

    /**
     * 执行子任务
     * @param mainThreadId 主线程 ID
     * @param index 子任务索引
     * @param subtask 子任务描述
     * @return 子任务运行结果
     */
    private SubagentRun executeSubtask(String mainThreadId, int index, String subtask) {
        SubagentRun run = new SubagentRun();
        run.setId(mainThreadId + "-sub-" + index);
        run.setTask(subtask);
        run.setStartTime(System.currentTimeMillis());
        
        try {
            // 初始化子智能体的工作空间
            workspaceManager.initializeWorkspace(run.getId()).block();
            
            // 执行子任务
            // 这里可以实现更复杂的子任务执行逻辑
            // 例如创建一个新的 Agent 实例来执行子任务
            String result = executeSubtaskLogic(run.getId(), subtask);
            
            run.setResult(result);
            run.setSuccess(true);
        } catch (Exception e) {
            run.setResult("执行失败：" + e.getMessage());
            run.setSuccess(false);
            log.error("执行子任务失败: task={}, error={}", subtask, e.getMessage());
        } finally {
            run.setEndTime(System.currentTimeMillis());
        }
        
        return run;
    }

    /**
     * 执行子任务逻辑
     * @param subagentId 子智能体 ID
     * @param subtask 子任务描述
     * @return 执行结果
     */
    private String executeSubtaskLogic(String subagentId, String subtask) {
        try {
            // 1. 从 AgentManager 获取子智能体实例
            Agent agent = agentManager.getAgent(subagentId)
                .block(Duration.ofSeconds(5));

            if (agent == null) {
                log.error("子智能体不存在: subagentId={}", subagentId);
                return "错误：子智能体不存在 (ID: " + subagentId + ")";
            }

            // 2. 创建任务对象
            AgentTask task = new AgentTask();
            task.setTaskId(UUID.randomUUID().toString());
            task.setTaskDescription(subtask);

            // 3. 执行任务
            log.info("开始执行子任务: subagentId={}, task={}", subagentId, subtask);
            AgentResponse response = agent.execute(task, new HashMap<>())
                .timeout(Duration.ofMinutes(5))
                .block();

            // 4. 处理执行结果
            if (response != null && response.isSuccess()) {
                String output = response.getResponseData() != null
                    ? String.valueOf(response.getResponseData().get("output"))
                    : "执行成功";

                log.info("子任务执行成功: subagentId={}, task={}", subagentId, subtask);
                return output;
            } else {
                String errorMsg = response != null ? response.getErrorMessage() : "无响应";
                log.error("子任务执行失败: subagentId={}, task={}, error={}",
                    subagentId, subtask, errorMsg);
                return "错误：" + errorMsg;
            }

        } catch (Exception e) {
            log.error("执行子任务异常: subagentId={}, task={}, error={}",
                subagentId, subtask, e.getMessage(), e);
            return "异常：" + e.getMessage();
        }
    }

    /**
     * 合成结果
     * @param runs 子智能体运行结果列表
     * @return 合成后的结果
     */
    public Mono<String> synthesizeResults(List<SubagentRun> runs) {
        return Mono.fromCallable(() -> {
            StringBuilder synthesis = new StringBuilder();
            
            synthesis.append("# 任务执行结果\n\n");
            
            for (SubagentRun run : runs) {
                synthesis.append("## 子任务: " + run.getTask() + "\n");
                synthesis.append("状态: " + (run.isSuccess() ? "成功" : "失败") + "\n");
                synthesis.append("执行时间: " + (run.getEndTime() - run.getStartTime()) + "ms\n");
                synthesis.append("结果: " + run.getResult() + "\n\n");
            }
            
            // 添加总结
            long totalTime = runs.stream().mapToLong(r -> r.getEndTime() - r.getStartTime()).sum();
            long successCount = runs.stream().filter(SubagentRun::isSuccess).count();
            
            synthesis.append("# 总结\n");
            synthesis.append("总子任务数: " + runs.size() + "\n");
            synthesis.append("成功数: " + successCount + "\n");
            synthesis.append("失败数: " + (runs.size() - successCount) + "\n");
            synthesis.append("总执行时间: " + totalTime + "ms\n");
            synthesis.append("平均执行时间: " + (runs.size() > 0 ? totalTime / runs.size() : 0) + "ms\n");
            
            return synthesis.toString();
        });
    }

    /**
     * 执行复杂任务并合成结果
     * @param mainThreadId 主线程 ID
     * @param task 任务描述
     * @return 合成后的结果
     */
    public Mono<String> executeAndSynthesize(String mainThreadId, String task) {
        return executeComplexTask(mainThreadId, task)
            .flatMap(this::synthesizeResults);
    }
}
