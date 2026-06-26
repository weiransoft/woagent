package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import com.weiransoft.woagent.core.entity.r2dbc.AgentPromptTemplateEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveAgentPromptTemplateRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * ReactiveAgentPromptTemplateService 单元测试
 *
 * 测试策略：
 * 1. 使用 Mockito 模拟 ReactiveAgentPromptTemplateRepository
 * 2. 使用 StepVerifier 验证响应式流
 * 3. 覆盖所有响应式方法路径（成功/失败/边界）
 * 4. 特别验证事务性版本切换（activateNewVersion）
 */
@ExtendWith(MockitoExtension.class)
class ReactiveAgentPromptTemplateServiceTest {

    @Mock
    private ReactiveAgentPromptTemplateRepository reactiveRepository;

    private ReactiveAgentPromptTemplateService service;

    @BeforeEach
    void setUp() {
        service = new ReactiveAgentPromptTemplateService(reactiveRepository);
    }

    @Test
    @DisplayName("保存模板 - 成功（ID 自动生成）")
    void save_AutoId_Success() {
        // Given
        AgentPromptTemplateEntity tpl = new AgentPromptTemplateEntity();
        tpl.setRoleType("BOSS");
        tpl.setVersion("1.0.0");
        tpl.setTemplateType(AgentPromptTemplateEntity.TemplateType.SYSTEM);
        when(reactiveRepository.save(any(AgentPromptTemplateEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        // When & Then
        StepVerifier.create(service.save(tpl))
                .assertNext(saved -> {
                    assertThat(saved.getId()).isNotNull();
                    assertThat(saved.getRoleType()).isEqualTo("BOSS");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("保存模板 - 失败")
    void save_Failure() {
        AgentPromptTemplateEntity tpl = new AgentPromptTemplateEntity();
        tpl.setRoleType("BOSS");
        tpl.setVersion("1.0.0");
        tpl.setTemplateType(AgentPromptTemplateEntity.TemplateType.SYSTEM);
        when(reactiveRepository.save(any(AgentPromptTemplateEntityR2dbc.class)))
                .thenReturn(Mono.error(new RuntimeException("DB Error")));

        StepVerifier.create(service.save(tpl))
                .expectErrorMatches(e -> e.getMessage().equals("DB Error"))
                .verify();
    }

    @Test
    @DisplayName("保存模板 - null 入参")
    void save_NullInput() {
        StepVerifier.create(service.save(null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("template must not be null"))
                .verify();
    }

    @Test
    @DisplayName("保存模板 - 不修改入参对象")
    void save_DoesNotMutateInput() {
        AgentPromptTemplateEntity original = new AgentPromptTemplateEntity();
        original.setRoleType("BOSS");
        original.setVersion("1.0.0");
        original.setTemplateType(AgentPromptTemplateEntity.TemplateType.SYSTEM);
        String originalId = original.getId();
        String originalRole = original.getRoleType();
        when(reactiveRepository.save(any(AgentPromptTemplateEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.save(original))
                .assertNext(saved -> assertThat(saved.getId()).isNotNull())
                .verifyComplete();

        assertThat(original.getId()).isEqualTo(originalId);
        assertThat(original.getRoleType()).isEqualTo(originalRole);
    }

    @Test
    @DisplayName("根据 ID 查询 - 存在")
    void findById_Exists() {
        AgentPromptTemplateEntityR2dbc r2dbc = new AgentPromptTemplateEntityR2dbc();
        r2dbc.setId("tpl-001");
        r2dbc.setRoleType("BOSS");
        r2dbc.setTemplateType("SYSTEM");
        when(reactiveRepository.findById("tpl-001")).thenReturn(Mono.just(r2dbc));

        StepVerifier.create(service.findById("tpl-001"))
                .assertNext(t -> {
                    assertThat(t.getId()).isEqualTo("tpl-001");
                    assertThat(t.getRoleType()).isEqualTo("BOSS");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("查询激活模板 - 存在")
    void findActiveByRoleType_Exists() {
        AgentPromptTemplateEntityR2dbc r2dbc = new AgentPromptTemplateEntityR2dbc();
        r2dbc.setId("tpl-active");
        r2dbc.setRoleType("BOSS");
        r2dbc.setVersion("1.0.0");
        r2dbc.setTemplateType("SYSTEM");
        when(reactiveRepository.findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc("BOSS"))
                .thenReturn(Mono.just(r2dbc));

        StepVerifier.create(service.findActiveByRoleType("BOSS"))
                .assertNext(t -> {
                    assertThat(t.getId()).isEqualTo("tpl-active");
                    assertThat(t.getRoleType()).isEqualTo("BOSS");
                    assertThat(t.getVersion()).isEqualTo("1.0.0");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("查询激活模板 - 不存在返回空 Mono")
    void findActiveByRoleType_NotExists() {
        when(reactiveRepository.findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc("NEW_ROLE"))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.findActiveByRoleType("NEW_ROLE")).verifyComplete();
    }

    @Test
    @DisplayName("查询角色历史版本 - 按版本倒序")
    void findByRoleTypeOrderByVersionDesc_Success() {
        AgentPromptTemplateEntityR2dbc v1 = new AgentPromptTemplateEntityR2dbc();
        v1.setId("tpl-v2");
        v1.setVersion("2.0.0");
        AgentPromptTemplateEntityR2dbc v2 = new AgentPromptTemplateEntityR2dbc();
        v2.setId("tpl-v1");
        v2.setVersion("1.0.0");
        when(reactiveRepository.findByRoleTypeOrderByVersionDesc("BOSS"))
                .thenReturn(Flux.just(v1, v2));

        StepVerifier.create(service.findByRoleTypeOrderByVersionDesc("BOSS"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("搜索模板 - 多条件分页")
    void searchTemplates_Success() {
        AgentPromptTemplateEntityR2dbc r2dbc = new AgentPromptTemplateEntityR2dbc();
        r2dbc.setId("tpl-001");
        r2dbc.setTemplateType("SYSTEM");
        when(reactiveRepository.searchTemplates(any(), any(), any(), anyInt(), anyLong()))
                .thenReturn(Flux.just(r2dbc));

        StepVerifier.create(service.searchTemplates("BOSS", "SYSTEM", true, 0, 10))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("停用角色全部模板")
    void deactivateAllByRoleType_Success() {
        when(reactiveRepository.deactivateAllByRoleType(any(), any(Instant.class)))
                .thenReturn(Mono.just(2L));

        StepVerifier.create(service.deactivateAllByRoleType("BOSS"))
                .assertNext(count -> assertThat(count).isEqualTo(2L))
                .verifyComplete();
    }

    @Test
    @DisplayName("激活指定 ID 模板")
    void activateById_Success() {
        when(reactiveRepository.activateById(any(), any(Instant.class)))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(service.activateById("tpl-new"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("版本切换 - 事务性（M-4）")
    void activateNewVersion_Success() {
        // Given
        when(reactiveRepository.deactivateAllByRoleType(any(), any(Instant.class)))
                .thenReturn(Mono.just(1L));
        when(reactiveRepository.activateById(any(), any(Instant.class)))
                .thenReturn(Mono.just(1L));

        // When & Then
        StepVerifier.create(service.activateNewVersion("BOSS", "tpl-new"))
                .assertNext(success -> assertThat(success).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("版本切换 - 激活步骤失败返回 false")
    void activateNewVersion_ActivateFailed() {
        // Given
        when(reactiveRepository.deactivateAllByRoleType(any(), any(Instant.class)))
                .thenReturn(Mono.just(1L));
        when(reactiveRepository.activateById(any(), any(Instant.class)))
                .thenReturn(Mono.just(0L));

        // When & Then
        StepVerifier.create(service.activateNewVersion("BOSS", "tpl-bad"))
                .assertNext(success -> assertThat(success).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("判断激活状态存在性 - 存在")
    void existsByRoleTypeAndActive_True() {
        when(reactiveRepository.existsByRoleTypeAndIsActive(any(), anyBoolean()))
                .thenReturn(true);

        StepVerifier.create(service.existsByRoleTypeAndActive("BOSS", true))
                .assertNext(exists -> assertThat(exists).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("判断激活状态存在性 - 不存在")
    void existsByRoleTypeAndActive_False() {
        when(reactiveRepository.existsByRoleTypeAndIsActive(any(), anyBoolean()))
                .thenReturn(false);

        StepVerifier.create(service.existsByRoleTypeAndActive("BOSS", true))
                .assertNext(exists -> assertThat(exists).isFalse())
                .verifyComplete();
    }

    @Test
    @DisplayName("统计角色模板数量")
    void countByRoleType_Success() {
        when(reactiveRepository.countByRoleType("BOSS")).thenReturn(Mono.just(4L));
        StepVerifier.create(service.countByRoleType("BOSS"))
                .assertNext(count -> assertThat(count).isEqualTo(4L))
                .verifyComplete();
    }

    @Test
    @DisplayName("创建模板 - 工厂方法")
    void create_FactoryMethod() {
        when(reactiveRepository.save(any(AgentPromptTemplateEntityR2dbc.class)))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.create("BOSS", "目标", "内容", "1.0.0",
                        AgentPromptTemplateEntity.TemplateType.SYSTEM))
                .assertNext(t -> {
                    assertThat(t.getId()).isNotNull();
                    assertThat(t.getRoleType()).isEqualTo("BOSS");
                    assertThat(t.getVersion()).isEqualTo("1.0.0");
                    assertThat(t.getTemplateType()).isEqualTo(AgentPromptTemplateEntity.TemplateType.SYSTEM);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("创建模板 - templateType 为 null 报错")
    void create_NullTemplateType() {
        StepVerifier.create(service.create("BOSS", "目标", "内容", "1.0.0", null))
                .expectErrorMatches(e -> e instanceof IllegalArgumentException
                        && e.getMessage().contains("templateType must not be null"))
                .verify();
    }
}
