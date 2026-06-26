package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.api.template.AgentTemplateController;
import com.weiransoft.woagent.business.template.AgentTemplateService;
import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 智能体模板控制器 API 接口测试
 * 验证模板相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 模板列表查询
 * - 模板详情查询
 * - 按类型/分类查询模板
 * - 内置模板
 * - 分类列表
 * - 模板搜索
 * - 热门/高分模板
 * - 按角色查询模板
 * - 模板 CRUD 操作
 * - 模板统计
 * - 批量导入
 * - 使用次数和评分更新
 * 
 * @author woagent
 */
@WebFluxTest(AgentTemplateController.class)
@DisplayName("智能体模板 Controller API 测试")
class AgentTemplateControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private AgentTemplateService templateService;

    private AgentTemplateEntity mockTemplate;

    /**
     * 初始化 Mock 设置
     * 配置 AgentTemplateService 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 创建 Mock 模板实体
        mockTemplate = mock(AgentTemplateEntity.class);
        when(mockTemplate.getId()).thenReturn("template-001");
        when(mockTemplate.getName()).thenReturn("测试模板");
        when(mockTemplate.getDescription()).thenReturn("测试模板描述");
        when(mockTemplate.getType()).thenReturn("agent");
        when(mockTemplate.getCategory()).thenReturn("general");
        when(mockTemplate.getRole()).thenReturn("assistant");
        when(mockTemplate.getIsBuiltin()).thenReturn(true);
        when(mockTemplate.getStatus()).thenReturn(true);
    }

    /**
     * 获取所有已启用模板 - 正常返回200
     */
    @Test
    @DisplayName("获取所有已启用模板 - 正常返回200")
    void getAllTemplates_shouldReturnOk() {
        when(templateService.getAllEnabledTemplates()).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 根据ID获取模板 - 正常流程返回200
     */
    @Test
    @DisplayName("根据ID获取模板 - 存在的模板返回200")
    void getTemplateById_shouldReturnOk() {
        when(templateService.getTemplateById("template-001")).thenReturn(Mono.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/template-001")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 根据ID获取模板 - 不存在的模板返回404
     */
    @Test
    @DisplayName("根据ID获取模板 - 不存在的模板返回404")
    void getTemplateById_notFound_shouldReturn404() {
        when(templateService.getTemplateById("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/v1/templates/non-existent")
                .exchange()
                .expectStatus().isNotFound();
    }

    /**
     * 根据类型获取模板 - 正常返回200
     */
    @Test
    @DisplayName("根据类型获取模板 - 正常返回200")
    void getTemplatesByType_shouldReturnOk() {
        when(templateService.getTemplatesByType("agent")).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/type/agent")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 根据分类获取模板 - 正常返回200
     */
    @Test
    @DisplayName("根据分类获取模板 - 正常返回200")
    void getTemplatesByCategory_shouldReturnOk() {
        when(templateService.getTemplatesByCategory("general")).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/category/general")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 获取内置模板 - 正常返回200
     */
    @Test
    @DisplayName("获取内置模板 - 正常返回200")
    void getBuiltinTemplates_shouldReturnOk() {
        when(templateService.getBuiltinTemplates()).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/builtin")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 获取所有分类 - 正常返回200
     */
    @Test
    @DisplayName("获取所有分类 - 正常返回200")
    void getAllCategories_shouldReturnOk() {
        when(templateService.getAllCategories()).thenReturn(Flux.just("general", "finance", "medical"));

        webTestClient.get()
                .uri("/api/v1/templates/categories")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 搜索模板 - 正常返回200
     */
    @Test
    @DisplayName("搜索模板 - 正常返回200")
    void searchTemplates_shouldReturnOk() {
        when(templateService.searchTemplates("测试")).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/search?keyword=测试")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 获取热门模板 - 正常返回200
     */
    @Test
    @DisplayName("获取热门模板 - 正常返回200")
    void getPopularTemplates_shouldReturnOk() {
        when(templateService.getPopularTemplates(anyInt())).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/popular?limit=5")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 获取高分模板 - 正常返回200
     */
    @Test
    @DisplayName("获取高分模板 - 正常返回200")
    void getTopRatedTemplates_shouldReturnOk() {
        when(templateService.getTopRatedTemplates(anyInt())).thenReturn(Flux.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/top-rated?limit=5")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 根据角色获取模板 - 正常流程返回200
     */
    @Test
    @DisplayName("根据角色获取模板 - 存在的角色返回200")
    void getTemplateByRole_shouldReturnOk() {
        when(templateService.getTemplateByRole("assistant")).thenReturn(Mono.just(mockTemplate));

        webTestClient.get()
                .uri("/api/v1/templates/role/assistant")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 根据角色获取模板 - 不存在的角色返回404
     */
    @Test
    @DisplayName("根据角色获取模板 - 不存在的角色返回404")
    void getTemplateByRole_notFound_shouldReturn404() {
        when(templateService.getTemplateByRole("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/v1/templates/role/non-existent")
                .exchange()
                .expectStatus().isNotFound();
    }

    /**
     * 创建自定义模板 - 正常返回200
     */
    @Test
    @DisplayName("创建自定义模板 - 正常创建返回200")
    void createTemplate_shouldReturnOk() {
        when(templateService.createTemplate(any(AgentTemplateEntity.class)))
                .thenReturn(Mono.just(mockTemplate));

        webTestClient.post()
                .uri("/api/v1/templates")
                .bodyValue(mockTemplate)
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 更新模板 - 正常返回200
     */
    @Test
    @DisplayName("更新模板 - 正常更新返回200")
    void updateTemplate_shouldReturnOk() {
        when(templateService.updateTemplate(eq("template-001"), any(AgentTemplateEntity.class)))
                .thenReturn(Mono.just(mockTemplate));

        webTestClient.put()
                .uri("/api/v1/templates/template-001")
                .bodyValue(mockTemplate)
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 删除模板 - 正常返回200
     */
    @Test
    @DisplayName("删除模板 - 正常删除返回200")
    void deleteTemplate_shouldReturnOk() {
        when(templateService.deleteTemplate("template-001")).thenReturn(Mono.empty());

        webTestClient.delete()
                .uri("/api/v1/templates/template-001")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 获取模板统计 - 正常返回200
     */
    @Test
    @DisplayName("获取模板统计 - 正常返回200")
    void getTemplateStats_shouldReturnOk() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", 100);
        stats.put("builtin", 50);
        stats.put("custom", 50);
        when(templateService.getTemplateStats()).thenReturn(stats);

        webTestClient.get()
                .uri("/api/v1/templates/stats")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 批量导入模板 - 正常返回200
     */
    @Test
    @DisplayName("批量导入模板 - 正常导入返回200")
    void batchImportTemplates_shouldReturnOk() {
        when(templateService.batchImportTemplates(anyList())).thenReturn(Mono.just(3));

        webTestClient.post()
                .uri("/api/v1/templates/batch-import")
                .bodyValue(List.of(mockTemplate, mockTemplate, mockTemplate))
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 增加模板使用次数 - 正常返回200
     */
    @Test
    @DisplayName("增加模板使用次数 - 正常返回200")
    void incrementUsageCount_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/v1/templates/template-001/use")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 更新模板评分 - 正常返回200
     */
    @Test
    @DisplayName("更新模板评分 - 正常返回200")
    void updateRating_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/v1/templates/template-001/rating?rating=4.5")
                .exchange()
                .expectStatus().isOk();
    }
}