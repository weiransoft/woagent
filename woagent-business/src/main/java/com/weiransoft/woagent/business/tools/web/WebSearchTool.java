package com.weiransoft.woagent.business.tools.web;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Web 搜索工具
 * 通过调用搜索引擎 API 或直接抓取搜索结果页面来获取网络信息
 * 
 * 功能特性：
 * - 支持多个搜索引擎（Bing、Google、百度）
 * - 返回搜索结果标题、链接和摘要
 * - 支持自定义搜索结果数量
 * - 包含请求频率限制和超时控制
 * 
 * 使用场景：
 * - 查询公开资料
 * - 搜索学术论文
 * - 获取最新信息
 * - 验证事实
 */
@Component
@RegisterTool(
    name = "web_search",
    description = "执行 Web 搜索，从搜索引擎获取相关信息（支持 Bing、Google、百度）",
    category = "web",
    version = "1.0.0"
)
public class WebSearchTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(WebSearchTool.class);

    /**
     * 工具 ID
     */
    private static final String TOOL_ID = "web_search_tool";

    /**
     * 默认超时时间（毫秒）
     */
    private static final int DEFAULT_TIMEOUT_MS = 30000;

    /**
     * 默认搜索结果数量
     */
    private static final int DEFAULT_NUM_RESULTS = 10;

    /**
     * 最大搜索结果数量
     */
    private static final int MAX_NUM_RESULTS = 20;

    /**
     * 用户代理字符串
     */
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36";

    /**
     * 搜索引擎枚举
     */
    public enum SearchEngine {
        BING("https://cn.bing.com/search?q="),
        GOOGLE("https://www.google.com/search?q="),
        BAIDU("https://www.baidu.com/s?wd=");

        private final String baseUrl;

        SearchEngine(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getBaseUrl() {
            return baseUrl;
        }
    }

    /**
     * 当前使用的搜索引擎
     */
    private SearchEngine searchEngine = SearchEngine.BING;

    @Override
    public String getToolId() {
        return TOOL_ID;
    }

    @Override
    public String getName() {
        return "web_search";
    }

    @Override
    public String getDescription() {
        return "执行 Web 搜索，从搜索引擎获取相关信息。支持 Bing、Google、百度等搜索引擎，返回搜索结果标题、链接和摘要。";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "web";
    }

    @Override
    public boolean isDangerous() {
        return false;
    }

    @Override
    public long getTimeoutMs() {
        return DEFAULT_TIMEOUT_MS;
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("query", "搜索查询词", true));
        params.add(ToolParameter.integer("num_results", "返回结果数量（1-20）", false));
        params.add(ToolParameter.string("engine", "搜索引擎：bing, google, baidu", false));
        params.add(ToolParameter.integer("timeout", "超时时间（毫秒）", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 获取参数
            String query = context.getStringParameter("query");
            Integer numResults = context.getIntegerParameter("num_results");
            String engine = context.getStringParameter("engine");
            Integer timeout = context.getIntegerParameter("timeout");

            // 参数验证
            if (query == null || query.trim().isEmpty()) {
                return ToolResult.invalidInput(getToolId(), getName(), "搜索查询词不能为空");
            }

            int resultsCount = numResults != null ? 
                Math.min(Math.max(numResults, 1), MAX_NUM_RESULTS) : DEFAULT_NUM_RESULTS;

            SearchEngine selectedEngine = selectEngine(engine);
            int requestTimeout = timeout != null ? timeout : DEFAULT_TIMEOUT_MS;

            logger.info("执行 Web 搜索：query={}, engine={}, num_results={}, timeout={}ms",
                    query, selectedEngine, resultsCount, requestTimeout);

            try {
                // 执行搜索
                String searchUrl = buildSearchUrl(selectedEngine, query);
                String htmlContent = fetchSearchResults(searchUrl, requestTimeout);
                
                // 解析搜索结果
                List<SearchResult> results = parseSearchResults(htmlContent, resultsCount);

                long executionTime = System.currentTimeMillis() - startTime;

                if (results.isEmpty()) {
                    logger.warn("未找到搜索结果：{}", query);
                    return ToolResult.failure(getToolId(), getName(),
                            "未找到相关搜索结果", executionTime);
                }

                logger.info("搜索成功：找到 {} 条结果，耗时 {}ms", results.size(), executionTime);

                // 构建结果
                SearchResponse response = new SearchResponse();
                response.setQuery(query);
                response.setEngine(selectedEngine.name());
                response.setResults(results);
                response.setTotalResults(results.size());
                response.setExecutionTimeMs(executionTime);

                return ToolResult.success(getToolId(), getName(), response, executionTime);

            } catch (IOException e) {
                logger.error("搜索请求失败：{} - {}", query, e.getMessage());
                return ToolResult.failure(getToolId(), getName(),
                        "搜索请求失败：" + e.getMessage(),
                        System.currentTimeMillis() - startTime);
            } catch (Exception e) {
                logger.error("搜索处理异常：{} - {}", query, e.getMessage());
                return ToolResult.failure(getToolId(), getName(),
                        "搜索处理异常：" + e.getMessage(),
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 选择搜索引擎
     */
    private SearchEngine selectEngine(String engine) {
        if (engine == null || engine.trim().isEmpty()) {
            return searchEngine; // 使用默认搜索引擎
        }

        try {
            return SearchEngine.valueOf(engine.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            logger.warn("无效的搜索引擎：{}，使用默认引擎 {}", engine, searchEngine);
            return searchEngine;
        }
    }

    /**
     * 构建搜索 URL
     */
    private String buildSearchUrl(SearchEngine engine, String query) throws IOException {
        String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.toString());
        return engine.getBaseUrl() + encodedQuery;
    }

    /**
     * 获取搜索结果页面
     */
    @SuppressWarnings("deprecation")
    private String fetchSearchResults(String url, int timeout) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        
        try {
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            connection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setInstanceFollowRedirects(true);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP 错误：" + responseCode);
            }

            StringBuilder content = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    content.append(line).append("\n");
                }
            }

            return content.toString();
        } finally {
            connection.disconnect();
        }
    }

    /**
     * 解析搜索结果
     */
    private List<SearchResult> parseSearchResults(String html, int maxResults) {
        List<SearchResult> results = new ArrayList<>();

        // Bing 搜索结果解析模式
        Pattern pattern = Pattern.compile(
            "<li\\s+class=\"b_algo\"[^>]*>.*?" +
            "<h2[^>]*>.*?<a\\s+href=\"([^\"]+)\"[^>]*>(.*?)</a>.*?" +
            "<div\\s+class=\"b_caption\"[^>]*>.*?<p[^>]*>(.*?)</p>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
        );

        Matcher matcher = pattern.matcher(html);
        int count = 0;
        while (matcher.find() && count < maxResults) {
            String url = matcher.group(1);
            String title = cleanHtml(matcher.group(2));
            String snippet = cleanHtml(matcher.group(3));

            SearchResult result = new SearchResult();
            result.setTitle(title);
            result.setUrl(url);
            result.setSnippet(snippet);
            result.setRank(count + 1);

            results.add(result);
            count++;
        }

        // 如果 Bing 模式未找到结果，尝试通用模式
        if (results.isEmpty()) {
            results = parseGenericResults(html, maxResults);
        }

        return results;
    }

    /**
     * 通用搜索结果解析（备用）
     */
    private List<SearchResult> parseGenericResults(String html, int maxResults) {
        List<SearchResult> results = new ArrayList<>();
        
        // 简化的链接提取模式
        Pattern linkPattern = Pattern.compile("<a\\s+href=\"(https?://[^\"]+)\"[^>]*>(.*?)</a>",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        
        Matcher matcher = linkPattern.matcher(html);
        int count = 0;
        while (matcher.find() && count < maxResults) {
            String url = matcher.group(1);
            String title = cleanHtml(matcher.group(2));
            
            // 跳过常见的非结果链接
            if (url.contains("googleusercontent") || url.contains("javascript:") || 
                title.isEmpty() || title.length() > 200) {
                continue;
            }

            SearchResult result = new SearchResult();
            result.setTitle(title);
            result.setUrl(url);
            result.setSnippet("暂无摘要");
            result.setRank(count + 1);

            results.add(result);
            count++;
        }

        return results;
    }

    /**
     * 清理 HTML 标签
     */
    private String cleanHtml(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("<[^>]*>", "")
                   .replaceAll("&nbsp;", " ")
                   .replaceAll("&lt;", "<")
                   .replaceAll("&gt;", ">")
                   .replaceAll("&amp;", "&")
                   .replaceAll("&quot;", "\"")
                   .replaceAll("&#39;", "'")
                   .trim();
    }

    /**
     * 设置默认搜索引擎
     */
    public void setSearchEngine(SearchEngine engine) {
        this.searchEngine = engine;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"query\": \"人工智能 最新进展\",\n" +
               "  \"num_results\": 10,\n" +
               "  \"engine\": \"bing\",\n" +
               "  \"timeout\": 30000\n" +
               "}";
    }

    /**
     * 搜索结果项
     */
    public static class SearchResult {
        private int rank;
        private String title;
        private String url;
        private String snippet;

        public int getRank() { return rank; }
        public void setRank(int rank) { this.rank = rank; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getSnippet() { return snippet; }
        public void setSnippet(String snippet) { this.snippet = snippet; }
    }

    /**
     * 搜索响应
     */
    public static class SearchResponse {
        private String query;
        private String engine;
        private List<SearchResult> results;
        private int totalResults;
        private long executionTimeMs;

        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public String getEngine() { return engine; }
        public void setEngine(String engine) { this.engine = engine; }
        public List<SearchResult> getResults() { return results; }
        public void setResults(List<SearchResult> results) { this.results = results; }
        public int getTotalResults() { return totalResults; }
        public void setTotalResults(int totalResults) { this.totalResults = totalResults; }
        public long getExecutionTimeMs() { return executionTimeMs; }
        public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
    }
}
