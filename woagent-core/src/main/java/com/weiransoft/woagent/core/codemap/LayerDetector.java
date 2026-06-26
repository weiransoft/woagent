package com.weiransoft.woagent.core.codemap;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 架构层检测器
 *
 * 根据文件路径和名称判断所属架构层
 *
 * @author WoAgent Team
 * @version 1.0
 */
public class LayerDetector {

    public enum Layer {
        API("API层", "controller", "handler", "route", "endpoint", "api", "controller", "rest"),
        SERVICE("服务层", "service", "usecase", "business", "manager"),
        DOMAIN("领域层", "model", "entity", "domain", "vo", "dto", "query"),
        DATA("数据层", "repository", "dao", "mapper", "database", "db", "jpa", "r2dbc"),
        MIDDLEWARE("中间件层", "middleware", "filter", "interceptor", "aspect", "advice"),
        UTIL("工具层", "util", "helper", "common", "utils", "constant", "enums"),
        CONFIG("配置层", "config", "configuration", "properties"),
        EVENT("事件层", "event", "listener", "publisher", "subscriber"),
        CORE("核心层", "");

        private final String description;
        private final Pattern[] pathPatterns;

        Layer(String description, String... patterns) {
            this.description = description;
            this.pathPatterns = Arrays.stream(patterns)
                    .map(p -> Pattern.compile("(?:^|/|" + Pattern.quote("src") + "/)" + p + "(?:/|$)", Pattern.CASE_INSENSITIVE))
                    .toArray(Pattern[]::new);
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 检测文件所属架构层
     */
    public static Layer detect(String filePath) {
        String normalized = filePath.replace('\\', '/').toLowerCase();

        for (Layer layer : Layer.values()) {
            if (layer == Layer.CORE) continue;

            for (Pattern pattern : layer.pathPatterns) {
                if (pattern.matcher(normalized).find()) {
                    return layer;
                }
            }
        }

        return Layer.CORE;
    }

    /**
     * 检测文件所属架构层名称
     */
    public static String detectLayerName(String filePath) {
        return detect(filePath).name();
    }

    /**
     * 按架构层分组
     */
    public static Map<Layer, List<String>> groupByLayer(List<String> filePaths) {
        return filePaths.stream()
                .collect(Collectors.groupingBy(LayerDetector::detect));
    }

    /**
     * 获取架构层级列表
     */
    public static List<Layer> getLayerOrder() {
        return Arrays.asList(
                Layer.API,
                Layer.SERVICE,
                Layer.DOMAIN,
                Layer.DATA,
                Layer.MIDDLEWARE,
                Layer.EVENT,
                Layer.CONFIG,
                Layer.UTIL,
                Layer.CORE
        );
    }
}
