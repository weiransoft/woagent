package com.weiransoft.woagent.business.longtask.config;

import com.weiransoft.woagent.business.longtask.context.LongTaskContextBuilder;
import com.weiransoft.woagent.business.longtask.controller.LongTaskController;
import com.weiransoft.woagent.business.longtask.coordinator.LongTaskCoordinator;
import com.weiransoft.woagent.business.longtask.handoff.HandoffManager;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.longtask.repository.CheckpointRepository;
import com.weiransoft.woagent.business.longtask.repository.LongTaskRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskListRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 长程任务测试专用配置
 * 提供测试所需的Bean配置，不依赖 SoulEngine 和 DualLayerContextManager
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@TestConfiguration
public class LongTaskTestConfiguration {

    /**
     * 创建ObjectMapper Bean（支持Java Time类型）
     */
    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    /**
     * 创建CheckpointManager Bean
     */
    @Bean
    @Primary
    public CheckpointManager checkpointManager(
            CheckpointRepository checkpointRepository,
            ObjectMapper objectMapper) {
        return new CheckpointManager(checkpointRepository, objectMapper);
    }

    /**
     * 创建TaskListManager Bean
     */
    @Bean
    @Primary
    public TaskListManager taskListManager(
            TaskListRepository taskListRepository,
            TaskItemRepository taskItemRepository,
            ObjectMapper objectMapper) {
        return new TaskListManager(taskListRepository, taskItemRepository, objectMapper);
    }

    /**
     * 创建LongTaskController Bean
     */
    @Bean
    @Primary
    public LongTaskController longTaskController(
            LongTaskRepository longTaskRepository,
            TaskItemRepository taskItemRepository,
            CheckpointManager checkpointManager,
            TaskListManager taskListManager) {
        return new LongTaskController(
                longTaskRepository,
                taskItemRepository,
                checkpointManager,
                taskListManager);
    }

    /**
     * 创建LongTaskSoulConfig Bean（不使用SoulEngine）
     */
    @Bean
    @Primary
    public LongTaskSoulConfig longTaskSoulConfig() {
        return new LongTaskSoulConfig(null);
    }

    /**
     * 创建LongTaskContextBuilder Bean（不使用DualLayerContextManager）
     */
    @Bean
    @Primary
    public LongTaskContextBuilder longTaskContextBuilder() {
        return new LongTaskContextBuilder(null);
    }

    /**
     * 创建HandoffManager Bean
     */
    @Bean
    @Primary
    public HandoffManager handoffManager(
            CheckpointManager checkpointManager,
            ObjectMapper objectMapper) {
        return new HandoffManager(checkpointManager, objectMapper);
    }

    /**
     * 创建LongTaskCoordinator Bean
     */
    @Bean
    @Primary
    public LongTaskCoordinator longTaskCoordinator(
            LongTaskRepository longTaskRepository,
            TaskItemRepository taskItemRepository,
            LongTaskController longTaskController,
            CheckpointManager checkpointManager,
            TaskListManager taskListManager,
            HandoffManager handoffManager,
            LongTaskSoulConfig soulConfig,
            LongTaskContextBuilder contextBuilder,
            ObjectMapper objectMapper) {
        return new LongTaskCoordinator(
                longTaskRepository,
                longTaskController,
                checkpointManager,
                taskListManager,
                handoffManager,
                soulConfig,
                contextBuilder,
                objectMapper);
    }
}
