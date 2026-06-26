package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.entity.r2dbc.KnowledgeItemR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveKnowledgeItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * ReactiveKnowledgeItemService 单元测试
 *
 * 测试策略：
 * 1. 使用 Mockito 模拟 ReactiveKnowledgeItemRepository
 * 2. 使用 StepVerifier 验证响应式流
 * 3. 覆盖所有响应式方法路径（成功/失败/边界）
 */
@ExtendWith(MockitoExtension.class)
class ReactiveKnowledgeItemServiceTest {

    @Mock
    private ReactiveKnowledgeItemRepository reactiveRepository;

    private ReactiveKnowledgeItemService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveKnowledgeItemService(reactiveRepository);
    }

    @Test
    @DisplayName("保存知识项 - 成功（ID 自动生成）")
    void save_AutoId_Success() {
        // Given
        KnowledgeItem item = KnowledgeItem.create("标题", "内容", "GENERAL", "分类");
        when(reactiveRepository.save(any(KnowledgeItemR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(item))
                .assertNext(saved -> {
                    assertThat(saved.getId()).isNotNull();
                    assertThat(saved.getTitle()).isEqualTo("标题");
                    assertThat(saved.getCreatedAt()).isNotNull();
                    assertThat(saved.getUpdatedAt()).isNotNull();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("保存知识项 - 使用已有 ID")
    void save_ExistingId_Success() {
        // Given
        KnowledgeItem item = KnowledgeItem.create("标题", "内容", "GENERAL", "分类");
        item.setId("knowledge-001");
        when(reactiveRepository.save(any(KnowledgeItemR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(item))
                .assertNext(saved -> assertThat(saved.getId()).isEqualTo("knowledge-001"))
                .verifyComplete();
    }

    @Test
    @DisplayName("保存知识项 - 失败")
    void save_Failure() {
        // Given
        KnowledgeItem item = KnowledgeItem.create("标题", "内容", "GENERAL", "分类");
        when(reactiveRepository.save(any(KnowledgeItemR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("DB Error")));

        // When & Then
        StepVerifier.create(service.save(item))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("保存知识项 - null 入参返回 IllegalArgumentException")
    void save_NullInput() {
        StepVerifier.create(service.save(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("item must not be null"))
                .verify();
    }

    @Test
    @DisplayName("保存知识项 - 不修改入参对象")
    void save_DoesNotMutateInput() {
        // Given
        KnowledgeItem original = KnowledgeItem.create("原标题", "原内容", "GENERAL", "原分类");
        String originalId = original.getId();
        String originalTitle = original.getTitle();
        when(reactiveRepository.save(any(KnowledgeItemR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When
        StepVerifier.create(service.save(original))
                .assertNext(saved -> assertThat(saved.getId()).isNotNull())
                .verifyComplete();

        // Then
        assertThat(original.getId()).isEqualTo(originalId);
        assertThat(original.getTitle()).isEqualTo(originalTitle);
    }

    @Test
    @DisplayName("批量保存 - 成功")
    @SuppressWarnings("unchecked")
    void saveAll_Success() {
        // Given
        KnowledgeItem k1 = KnowledgeItem.create("标题1", "内容1", "GENERAL", "分类1");
        KnowledgeItem k2 = KnowledgeItem.create("标题2", "内容2", "INDUSTRY", "分类2");
        List<KnowledgeItem> items = Arrays.asList(k1, k2);

        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<KnowledgeItemR2dbc> batch = inv.getArgument(0);
                    return Flux.fromIterable(batch);
                });

        // When & Then
        StepVerifier.create(service.saveAll(items))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("批量保存 - null 入参")
    void saveAll_NullInput() {
        StepVerifier.create(service.saveAll(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException)
                .verify();
    }

    @Test
    @DisplayName("根据 ID 查询 - 存在")
    void findById_Exists() {
        // Given
        KnowledgeItemR2dbc r2dbc = new KnowledgeItemR2dbc();
        r2dbc.setId("knowledge-001");
        r2dbc.setTitle("标题");
        when(reactiveRepository.findById("knowledge-001")).thenReturn(Mono.just(r2dbc));

        // When & Then
        StepVerifier.create(service.findById("knowledge-001"))
                .assertNext(k -> {
                    assertThat(k.getId()).isEqualTo("knowledge-001");
                    assertThat(k.getTitle()).isEqualTo("标题");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据 ID 查询 - 不存在")
    void findById_NotExists() {
        when(reactiveRepository.findById("non-existent")).thenReturn(Mono.empty());
        StepVerifier.create(service.findById("non-existent")).verifyComplete();
    }

    @Test
    @DisplayName("根据工作空间查询")
    void findByWorkspaceId_Success() {
        // Given
        KnowledgeItemR2dbc k1 = new KnowledgeItemR2dbc();
        k1.setId("knowledge-001");
        KnowledgeItemR2dbc k2 = new KnowledgeItemR2dbc();
        k2.setId("knowledge-002");
        when(reactiveRepository.findByWorkspaceId("ws-001")).thenReturn(Flux.just(k1, k2));

        // When & Then
        StepVerifier.create(service.findByWorkspaceId("ws-001"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("增加访问次数 - 成功")
    void recordAccess_Success() {
        // Given
        when(reactiveRepository.incrementAccessById(eq("knowledge-001"), any(Instant.class)))
                .thenReturn(Mono.just(1L));

        // When & Then
        StepVerifier.create(service.recordAccess("knowledge-001"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("清理过期项 - 成功")
    void cleanupExpired_Success() {
        // Given
        Instant cutoff = Instant.now();
        when(reactiveRepository.deleteExpired(cutoff)).thenReturn(Mono.just(5L));

        // When & Then
        StepVerifier.create(service.cleanupExpired(cutoff))
                .assertNext(count -> assertThat(count).isEqualTo(5L))
                .verifyComplete();
    }

    @Test
    @DisplayName("删除知识项 - 成功")
    void deleteById_Success() {
        when(reactiveRepository.deleteByIdReturningCount("knowledge-001")).thenReturn(Mono.just(1L));
        StepVerifier.create(service.deleteById("knowledge-001"))
                .assertNext(deleted -> assertThat(deleted).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("删除知识项 - 不存在返回 false")
    void deleteById_NotExists() {
        when(reactiveRepository.deleteByIdReturningCount("non-existent")).thenReturn(Mono.just(0L));
        StepVerifier.create(service.deleteById("non-existent"))
                .assertNext(deleted -> assertThat(deleted).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("统计工作空间数量")
    void countByWorkspaceId_Success() {
        when(reactiveRepository.countByWorkspaceId("ws-001")).thenReturn(Mono.just(7L));
        StepVerifier.create(service.countByWorkspaceId("ws-001"))
                .assertNext(count -> assertThat(count).isEqualTo(7L))
                .verifyComplete();
    }

    @Test
    @DisplayName("创建知识项 - 工厂方法")
    void create_FactoryMethod() {
        when(reactiveRepository.save(any(KnowledgeItemR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.create("测试标题", "测试内容", "GENERAL", "测试分类"))
                .assertNext(k -> {
                    assertThat(k.getId()).isNotNull();
                    assertThat(k.getTitle()).isEqualTo("测试标题");
                    assertThat(k.getKnowledgeType()).isEqualTo("GENERAL");
                })
                .verifyComplete();
    }
}
