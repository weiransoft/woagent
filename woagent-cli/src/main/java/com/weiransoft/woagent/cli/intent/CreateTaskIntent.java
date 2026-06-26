package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.business.task.Task;
import com.weiransoft.woagent.business.task.TaskManager;
import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.core.collaboration.TaskPriority;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import reactor.core.publisher.Mono;

/**
 * 创建任务意图
 * 通过对话式理解用户需求创建任务
 *
 * 使用方式：
 * - "创建任务 标题是xxx"
 * - "创建一个高优先级的任务"
 *
 * @since 1.0.0
 */
public class CreateTaskIntent extends Intent {

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String description;

    /** 优先级字符串 */
    private String priority = "MEDIUM";

    @Override
    public String getIntentName() {
        return "create_task";
    }

    /**
     * 执行创建任务
     *
     * @param bridge 服务桥接器
     * @return 创建的任务对象
     */
    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        if (title == null || title.trim().isEmpty()) {
            return Mono.just("错误：任务标题不能为空");
        }

        Task task = new Task();
        task.setTitle(title.trim());
        task.setDescription(description != null ? description.trim() : "");
        task.setStatus(TaskStatus.PENDING);

        int priorityLevel = parsePriority(priority);
        task.setPriority(priorityLevel);

        TaskManager taskManager = bridge.getTaskBridge().getTaskManager();
        if (taskManager != null) {
            try {
                TaskManager.TaskProcessingResult result =
                    taskManager.processTask(task, "cli-user", false).block();
                if (result != null && result.isSuccess()) {
                    return Mono.just("任务创建成功！任务ID: " + result.getTaskId());
                } else if (result != null) {
                    return Mono.just("任务创建失败: " + result.getMessage());
                }
            } catch (Exception e) {
                return Mono.just("任务创建失败: " + e.getMessage());
            }
        }

        task.setId("task-" + System.currentTimeMillis());
        return Mono.just(task);
    }

    /**
     * 解析优先级字符串为数值
     *
     * @param priority 优先级字符串
     * @return 优先级数值
     */
    private int parsePriority(String priority) {
        if (priority == null || priority.trim().isEmpty()) {
            return TaskPriority.MEDIUM;
        }
        String upper = priority.toUpperCase().trim();
        return switch (upper) {
            case "LOW" -> TaskPriority.LOW;
            case "HIGH", "高" -> TaskPriority.HIGH;
            case "URGENT", "紧急" -> TaskPriority.URGENT;
            default -> TaskPriority.MEDIUM;
        };
    }

    @Override
    public Intent validate() {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("任务标题不能为空");
        }
        return this;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }
}