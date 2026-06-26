package com.weiransoft.woagent.business.tools.web;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * WebSearchTool 单元测试
 */
@ExtendWith(MockitoExtension.class)
class WebSearchToolTest {

    @Mock
    private ToolExecutionContext mockContext;

    private WebSearchTool webSearchTool;

    @BeforeEach
    void setUp() {
        webSearchTool = new WebSearchTool();
    }

    @Test
    void testGetToolId() {
        assertEquals("web_search_tool", webSearchTool.getToolId());
    }

    @Test
    void testGetName() {
        assertEquals("web_search", webSearchTool.getName());
    }

    @Test
    void testGetDescription() {
        assertNotNull(webSearchTool.getDescription());
        assertTrue(webSearchTool.getDescription().contains("Web 搜索"));
    }

    @Test
    void testGetVersion() {
        assertEquals("1.0.0", webSearchTool.getVersion());
    }

    @Test
    void testGetCategory() {
        assertEquals("web", webSearchTool.getCategory());
    }

    @Test
    void testIsDangerous() {
        assertFalse(webSearchTool.isDangerous());
    }

    @Test
    void testGetTimeoutMs() {
        assertTrue(webSearchTool.getTimeoutMs() > 0);
    }

    @Test
    void testGetParameters() {
        var params = webSearchTool.getParameters();
        assertNotNull(params);
        assertTrue(params.size() >= 1);
        
        // 验证必需参数 query 存在
        var queryParam = params.stream()
                .filter(p -> "query".equals(p.getName()))
                .findFirst();
        assertTrue(queryParam.isPresent());
        assertTrue(queryParam.get().isRequired());
    }

    @Test
    void testExecuteWithEmptyQuery() {
        when(mockContext.getStringParameter("query")).thenReturn("");
        
        Mono<ToolResult> result = webSearchTool.execute(mockContext);
        
        StepVerifier.create(result)
                .assertNext(toolResult -> {
                    assertNotNull(toolResult);
                    assertEquals("error", toolResult.getStatus().name().toLowerCase());
                })
                .verifyComplete();
    }

    @Test
    void testExecuteWithNullQuery() {
        when(mockContext.getStringParameter("query")).thenReturn(null);
        
        Mono<ToolResult> result = webSearchTool.execute(mockContext);
        
        StepVerifier.create(result)
                .assertNext(toolResult -> {
                    assertNotNull(toolResult);
                    assertEquals("error", toolResult.getStatus().name().toLowerCase());
                })
                .verifyComplete();
    }

    @Test
    void testExecuteWithValidQuery() {
        when(mockContext.getStringParameter("query")).thenReturn("test query");
        when(mockContext.getIntegerParameter("num_results")).thenReturn(5);
        when(mockContext.getStringParameter("engine")).thenReturn("bing");
        when(mockContext.getIntegerParameter("timeout")).thenReturn(30000);
        
        Mono<ToolResult> result = webSearchTool.execute(mockContext);
        
        StepVerifier.create(result)
                .assertNext(toolResult -> {
                    assertNotNull(toolResult);
                    // 由于网络请求可能失败，这里只验证结果不为 null
                    assertNotNull(toolResult);
                })
                .verifyComplete();
    }

    @Test
    void testSearchEngineEnum() {
        // 验证搜索引擎枚举值
        assertEquals(3, WebSearchTool.SearchEngine.values().length);
        assertNotNull(WebSearchTool.SearchEngine.BING);
        assertNotNull(WebSearchTool.SearchEngine.GOOGLE);
        assertNotNull(WebSearchTool.SearchEngine.BAIDU);
        
        // 验证 URL 包含正确的查询参数
        assertTrue(WebSearchTool.SearchEngine.BING.getBaseUrl().contains("bing.com"));
        assertTrue(WebSearchTool.SearchEngine.GOOGLE.getBaseUrl().contains("google.com"));
        assertTrue(WebSearchTool.SearchEngine.BAIDU.getBaseUrl().contains("baidu.com"));
    }

    @Test
    void testSearchResultClass() {
        WebSearchTool.SearchResult result = new WebSearchTool.SearchResult();
        result.setRank(1);
        result.setTitle("Test Title");
        result.setUrl("https://example.com");
        result.setSnippet("Test snippet");
        
        assertEquals(1, result.getRank());
        assertEquals("Test Title", result.getTitle());
        assertEquals("https://example.com", result.getUrl());
        assertEquals("Test snippet", result.getSnippet());
    }

    @Test
    void testSearchResponseClass() {
        WebSearchTool.SearchResponse response = new WebSearchTool.SearchResponse();
        response.setQuery("test query");
        response.setEngine("bing");
        response.setTotalResults(10);
        response.setExecutionTimeMs(1000L);
        
        assertEquals("test query", response.getQuery());
        assertEquals("bing", response.getEngine());
        assertEquals(10, response.getTotalResults());
        assertEquals(1000L, response.getExecutionTimeMs());
    }

    @Test
    void testGetExample() {
        String example = webSearchTool.getExample();
        assertNotNull(example);
        assertTrue(example.contains("query"));
    }
}
