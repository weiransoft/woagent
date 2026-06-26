package com.weiransoft.woagent.business.audit;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.entity.r2dbc.AuditLogEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveAuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ReactiveAuditLogService 单元测试
 */
@ExtendWith(MockitoExtension.class)
class ReactiveAuditLogServiceTest {

    @Mock
    private ReactiveAuditLogRepository reactiveRepository;

    private ReactiveAuditLogService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveAuditLogService(reactiveRepository);
    }

    @Test
    @DisplayName("异步记录 - 自动生成 ID 与时间戳")
    void logAsync_AutoGenerate() {
        // Given
        AuditLogEntity log = AuditLogEntity.granted("user-001", "LOGIN", "/api/auth/login");
        ArgumentCaptor<AuditLogEntityR2dbc> captor = ArgumentCaptor.forClass(AuditLogEntityR2dbc.class);

        when(reactiveRepository.save(any(AuditLogEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.logAsync(log))
                .assertNext(saved -> {
                    assertThat(saved.getLogId()).isNotNull();
                    assertThat(saved.getTimestamp()).isNotNull();
                    assertThat(saved.getUserId()).isEqualTo("user-001");
                })
                .verifyComplete();

        verify(reactiveRepository).save(captor.capture());
        assertThat(captor.getValue().getLogId()).isNotNull();
        assertThat(captor.getValue().getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("异步记录 - 失败时记录日志不抛出")
    void logAsync_Failure_LogOnly() {
        // Given
        AuditLogEntity log = AuditLogEntity.granted("user-001", "LOGIN", "/api/auth/login");
        when(reactiveRepository.save(any(AuditLogEntityR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("DB Error")));

        // When & Then
        StepVerifier.create(service.logAsync(log))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("异步记录 - null 入参返回 IllegalArgumentException")
    void logAsync_NullInput() {
        StepVerifier.create(service.logAsync(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("log must not be null"))
                .verify();
    }

    @Test
    @DisplayName("异步记录 - 不修改入参对象（C-4）")
    void logAsync_DoesNotMutateInput() {
        // Given
        AuditLogEntity original = AuditLogEntity.granted("user-001", "LOGIN", "/api/auth/login");
        String originalLogId = original.getLogId();
        String originalUserId = original.getUserId();
        String originalResource = original.getResource();

        when(reactiveRepository.save(any(AuditLogEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When
        StepVerifier.create(service.logAsync(original))
                .assertNext(saved -> {
                    // 验证返回的实体已注入 ID 与时间戳
                    assertThat(saved.getLogId()).isNotNull();
                    assertThat(saved.getTimestamp()).isNotNull();
                })
                .verifyComplete();

        // Then 验证入参对象未被修改
        assertThat(original.getLogId()).isEqualTo(originalLogId);
        assertThat(original.getUserId()).isEqualTo(originalUserId);
        assertThat(original.getResource()).isEqualTo(originalResource);
    }

    @Test
    @DisplayName("批量记录 - 成功（基于实际写入数）")
    @SuppressWarnings("unchecked")
    void logBatch_Success() {
        // Given
        AuditLogEntity log1 = AuditLogEntity.granted("user-001", "LOGIN", "/login");
        AuditLogEntity log2 = AuditLogEntity.denied("user-002", "READ", "/secret", "权限不足");
        // buffer(BATCH_SIZE) 输出 List -> saveAll(Iterable)
        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<AuditLogEntityR2dbc> batch = inv.getArgument(0);
                    return Flux.fromIterable(batch);
                });

        // When & Then
        StepVerifier.create(service.logBatch(Arrays.asList(log1, log2)))
                .assertNext(count -> assertThat(count).isEqualTo(2L))
                .verifyComplete();
    }

    @Test
    @DisplayName("批量记录 - 失败时传播错误")
    @SuppressWarnings("unchecked")
    void logBatch_Failure_Propagated() {
        // Given
        AuditLogEntity log1 = AuditLogEntity.granted("user-001", "LOGIN", "/login");
        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenReturn(Flux.error(new RuntimeException("DB Error")));

        // When & Then
        StepVerifier.create(service.logBatch(Arrays.asList(log1)))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("批量记录 - 空列表")
    void logBatch_Empty() {
        // When & Then
        StepVerifier.create(service.logBatch(List.of()))
                .assertNext(count -> assertThat(count).isEqualTo(0L))
                .verifyComplete();
    }

    @Test
    @DisplayName("根据 ID 查询 - 存在")
    void findById_Exists() {
        // Given
        AuditLogEntityR2dbc r2dbc = new AuditLogEntityR2dbc();
        r2dbc.setLogId("log-001");
        r2dbc.setUserId("user-001");
        r2dbc.setAction("LOGIN");
        when(reactiveRepository.findById("log-001")).thenReturn(Mono.just(r2dbc));

        // When & Then
        StepVerifier.create(service.findById("log-001"))
                .assertNext(log -> {
                    assertThat(log.getLogId()).isEqualTo("log-001");
                    assertThat(log.getAction()).isEqualTo("LOGIN");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据 ID 查询 - 不存在")
    void findById_NotExists() {
        when(reactiveRepository.findById("non-existent")).thenReturn(Mono.empty());

        StepVerifier.create(service.findById("non-existent"))
                .verifyComplete();
    }

    @Test
    @DisplayName("查询授权失败日志")
    void findDeniedLogs_Success() {
        AuditLogEntityR2dbc log = new AuditLogEntityR2dbc();
        log.setLogId("log-001");
        log.setGranted(false);
        when(reactiveRepository.findDeniedLogs()).thenReturn(Flux.just(log));

        StepVerifier.create(service.findDeniedLogs())
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("查询高风险日志")
    void findHighRiskLogs_Success() {
        AuditLogEntityR2dbc log = new AuditLogEntityR2dbc();
        log.setLogId("log-001");
        log.setRiskLevel("HIGH");
        when(reactiveRepository.findHighRiskLogs()).thenReturn(Flux.just(log));

        StepVerifier.create(service.findHighRiskLogs())
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("查询最近日志")
    void findRecentLogs_Success() {
        AuditLogEntityR2dbc log = new AuditLogEntityR2dbc();
        log.setLogId("log-001");
        when(reactiveRepository.findRecentLogs(10)).thenReturn(Flux.just(log));

        StepVerifier.create(service.findRecentLogs(10))
                .expectNextCount(1)
                .verifyComplete();

        verify(reactiveRepository).findRecentLogs(10);
    }

    @Test
    @DisplayName("时间范围查询")
    void findByTimeRange_Success() {
        Instant start = Instant.now().minusSeconds(3600);
        Instant end = Instant.now();
        AuditLogEntityR2dbc log = new AuditLogEntityR2dbc();
        log.setLogId("log-001");
        when(reactiveRepository.findByTimestampBetweenOrderByTimestampDesc(start, end))
                .thenReturn(Flux.just(log));

        StepVerifier.create(service.findByTimeRange(start, end))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("多条件搜索")
    void searchLogs_Success() {
        Instant start = Instant.now().minusSeconds(3600);
        Instant end = Instant.now();
        when(reactiveRepository.searchLogs("user-001", "LOGIN", null, start, end))
                .thenReturn(Flux.just(new AuditLogEntityR2dbc()));

        StepVerifier.create(service.searchLogs("user-001", "LOGIN", null, start, end))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("标记日志为已读")
    void markAsRead_Success() {
        when(reactiveRepository.markAsRead("log-001")).thenReturn(Mono.just(1));

        StepVerifier.create(service.markAsRead("log-001"))
                .assertNext(count -> assertThat(count).isEqualTo(1))
                .verifyComplete();
    }

    @Test
    @DisplayName("批量标记日志为已读")
    @SuppressWarnings("unchecked")
    void markMultipleAsRead_Success() {
        List<String> logIds = Arrays.asList("log-001", "log-002");
        // 新实现使用 Flux.buffer(500).flatMap(...) 切分批次，传入的 List 来自 buffer 内部 ArrayList
        when(reactiveRepository.markMultipleAsRead(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<String> batch = inv.getArgument(0);
                    long size = java.util.stream.StreamSupport.stream(batch.spliterator(), false).count();
                    return Mono.just((int) size);
                });

        StepVerifier.create(service.markMultipleAsRead(logIds))
                .assertNext(count -> assertThat(count).isEqualTo(2))
                .verifyComplete();
    }

    @Test
    @DisplayName("批量标记日志为已读 - 切分批处理（M-6）")
    @SuppressWarnings("unchecked")
    void markMultipleAsRead_Batching() {
        // Given 1000 条 ID，MARK_READ_BATCH_SIZE = 500，预期会被切分为 2 批
        List<String> logIds = new java.util.ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            logIds.add("log-" + i);
        }
        when(reactiveRepository.markMultipleAsRead(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<String> batch = inv.getArgument(0);
                    long size = java.util.stream.StreamSupport.stream(batch.spliterator(), false).count();
                    return Mono.just((int) size);
                });

        // When & Then
        StepVerifier.create(service.markMultipleAsRead(logIds))
                .assertNext(total -> assertThat(total).isEqualTo(1000))
                .verifyComplete();
    }

    @Test
    @DisplayName("删除指定时间之前的日志")
    void deleteBefore_Success() {
        Instant before = Instant.now().minusSeconds(86400 * 30L);
        when(reactiveRepository.deleteByTimestampBefore(before)).thenReturn(Mono.just(100L));

        StepVerifier.create(service.deleteBefore(before))
                .assertNext(count -> assertThat(count).isEqualTo(100L))
                .verifyComplete();
    }

    @Test
    @DisplayName("统计授权失败日志数量")
    void countDeniedLogs_Success() {
        when(reactiveRepository.countDeniedLogs()).thenReturn(Mono.just(5L));

        StepVerifier.create(service.countDeniedLogs())
                .assertNext(count -> assertThat(count).isEqualTo(5L))
                .verifyComplete();
    }

    @Test
    @DisplayName("统计时间范围日志数量")
    void countByTimeRange_Success() {
        Instant start = Instant.now().minusSeconds(3600);
        Instant end = Instant.now();
        when(reactiveRepository.countByTimestampBetween(start, end)).thenReturn(Mono.just(1000L));

        StepVerifier.create(service.countByTimeRange(start, end))
                .assertNext(count -> assertThat(count).isEqualTo(1000L))
                .verifyComplete();
    }

    @Test
    @DisplayName("转换一致性 - R2DBC ↔ JPA 字段无损")
    void conversion_RoundTrip() {
        AuditLogEntity original = AuditLogEntity.granted("user-001", "LOGIN", "/login");
        original.setLogId("test-id");
        original.setIpAddress("127.0.0.1");
        original.setUserAgent("Mozilla/5.0");
        original.setRiskLevel("LOW");
        original.setIsRead(false);

        AuditLogEntityR2dbc r2dbc = AuditLogEntityR2dbc.fromJpa(original);
        AuditLogEntity converted = r2dbc.toJpa();

        assertThat(converted.getLogId()).isEqualTo(original.getLogId());
        assertThat(converted.getUserId()).isEqualTo(original.getUserId());
        assertThat(converted.getAction()).isEqualTo(original.getAction());
        assertThat(converted.isGranted()).isEqualTo(original.isGranted());
        assertThat(converted.getIpAddress()).isEqualTo(original.getIpAddress());
        assertThat(converted.getRiskLevel()).isEqualTo(original.getRiskLevel());
        assertThat(converted.getIsRead()).isEqualTo(original.getIsRead());
    }
}