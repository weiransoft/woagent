package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.ChatMessageEntity;
import com.weiransoft.woagent.core.entity.r2dbc.ChatMessageEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveChatMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * 响应式聊天消息服务单元测试
 * 
 * 测试 ReactiveChatMessageService 的所有方法，验证：
 * - 响应式流的正确性
 * - JPA 与 R2DBC 实体转换的准确性
 * - 仓库方法的正确调用
 * - 错误处理逻辑
 * 
 * @author WoAgent Team
 * @since 2026-06-13
 */
@ExtendWith(MockitoExtension.class)
class ReactiveChatMessageServiceTest {

    @Mock
    private ReactiveChatMessageRepository reactiveRepository;

    private ReactiveChatMessageService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveChatMessageService(reactiveRepository);
    }

    /**
     * 测试保存消息 - 成功场景
     * 验证：
     * 1. JPA 实体正确转换为 R2DBC 实体
     * 2. 仓库 save 方法被调用
     * 3. 保存结果正确转换回 JPA 实体
     */
    @Test
    @DisplayName("保存消息 - 成功")
    void save_Success() {
        // 准备测试数据
        ChatMessageEntity jpaEntity = createTestEntity("msg-001", "run-001", "AGENT_MESSAGE", "测试内容");
        ChatMessageEntityR2dbc r2dbcEntity = ChatMessageEntityR2dbc.fromJpa(jpaEntity);

        // 模拟仓库行为
        when(reactiveRepository.save(any(ChatMessageEntityR2dbc.class)))
                .thenReturn(Mono.just(r2dbcEntity));

        // 执行并验证
        StepVerifier.create(service.save(jpaEntity))
                .assertNext(saved -> {
                    assertThat(saved.getMessageId()).isEqualTo("msg-001");
                    assertThat(saved.getRunId()).isEqualTo("run-001");
                    assertThat(saved.getMessageType()).isEqualTo("AGENT_MESSAGE");
                    assertThat(saved.getContent()).isEqualTo("测试内容");
                })
                .verifyComplete();

        // 验证仓库方法被调用
        verify(reactiveRepository, times(1)).save(any(ChatMessageEntityR2dbc.class));
    }

    /**
     * 测试保存消息 - 仓库异常场景
     * 验证：错误正确传播
     */
    @Test
    @DisplayName("保存消息 - 仓库异常")
    void save_RepositoryError() {
        ChatMessageEntity jpaEntity = createTestEntity("msg-001", "run-001", "AGENT_MESSAGE", "测试内容");

        when(reactiveRepository.save(any(ChatMessageEntityR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("数据库连接失败")));

        StepVerifier.create(service.save(jpaEntity))
                .expectErrorMatches(throwable -> throwable.getMessage().contains("数据库连接失败"))
                .verify();
    }

    /**
     * 测试根据消息 ID 查询 - 找到消息
     */
    @Test
    @DisplayName("根据消息 ID 查询 - 找到")
    void findById_Found() {
        ChatMessageEntityR2dbc r2dbcEntity = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "测试内容");

        when(reactiveRepository.findById("msg-001"))
                .thenReturn(Mono.just(r2dbcEntity));

        StepVerifier.create(service.findById("msg-001"))
                .assertNext(entity -> {
                    assertThat(entity.getMessageId()).isEqualTo("msg-001");
                    assertThat(entity.getRunId()).isEqualTo("run-001");
                })
                .verifyComplete();
    }

    /**
     * 测试根据消息 ID 查询 - 未找到
     */
    @Test
    @DisplayName("根据消息 ID 查询 - 未找到")
    void findById_NotFound() {
        when(reactiveRepository.findById("msg-not-exist"))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.findById("msg-not-exist"))
                .verifyComplete();
    }

    /**
     * 测试根据运行 ID 查询消息列表
     */
    @Test
    @DisplayName("根据运行 ID 查询消息列表")
    void findByRunIdOrderByTimestampAsc() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "消息1");
        ChatMessageEntityR2dbc msg2 = createTestR2dbcEntity("msg-002", "run-001", "AGENT_MESSAGE", "消息2");

        when(reactiveRepository.findByRunIdOrderByTimestampAsc("run-001"))
                .thenReturn(Flux.just(msg1, msg2));

        StepVerifier.create(service.findByRunIdOrderByTimestampAsc("run-001"))
                .assertNext(entity -> assertThat(entity.getMessageId()).isEqualTo("msg-001"))
                .assertNext(entity -> assertThat(entity.getMessageId()).isEqualTo("msg-002"))
                .verifyComplete();
    }

    /**
     * 测试根据任务 ID 查询消息列表
     */
    @Test
    @DisplayName("根据任务 ID 查询消息列表")
    void findByTaskIdOrderByTimestampAsc() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "BOSS_APPROVAL", "审批消息");

        when(reactiveRepository.findByTaskIdOrderByTimestampAsc("task-001"))
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findByTaskIdOrderByTimestampAsc("task-001"))
                .assertNext(entity -> {
                    assertThat(entity.getMessageId()).isEqualTo("msg-001");
                    assertThat(entity.getMessageType()).isEqualTo("BOSS_APPROVAL");
                })
                .verifyComplete();
    }

    /**
     * 测试根据消息类型查询
     */
    @Test
    @DisplayName("根据消息类型查询")
    void findByMessageType() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "CLARIFICATION", "澄清消息");

        when(reactiveRepository.findByMessageType("CLARIFICATION"))
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findByMessageType("CLARIFICATION"))
                .assertNext(entity -> assertThat(entity.getMessageType()).isEqualTo("CLARIFICATION"))
                .verifyComplete();
    }

    /**
     * 测试查询未读消息
     */
    @Test
    @DisplayName("查询未读消息")
    void findUnreadMessages() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "未读消息");
        msg1.setRead(false);

        when(reactiveRepository.findUnreadMessages())
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findUnreadMessages())
                .assertNext(entity -> assertThat(entity.isRead()).isFalse())
                .verifyComplete();
    }

    /**
     * 测试标记消息为已读
     */
    @Test
    @DisplayName("标记消息为已读")
    void markAsRead() {
        when(reactiveRepository.markAsRead("msg-001"))
                .thenReturn(Mono.just(1));

        StepVerifier.create(service.markAsRead("msg-001"))
                .assertNext(count -> assertThat(count).isEqualTo(1))
                .verifyComplete();
    }

    /**
     * 测试批量标记为已读
     */
    @Test
    @DisplayName("批量标记为已读")
    void markAllAsReadByRunId() {
        when(reactiveRepository.markAllAsReadByRunId("run-001"))
                .thenReturn(Mono.just(5));

        StepVerifier.create(service.markAllAsReadByRunId("run-001"))
                .assertNext(count -> assertThat(count).isEqualTo(5))
                .verifyComplete();
    }

    /**
     * 测试统计消息数量
     */
    @Test
    @DisplayName("统计消息数量")
    void countByRunId() {
        when(reactiveRepository.countByRunId("run-001"))
                .thenReturn(Mono.just(10L));

        StepVerifier.create(service.countByRunId("run-001"))
                .assertNext(count -> assertThat(count).isEqualTo(10L))
                .verifyComplete();
    }

    /**
     * 测试统计未读消息数量
     */
    @Test
    @DisplayName("统计未读消息数量")
    void countUnreadMessages() {
        when(reactiveRepository.countUnreadMessages())
                .thenReturn(Mono.just(3L));

        StepVerifier.create(service.countUnreadMessages())
                .assertNext(count -> assertThat(count).isEqualTo(3L))
                .verifyComplete();
    }

    /**
     * 测试删除指定运行 ID 的消息
     */
    @Test
    @DisplayName("删除指定运行 ID 的消息")
    void deleteByRunId() {
        when(reactiveRepository.deleteByRunId("run-001"))
                .thenReturn(Mono.just(5));

        StepVerifier.create(service.deleteByRunId("run-001"))
                .assertNext(count -> assertThat(count).isEqualTo(5))
                .verifyComplete();
    }

    /**
     * 测试删除指定任务 ID 的消息
     */
    @Test
    @DisplayName("删除指定任务 ID 的消息")
    void deleteByTaskId() {
        when(reactiveRepository.deleteByTaskId("task-001"))
                .thenReturn(Mono.just(3));

        StepVerifier.create(service.deleteByTaskId("task-001"))
                .assertNext(count -> assertThat(count).isEqualTo(3))
                .verifyComplete();
    }

    /**
     * 测试清理过期消息
     */
    @Test
    @DisplayName("清理过期消息")
    void deleteOlderThan() {
        Instant cutoffTime = Instant.now().minus(Duration.ofDays(7));
        when(reactiveRepository.deleteOlderThan(any(Instant.class)))
                .thenReturn(Mono.just(100));

        StepVerifier.create(service.deleteOlderThan(cutoffTime))
                .assertNext(count -> assertThat(count).isEqualTo(100))
                .verifyComplete();
    }

    /**
     * 测试批量保存消息
     */
    @Test
    @DisplayName("批量保存消息")
    void saveAll() {
        ChatMessageEntity jpa1 = createTestEntity("msg-001", "run-001", "AGENT_MESSAGE", "消息1");
        ChatMessageEntity jpa2 = createTestEntity("msg-002", "run-001", "AGENT_MESSAGE", "消息2");
        
        ChatMessageEntityR2dbc r2dbc1 = ChatMessageEntityR2dbc.fromJpa(jpa1);
        ChatMessageEntityR2dbc r2dbc2 = ChatMessageEntityR2dbc.fromJpa(jpa2);

        when(reactiveRepository.save(any(ChatMessageEntityR2dbc.class)))
                .thenReturn(Mono.just(r2dbc1))
                .thenReturn(Mono.just(r2dbc2));

        StepVerifier.create(service.saveAll(List.of(jpa1, jpa2)))
                .assertNext(entity -> assertThat(entity.getMessageId()).isEqualTo("msg-001"))
                .assertNext(entity -> assertThat(entity.getMessageId()).isEqualTo("msg-002"))
                .verifyComplete();

        verify(reactiveRepository, times(2)).save(any(ChatMessageEntityR2dbc.class));
    }

    /**
     * 测试根据消息 ID 删除
     */
    @Test
    @DisplayName("根据消息 ID 删除")
    void deleteById() {
        when(reactiveRepository.deleteById("msg-001"))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.deleteById("msg-001"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    /**
     * 测试检查消息是否存在
     */
    @Test
    @DisplayName("检查消息是否存在 - 存在")
    void existsById_Exists() {
        when(reactiveRepository.existsById("msg-001"))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.existsById("msg-001"))
                .assertNext(exists -> assertThat(exists).isTrue())
                .verifyComplete();
    }

    /**
     * 测试检查消息是否存在 - 不存在
     */
    @Test
    @DisplayName("检查消息是否存在 - 不存在")
    void existsById_NotExists() {
        when(reactiveRepository.existsById("msg-not-exist"))
                .thenReturn(Mono.just(false));

        StepVerifier.create(service.existsById("msg-not-exist"))
                .assertNext(exists -> assertThat(exists).isFalse())
                .verifyComplete();
    }

    /**
     * 测试根据工作空间 ID 查询消息
     */
    @Test
    @DisplayName("根据工作空间 ID 查询消息")
    void findByWorkspaceId() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "消息");
        msg1.setWorkspaceId("workspace-001");

        when(reactiveRepository.findByWorkspaceId("workspace-001"))
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findByWorkspaceId("workspace-001"))
                .assertNext(entity -> assertThat(entity.getWorkspaceId()).isEqualTo("workspace-001"))
                .verifyComplete();
    }

    /**
     * 测试根据会话 ID 查询消息
     */
    @Test
    @DisplayName("根据会话 ID 查询消息")
    void findByConversationId() {
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "消息");
        msg1.setConversationId("conv-001");

        when(reactiveRepository.findByConversationId("conv-001"))
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findByConversationId("conv-001"))
                .assertNext(entity -> assertThat(entity.getConversationId()).isEqualTo("conv-001"))
                .verifyComplete();
    }

    /**
     * 测试根据时间范围查询消息
     */
    @Test
    @DisplayName("根据时间范围查询消息")
    void findByTimestampBetween() {
        Instant start = Instant.now().minus(Duration.ofDays(1));
        Instant end = Instant.now();
        ChatMessageEntityR2dbc msg1 = createTestR2dbcEntity("msg-001", "run-001", "AGENT_MESSAGE", "消息");

        when(reactiveRepository.findByTimestampBetween(any(Instant.class), any(Instant.class)))
                .thenReturn(Flux.just(msg1));

        StepVerifier.create(service.findByTimestampBetween(start, end))
                .assertNext(entity -> assertThat(entity.getMessageId()).isEqualTo("msg-001"))
                .verifyComplete();
    }

    // ==================== 辅助方法 ====================

    /**
     * 创建测试用 JPA 实体
     */
    private ChatMessageEntity createTestEntity(String messageId, String runId, String messageType, String content) {
        ChatMessageEntity entity = new ChatMessageEntity();
        entity.setMessageId(messageId);
        entity.setRunId(runId);
        entity.setTaskId("task-001");
        entity.setMessageType(messageType);
        entity.setSenderId("sender-001");
        entity.setSenderName("测试发送者");
        entity.setRecipientId("recipient-001");
        entity.setContent(content);
        entity.setTimestamp(Instant.now());
        entity.setWorkspaceId("workspace-001");
        entity.setConversationId("conv-001");
        entity.setRead(false);
        return entity;
    }

    /**
     * 创建测试用 R2DBC 实体
     */
    private ChatMessageEntityR2dbc createTestR2dbcEntity(String messageId, String runId, String messageType, String content) {
        ChatMessageEntityR2dbc entity = new ChatMessageEntityR2dbc();
        entity.setMessageId(messageId);
        entity.setRunId(runId);
        entity.setTaskId("task-001");
        entity.setMessageType(messageType);
        entity.setSenderId("sender-001");
        entity.setSenderName("测试发送者");
        entity.setRecipientId("recipient-001");
        entity.setContent(content);
        entity.setTimestamp(Instant.now());
        entity.setWorkspaceId("workspace-001");
        entity.setConversationId("conv-001");
        entity.setRead(false);
        return entity;
    }
}
