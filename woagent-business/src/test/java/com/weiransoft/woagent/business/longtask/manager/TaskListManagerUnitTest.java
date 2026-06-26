package com.weiransoft.woagent.business.longtask.manager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskListRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskListManager 单元测试")
public class TaskListManagerUnitTest {

    @Mock
    private TaskListRepository taskListRepository;

    @Mock
    private TaskItemRepository taskItemRepository;

    private ObjectMapper objectMapper;

    private TaskListManager taskListManager;

    private static final String TEST_TASK_LIST_ID = "tl-001";
    private static final String TEST_TASK_ITEM_ID = "ti-001";
    private static final String TEST_CREATOR_ID = "user-001";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        taskListManager = new TaskListManager(taskListRepository, taskItemRepository, objectMapper);
    }

    @Test
    @DisplayName("TLM-001: 创建任务清单")
    void testCreateTaskList() {
        TaskList savedList = createMockTaskList(TEST_TASK_LIST_ID);
        when(taskListRepository.save(any(TaskList.class))).thenReturn(savedList);

        TaskList result = taskListManager.createTaskList(
                "Test Task List",
                "Test Description",
                TEST_CREATOR_ID
        );

        assertNotNull(result);
        assertEquals(TEST_TASK_LIST_ID, result.getTaskListId());
        assertEquals("Test Task List", result.getName());
        verify(taskListRepository).save(any(TaskList.class));
    }

    @Test
    @DisplayName("TLM-002: 获取任务清单")
    void testGetTaskList() {
        TaskList mockList = createMockTaskList(TEST_TASK_LIST_ID);
        when(taskListRepository.findById(TEST_TASK_LIST_ID)).thenReturn(Optional.of(mockList));

        Optional<TaskList> result = taskListManager.getTaskList(TEST_TASK_LIST_ID);

        assertTrue(result.isPresent());
        assertEquals(TEST_TASK_LIST_ID, result.get().getTaskListId());
    }

    @Test
    @DisplayName("TLM-003: 获取不存在的任务清单")
    void testGetTaskList_NotFound() {
        when(taskListRepository.findById("nonexistent")).thenReturn(Optional.empty());

        Optional<TaskList> result = taskListManager.getTaskList("nonexistent");

        assertFalse(result.isPresent());
    }

    @Test
    @DisplayName("TLM-004: 添加任务项")
    void testAddTaskItem() {
        TaskList mockList = createMockTaskList(TEST_TASK_LIST_ID);
        TaskItem savedItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskListRepository.findById(TEST_TASK_LIST_ID)).thenReturn(Optional.of(mockList));
        when(taskItemRepository.save(any(TaskItem.class))).thenReturn(savedItem);

        TaskItem result = taskListManager.addTaskItem(
                TEST_TASK_LIST_ID,
                "Test Task",
                "Test Description",
                TaskPriority.MEDIUM,
                TEST_CREATOR_ID
        );

        assertNotNull(result);
        assertEquals("Test Task", result.getTitle());
        verify(taskItemRepository).save(any(TaskItem.class));
    }

    @Test
    @DisplayName("TLM-005: 获取任务项")
    void testGetTaskItem() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));

        Optional<TaskItem> result = taskListManager.getTaskItem(TEST_TASK_ITEM_ID);

        assertTrue(result.isPresent());
        assertEquals(TEST_TASK_ITEM_ID, result.get().getTaskId());
    }

    @Test
    @DisplayName("TLM-006: 更新任务项状态")
    void testUpdateTaskItemStatus() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));
        when(taskItemRepository.save(any(TaskItem.class))).thenReturn(mockItem);

        TaskItem result = taskListManager.updateTaskItemStatus(TEST_TASK_ITEM_ID, TaskItemStatus.IN_PROGRESS);

        assertNotNull(result);
        verify(taskItemRepository).save(any(TaskItem.class));
    }

    @Test
    @DisplayName("TLM-007: 删除任务项")
    void testDeleteTaskItem() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        TaskList mockList = createMockTaskList(TEST_TASK_LIST_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));
        when(taskListRepository.findById(TEST_TASK_LIST_ID)).thenReturn(Optional.of(mockList));

        taskListManager.deleteTaskItem(TEST_TASK_ITEM_ID);

        verify(taskItemRepository).deleteById(TEST_TASK_ITEM_ID);
    }

    @Test
    @DisplayName("TLM-008: 获取任务清单的所有任务项")
    void testGetTaskItems() {
        TaskItem item1 = createMockTaskItem("ti-001");
        TaskItem item2 = createMockTaskItem("ti-002");
        when(taskItemRepository.findByTaskListId(TEST_TASK_LIST_ID))
                .thenReturn(List.of(item1, item2));

        List<TaskItem> results = taskListManager.getTaskItems(TEST_TASK_LIST_ID);

        assertEquals(2, results.size());
    }

    @Test
    @DisplayName("TLM-009: 获取可执行的任务项")
    void testGetExecutableTasks() {
        TaskItem item1 = createMockTaskItem("ti-001");
        item1.setStatus(TaskItemStatus.PENDING);
        item1.setDependsOnJson("[]");
        when(taskItemRepository.findByTaskListIdAndStatus(TEST_TASK_LIST_ID, TaskItemStatus.PENDING))
                .thenReturn(List.of(item1));
        when(taskItemRepository.findById("ti-001")).thenReturn(Optional.of(item1));

        List<TaskItem> results = taskListManager.getExecutableTasks(TEST_TASK_LIST_ID);

        assertEquals(1, results.size());
    }

    @Test
    @DisplayName("TLM-010: 分配任务项")
    void testAssignTaskItem() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));
        when(taskItemRepository.save(any(TaskItem.class))).thenReturn(mockItem);

        TaskItem result = taskListManager.assignTaskItem(TEST_TASK_ITEM_ID, "agent-001");

        assertNotNull(result);
        verify(taskItemRepository).save(any(TaskItem.class));
    }

    @Test
    @DisplayName("TLM-011: 获取任务清单统计信息")
    void testGetTaskListStatistics() {
        TaskItem item1 = createMockTaskItem("ti-001");
        item1.setStatus(TaskItemStatus.COMPLETED);
        TaskItem item2 = createMockTaskItem("ti-002");
        item2.setStatus(TaskItemStatus.IN_PROGRESS);
        TaskItem item3 = createMockTaskItem("ti-003");
        item3.setStatus(TaskItemStatus.PENDING);
        TaskItem item4 = createMockTaskItem("ti-004");
        item4.setStatus(TaskItemStatus.BLOCKED);

        when(taskItemRepository.findByTaskListId(TEST_TASK_LIST_ID))
                .thenReturn(List.of(item1, item2, item3, item4));

        int[] stats = taskListManager.getTaskListStatistics(TEST_TASK_LIST_ID);

        assertEquals(4, stats[0]);
        assertEquals(1, stats[1]);
        assertEquals(1, stats[2]);
        assertEquals(1, stats[3]);
        assertEquals(1, stats[4]);
    }

    @Test
    @DisplayName("TLM-012: 按优先级排序获取任务项")
    void testGetTaskItemsSortedByPriority() {
        TaskItem lowPriority = createMockTaskItem("ti-001");
        lowPriority.setPriority(TaskPriority.LOW);
        TaskItem highPriority = createMockTaskItem("ti-002");
        highPriority.setPriority(TaskPriority.HIGH);

        when(taskItemRepository.findByTaskListIdOrderByPriority(TEST_TASK_LIST_ID))
                .thenReturn(List.of(highPriority, lowPriority));

        List<TaskItem> results = taskListManager.getTaskItemsSortedByPriority(TEST_TASK_LIST_ID);

        assertEquals(2, results.size());
        assertEquals(TaskPriority.HIGH, results.get(0).getPriority());
    }

    @Test
    @DisplayName("TLM-013: 开始任务项")
    void testStartTaskItem() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));
        when(taskItemRepository.save(any(TaskItem.class))).thenReturn(mockItem);

        TaskItem result = taskListManager.startTaskItem(TEST_TASK_ITEM_ID);

        assertNotNull(result);
        verify(taskItemRepository).save(any(TaskItem.class));
    }

    @Test
    @DisplayName("TLM-014: 完成任务项")
    void testCompleteTaskItem() {
        TaskItem mockItem = createMockTaskItem(TEST_TASK_ITEM_ID);
        when(taskItemRepository.findById(TEST_TASK_ITEM_ID)).thenReturn(Optional.of(mockItem));
        when(taskItemRepository.save(any(TaskItem.class))).thenReturn(mockItem);

        TaskItem result = taskListManager.completeTaskItem(TEST_TASK_ITEM_ID);

        assertNotNull(result);
        verify(taskItemRepository).save(any(TaskItem.class));
    }

    @Test
    @DisplayName("TLM-015: 批量添加任务项")
    void testAddTaskItems() {
        List<TaskItem> itemsToAdd = new ArrayList<>();
        TaskItem item1 = createMockTaskItem("ti-001");
        TaskItem item2 = createMockTaskItem("ti-002");
        itemsToAdd.add(item1);
        itemsToAdd.add(item2);

        when(taskItemRepository.save(any(TaskItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<TaskItem> results = taskListManager.addTaskItems(TEST_TASK_LIST_ID, itemsToAdd);

        assertEquals(2, results.size());
        verify(taskItemRepository, times(2)).save(any(TaskItem.class));
    }

    private TaskList createMockTaskList(String id) {
        TaskList taskList = new TaskList(id, "Test Task List");
        taskList.setDescription("Test Description");
        taskList.setCreatedAt(Instant.now());
        return taskList;
    }

    private TaskItem createMockTaskItem(String id) {
        TaskItem taskItem = new TaskItem(id, TEST_TASK_LIST_ID, "Test Task");
        taskItem.setDescription("Test Description");
        taskItem.setStatus(TaskItemStatus.PENDING);
        taskItem.setPriority(TaskPriority.MEDIUM);
        taskItem.setCreatedBy(TEST_CREATOR_ID);
        taskItem.setCreatedAt(Instant.now());
        return taskItem;
    }
}