package com.weiransoft.woagent.business.longtask.manager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskListRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 任务清单管理器
 *
 * 核心功能：
 * 1. 任务清单创建 - 创建新的任务清单
 * 2. 任务项添加和管理 - 管理清单中的任务项
 * 3. 依赖关系处理 - 支持任务依赖管理
 * 4. 进度跟踪 - 跟踪整体进度
 * 5. Markdown导出 - 导出为Markdown格式
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Component
public class TaskListManager {

    private static final Logger logger = LoggerFactory.getLogger(TaskListManager.class);

    /** 任务清单仓储 */
    private final TaskListRepository taskListRepository;

    /** 任务项仓储 */
    private final TaskItemRepository taskItemRepository;

    /** JSON处理对象 */
    private final ObjectMapper objectMapper;

    /**
     * 构造函数
     *
     * @param taskListRepository 任务清单仓储
     * @param taskItemRepository 任务项仓储
     * @param objectMapper JSON处理对象
     */
    public TaskListManager(
            @Autowired(required = false) TaskListRepository taskListRepository,
            @Autowired(required = false) TaskItemRepository taskItemRepository,
            ObjectMapper objectMapper) {
        this.taskListRepository = taskListRepository;
        this.taskItemRepository = taskItemRepository;
        this.objectMapper = objectMapper;
    }

    // ==================== 任务清单操作 ====================

    /**
     * 创建任务清单
     *
     * @param name 清单名称
     * @param description 清单描述
     * @param createdBy 创建者
     * @return 创建的任务清单
     */
    @Transactional
    public TaskList createTaskList(String name, String description, String createdBy) {
        String taskListId = generateTaskListId();

        TaskList taskList = new TaskList(taskListId, name);
        taskList.setDescription(description);
        taskList.setCreatedBy(createdBy);
        taskList.setStatus("active");
        taskList.setCreatedAt(Instant.now());
        taskList.setUpdatedAt(Instant.now());

        TaskList saved = taskListRepository.save(taskList);
        logger.info("创建任务清单成功: {}", saved.toSummary());

        return saved;
    }

    /**
     * 获取任务清单
     *
     * @param taskListId 任务清单ID
     * @return 任务清单
     */
    public Optional<TaskList> getTaskList(String taskListId) {
        return taskListRepository.findById(taskListId);
    }

    /**
     * 更新任务清单
     *
     * @param taskList 任务清单
     * @return 更新后的任务清单
     */
    @Transactional
    public TaskList updateTaskList(TaskList taskList) {
        taskList.setUpdatedAt(Instant.now());
        return taskListRepository.save(taskList);
    }

    /**
     * 删除任务清单（同时删除所有任务项）
     *
     * @param taskListId 任务清单ID
     */
    @Transactional
    public void deleteTaskList(String taskListId) {
        // 先删除所有任务项
        taskItemRepository.deleteByTaskListId(taskListId);
        // 再删除任务清单
        taskListRepository.deleteById(taskListId);
        logger.info("删除任务清单: {}", taskListId);
    }

    /**
     * 获取用户的所有任务清单
     *
     * @param createdBy 创建者
     * @return 任务清单列表
     */
    public List<TaskList> getTaskListsByCreator(String createdBy) {
        return taskListRepository.findByCreatedBy(createdBy);
    }

    // ==================== 任务项操作 ====================

    /**
     * 添加任务项到清单
     *
     * @param taskListId 任务清单ID
     * @param title 任务标题
     * @param description 任务描述
     * @param priority 优先级
     * @param createdBy 创建者
     * @return 添加的任务项
     */
    @Transactional
    public TaskItem addTaskItem(
            String taskListId,
            String title,
            String description,
            TaskPriority priority,
            String createdBy) {

        String taskId = generateTaskItemId();

        TaskItem taskItem = new TaskItem(taskId, taskListId, title);
        taskItem.setDescription(description);
        taskItem.setPriority(priority != null ? priority : TaskPriority.MEDIUM);
        taskItem.setCreatedBy(createdBy);
        taskItem.setStatus(TaskItemStatus.PENDING);
        taskItem.setCreatedAt(Instant.now());

        TaskItem saved = taskItemRepository.save(taskItem);
        logger.info("添加任务项成功: {}", saved.toSummary());

        // 更新清单的总工时
        updateTaskListTotalHours(taskListId);

        return saved;
    }

    /**
     * 批量添加任务项
     *
     * @param taskListId 任务清单ID
     * @param items 任务项列表
     * @return 添加的任务项列表
     */
    @Transactional
    public List<TaskItem> addTaskItems(String taskListId, List<TaskItem> items) {
        List<TaskItem> savedItems = new ArrayList<>();

        for (TaskItem item : items) {
            if (item.getTaskId() == null || item.getTaskId().isEmpty()) {
                item.setTaskId(generateTaskItemId());
            }
            item.setTaskListId(taskListId);
            item.setCreatedAt(Instant.now());
            if (item.getStatus() == null) {
                item.setStatus(TaskItemStatus.PENDING);
            }
            if (item.getPriority() == null) {
                item.setPriority(TaskPriority.MEDIUM);
            }
            savedItems.add(taskItemRepository.save(item));
        }

        logger.info("批量添加任务项: {} 个", savedItems.size());

        // 更新清单的总工时
        updateTaskListTotalHours(taskListId);

        return savedItems;
    }

    /**
     * 获取任务项
     *
     * @param taskId 任务项ID
     * @return 任务项
     */
    public Optional<TaskItem> getTaskItem(String taskId) {
        return taskItemRepository.findById(taskId);
    }

    /**
     * 更新任务项
     *
     * @param taskItem 任务项
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem updateTaskItem(TaskItem taskItem) {
        TaskItem saved = taskItemRepository.save(taskItem);

        // 更新清单进度
        updateTaskListProgress(taskItem.getTaskListId());

        return saved;
    }

    /**
     * 删除任务项
     *
     * @param taskId 任务项ID
     */
    @Transactional
    public void deleteTaskItem(String taskId) {
        Optional<TaskItem> optionalItem = taskItemRepository.findById(taskId);
        if (optionalItem.isPresent()) {
            String taskListId = optionalItem.get().getTaskListId();
            taskItemRepository.deleteById(taskId);
            logger.info("删除任务项: {}", taskId);

            // 更新清单进度
            updateTaskListProgress(taskListId);
        }
    }

    /**
     * 获取任务清单的所有任务项
     *
     * @param taskListId 任务清单ID
     * @return 任务项列表
     */
    public List<TaskItem> getTaskItems(String taskListId) {
        return taskItemRepository.findByTaskListId(taskListId);
    }

    /**
     * 获取任务清单的所有任务项（按优先级排序）
     *
     * @param taskListId 任务清单ID
     * @return 按优先级排序的任务项列表
     */
    public List<TaskItem> getTaskItemsSortedByPriority(String taskListId) {
        List<TaskItem> items = taskItemRepository.findByTaskListIdOrderByPriority(taskListId);
        return sortByPriority(items);
    }

    // ==================== 任务状态管理 ====================

    /**
     * 更新任务项状态
     *
     * @param taskId 任务项ID
     * @param status 新状态
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem updateTaskItemStatus(String taskId, TaskItemStatus status) {
        Optional<TaskItem> optionalItem = taskItemRepository.findById(taskId);

        if (optionalItem.isEmpty()) {
            throw new RuntimeException("任务项不存在: " + taskId);
        }

        TaskItem taskItem = optionalItem.get();
        taskItem.updateStatus(status);
        TaskItem saved = taskItemRepository.save(taskItem);

        // 更新清单进度
        updateTaskListProgress(taskItem.getTaskListId());

        logger.info("更新任务项状态: {} -> {}", taskId, status);
        return saved;
    }

    /**
     * 标记任务项为进行中
     *
     * @param taskId 任务项ID
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem startTaskItem(String taskId) {
        return updateTaskItemStatus(taskId, TaskItemStatus.IN_PROGRESS);
    }

    /**
     * 标记任务项为已完成
     *
     * @param taskId 任务项ID
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem completeTaskItem(String taskId) {
        return updateTaskItemStatus(taskId, TaskItemStatus.COMPLETED);
    }

    /**
     * 标记任务项为被阻塞
     *
     * @param taskId 任务项ID
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem blockTaskItem(String taskId) {
        return updateTaskItemStatus(taskId, TaskItemStatus.BLOCKED);
    }

    /**
     * 标记任务项为已取消
     *
     * @param taskId 任务项ID
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem cancelTaskItem(String taskId) {
        return updateTaskItemStatus(taskId, TaskItemStatus.CANCELLED);
    }

    // ==================== 依赖关系管理 ====================

    /**
     * 设置任务项的依赖
     *
     * @param taskId 任务项ID
     * @param dependsOn 依赖的任务ID列表
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem setTaskDependencies(String taskId, List<String> dependsOn) {
        Optional<TaskItem> optionalItem = taskItemRepository.findById(taskId);

        if (optionalItem.isEmpty()) {
            throw new RuntimeException("任务项不存在: " + taskId);
        }

        TaskItem taskItem = optionalItem.get();

        try {
            taskItem.setDependsOnJson(objectMapper.writeValueAsString(dependsOn));
        } catch (JsonProcessingException e) {
            logger.error("序列化依赖列表失败", e);
            throw new RuntimeException("序列化依赖列表失败", e);
        }

        return taskItemRepository.save(taskItem);
    }

    /**
     * 获取任务项的依赖列表
     *
     * @param taskItem 任务项
     * @return 依赖的任务ID列表
     */
    public List<String> getTaskDependencies(TaskItem taskItem) {
        try {
            if (taskItem.getDependsOnJson() == null || taskItem.getDependsOnJson().isEmpty()) {
                return new ArrayList<>();
            }
            return objectMapper.readValue(
                    taskItem.getDependsOnJson(),
                    new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析依赖列表失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 检查任务项的依赖是否都完成
     *
     * @param taskId 任务项ID
     * @return 如果所有依赖都完成返回true
     */
    public boolean checkDependenciesCompleted(String taskId) {
        Optional<TaskItem> optionalItem = taskItemRepository.findById(taskId);

        if (optionalItem.isEmpty()) {
            return false;
        }

        TaskItem taskItem = optionalItem.get();
        List<String> dependencies = getTaskDependencies(taskItem);

        if (dependencies.isEmpty()) {
            return true;
        }

        for (String depId : dependencies) {
            Optional<TaskItem> depItem = taskItemRepository.findById(depId);
            if (depItem.isEmpty() || depItem.get().getStatus() != TaskItemStatus.COMPLETED) {
                return false;
            }
        }

        return true;
    }

    /**
     * 获取可执行的任务项（依赖都已完成的任务项）
     *
     * @param taskListId 任务清单ID
     * @return 可执行的任务项列表
     */
    public List<TaskItem> getExecutableTasks(String taskListId) {
        List<TaskItem> pendingTasks = taskItemRepository.findByTaskListIdAndStatus(
                taskListId, TaskItemStatus.PENDING);

        return pendingTasks.stream()
                .filter(task -> checkDependenciesCompleted(task.getTaskId()))
                .collect(Collectors.toList());
    }

    // ==================== 进度跟踪 ====================

    /**
     * 获取任务清单进度
     *
     * @param taskListId 任务清单ID
     * @return 进度百分比 (0-100)
     */
    public double getTaskListProgress(String taskListId) {
        Optional<TaskList> optionalList = taskListRepository.findById(taskListId);

        if (optionalList.isEmpty()) {
            return 0.0;
        }

        TaskList taskList = optionalList.get();
        return taskList.calculateProgress();
    }

    /**
     * 获取任务清单统计信息
     *
     * @param taskListId 任务清单ID
     * @return 统计信息 [总数, 已完成, 进行中, 待处理, 已阻塞]
     */
    public int[] getTaskListStatistics(String taskListId) {
        List<TaskItem> items = taskItemRepository.findByTaskListId(taskListId);

        int total = items.size();
        int completed = 0;
        int inProgress = 0;
        int pending = 0;
        int blocked = 0;

        for (TaskItem item : items) {
            switch (item.getStatus()) {
                case COMPLETED:
                    completed++;
                    break;
                case IN_PROGRESS:
                    inProgress++;
                    break;
                case PENDING:
                    pending++;
                    break;
                case BLOCKED:
                    blocked++;
                    break;
                case CANCELLED:
                    break;
            }
        }

        return new int[]{total, completed, inProgress, pending, blocked};
    }

    /**
     * 更新任务清单的总工时
     *
     * @param taskListId 任务清单ID
     */
    private void updateTaskListTotalHours(String taskListId) {
        Optional<TaskList> optionalList = taskListRepository.findById(taskListId);

        if (optionalList.isEmpty()) {
            return;
        }

        TaskList taskList = optionalList.get();
        List<TaskItem> items = taskItemRepository.findByTaskListId(taskListId);

        double totalHours = items.stream()
                .mapToDouble(TaskItem::getEstimatedHours)
                .sum();

        taskList.updateTotalHours(totalHours);
        taskListRepository.save(taskList);
    }

    /**
     * 更新任务清单的进度
     *
     * @param taskListId 任务清单ID
     */
    private void updateTaskListProgress(String taskListId) {
        Optional<TaskList> optionalList = taskListRepository.findById(taskListId);

        if (optionalList.isEmpty()) {
            return;
        }

        TaskList taskList = optionalList.get();
        List<TaskItem> items = taskItemRepository.findByTaskListId(taskListId);

        // 计算已完成工时
        double completedHours = items.stream()
                .filter(item -> item.getStatus() == TaskItemStatus.COMPLETED)
                .mapToDouble(TaskItem::getEstimatedHours)
                .sum();

        taskList.updateCompletedHours(completedHours);
        taskListRepository.save(taskList);
    }

    // ==================== Markdown导出 ====================

    /**
     * 导出任务清单为Markdown格式
     *
     * @param taskListId 任务清单ID
     * @return Markdown格式字符串
     */
    public String exportToMarkdown(String taskListId) {
        Optional<TaskList> optionalList = taskListRepository.findById(taskListId);

        if (optionalList.isEmpty()) {
            throw new RuntimeException("任务清单不存在: " + taskListId);
        }

        TaskList taskList = optionalList.get();
        List<TaskItem> items = getTaskItemsSortedByPriority(taskListId);

        StringBuilder sb = new StringBuilder();

        // 标题
        sb.append("# ").append(taskList.getName()).append("\n\n");

        // 描述
        if (taskList.getDescription() != null && !taskList.getDescription().isEmpty()) {
            sb.append(taskList.getDescription()).append("\n\n");
        }

        // 进度
        int[] stats = getTaskListStatistics(taskListId);
        sb.append("## 进度\n\n");
        sb.append(String.format("- 总计: %d\n", stats[0]));
        sb.append(String.format("- 已完成: %d\n", stats[1]));
        sb.append(String.format("- 进行中: %d\n", stats[2]));
        sb.append(String.format("- 待处理: %d\n", stats[3]));
        sb.append(String.format("- 已阻塞: %d\n", stats[4]));
        sb.append(String.format("- 进度: %.1f%%\n\n", taskList.calculateProgress()));

        // 任务列表
        sb.append("## 任务列表\n\n");

        for (TaskItem item : items) {
            String checkbox = item.getStatus() == TaskItemStatus.COMPLETED ? "[x]" : "[ ]";
            String priorityEmoji = getPriorityEmoji(item.getPriority());

            sb.append(String.format("- %s %s %s\n",
                    checkbox, priorityEmoji, item.getTitle()));

            if (item.getDescription() != null && !item.getDescription().isEmpty()) {
                sb.append(String.format("  - %s\n", item.getDescription()));
            }

            if (item.getAssignedAgent() != null) {
                sb.append(String.format("  - 负责: %s\n", item.getAssignedAgent()));
            }
        }

        return sb.toString();
    }

    /**
     * 获取优先级对应的表情符号
     *
     * @param priority 优先级
     * @return 表情符号
     */
    private String getPriorityEmoji(TaskPriority priority) {
        if (priority == null) {
            return "";
        }
        switch (priority) {
            case CRITICAL:
                return "🔴";
            case HIGH:
                return "🟠";
            case MEDIUM:
                return "🟡";
            case LOW:
                return "🟢";
            default:
                return "";
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 按优先级排序任务项
     *
     * @param items 任务项列表
     * @return 排序后的列表
     */
    private List<TaskItem> sortByPriority(List<TaskItem> items) {
        return items.stream()
                .sorted(Comparator.comparing(
                        item -> item.getPriority() != null ? item.getPriority().getValue() : 999))
                .collect(Collectors.toList());
    }

    /**
     * 生成任务清单ID
     *
     * @return 任务清单ID
     */
    private String generateTaskListId() {
        return String.format("tl-%s", UUID.randomUUID().toString().substring(0, 8));
    }

    /**
     * 生成任务项ID
     *
     * @return 任务项ID
     */
    private String generateTaskItemId() {
        return String.format("ti-%s", UUID.randomUUID().toString().substring(0, 8));
    }

    /**
     * 分配任务项给Agent
     *
     * @param taskId 任务项ID
     * @param agentId Agent ID
     * @return 更新后的任务项
     */
    @Transactional
    public TaskItem assignTaskItem(String taskId, String agentId) {
        Optional<TaskItem> optionalItem = taskItemRepository.findById(taskId);

        if (optionalItem.isEmpty()) {
            throw new RuntimeException("任务项不存在: " + taskId);
        }

        TaskItem taskItem = optionalItem.get();
        taskItem.assignTo(agentId);

        return taskItemRepository.save(taskItem);
    }
}