package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.entity.r2dbc.ExperienceR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveExperienceRepository;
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
 * ReactiveExperienceService 单元测试
 *
 * 测试策略：
 * 1. 使用 Mockito 模拟 ReactiveExperienceRepository
 * 2. 使用 StepVerifier 验证响应式流
 * 3. 覆盖所有响应式方法路径（成功/失败/边界）
 */
@ExtendWith(MockitoExtension.class)
class ReactiveExperienceServiceTest {

    @Mock
    private ReactiveExperienceRepository reactiveRepository;

    private ReactiveExperienceService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveExperienceService(reactiveRepository);
    }

    @Test
    @DisplayName("保存经验 - 成功（ID 自动生成）")
    void save_AutoId_Success() {
        // Given
        Experience exp = Experience.createSuccess("agent-001", "成功标题", "描述", "方案");
        when(reactiveRepository.save(any(ExperienceR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(exp))
                .assertNext(saved -> {
                    assertThat(saved.getId()).isNotNull();
                    assertThat(saved.getExperienceType()).isEqualTo("SUCCESS");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("保存经验 - 失败")
    void save_Failure() {
        // Given
        Experience exp = Experience.createSuccess("agent-001", "标题", "描述", "方案");
        when(reactiveRepository.save(any(ExperienceR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("DB Error")));

        StepVerifier.create(service.save(exp))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("保存经验 - null 入参")
    void save_NullInput() {
        StepVerifier.create(service.save(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("experience must not be null"))
                .verify();
    }

    @Test
    @DisplayName("保存经验 - 不修改入参对象")
    void save_DoesNotMutateInput() {
        // Given
        Experience original = Experience.createSuccess("agent-001", "原标题", "原描述", "原方案");
        String originalId = original.getId();
        String originalTitle = original.getTitle();
        when(reactiveRepository.save(any(ExperienceR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.save(original))
                .assertNext(saved -> assertThat(saved.getId()).isNotNull())
                .verifyComplete();

        assertThat(original.getId()).isEqualTo(originalId);
        assertThat(original.getTitle()).isEqualTo(originalTitle);
    }

    @Test
    @DisplayName("批量保存 - 成功")
    @SuppressWarnings("unchecked")
    void saveAll_Success() {
        Experience e1 = Experience.createSuccess("agent-001", "t1", "d1", "s1");
        Experience e2 = Experience.createFailure("agent-001", "t2", "d2", "c2");
        List<Experience> experiences = Arrays.asList(e1, e2);

        when(reactiveRepository.saveAll(any(Iterable.class)))
                .thenAnswer(inv -> {
                    Iterable<ExperienceR2dbc> batch = inv.getArgument(0);
                    return Flux.fromIterable(batch);
                });

        StepVerifier.create(service.saveAll(experiences))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("根据 ID 查询 - 存在")
    void findById_Exists() {
        ExperienceR2dbc r2dbc = new ExperienceR2dbc();
        r2dbc.setId("exp-001");
        r2dbc.setTitle("标题");
        when(reactiveRepository.findById("exp-001")).thenReturn(Mono.just(r2dbc));

        StepVerifier.create(service.findById("exp-001"))
                .assertNext(e -> {
                    assertThat(e.getId()).isEqualTo("exp-001");
                    assertThat(e.getTitle()).isEqualTo("标题");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("根据智能体查询")
    void findByAgentId_Success() {
        ExperienceR2dbc e1 = new ExperienceR2dbc();
        e1.setId("exp-001");
        ExperienceR2dbc e2 = new ExperienceR2dbc();
        e2.setId("exp-002");
        when(reactiveRepository.findByAgentId("agent-001")).thenReturn(Flux.just(e1, e2));

        StepVerifier.create(service.findByAgentId("agent-001"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("增加使用次数 - 成功")
    void recordUsage_Success() {
        when(reactiveRepository.incrementUsageById(eq("exp-001"), any(Instant.class)))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(service.recordUsage("exp-001"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("删除经验 - 成功")
    void deleteById_Success() {
        when(reactiveRepository.deleteByIdReturningCount("exp-001")).thenReturn(Mono.just(1L));
        StepVerifier.create(service.deleteById("exp-001"))
                .assertNext(deleted -> assertThat(deleted).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("删除经验 - 不存在返回 false")
    void deleteById_NotExists() {
        when(reactiveRepository.deleteByIdReturningCount("non-existent")).thenReturn(Mono.just(0L));
        StepVerifier.create(service.deleteById("non-existent"))
                .assertNext(deleted -> assertThat(deleted).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("统计智能体数量")
    void countByAgentId_Success() {
        when(reactiveRepository.countByAgentId("agent-001")).thenReturn(Mono.just(3L));
        StepVerifier.create(service.countByAgentId("agent-001"))
                .assertNext(count -> assertThat(count).isEqualTo(3L))
                .verifyComplete();
    }

    @Test
    @DisplayName("创建成功经验 - 工厂方法")
    void createSuccess_FactoryMethod() {
        when(reactiveRepository.save(any(ExperienceR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.createSuccess("agent-001", "成功标题", "成功描述", "解决方案"))
                .assertNext(e -> {
                    assertThat(e.getId()).isNotNull();
                    assertThat(e.getExperienceType()).isEqualTo("SUCCESS");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("创建失败经验 - 工厂方法")
    void createFailure_FactoryMethod() {
        when(reactiveRepository.save(any(ExperienceR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.createFailure("agent-001", "失败标题", "失败描述", "失败上下文"))
                .assertNext(e -> {
                    assertThat(e.getId()).isNotNull();
                    assertThat(e.getExperienceType()).isEqualTo("FAILURE");
                })
                .verifyComplete();
    }
}
