package com.weiransoft.woagent.core.memory.update;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Web API 数据源实现
 * 从 REST API 获取最新更新
 */
public class WebApiDataSource implements ExternalDataSource {

    private static final Logger log = LoggerFactory.getLogger(WebApiDataSource.class);

    private final String apiUrl;
    private final RestTemplate restTemplate;
    private final String apiKey;
    private final long updateFrequency;

    public WebApiDataSource(String apiUrl, String apiKey, long updateFrequency) {
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.updateFrequency = updateFrequency;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public SourceType getSourceType() {
        return SourceType.WEB_API;
    }

    @Override
    public String getSourceName() {
        return "WebAPI-" + apiUrl;
    }

    @Override
    public Mono<List<UpdateContent>> getLatestUpdates(String knowledgeId) {
        return Mono.fromCallable(() -> {
            List<UpdateContent> updates = new ArrayList<>();
            try {
                log.debug("从 Web API 获取更新：{} - {}", knowledgeId, apiUrl);
                
                // 构建请求 URL
                String url = String.format("%s?knowledgeId=%s&timestamp=%d", 
                    apiUrl, knowledgeId, Instant.now().toEpochMilli());
                
                // 发送请求
                ResponseEntity<JsonNode> response = restTemplate.getForEntity(url, JsonNode.class);
                
                if (!response.getStatusCode().is2xxSuccessful()) {
                    log.warn("API 请求失败：{}", response.getStatusCode());
                    return updates;
                }
                
                // 解析响应
                JsonNode body = response.getBody();
                
                if (body != null && body.has("data")) {
                    JsonNode dataArray = body.get("data");
                    
                    for (JsonNode item : dataArray) {
                        String content = item.has("content") ? item.get("content").asText() : "";
                        String source = item.has("source") ? item.get("source").asText() : "WEB_API";
                        
                        // 修复类型转换错误：处理 timestamp 可能为字符串或数字的情况
                        long timestamp;
                        if (item.has("timestamp")) {
                            JsonNode timestampNode = item.get("timestamp");
                            if (timestampNode.isNumber()) {
                                timestamp = timestampNode.asLong();
                            } else if (timestampNode.isTextual()) {
                                try {
                                    timestamp = Long.parseLong(timestampNode.asText());
                                } catch (NumberFormatException e) {
                                    timestamp = System.currentTimeMillis();
                                }
                            } else {
                                timestamp = System.currentTimeMillis();
                            }
                        } else {
                            timestamp = System.currentTimeMillis();
                        }
                        
                        String contentType = item.has("type") ? item.get("type").asText() : "text";
                        
                        // 修复类型转换错误：处理 credibility 可能为 null 或无效值的情况
                        double credibility;
                        if (item.has("credibility") && !item.get("credibility").isNull()) {
                            try {
                                credibility = item.get("credibility").asDouble();
                            } catch (Exception e) {
                                credibility = 0.8;
                            }
                        } else {
                            credibility = 0.8;
                        }
                        
                        updates.add(new UpdateContent(content, source, timestamp, contentType, credibility));
                    }
                }
                
                log.info("从 Web API 获取到 {} 条更新", updates.size());
                return updates;
                
            } catch (Exception e) {
                log.error("从 Web API 获取更新失败：{}", e.getMessage(), e);
                return updates;
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return Mono.fromCallable(() -> {
            try {
                ResponseEntity<JsonNode> response = restTemplate.getForEntity(apiUrl, JsonNode.class);
                return response.getStatusCode().is2xxSuccessful();
            } catch (Exception e) {
                log.debug("API 不可用：{}", e.getMessage());
                return false;
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public long getUpdateFrequency() {
        return updateFrequency;
    }
}
