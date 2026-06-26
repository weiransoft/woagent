package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.entity.r2dbc.MemoryEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveMemoryRepository;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ReactiveMemoryService 单元测试
 * 
 * 测试策略：
 * 1. 使用 Mockito 模拟 ReactiveMemoryRepository
 * 2. 使用 StepVerifier 验证响应式流
 * 3. 覆盖所有响应式方法路径（成功/失败/边界）
 */
@ExtendWith(MockitoExtension.class)
class ReactiveMemoryServiceTest {

    @Mock
    private ReactiveMemoryRepository reactiveRepository;

    private ReactiveMemoryService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveMemoryService(reactiveRepository);
    }

    @Test
    @DisplayName("保存记忆 - 成功（ID 自动生成）")
    void save_AutoId_Success() {
        // Given
        Memory memory = Memory.createEpisodic("agent-001", "测试内容", "测试上下文");
        ArgumentCaptor<MemoryEntityR2dbc> captor = ArgumentCaptor.forClass(MemoryEntityR2dbc.class);

        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(memory))
                .assertNext(saved -> {
                    assertThat(saved.getId()).isNotNull();
                    assertThat(saved.getAgentId()).isEqualTo("agent-001");
                    assertThat(saved.getMemoryType()).isEqualTo("EPISODIC");
                    assertThat(saved.getCreatedAt()).isNotNull();
                    assertThat(saved.getUpdatedAt()).isNotNull();
                })
                .verifyComplete();

        verify(reactiveRepository, times(1)).save(captor.capture());
        MemoryEntityR2dbc savedEntity = captor.getValue();
        assertThat(savedEntity.getId()).isNotNull();
        assertThat(savedEntity.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("保存记忆 - 使用已有 ID")
    void save_ExistingId_Success() {
        // Given
        Memory memory = Memory.createEpisodic("agent-001", "测试内容", "测试上下文");
        memory.setId("memory-001");

        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(memory))
                .assertNext(saved -> assertThat(saved.getId()).isEqualTo("memory-001"))
                .verifyComplete();
    }

    @Test
    @DisplayName("保存记忆 - 失败")
    void save_Failure() {
        // Given
        Memory memory = Memory.createEpisodic("agent-001", "内容", "上下文");
        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("DB Error")));

        // When & Then
        StepVerifier.create(service.save(memory))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("保存记忆 - null 入参返回 IllegalArgumentException")
    void save_NullInput() {
        StepVerifier.create(service.save(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("memory must not be null"))
                .verify();
    }

    @Test
    @DisplayName("保存记忆 - 不修改入参 Memory 对象（C-2）")
    void save_DoesNotMutateInput() {
        // Given
        Memory original = Memory.createEpisodic("agent-001", "内容", "上下文");
        String originalId = original.getId();  // null at this point
        String originalContent = original.getContent();

        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When
        StepVerifier.create(service.save(original))
                .assertNext(saved -> {
                    // 验证返回的实体 ID 已生成
                    assertThat(saved.getId()).isNotNull();
                })
                .verifyComplete();

        // Then 验证入参对象未被修改
        assertThat(original.getId()).isEqualTo(originalId);
        assertThat(original.getContent()).isEqualTo(originalContent);
    }

    @Test
    @DisplayName("批量保存 - 成功（Flux.buffer 分批）")
    @SuppressWarnings("unchecked")
    void saveAll_Success() {
        // Given
        Memory m1 = Memory.createEpisodic("agent-001", "内容1", "上下文1");
        Memory m2 = Memory.createSemantic("agent-001", "内容2", "关键词2");
        List<Memory> memories = Arrays.asList(m1, m2);

        // buffer(MEMORY_BATCH_SIZE) 输出 List<MemoryEntityR2dbc> -> saveAll(Iterable)
        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<MemoryEntityR2dbc> batch = inv.getArgument(0);
                    return Flux.fromIterable(batch);
                });

        // When & Then
        StepVerifier.create(service.saveAll(memories))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("批量保存 - 失败传播")
    @SuppressWarnings("unchecked")
    void saveAll_Failure_Propagated() {
        // Given
        Memory m1 = Memory.createEpisodic("agent-001", "内容1", "上下文1");
        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenReturn(Flux.error(new RuntimeException("DB Error")));

        // When & Then
        StepVerifier.create(service.saveAll(Arrays.asList(m1)))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("根据 ID 查询 - 存在")
    void findById_Exists() {
        // Given
        MemoryEntityR2dbc r2dbc = new MemoryEntityR2dbc();
        r2dbc.setId("memory-001");
        r2dbc.setAgentId("agent-001");
        r2dbc.setMemoryType("EPISODIC");
        when(reactiveRepository.findById("memory-001")).thenReturn(Mono.just(r2dbc));

        // When & Then
        StepVerifier.create(service.findById("memory-001"))
                .assertNext(m -> {
                    assertThat(m.getId()).isEqualTo("memory-001");
                    assertThat(m.getAgentId()).isEqualTo("agent-001");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据 ID 查询 - 不存在")
    void findById_NotExists() {
        // Given
        when(reactiveRepository.findById("non-existent")).thenReturn(Mono.empty());

        // When & Then
        StepVerifier.create(service.findById("non-existent"))
                .verifyComplete();
    }

    @Test
    @DisplayName("根据智能体 ID 查询")
    void findByAgentId_Success() {
        // Given
        MemoryEntityR2dbc m1 = new MemoryEntityR2dbc();
        m1.setId("memory-001");
        m1.setAgentId("agent-001");
        MemoryEntityR2dbc m2 = new MemoryEntityR2dbc();
        m2.setId("memory-002");
        m2.setAgentId("agent-001");
        when(reactiveRepository.findByAgentId("agent-001"))
                .thenReturn(Flux.just(m1, m2));

        // When & Then
        StepVerifier.create(service.findByAgentId("agent-001"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("根据智能体和类型查询")
    void findByAgentIdAndType_Success() {
        // Given
        MemoryEntityR2dbc m = new MemoryEntityR2dbc();
        m.setId("memory-001");
        m.setMemoryType("EPISODIC");
        when(reactiveRepository.findByAgentIdAndMemoryType("agent-001", "EPISODIC"))
                .thenReturn(Flux.just(m));

        // When & Then
        StepVerifier.create(service.findByAgentIdAndType("agent-001", "EPISODIC"))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("增加访问次数 - 成功")
    void incrementAccess_Success() {
        // Given
        when(reactiveRepository.incrementAccessCount("memory-001")).thenReturn(Mono.just(1L));

        // When & Then
        StepVerifier.create(service.incrementAccess("memory-001"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("增加访问次数 - 失败（无影响行）")
    void incrementAccess_NotFound() {
        // Given
        when(reactiveRepository.incrementAccessCount("non-existent")).thenReturn(Mono.just(0L));

        // When & Then
        StepVerifier.create(service.incrementAccess("non-existent"))
                .assertNext(success -> assertThat(success).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("应用衰减 - 成功")
    void applyDecay_Success() {
        // Given
        when(reactiveRepository.applyDecay("memory-001", 0.1)).thenReturn(Mono.just(1L));

        // When & Then
        StepVerifier.create(service.applyDecay("memory-001", 0.1))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("删除记忆 - 成功（C-3 真实行数）")
    void deleteById_Success() {
        // Given
        when(reactiveRepository.deleteByIdReturningCount("memory-001")).thenReturn(Mono.just(1L));

        // When & Then
        StepVerifier.create(service.deleteById("memory-001"))
                .assertNext(deleted -> assertThat(deleted).isTrue())
                .verifyComplete();

        verify(reactiveRepository, times(1)).deleteByIdReturningCount("memory-001");
    }

    @Test
    @DisplayName("删除记忆 - 记录不存在返回 false（C-3）")
    void deleteById_NotExists() {
        // Given
        when(reactiveRepository.deleteByIdReturningCount("non-existent")).thenReturn(Mono.just(0L));

        // When & Then
        StepVerifier.create(service.deleteById("non-existent"))
                .assertNext(deleted -> assertThat(deleted).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("删除智能体所有记忆")
    void deleteByAgentId_Success() {
        // Given
        when(reactiveRepository.deleteByAgentId("agent-001")).thenReturn(Mono.just(5L));

        // When & Then
        StepVerifier.create(service.deleteByAgentId("agent-001"))
                .assertNext(count -> assertThat(count).isEqualTo(5L))
                .verifyComplete();
    }

    @Test
    @DisplayName("统计智能体记忆数量")
    void countByAgentId_Success() {
        // Given
        when(reactiveRepository.countByAgentId("agent-001")).thenReturn(Mono.just(10L));

        // When & Then
        StepVerifier.create(service.countByAgentId("agent-001"))
                .assertNext(count -> assertThat(count).isEqualTo(10L))
                .verifyComplete();
    }

    @Test
    @DisplayName("创建情景记忆 - 完整流程")
    void createEpisodic_Success() {
        // Given
        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.createEpisodic("agent-001", "新记忆", "上下文"))
                .assertNext(memory -> {
                    assertThat(memory.getId()).isNotNull();
                    assertThat(memory.getMemoryType()).isEqualTo("EPISODIC");
                    assertThat(memory.getSource()).isEqualTo("CONVERSATION");
                    assertThat(memory.getCreatedAt()).isNotNull();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("创建语义记忆")
    void createSemantic_Success() {
        // Given
        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.createSemantic("agent-001", "新知识", "关键词"))
                .assertNext(memory -> {
                    assertThat(memory.getMemoryType()).isEqualTo("SEMANTIC");
                    assertThat(memory.getSource()).isEqualTo("MANUAL");
                    assertThat(memory.getImportance()).isEqualTo(7);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("创建程序记忆")
    void createProcedural_Success() {
        // Given
        when(reactiveRepository.save(any(MemoryEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.createProcedural("agent-001", "步骤1", "流程摘要"))
                .assertNext(memory -> {
                    assertThat(memory.getMemoryType()).isEqualTo("PROCEDURAL");
                    assertThat(memory.getSource()).isEqualTo("TASK");
                    assertThat(memory.getImportance()).isEqualTo(8);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("转换一致性 - R2DBC → JPA → R2DBC 字段无损")
    void conversion_RoundTrip() {
        // Given
        Memory original = Memory.createEpisodic("agent-001", "内容", "上下文");
        original.setId("test-id");
        original.setImportance(8);
        original.setDecayFactor(0.95);
        original.setLastAccessedAt(Instant.now());

        // When
        MemoryEntityR2dbc r2dbc = MemoryEntityR2dbc.fromJpa(original);
        Memory converted = r2dbc.toJpa();

        // Then
        assertThat(converted.getId()).isEqualTo(original.getId());
        assertThat(converted.getAgentId()).isEqualTo(original.getAgentId());
        assertThat(converted.getMemoryType()).isEqualTo(original.getMemoryType());
        assertThat(converted.getImportance()).isEqualTo(original.getImportance());
        assertThat(converted.getDecayFactor()).isEqualTo(original.getDecayFactor());
        assertThat(converted.getLastAccessedAt()).isEqualTo(original.getLastAccessedAt());
    }
}