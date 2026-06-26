package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.skill.ClawHubClient;
import com.weiransoft.woagent.business.skill.SkillExecutionResult;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.skill.SkillManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 技能管理控制器 API 接口测试
 * 验证技能相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 技能搜索
 * - 技能列表
 * - 本地已安装技能
 * - 技能详情
 * - 技能安装/卸载
 * - 技能启用/禁用
 * - 技能更新
 * - 技能统计
 * - 技能推荐
 * - 技能执行
 * - 技能文档内容
 * 
 * @author woagent
 */
@WebFluxTest(SkillController.class)
@DisplayName("技能管理 Controller API 测试")
class SkillControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private SkillManager skillManager;

    @MockBean
    private SkillExecutor skillExecutor;

    private ClawHubClient.SkillSearchResult mockSearchResult;
    private SkillManager.InstalledSkill mockInstalledSkill;
    private ClawHubClient.SkillInfo mockSkillInfo;
    private SkillManager.SkillStats mockSkillStats;
    private SkillExecutionResult mockExecutionResult;

    /**
     * 初始化 Mock 设置
     * 配置 SkillManager 和 SkillExecutor 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 创建 Mock 搜索结果
        mockSearchResult = mock(ClawHubClient.SkillSearchResult.class);
        when(mockSearchResult.getTotal()).thenReturn(10);
        when(mockSearchResult.getSkills()).thenReturn(List.of());

        // 创建 Mock 已安装技能
        mockInstalledSkill = mock(SkillManager.InstalledSkill.class);
        when(mockInstalledSkill.getSkillId()).thenReturn("skill-001");
        when(mockInstalledSkill.getName()).thenReturn("测试技能");
        when(mockInstalledSkill.getVersion()).thenReturn("1.0.0");
        when(mockInstalledSkill.isEnabled()).thenReturn(true);

        // 创建 Mock 技能详情
        mockSkillInfo = mock(ClawHubClient.SkillInfo.class);
        when(mockSkillInfo.getId()).thenReturn("skill-001");
        when(mockSkillInfo.getName()).thenReturn("测试技能");
        when(mockSkillInfo.getDescription()).thenReturn("测试技能描述");

        // 创建 Mock 技能统计
        mockSkillStats = mock(SkillManager.SkillStats.class);
        when(mockSkillStats.getTotalInstalled()).thenReturn(5);
        when(mockSkillStats.getEnabledCount()).thenReturn(4);
        when(mockSkillStats.getDisabledCount()).thenReturn(1);

        // 创建 Mock 执行结果
        mockExecutionResult = mock(SkillExecutionResult.class);
        when(mockExecutionResult.isSuccess()).thenReturn(true);
        when(mockExecutionResult.getOutput()).thenReturn(Map.of("result", "执行成功"));
    }

    /**
     * 搜索技能 - 正常返回200
     */
    @Test
    @DisplayName("搜索技能 - 正常搜索返回200")
    void searchSkills_shouldReturnOk() {
        when(skillManager.searchSkills(anyString(), any(ClawHubClient.SkillSearchOptions.class)))
                .thenReturn(Mono.just(mockSearchResult));

        webTestClient.get()
                .uri("/api/skills/search?query=测试")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 列出技能 - 正常返回200
     */
    @Test
    @DisplayName("列出技能 - 正常列表返回200")
    void listSkills_shouldReturnOk() {
        when(skillManager.listSkills(any(ClawHubClient.SkillListOptions.class)))
                .thenReturn(Mono.just(mockSearchResult));

        webTestClient.get()
                .uri("/api/skills")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取本地已安装技能 - 正常返回200
     */
    @Test
    @DisplayName("获取本地已安装技能 - 正常返回200")
    void getLocalSkills_shouldReturnOk() {
        when(skillManager.getLocalInstalledSkills()).thenReturn(Mono.just(List.of(mockInstalledSkill)));

        webTestClient.get()
                .uri("/api/skills/local")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取技能详情 - 正常流程返回200
     */
    @Test
    @DisplayName("获取技能详情 - 存在的技能返回200")
    void getSkill_shouldReturnOk() {
        when(skillManager.getSkillInfo("skill-001")).thenReturn(Mono.just(mockSkillInfo));

        webTestClient.get()
                .uri("/api/skills/skill-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取技能详情 - 不存在的技能返回错误
     */
    @Test
    @DisplayName("获取技能详情 - 不存在的技能返回错误")
    void getSkill_notFound_shouldReturnError() {
        when(skillManager.getSkillInfo("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/skills/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 安装技能 - 正常返回200
     */
    @Test
    @DisplayName("安装技能 - 正常安装返回200")
    void installSkill_shouldReturnOk() {
        when(skillManager.installSkill("skill-001", "1.0.0", "user-001"))
                .thenReturn(Mono.just(mockInstalledSkill));

        Map<String, String> request = Map.of(
                "skillId", "skill-001",
                "version", "1.0.0",
                "userId", "user-001"
        );

        webTestClient.post()
                .uri("/api/skills/install")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 卸载技能 - 正常返回200
     */
    @Test
    @DisplayName("卸载技能 - 正常卸载返回200")
    void uninstallSkill_shouldReturnOk() {
        when(skillManager.uninstallSkill("skill-001")).thenReturn(Mono.empty());

        webTestClient.delete()
                .uri("/api/skills/skill-001/uninstall")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 启用技能 - 正常返回200
     */
    @Test
    @DisplayName("启用技能 - 正常启用返回200")
    void enableSkill_shouldReturnOk() {
        when(skillManager.enableSkill("skill-001")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/skills/skill-001/enable")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 禁用技能 - 正常返回200
     */
    @Test
    @DisplayName("禁用技能 - 正常禁用返回200")
    void disableSkill_shouldReturnOk() {
        when(skillManager.disableSkill("skill-001")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/skills/skill-001/disable")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新技能 - 正常返回200
     */
    @Test
    @DisplayName("更新技能 - 正常更新返回200")
    void updateSkill_shouldReturnOk() {
        when(skillManager.updateSkill("skill-001", "user-001"))
                .thenReturn(Mono.just(mockInstalledSkill));

        Map<String, String> request = Map.of("userId", "user-001");

        webTestClient.post()
                .uri("/api/skills/skill-001/update")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取技能统计 - 正常返回200
     */
    @Test
    @DisplayName("获取技能统计 - 正常返回200")
    void getSkillStats_shouldReturnOk() {
        when(skillManager.getSkillStats()).thenReturn(Mono.just(mockSkillStats));

        webTestClient.get()
                .uri("/api/skills/stats")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取已安装技能列表 - 正常返回200
     */
    @Test
    @DisplayName("获取已安装技能列表 - 正常返回200")
    void getInstalledSkills_shouldReturnOk() {
        when(skillManager.getInstalledSkills()).thenReturn(Mono.just(List.of(mockInstalledSkill)));

        webTestClient.get()
                .uri("/api/skills/installed")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 推荐技能 - 正常返回200
     */
    @Test
    @DisplayName("推荐技能 - 正常推荐返回200")
    void recommendSkills_shouldReturnOk() {
        when(skillManager.recommendSkills(anyString(), anyList()))
                .thenReturn(Mono.just(List.of(mockSkillInfo)));

        webTestClient.get()
                .uri("/api/skills/recommend?context=数据分析")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 执行技能 - 正常返回200
     */
    @Test
    @DisplayName("执行技能 - 正常执行返回200")
    void executeSkill_shouldReturnOk() {
        when(skillManager.executeSkill(eq("测试技能"), any()))
                .thenReturn(Mono.just(mockExecutionResult));

        Map<String, Object> request = Map.of(
                "skillName", "测试技能",
                "arguments", Map.of("key", "value")
        );

        webTestClient.post()
                .uri("/api/skills/execute")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取技能文档内容 - 正常返回200
     */
    @Test
    @DisplayName("获取技能文档内容 - 存在的技能返回200")
    void getSkillContent_shouldReturnOk() {
        when(skillManager.getSkillContent("测试技能")).thenReturn(Mono.just("# 测试技能文档内容"));

        webTestClient.get()
                .uri("/api/skills/content?name=测试技能")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取技能文档内容 - 不存在的技能返回错误
     */
    @Test
    @DisplayName("获取技能文档内容 - 不存在的技能返回错误")
    void getSkillContent_notFound_shouldReturnError() {
        when(skillManager.getSkillContent("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/skills/content?name=non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }
}