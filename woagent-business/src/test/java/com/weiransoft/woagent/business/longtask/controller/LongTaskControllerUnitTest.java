package com.weiransoft.woagent.business.longtask.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LongTaskController 单元测试")
public class LongTaskControllerUnitTest {

    @Test
    @DisplayName("LTC-001: LoopProgress 创建和基本属性")
    void testLoopProgressCreation() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertEquals("task-001", progress.getTaskId());
        assertEquals("agent-001", progress.getAgentId());
        assertEquals(0, progress.getIterationCount());
        assertEquals(0, progress.getCompletedStepsInCurrentCheckpoint());
        assertFalse(progress.isPaused());
        assertFalse(progress.isCancelled());
        assertNotNull(progress.getStartTime());
        assertNotNull(progress.getLastCheckpointTime());
    }

    @Test
    @DisplayName("LTC-002: LoopProgress 迭代计数递增")
    void testLoopProgressIterationIncrement() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertEquals(1, progress.incrementIteration());
        assertEquals(2, progress.incrementIteration());
        assertEquals(3, progress.incrementIteration());
        assertEquals(3, progress.getIterationCount());
    }

    @Test
    @DisplayName("LTC-003: LoopProgress 已完成步骤递增")
    void testLoopProgressCompletedStepsIncrement() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertEquals(1, progress.incrementCompletedSteps());
        assertEquals(2, progress.incrementCompletedSteps());
        assertEquals(2, progress.getCompletedStepsInCurrentCheckpoint());
    }

    @Test
    @DisplayName("LTC-004: LoopProgress 已完成步骤重置")
    void testLoopProgressResetCompletedSteps() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        progress.incrementCompletedSteps();
        progress.incrementCompletedSteps();
        assertEquals(2, progress.getCompletedStepsInCurrentCheckpoint());

        progress.resetCompletedSteps();
        assertEquals(0, progress.getCompletedStepsInCurrentCheckpoint());
    }

    @Test
    @DisplayName("LTC-005: LoopProgress 暂停和恢复")
    void testLoopProgressPauseAndResume() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertFalse(progress.isPaused());

        progress.setPaused(true);
        assertTrue(progress.isPaused());

        progress.setPaused(false);
        assertFalse(progress.isPaused());
    }

    @Test
    @DisplayName("LTC-006: LoopProgress 取消状态")
    void testLoopProgressCancellation() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertFalse(progress.isCancelled());

        progress.setCancelled(true);
        assertTrue(progress.isCancelled());
    }

    @Test
    @DisplayName("LTC-007: LoopProgress 检查点ID管理")
    void testLoopProgressCheckpointId() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertNull(progress.getLastCheckpointId());

        progress.setLastCheckpointId("checkpoint-001");
        assertEquals("checkpoint-001", progress.getLastCheckpointId());
    }

    @Test
    @DisplayName("LTC-008: LoopProgress 退出原因管理")
    void testLoopProgressExitReason() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        assertEquals("", progress.getExitReason());

        progress.setExitReason("任务完成");
        assertEquals("任务完成", progress.getExitReason());
    }

    @Test
    @DisplayName("LTC-009: LoopProgress 检查点时间管理")
    void testLoopProgressCheckpointTime() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        Instant newTime = Instant.now();
        progress.setLastCheckpointTime(newTime);

        assertEquals(newTime, progress.getLastCheckpointTime());
    }

    @Test
    @DisplayName("LTC-010: LoopProgress 运行分钟数计算")
    void testLoopProgressRunningMinutes() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");

        long minutes = progress.getRunningMinutes();

        assertTrue(minutes >= 0);
    }

    @Test
    @DisplayName("LTC-011: LoopProgress 开始时间不可变")
    void testLoopProgressStartTimeImmutable() {
        LongTaskController.LoopProgress progress = new LongTaskController.LoopProgress("task-001", "agent-001");
        Instant startTime = progress.getStartTime();

        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        assertEquals(startTime, progress.getStartTime());
    }
}