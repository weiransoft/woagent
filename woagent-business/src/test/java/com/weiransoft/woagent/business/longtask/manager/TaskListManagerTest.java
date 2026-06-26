package com.weiransoft.woagent.business.longtask.manager;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.longtask.config.LongTaskTestConfiguration;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskListRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TaskListManager 单元测试
 *
 * 测试覆盖：
 * - TLM-001: 任务清单创建
 * - TLM-002: 任务项添加和管理
 * - TLM-003: 依赖关系处理
 * - TLM-004: 进度跟踪
 * - TLM-005: 状态管理
 * - TLM-006: Markdown导出
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(LongTaskTestConfiguration.class)
@DisplayName("TaskListManager 单元测试")
public class TaskListManagerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private TaskListRepository taskListRepository;

    @Autowired
    private TaskItemRepository taskItemRepository;

    @Autowired
    private TaskListManager taskListManager;

    private static final String TEST_CREATOR = "test-creator-001";
    private static final String TEST_AGENT_ID = "test-agent-001";

    @BeforeEach
    public void setUp() {
        logger.info("清理测试数据");
        cleanupAllTestData();
    }

    @AfterEach
    public void tearDown() {
        logger.info("测试方法执行完成");
    }

    @AfterAll
    void tearDownClass() {
        cleanupAllTestData();
    }

    /**
     * 清理测试数据
     */
    private void cleanupAllTestData() {
        // 先删除任务项
        List<TaskList> taskLists = taskListRepository.findByCreatedBy(TEST_CREATOR);
        for (TaskList tl : taskLists) {
            taskItemRepository.deleteByTaskListId(tl.getTaskListId());
        }
        // 再删除任务清单
        taskListRepository.deleteAll(taskListRepository.findByCreatedBy(TEST_CREATOR));
    }

    private String generateUniqueId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    // ==================== TLM-001: 任务清单创建 ====================

    @Test
    @Order(1)
    @DisplayName("TLM-001-01: 创建任务清单 - 基本创建")
    void testCreateTaskList_BasicCreation() {
        String name = "测试任务清单-" + generateUniqueId();
        String description = "这是一个测试任务清单";

        TaskList taskList = taskListManager.createTaskList(name, description, TEST_CREATOR);

        assertNotNull(taskList, "任务清单不应为空");
        assertNotNull(taskList.getTaskListId(), "任务清单ID不应为空");
        assertEquals(name, taskList.getName(), "名称应匹配");
        assertEquals(description, taskList.getDescription(), "描述应匹配");
        assertEquals(TEST_CREATOR, taskList.getCreatedBy(), "创建者应匹配");
        assertEquals("active", taskList.getStatus(), "状态应为active");
        assertNotNull(taskList.getCreatedAt(), "创建时间不应为空");

        logger.info("创建任务清单成功: {}", taskList.toSummary());
    }

    @Test
    @Order(2)
    @DisplayName("TLM-001-02: 创建任务清单 - 无描述")
    void testCreateTaskList_NoDescription() {
        String name = "无描述清单-" + generateUniqueId();

        TaskList taskList = taskListManager.createTaskList(name, null, TEST_CREATOR);

        assertNotNull(taskList, "任务清单不应为空");
        assertNull(taskList.getDescription(), "描述应为空");
    }

    @Test
    @Order(3)
    @DisplayName("TLM-001-03: 获取任务清单")
    void testGetTaskList() {
        String name = "获取测试-" + generateUniqueId();
        TaskList created = taskListManager.createTaskList(name, "测试获取", TEST_CREATOR);

        Optional<TaskList> retrieved = taskListManager.getTaskList(created.getTaskListId());

        assertTrue(retrieved.isPresent(), "应该能获取到任务清单");
        assertEquals(created.getTaskListId(), retrieved.get().getTaskListId(), "ID应匹配");
        assertEquals(name, retrieved.get().getName(), "名称应匹配");
    }

    @Test
    @Order(4)
    @DisplayName("TLM-001-04: 获取任务清单 - 不存在")
    void testGetTaskList_NotExists() {
        Optional<TaskList> retrieved = taskListManager.getTaskList("non-existent");

        assertTrue(retrieved.isEmpty(), "不存在的任务清单应返回空");
    }

    @Test
    @Order(5)
    @DisplayName("TLM-001-05: 更新任务清单")
    void testUpdateTaskList() {
        String name = "更新测试-" + generateUniqueId();
        TaskList created = taskListManager.createTaskList(name, "原始描述", TEST_CREATOR);

        created.setDescription("更新后的描述");
        created.setName("更新后的名称");
        TaskList updated = taskListManager.updateTaskList(created);

        assertEquals("更新后的描述", updated.getDescription(), "描述应已更新");
        assertEquals("更新后的名称", updated.getName(), "名称应已更新");
    }

    @Test
    @Order(6)
    @DisplayName("TLM-001-06: 获取用户的所有任务清单")
    void testGetTaskListsByCreator() {
        // 创建多个任务清单
        taskListManager.createTaskList("清单1-" + generateUniqueId(), "描述1", TEST_CREATOR);
        taskListManager.createTaskList("清单2-" + generateUniqueId(), "描述2", TEST_CREATOR);

        List<TaskList> taskLists = taskListManager.getTaskListsByCreator(TEST_CREATOR);

        assertNotNull(taskLists, "任务清单列表不应为空");
        assertTrue(taskLists.size() >= 2, "应该至少有两个任务清单");
    }

    @Test
    @Order(7)
    @DisplayName("TLM-001-07: 删除任务清单")
    void testDeleteTaskList() {
        TaskList created = taskListManager.createTaskList("删除测试-" + generateUniqueId(), "测试删除", TEST_CREATOR);
        String taskListId = created.getTaskListId();

        taskListManager.deleteTaskList(taskListId);

        Optional<TaskList> deleted = taskListManager.getTaskList(taskListId);
        assertTrue(deleted.isEmpty(), "任务清单应该已被删除");
    }

    // ==================== TLM-002: 任务项添加和管理 ====================

    @Test
    @Order(10)
    @DisplayName("TLM-002-01: 添加任务项 - 基本添加")
    void testAddTaskItem_BasicAddition() {
        TaskList taskList = taskListManager.createTaskList("任务项测试-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem taskItem = taskListManager.addTaskItem(
                taskListId,
                "测试任务",
                "这是测试任务描述",
                TaskPriority.HIGH,
                TEST_CREATOR
        );

        assertNotNull(taskItem, "任务项不应为空");
        assertNotNull(taskItem.getTaskId(), "任务项ID不应为空");
        assertEquals(taskListId, taskItem.getTaskListId(), "任务清单ID应匹配");
        assertEquals("测试任务", taskItem.getTitle(), "标题应匹配");
        assertEquals(TaskPriority.HIGH, taskItem.getPriority(), "优先级应匹配");
        assertEquals(TaskItemStatus.PENDING, taskItem.getStatus(), "状态应为PENDING");

        logger.info("添加任务项成功: {}", taskItem.toSummary());
    }

    @Test
    @Order(11)
    @DisplayName("TLM-002-02: 添加任务项 - 默认优先级")
    void testAddTaskItem_DefaultPriority() {
        TaskList taskList = taskListManager.createTaskList("默认优先级-" + generateUniqueId(), "测试", TEST_CREATOR);

        TaskItem taskItem = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "默认优先级任务",
                null,
                null, // 使用默认优先级
                TEST_CREATOR
        );

        assertEquals(TaskPriority.MEDIUM, taskItem.getPriority(), "默认优先级应为MEDIUM");
    }

    @Test
    @Order(12)
    @DisplayName("TLM-002-03: 批量添加任务项")
    void testAddTaskItems_BatchAddition() {
        TaskList taskList = taskListManager.createTaskList("批量添加-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem item1 = new TaskItem("item-1-" + generateUniqueId(), taskListId, "任务1");
        item1.setPriority(TaskPriority.HIGH);
        TaskItem item2 = new TaskItem("item-2-" + generateUniqueId(), taskListId, "任务2");
        item2.setPriority(TaskPriority.MEDIUM);
        TaskItem item3 = new TaskItem("item-3-" + generateUniqueId(), taskListId, "任务3");
        item3.setPriority(TaskPriority.LOW);

        List<TaskItem> addedItems = taskListManager.addTaskItems(taskListId, List.of(item1, item2, item3));

        assertNotNull(addedItems, "添加的任务项列表不应为空");
        assertEquals(3, addedItems.size(), "应该添加3个任务项");
    }

    @Test
    @Order(13)
    @DisplayName("TLM-002-04: 获取任务项")
    void testGetTaskItem() {
        TaskList taskList = taskListManager.createTaskList("获取任务项-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem added = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "获取测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        Optional<TaskItem> retrieved = taskListManager.getTaskItem(added.getTaskId());

        assertTrue(retrieved.isPresent(), "应该能获取到任务项");
        assertEquals(added.getTaskId(), retrieved.get().getTaskId(), "ID应匹配");
    }

    @Test
    @Order(14)
    @DisplayName("TLM-002-05: 更新任务项")
    void testUpdateTaskItem() {
        TaskList taskList = taskListManager.createTaskList("更新任务项-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "原始标题",
                "原始描述",
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        item.setTitle("更新后的标题");
        item.setDescription("更新后的描述");
        item.setPriority(TaskPriority.HIGH);
        TaskItem updated = taskListManager.updateTaskItem(item);

        assertEquals("更新后的标题", updated.getTitle(), "标题应已更新");
        assertEquals("更新后的描述", updated.getDescription(), "描述应已更新");
        assertEquals(TaskPriority.HIGH, updated.getPriority(), "优先级应已更新");
    }

    @Test
    @Order(15)
    @DisplayName("TLM-002-06: 删除任务项")
    void testDeleteTaskItem() {
        TaskList taskList = taskListManager.createTaskList("删除任务项-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "待删除任务",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        taskListManager.deleteTaskItem(item.getTaskId());

        Optional<TaskItem> deleted = taskListManager.getTaskItem(item.getTaskId());
        assertTrue(deleted.isEmpty(), "任务项应该已被删除");
    }

    @Test
    @Order(16)
    @DisplayName("TLM-002-07: 获取任务清单的所有任务项")
    void testGetTaskItems() {
        TaskList taskList = taskListManager.createTaskList("所有任务项-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        // 添加多个任务项
        taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.MEDIUM, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.HIGH, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "任务3", null, TaskPriority.LOW, TEST_CREATOR);

        List<TaskItem> items = taskListManager.getTaskItems(taskListId);

        assertNotNull(items, "任务项列表不应为空");
        assertEquals(3, items.size(), "应该有3个任务项");
    }

    // ==================== TLM-003: 依赖关系处理 ====================

    @Test
    @Order(20)
    @DisplayName("TLM-003-01: 设置任务依赖")
    void testSetTaskDependencies() {
        TaskList taskList = taskListManager.createTaskList("依赖测试-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);

        // 设置task2依赖task1
        TaskItem updated = taskListManager.setTaskDependencies(task2.getTaskId(), List.of(task1.getTaskId()));

        assertNotNull(updated.getDependsOnJson(), "依赖JSON不应为空");
        assertTrue(updated.getDependsOnJson().contains(task1.getTaskId()), "应包含依赖的TaskId");
    }

    @Test
    @Order(21)
    @DisplayName("TLM-003-02: 获取任务依赖")
    void testGetTaskDependencies() {
        TaskList taskList = taskListManager.createTaskList("获取依赖-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);

        // 设置依赖
        taskListManager.setTaskDependencies(task2.getTaskId(), List.of(task1.getTaskId()));

        // 获取依赖
        Optional<TaskItem> retrieved = taskListManager.getTaskItem(task2.getTaskId());
        List<String> dependencies = taskListManager.getTaskDependencies(retrieved.get());

        assertNotNull(dependencies, "依赖列表不应为空");
        assertEquals(1, dependencies.size(), "应该有1个依赖");
        assertEquals(task1.getTaskId(), dependencies.get(0), "依赖应该是task1");
    }

    @Test
    @Order(22)
    @DisplayName("TLM-003-03: 检查依赖是否完成 - 全部完成")
    void testCheckDependenciesCompleted_AllCompleted() {
        TaskList taskList = taskListManager.createTaskList("依赖完成-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);

        // 设置task2依赖task1
        taskListManager.setTaskDependencies(task2.getTaskId(), List.of(task1.getTaskId()));

        // 完成task1
        taskListManager.completeTaskItem(task1.getTaskId());

        // 检查task2的依赖
        boolean canExecute = taskListManager.checkDependenciesCompleted(task2.getTaskId());

        assertTrue(canExecute, "依赖全部完成，应该可以执行");
    }

    @Test
    @Order(23)
    @DisplayName("TLM-003-04: 检查依赖是否完成 - 未完成")
    void testCheckDependenciesCompleted_NotCompleted() {
        TaskList taskList = taskListManager.createTaskList("依赖未完成-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);

        // 设置task2依赖task1（但task1未完成）
        taskListManager.setTaskDependencies(task2.getTaskId(), List.of(task1.getTaskId()));

        // 检查task2的依赖
        boolean canExecute = taskListManager.checkDependenciesCompleted(task2.getTaskId());

        assertFalse(canExecute, "依赖未完成，不应该可以执行");
    }

    @Test
    @Order(24)
    @DisplayName("TLM-003-05: 获取可执行任务")
    void testGetExecutableTasks() {
        TaskList taskList = taskListManager.createTaskList("可执行任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "任务3", null, TaskPriority.LOW, TEST_CREATOR);

        // 设置task2依赖task1
        taskListManager.setTaskDependencies(task2.getTaskId(), List.of(task1.getTaskId()));

        // 完成task1
        taskListManager.completeTaskItem(task1.getTaskId());

        // 获取可执行任务
        List<TaskItem> executableTasks = taskListManager.getExecutableTasks(taskListId);

        // task1已完成，task2有未完成的依赖，task3无依赖可执行
        assertEquals(2, executableTasks.size(), "应该有2个可执行任务（task1已完成，task3无依赖）");
    }

    // ==================== TLM-004: 进度跟踪 ====================

    @Test
    @Order(30)
    @DisplayName("TLM-004-01: 获取任务清单进度 - 初始")
    void testGetTaskListProgress_Initial() {
        TaskList taskList = taskListManager.createTaskList("进度测试-" + generateUniqueId(), "测试", TEST_CREATOR);

        double progress = taskListManager.getTaskListProgress(taskList.getTaskListId());

        assertTrue(Math.abs(progress - 0.0) < 0.01, "初始进度应为0%");
    }

    @Test
    @Order(31)
    @DisplayName("TLM-004-02: 获取任务清单进度 - 有任务")
    void testGetTaskListProgress_WithTasks() {
        TaskList taskList = taskListManager.createTaskList("进度测试2-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);

        // 设置预估工时
        task1.setEstimatedHours(10.0);
        task2.setEstimatedHours(10.0);
        taskListManager.updateTaskItem(task1);
        taskListManager.updateTaskItem(task2);

        double progress = taskListManager.getTaskListProgress(taskListId);

        assertTrue(Math.abs(progress - 0.0) < 0.01, "未完成任何任务时进度应为0%");
    }

    @Test
    @Order(32)
    @DisplayName("TLM-004-03: 获取任务清单进度 - 部分完成")
    void testGetTaskListProgress_PartiallyCompleted() {
        TaskList taskList = taskListManager.createTaskList("进度测试3-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "任务1", null, TaskPriority.HIGH, TEST_CREATOR);
        task1.setEstimatedHours(10.0);
        taskListManager.updateTaskItem(task1);

        TaskItem task2 = taskListManager.addTaskItem(taskListId, "任务2", null, TaskPriority.MEDIUM, TEST_CREATOR);
        task2.setEstimatedHours(10.0);
        taskListManager.updateTaskItem(task2);

        // 完成task1
        taskListManager.completeTaskItem(task1.getTaskId());

        double progress = taskListManager.getTaskListProgress(taskListId);

        assertTrue(Math.abs(progress - 50.0) < 0.01, "完成1/2任务时进度应为50%");
    }

    @Test
    @Order(33)
    @DisplayName("TLM-004-04: 获取任务清单统计信息")
    void testGetTaskListStatistics() {
        TaskList taskList = taskListManager.createTaskList("统计测试-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        // 添加不同状态的任务项
        TaskItem task1 = taskListManager.addTaskItem(taskListId, "已完成", null, TaskPriority.HIGH, TEST_CREATOR);
        taskListManager.completeTaskItem(task1.getTaskId());

        TaskItem task2 = taskListManager.addTaskItem(taskListId, "进行中", null, TaskPriority.MEDIUM, TEST_CREATOR);
        taskListManager.startTaskItem(task2.getTaskId());

        taskListManager.addTaskItem(taskListId, "待处理", null, TaskPriority.LOW, TEST_CREATOR);

        TaskItem task4 = taskListManager.addTaskItem(taskListId, "已阻塞", null, TaskPriority.MEDIUM, TEST_CREATOR);
        taskListManager.blockTaskItem(task4.getTaskId());

        int[] stats = taskListManager.getTaskListStatistics(taskListId);

        assertEquals(4, stats[0], "总任务数应为4");
        assertEquals(1, stats[1], "已完成任务数应为1");
        assertEquals(1, stats[2], "进行中任务数应为1");
        assertEquals(1, stats[3], "待处理任务数应为1");
        assertEquals(1, stats[4], "已阻塞任务数应为1");
    }

    // ==================== TLM-005: 状态管理 ====================

    @Test
    @Order(40)
    @DisplayName("TLM-005-01: 更新任务项状态 - 进行中")
    void testUpdateTaskItemStatus_InProgress() {
        TaskList taskList = taskListManager.createTaskList("状态测试-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "状态测试任务",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem updated = taskListManager.updateTaskItemStatus(item.getTaskId(), TaskItemStatus.IN_PROGRESS);

        assertEquals(TaskItemStatus.IN_PROGRESS, updated.getStatus(), "状态应为IN_PROGRESS");
        assertNotNull(updated.getStartedAt(), "开始时间不应为空");
    }

    @Test
    @Order(41)
    @DisplayName("TLM-005-02: 更新任务项状态 - 已完成")
    void testUpdateTaskItemStatus_Completed() {
        TaskList taskList = taskListManager.createTaskList("完成测试-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "完成测试任务",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem updated = taskListManager.updateTaskItemStatus(item.getTaskId(), TaskItemStatus.COMPLETED);

        assertEquals(TaskItemStatus.COMPLETED, updated.getStatus(), "状态应为COMPLETED");
        assertNotNull(updated.getCompletedAt(), "完成时间不应为空");
    }

    @Test
    @Order(42)
    @DisplayName("TLM-005-03: 快捷方法 - 开始任务")
    void testStartTaskItem() {
        TaskList taskList = taskListManager.createTaskList("开始任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "开始测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem started = taskListManager.startTaskItem(item.getTaskId());

        assertEquals(TaskItemStatus.IN_PROGRESS, started.getStatus(), "状态应为IN_PROGRESS");
    }

    @Test
    @Order(43)
    @DisplayName("TLM-005-04: 快捷方法 - 完成任务")
    void testCompleteTaskItem() {
        TaskList taskList = taskListManager.createTaskList("完成任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "完成测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem completed = taskListManager.completeTaskItem(item.getTaskId());

        assertEquals(TaskItemStatus.COMPLETED, completed.getStatus(), "状态应为COMPLETED");
    }

    @Test
    @Order(44)
    @DisplayName("TLM-005-05: 快捷方法 - 阻塞任务")
    void testBlockTaskItem() {
        TaskList taskList = taskListManager.createTaskList("阻塞任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "阻塞测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem blocked = taskListManager.blockTaskItem(item.getTaskId());

        assertEquals(TaskItemStatus.BLOCKED, blocked.getStatus(), "状态应为BLOCKED");
    }

    @Test
    @Order(45)
    @DisplayName("TLM-005-06: 快捷方法 - 取消任务")
    void testCancelTaskItem() {
        TaskList taskList = taskListManager.createTaskList("取消任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "取消测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem cancelled = taskListManager.cancelTaskItem(item.getTaskId());

        assertEquals(TaskItemStatus.CANCELLED, cancelled.getStatus(), "状态应为CANCELLED");
    }

    @Test
    @Order(46)
    @DisplayName("TLM-005-07: 分配任务给Agent")
    void testAssignTaskItem() {
        TaskList taskList = taskListManager.createTaskList("分配任务-" + generateUniqueId(), "测试", TEST_CREATOR);
        TaskItem item = taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "分配测试",
                null,
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        TaskItem assigned = taskListManager.assignTaskItem(item.getTaskId(), TEST_AGENT_ID);

        assertEquals(TEST_AGENT_ID, assigned.getAssignedAgent(), "Agent ID应匹配");
    }

    // ==================== TLM-006: Markdown导出 ====================

    @Test
    @Order(50)
    @DisplayName("TLM-006-01: 导出为Markdown - 基本导出")
    void testExportToMarkdown_Basic() {
        TaskList taskList = taskListManager.createTaskList("Markdown导出测试", "测试描述", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        taskListManager.addTaskItem(taskListId, "任务1", "描述1", TaskPriority.HIGH, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "任务2", "描述2", TaskPriority.MEDIUM, TEST_CREATOR);

        String markdown = taskListManager.exportToMarkdown(taskListId);

        assertNotNull(markdown, "Markdown内容不应为空");
        assertTrue(markdown.contains("# Markdown导出测试"), "应包含标题");
        assertTrue(markdown.contains("测试描述"), "应包含描述");
        assertTrue(markdown.contains("任务1"), "应包含任务1");
        assertTrue(markdown.contains("任务2"), "应包含任务2");
        assertTrue(markdown.contains("进度"), "应包含进度");
    }

    @Test
    @Order(51)
    @DisplayName("TLM-006-02: 导出为Markdown - 带进度")
    void testExportToMarkdown_WithProgress() {
        TaskList taskList = taskListManager.createTaskList("进度Markdown测试", "带进度的测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        TaskItem task1 = taskListManager.addTaskItem(taskListId, "已完成任务", null, TaskPriority.HIGH, TEST_CREATOR);
        taskListManager.completeTaskItem(task1.getTaskId());
        taskListManager.addTaskItem(taskListId, "待处理任务", null, TaskPriority.MEDIUM, TEST_CREATOR);

        String markdown = taskListManager.exportToMarkdown(taskListId);

        assertTrue(markdown.contains("[x]"), "应包含已完成标记");
        assertTrue(markdown.contains("[ ]"), "应包含待处理标记");
        assertTrue(markdown.contains("已完成"), "应包含已完成的文字");
        assertTrue(markdown.contains("待处理"), "应包含待处理的文字");
    }

    @Test
    @Order(52)
    @DisplayName("TLM-006-03: 导出为Markdown - 不存在的清单")
    void testExportToMarkdown_NotExists() {
        assertThrows(RuntimeException.class, () -> {
            taskListManager.exportToMarkdown("non-existent-tasklist");
        }, "应该抛出异常");
    }

    // ==================== 辅助测试 ====================

    @Test
    @Order(60)
    @DisplayName("TLM-007: 按优先级获取任务项")
    void testGetTaskItemsSortedByPriority() {
        TaskList taskList = taskListManager.createTaskList("优先级排序-" + generateUniqueId(), "测试", TEST_CREATOR);
        String taskListId = taskList.getTaskListId();

        taskListManager.addTaskItem(taskListId, "低优先级", null, TaskPriority.LOW, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "紧急重要", null, TaskPriority.CRITICAL, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "中优先级", null, TaskPriority.MEDIUM, TEST_CREATOR);
        taskListManager.addTaskItem(taskListId, "高优先级", null, TaskPriority.HIGH, TEST_CREATOR);

        List<TaskItem> sortedItems = taskListManager.getTaskItemsSortedByPriority(taskListId);

        assertEquals(TaskPriority.CRITICAL, sortedItems.get(0).getPriority(), "第一个应该是CRITICAL");
        assertEquals(TaskPriority.HIGH, sortedItems.get(1).getPriority(), "第二个应该是HIGH");
        assertEquals(TaskPriority.MEDIUM, sortedItems.get(2).getPriority(), "第三个应该是MEDIUM");
        assertEquals(TaskPriority.LOW, sortedItems.get(3).getPriority(), "第四个应该是LOW");
    }
}