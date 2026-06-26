package com.weiransoft.woagent.business.skill;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ClawHub 客户端
 * 用于与 ClawHub 平台交互，实现技能的搜索、列表、详情获取和推荐等功能
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class ClawHubClient {

    private static final Logger logger = LoggerFactory.getLogger(ClawHubClient.class);

    /**
     * 默认 ClawHub API 基础 URL
     */
    private static final String DEFAULT_API_BASE = "https://api.clawhub.io/v1";

    /**
     * 默认超时时间
     */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /**
     * HTTP 客户端
     */
    private final HttpClient httpClient;

    /**
     * API 基础 URL
     */
    private final String apiBase;

    /**
     * JSON 解析器
     */
    private final ObjectMapper objectMapper;

    /**
     * 缓存的技能信息
     */
    private final Map<String, CachedSkillInfo> skillCache;

    /**
     * 缓存大小限制
     */
    private int maxCacheSize = 100;

    /**
     * 缓存过期时间
     */
    private Duration cacheExpiry = Duration.ofMinutes(30);

    /**
     * 构造方法
     */
    public ClawHubClient() {
        this(DEFAULT_API_BASE);
    }

    /**
     * 构造方法
     *
     * @param apiBase API 基础 URL
     */
    public ClawHubClient(String apiBase) {
        this.apiBase = apiBase;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(DEFAULT_TIMEOUT)
                .build();
        this.objectMapper = new ObjectMapper();
        this.skillCache = new ConcurrentHashMap<>();
    }

    /**
     * 搜索技能
     *
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 搜索结果 Mono
     */
    public Mono<SkillSearchResult> searchSkills(String query, SkillSearchOptions options) {
        return Mono.fromCallable(() -> {
            logger.debug("搜索技能: {}", query);

            // 构建请求 URL
            StringBuilder urlBuilder = new StringBuilder(apiBase + "/skills/search");
            urlBuilder.append("?q=").append(query);

            if (options != null) {
                if (options.getCategory() != null) {
                    urlBuilder.append("&category=").append(options.getCategory());
                }
                if (options.getTags() != null && !options.getTags().isEmpty()) {
                    for (String tag : options.getTags()) {
                        urlBuilder.append("&tags=").append(tag);
                    }
                }
                if (options.getLimit() > 0) {
                    urlBuilder.append("&limit=").append(options.getLimit());
                }
                if (options.getOffset() > 0) {
                    urlBuilder.append("&offset=").append(options.getOffset());
                }
            }

            // 发送请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                logger.error("搜索技能失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                throw new RuntimeException("搜索技能失败: " + response.statusCode());
            }

            // 解析响应
            try {
                return objectMapper.readValue(response.body(), SkillSearchResult.class);
            } catch (Exception e) {
                logger.error("解析搜索结果失败: {}", e.getMessage());
                // 如果解析失败，返回空结果
                SkillSearchResult result = new SkillSearchResult();
                result.setTotal(0);
                result.setSkills(Collections.emptyList());
                return result;
            }
        }).onErrorResume(e -> {
            logger.error("搜索技能失败: {}", e.getMessage());
            // 错误时返回空结果
            SkillSearchResult result = new SkillSearchResult();
            result.setTotal(0);
            result.setSkills(Collections.emptyList());
            return Mono.just(result);
        });
    }

    /**
     * 列出技能
     *
     * @param options 列表选项
     * @return 搜索结果 Mono
     */
    public Mono<SkillSearchResult> listSkills(SkillListOptions options) {
        return Mono.fromCallable(() -> {
            logger.debug("列出技能");

            // 构建请求 URL
            StringBuilder urlBuilder = new StringBuilder(apiBase + "/skills");

            if (options != null) {
                if (options.getCategory() != null) {
                    urlBuilder.append("?category=").append(options.getCategory());
                }
                if (options.getSortBy() != null) {
                    urlBuilder.append(options.getCategory() != null ? "&" : "?")
                            .append("sort_by=").append(options.getSortBy());
                }
                if (options.getLimit() > 0) {
                    urlBuilder.append("&limit=").append(options.getLimit());
                }
                if (options.getOffset() > 0) {
                    urlBuilder.append("&offset=").append(options.getOffset());
                }
            }

            // 发送请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                logger.error("列出技能失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                throw new RuntimeException("列出技能失败: " + response.statusCode());
            }

            // 解析响应
            try {
                return objectMapper.readValue(response.body(), SkillSearchResult.class);
            } catch (Exception e) {
                logger.error("解析列表结果失败: {}", e.getMessage());
                // 如果解析失败，返回空结果
                SkillSearchResult result = new SkillSearchResult();
                result.setTotal(0);
                result.setSkills(Collections.emptyList());
                return result;
            }
        }).onErrorResume(e -> {
            logger.error("列出技能失败: {}", e.getMessage());
            // 错误时返回空结果
            SkillSearchResult result = new SkillSearchResult();
            result.setTotal(0);
            result.setSkills(Collections.emptyList());
            return Mono.just(result);
        });
    }

    /**
     * 获取技能详情
     *
     * @param skillId 技能 ID
     * @return 技能信息 Mono
     */
    public Mono<SkillInfo> getSkill(String skillId) {
        return Mono.fromCallable(() -> {
            logger.debug("获取技能详情: {}", skillId);

            // 检查缓存
            CachedSkillInfo cached = skillCache.get(skillId);
            if (cached != null && !cached.isExpired()) {
                logger.debug("从缓存获取技能: {}", skillId);
                return cached.getSkillInfo();
            }

            // 构建请求 URL
            String url = apiBase + "/skills/" + skillId;

            // 发送请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                logger.error("获取技能详情失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                throw new RuntimeException("获取技能详情失败: " + response.statusCode());
            }

            // 解析响应
            try {
                SkillInfo skillInfo = objectMapper.readValue(response.body(), SkillInfo.class);
                // 缓存结果
                cacheSkill(skillInfo);
                return skillInfo;
            } catch (Exception e) {
                logger.error("解析技能详情失败: {}", e.getMessage());
                throw new RuntimeException("解析技能详情失败", e);
            }
        }).onErrorResume(e -> {
            logger.error("获取技能详情失败: {}", e.getMessage());
            // 错误时返回空的技能信息
            SkillInfo skillInfo = new SkillInfo();
            skillInfo.setId(skillId);
            skillInfo.setName("未知技能");
            skillInfo.setDescription("获取技能详情失败");
            return Mono.just(skillInfo);
        });
    }

    /**
     * 推荐技能
     *
     * @param context 当前上下文
     * @param currentSkills 当前已安装的技能
     * @return 推荐的技能列表 Mono
     */
    public Mono<List<SkillInfo>> recommendSkills(String context, List<String> currentSkills) {
        return Mono.fromCallable(() -> {
            logger.debug("推荐技能，上下文: {}", context);

            // 构建请求 URL
            StringBuilder urlBuilder = new StringBuilder(apiBase + "/skills/recommend");
            boolean hasParam = false;
            
            if (context != null) {
                urlBuilder.append("?context=").append(URLEncoder.encode(context, StandardCharsets.UTF_8));
                hasParam = true;
            }

            if (currentSkills != null && !currentSkills.isEmpty()) {
                for (String skillId : currentSkills) {
                    urlBuilder.append(hasParam ? "&" : "?")
                            .append("current_skills=").append(URLEncoder.encode(skillId, StandardCharsets.UTF_8));
                    hasParam = true;
                }
            }

            // 发送请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                logger.error("推荐技能失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                throw new RuntimeException("推荐技能失败: " + response.statusCode());
            }

            // 解析响应
            try {
                List<SkillInfo> skills = objectMapper.readValue(response.body(), objectMapper.getTypeFactory().constructCollectionType(List.class, SkillInfo.class));
                return skills;
            } catch (Exception e) {
                logger.error("解析推荐结果失败: {}", e.getMessage());
                // 如果解析失败，返回空列表
                List<SkillInfo> emptyList = Collections.emptyList();
                return emptyList;
            }
        }).onErrorResume(e -> {
            logger.error("推荐技能失败: {}", e.getMessage());
            // 错误时返回空列表
            List<SkillInfo> emptyList = Collections.emptyList();
            return Mono.just(emptyList);
        });
    }

    /**
     * 下载技能
     *
     * @param skillId 技能 ID
     * @param version 版本（可选）
     * @return 下载信息 Mono
     */
    public Mono<DownloadInfo> downloadSkill(String skillId, String version) {
        return Mono.fromCallable(() -> {
            logger.debug("下载技能: {}@{}", skillId, version);

            // 构建请求 URL
            StringBuilder urlBuilder = new StringBuilder(apiBase + "/skills/" + skillId + "/download");
            if (version != null) {
                urlBuilder.append("?version=").append(version);
            }

            // 发送请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                logger.error("下载技能失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                throw new RuntimeException("下载技能失败: " + response.statusCode());
            }

            // 解析响应
            try {
                return objectMapper.readValue(response.body(), DownloadInfo.class);
            } catch (Exception e) {
                logger.error("解析下载信息失败: {}", e.getMessage());
                throw new RuntimeException("解析下载信息失败", e);
            }
        }).onErrorResume(e -> {
            logger.error("下载技能失败: {}", e.getMessage());
            // 错误时返回空的下载信息
            DownloadInfo info = new DownloadInfo();
            info.setSkillId(skillId);
            info.setVersion(version != null ? version : "1.0.0");
            info.setDownloadUrl("#");
            info.setChecksum("error");
            info.setSize(0);
            return Mono.just(info);
        });
    }

    /**
     * 缓存技能信息
     */
    private void cacheSkill(SkillInfo skillInfo) {
        if (skillCache.size() >= maxCacheSize) {
            evictOldestCache();
        }

        CachedSkillInfo cached = new CachedSkillInfo(skillInfo, cacheExpiry);
        skillCache.put(skillInfo.getId(), cached);
        logger.debug("缓存技能: {}", skillInfo.getName());
    }

    /**
     * 清除最旧的缓存
     */
    private void evictOldestCache() {
        if (skillCache.isEmpty()) return;

        String oldestKey = skillCache.entrySet().stream()
                .min((e1, e2) -> Long.compare(e1.getValue().getTimestamp(), e2.getValue().getTimestamp()))
                .map(Map.Entry::getKey)
                .orElse(null);

        if (oldestKey != null) {
            skillCache.remove(oldestKey);
        }
    }

    // 数据模型类

    /**
     * 技能搜索结果
     */
    public static class SkillSearchResult {
        private int total;
        private List<SkillInfo> skills;

        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }
        public List<SkillInfo> getSkills() { return skills; }
        public void setSkills(List<SkillInfo> skills) { this.skills = skills; }
    }

    /**
     * 技能信息
     */
    public static class SkillInfo {
        private String id;
        private String name;
        private String description;
        private String category;
        private String version;
        private String author;
        private List<String> tags;
        private double rating;
        private int downloads;
        private long lastUpdated;
        private String downloadUrl;
        private String documentationUrl;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getAuthor() { return author; }
        public void setAuthor(String author) { this.author = author; }
        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }
        public double getRating() { return rating; }
        public void setRating(double rating) { this.rating = rating; }
        public int getDownloads() { return downloads; }
        public void setDownloads(int downloads) { this.downloads = downloads; }
        public long getLastUpdated() { return lastUpdated; }
        public void setLastUpdated(long lastUpdated) { this.lastUpdated = lastUpdated; }
        public String getDownloadUrl() { return downloadUrl; }
        public void setDownloadUrl(String downloadUrl) { this.downloadUrl = downloadUrl; }
        public String getDocumentationUrl() { return documentationUrl; }
        public void setDocumentationUrl(String documentationUrl) { this.documentationUrl = documentationUrl; }
    }

    /**
     * 技能搜索选项
     */
    public static class SkillSearchOptions {
        private String category;
        private List<String> tags;
        private int limit;
        private int offset;

        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }
        public int getLimit() { return limit; }
        public void setLimit(int limit) { this.limit = limit; }
        public int getOffset() { return offset; }
        public void setOffset(int offset) { this.offset = offset; }
    }

    /**
     * 技能列表选项
     */
    public static class SkillListOptions {
        private String category;
        private String sortBy;
        private int limit;
        private int offset;

        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getSortBy() { return sortBy; }
        public void setSortBy(String sortBy) { this.sortBy = sortBy; }
        public int getLimit() { return limit; }
        public void setLimit(int limit) { this.limit = limit; }
        public int getOffset() { return offset; }
        public void setOffset(int offset) { this.offset = offset; }
    }

    /**
     * 下载信息
     */
    public static class DownloadInfo {
        private String skillId;
        private String version;
        private String downloadUrl;
        private String checksum;
        private long size;

        public String getSkillId() { return skillId; }
        public void setSkillId(String skillId) { this.skillId = skillId; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getDownloadUrl() { return downloadUrl; }
        public void setDownloadUrl(String downloadUrl) { this.downloadUrl = downloadUrl; }
        public String getChecksum() { return checksum; }
        public void setChecksum(String checksum) { this.checksum = checksum; }
        public long getSize() { return size; }
        public void setSize(long size) { this.size = size; }
    }

    /**
     * 缓存的技能信息
     */
    private static class CachedSkillInfo {
        private final SkillInfo skillInfo;
        private final long timestamp;
        private final long expiryMs;

        public CachedSkillInfo(SkillInfo skillInfo, Duration expiry) {
            this.skillInfo = skillInfo;
            this.timestamp = System.currentTimeMillis();
            this.expiryMs = expiry.toMillis();
        }

        public SkillInfo getSkillInfo() { return skillInfo; }
        public long getTimestamp() { return timestamp; }

        public boolean isExpired() {
            return System.currentTimeMillis() - timestamp > expiryMs;
        }
    }

    // Getters and Setters

    public String getApiBase() {
        return apiBase;
    }

    public int getMaxCacheSize() {
        return maxCacheSize;
    }

    public void setMaxCacheSize(int maxCacheSize) {
        this.maxCacheSize = maxCacheSize;
    }

    public Duration getCacheExpiry() {
        return cacheExpiry;
    }

    public void setCacheExpiry(Duration cacheExpiry) {
        this.cacheExpiry = cacheExpiry;
    }
}
