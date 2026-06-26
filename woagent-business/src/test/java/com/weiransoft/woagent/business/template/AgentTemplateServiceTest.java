package com.weiransoft.woagent.business.template;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import com.weiransoft.woagent.core.repository.AgentTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 智能体模板服务测试
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@ExtendWith(MockitoExtension.class)
class AgentTemplateServiceTest {

    @Mock
    private AgentTemplateRepository templateRepository;

    private ObjectMapper objectMapper;

    private AgentTemplateService templateService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        templateService = new AgentTemplateService(templateRepository, objectMapper);
    }

    @Test
    void testGetAllEnabledTemplates() {
        AgentTemplateEntity template1 = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");
        AgentTemplateEntity template2 = createTemplate("2", "backend-developer", "后端开发工程师", "engineering");

        when(templateRepository.findByStatus(true)).thenReturn(Arrays.asList(template1, template2));

        Flux<AgentTemplateEntity> result = templateService.getAllEnabledTemplates();

        StepVerifier.create(result)
                .expectNextCount(2)
                .verifyComplete();

        verify(templateRepository, times(1)).findByStatus(true);
    }

    @Test
    void testGetTemplatesByType() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");

        when(templateRepository.findByTypeAndStatus("engineering", true))
                .thenReturn(Arrays.asList(template));

        Flux<AgentTemplateEntity> result = templateService.getTemplatesByType("engineering");

        StepVerifier.create(result)
                .expectNextMatches(t -> t.getType().equals("engineering"))
                .verifyComplete();
    }

    @Test
    void testGetTemplatesByCategory() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");

        when(templateRepository.findByCategoryAndStatus("engineering", true))
                .thenReturn(Arrays.asList(template));

        Flux<AgentTemplateEntity> result = templateService.getTemplatesByCategory("engineering");

        StepVerifier.create(result)
                .expectNextMatches(t -> t.getCategory().equals("engineering"))
                .verifyComplete();
    }

    @Test
    void testGetBuiltinTemplates() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");
        template.setIsBuiltin(true);

        when(templateRepository.findByIsBuiltinAndStatus(true, true))
                .thenReturn(Arrays.asList(template));

        Flux<AgentTemplateEntity> result = templateService.getBuiltinTemplates();

        StepVerifier.create(result)
                .expectNextMatches(t -> t.getIsBuiltin())
                .verifyComplete();
    }

    @Test
    void testSearchTemplates() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");

        when(templateRepository.searchByKeyword("前端"))
                .thenReturn(Arrays.asList(template));

        Flux<AgentTemplateEntity> result = templateService.searchTemplates("前端");

        StepVerifier.create(result)
                .expectNextMatches(t -> t.getName().contains("前端"))
                .verifyComplete();
    }

    @Test
    void testGetPopularTemplates() {
        AgentTemplateEntity template1 = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");
        template1.setUsageCount(100);

        AgentTemplateEntity template2 = createTemplate("2", "backend-developer", "后端开发工程师", "engineering");
        template2.setUsageCount(50);

        when(templateRepository.findTopByUsageCount(10))
                .thenReturn(Arrays.asList(template1, template2));

        Flux<AgentTemplateEntity> result = templateService.getPopularTemplates(10);

        StepVerifier.create(result)
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    void testCreateTemplate() {
        AgentTemplateEntity template = createTemplate(null, "custom-role", "自定义角色", "custom");
        template.setIsBuiltin(false);

        when(templateRepository.save(any(AgentTemplateEntity.class)))
                .thenAnswer(invocation -> {
                    AgentTemplateEntity saved = invocation.getArgument(0);
                    saved.setId("generated-id");
                    return saved;
                });

        templateService.createTemplate(template)
                .as(StepVerifier::create)
                .expectNextMatches(t -> t.getId() != null)
                .verifyComplete();

        verify(templateRepository, times(1)).save(any(AgentTemplateEntity.class));
    }

    @Test
    void testDeleteBuiltinTemplate_ShouldThrowException() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");
        template.setIsBuiltin(true);

        when(templateRepository.findById("1")).thenReturn(java.util.Optional.of(template));

        templateService.deleteTemplate("1")
                .as(StepVerifier::create)
                .expectErrorMessage("内置模板不可删除")
                .verify();
    }

    @Test
    void testIncrementUsageCount() {
        AgentTemplateEntity template = createTemplate("1", "frontend-developer", "前端开发工程师", "engineering");
        template.setUsageCount(10);

        when(templateRepository.findById("1")).thenReturn(java.util.Optional.of(template));
        when(templateRepository.save(any(AgentTemplateEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        templateService.incrementUsageCount("1");

        verify(templateRepository, times(1)).save(argThat(t -> t.getUsageCount() == 11));
    }

    @Test
    void testParseJsonArray() {
        String jsonArray = "[\"能力1\", \"能力2\", \"能力3\"]";

        List<String> result = templateService.parseJsonArray(jsonArray);

        assertEquals(3, result.size());
        assertEquals("能力1", result.get(0));
        assertEquals("能力2", result.get(1));
        assertEquals("能力3", result.get(2));
    }

    @Test
    void testParseJsonArray_Empty() {
        List<String> result = templateService.parseJsonArray("");
        assertTrue(result.isEmpty());

        result = templateService.parseJsonArray(null);
        assertTrue(result.isEmpty());
    }

    @Test
    void testToJsonArray() {
        List<String> list = Arrays.asList("能力1", "能力2", "能力3");

        String result = templateService.toJsonArray(list);

        assertTrue(result.contains("能力1"));
        assertTrue(result.contains("能力2"));
        assertTrue(result.contains("能力3"));
    }

    @Test
    void testGetTemplateStats() {
        when(templateRepository.findAll()).thenReturn(Arrays.asList(
                createTemplate("1", "frontend-developer", "前端开发工程师", "engineering"),
                createTemplate("2", "backend-developer", "后端开发工程师", "engineering"),
                createTemplate("3", "growth-hacker", "增长黑客", "marketing")
        ));

        when(templateRepository.findByStatus(true)).thenReturn(Arrays.asList(
                createTemplate("1", "frontend-developer", "前端开发工程师", "engineering"),
                createTemplate("2", "backend-developer", "后端开发工程师", "engineering")
        ));

        Map<String, Object> stats = templateService.getTemplateStats();

        assertEquals(3L, stats.get("total"));
        assertEquals(2L, stats.get("enabled"));
        assertNotNull(stats.get("categoryCount"));
    }

    private AgentTemplateEntity createTemplate(String id, String type, String role, String category) {
        AgentTemplateEntity template = new AgentTemplateEntity();
        if (id != null) {
            template.setId(id);
        }
        template.setType(type);
        template.setRole(role);
        template.setCategory(category);
        template.setName(role);
        template.setDescription("测试模板描述");
        template.setStatus(true);
        template.setIsBuiltin(false);
        template.setUsageCount(0);
        return template;
    }
}
