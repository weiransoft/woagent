package com.weiransoft.woagent.cli.bridge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.weiransoft.woagent.core.config.LayeredConfigManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;

/**
 * 配置管理桥接器
 * CLI 通过此组件访问配置管理功能
 *
 * 功能：
 * - 查看配置值
 * - 设置配置值
 * - 导入配置
 * - 导出配置
 * - 验证配置
 *
 * @since 1.0.0
 */
public class ConfigBridge {

    private static final Logger logger = LoggerFactory.getLogger(ConfigBridge.class);

    /** JSON 序列化器，导出/导入配置时使用 */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    private final LayeredConfigManager configManager;

    /**
     * 构造函数
     * 
     * @param configManager 分层配置管理器
     */
    public ConfigBridge(LayeredConfigManager configManager) {
        this.configManager = configManager;
    }

    /**
     * CLI: 获取配置值
     * 
     * @param key 配置键
     * @return 配置值 Mono
     */
    public Mono<String> getConfig(String key) {
        return Mono.fromCallable(() -> {
            if (key == null || key.trim().isEmpty()) {
                return "错误：配置键不能为空";
            }

            Object value = configManager.getConfig(key);
            if (value == null) {
                return "未找到配置：" + key;
            }

            return key + " = " + value;
        });
    }

    /**
     * CLI: 设置配置值（应用层）
     * 
     * @param key 配置键
     * @param value 配置值
     * @return 操作结果 Mono
     */
    public Mono<String> setConfig(String key, String value) {
        return Mono.fromCallable(() -> {
            if (key == null || key.trim().isEmpty()) {
                return "错误：配置键不能为空";
            }
            if (value == null) {
                return "错误：配置值不能为空";
            }

            try {
                configManager.setApplicationConfig(key, value);
                logger.info("设置应用配置: key={}, value={}", key, value);
                return "配置已设置：" + key + " = " + value + "\n层级：APPLICATION";
            } catch (Exception e) {
                logger.error("设置配置失败: {}", e.getMessage());
                return "设置配置失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 列出所有配置
     * 
     * @param layer 配置层（可选：SYSTEM, APPLICATION, USER, TASK）
     * @param prefix 配置前缀过滤（可选）
     * @return 配置列表 Mono
     */
    public Mono<String> listConfigs(String layer, String prefix) {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("系统配置：\n");

            LayeredConfigManager.ConfigLayer configLayer = null;
            if (layer != null && !layer.trim().isEmpty()) {
                try {
                    configLayer = LayeredConfigManager.ConfigLayer.valueOf(layer.toUpperCase());
                } catch (IllegalArgumentException e) {
                    return "错误：无效的配置层，可选值：SYSTEM, APPLICATION, USER, TASK";
                }
            }

            Map<String, String> configs;
            if (configLayer != null) {
                configs = configManager.getConfigsByLayer(configLayer);
            } else {
                // 默认列出所有层
                configs = configManager.getConfigsByLayer(LayeredConfigManager.ConfigLayer.SYSTEM);
            }

            if (configs.isEmpty()) {
                return "暂无配置";
            }

            int count = 0;
            for (Map.Entry<String, String> entry : configs.entrySet()) {
                // 如果指定了前缀，只列出匹配的配置
                if (prefix != null && !prefix.trim().isEmpty() && 
                    !entry.getKey().startsWith(prefix)) {
                    continue;
                }

                sb.append("  ").append(entry.getKey())
                  .append(" = ").append(entry.getValue())
                  .append("\n");
                count++;
            }

            if (count == 0) {
                return "未找到匹配的配置";
            }

            sb.append("\n共 ").append(count).append(" 项配置");
            return sb.toString();
        });
    }

    /**
     * CLI: 导入配置
     * <p>从 JSON 文件读取配置，调用 LayeredConfigManager.setApplicationConfig 写入。
     * 严格限制：仅允许用户主目录下的配置文件，规避路径穿越攻击</p>
     *
     * @param filePath 配置文件路径
     * @return 导入结果 Mono
     */
    public Mono<String> importConfig(String filePath) {
        return Mono.fromCallable(() -> {
            if (filePath == null || filePath.trim().isEmpty()) {
                return "错误：文件路径不能为空";
            }
            try {
                Path path = resolveSafePath(filePath);
                if (!Files.exists(path)) {
                    return "错误：配置文件不存在：" + path;
                }
                byte[] bytes = Files.readAllBytes(path);
                @SuppressWarnings("unchecked")
                Map<String, Object> imported = objectMapper.readValue(
                        new String(bytes, StandardCharsets.UTF_8), Map.class);
                int successCount = 0;
                int failCount = 0;
                StringBuilder detail = new StringBuilder();
                for (Map.Entry<String, Object> entry : imported.entrySet()) {
                    try {
                        configManager.setApplicationConfig(entry.getKey(),
                                entry.getValue() == null ? null : String.valueOf(entry.getValue()));
                        successCount++;
                    } catch (Exception e) {
                        failCount++;
                        detail.append("[").append(entry.getKey()).append(": ")
                                .append(e.getMessage()).append("] ");
                    }
                }
                logger.info("导入配置完成: filePath={}, success={}, fail={}", path, successCount, failCount);
                return String.format("配置导入完成：成功 %d 条，失败 %d 条%s",
                        successCount, failCount, failCount > 0 ? "\n失败详情：" + detail : "");
            } catch (IOException e) {
                logger.error("导入配置失败: {}", e.getMessage());
                return "导入配置失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 导出配置
     * <p>将 LayeredConfigManager 中的所有应用层配置序列化为 JSON 写入文件。
     * 严格限制：仅允许用户主目录下的文件路径</p>
     *
     * @param filePath 导出文件路径
     * @return 导出结果 Mono
     */
    public Mono<String> exportConfig(String filePath) {
        return Mono.fromCallable(() -> {
            if (filePath == null || filePath.trim().isEmpty()) {
                return "错误：文件路径不能为空";
            }
            try {
                Path path = resolveSafePath(filePath);
                Map<String, String> allConfigs = configManager.getAllConfigs();
                String json = objectMapper.writeValueAsString(allConfigs);
                Files.write(path, json.getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE);
                logger.info("导出配置完成: filePath={}, count={}", path, allConfigs.size());
                return String.format("配置已导出：%d 条配置写入 %s", allConfigs.size(), path);
            } catch (IOException e) {
                logger.error("导出配置失败: {}", e.getMessage());
                return "导出配置失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 验证配置
     * <p>遍历所有应用层配置，检查 value 是否为 null/空/超长（>4096）等异常情况</p>
     *
     * @return 验证结果 Mono
     */
    public Mono<String> validateConfig() {
        return Mono.fromCallable(() -> {
            Map<String, String> allConfigs = configManager.getAllConfigs();
            int total = allConfigs.size();
            int nullCount = 0;
            int emptyCount = 0;
            int tooLongCount = 0;
            StringBuilder issues = new StringBuilder();
            for (Map.Entry<String, String> entry : allConfigs.entrySet()) {
                String v = entry.getValue();
                if (v == null) {
                    nullCount++;
                    issues.append("[").append(entry.getKey()).append(" 为 null] ");
                } else if (v.isEmpty()) {
                    emptyCount++;
                    issues.append("[").append(entry.getKey()).append(" 为空] ");
                } else if (v.length() > 4096) {
                    tooLongCount++;
                    issues.append("[").append(entry.getKey()).append(" 长度>4096] ");
                }
            }
            logger.info("配置验证完成: total={}, null={}, empty={}, tooLong={}",
                    total, nullCount, emptyCount, tooLongCount);
            return String.format("配置验证完成：总计 %d 条；空值 %d 条；空字符串 %d 条；过长 %d 条%s",
                    total, nullCount, emptyCount, tooLongCount,
                    issues.length() > 0 ? "\n问题项：" + issues : "");
        });
    }

    /**
     * CLI: 重置配置
     *
     * @param key 配置键（可选，不传则列出所有可重置键）
     * @return 重置结果 Mono
     */
    public Mono<String> resetConfig(String key) {
        return Mono.fromCallable(() -> {
            if (key != null && !key.trim().isEmpty()) {
                configManager.setApplicationConfig(key, null);
                logger.info("重置配置: key={}", key);
                return "配置已重置：" + key + "\n层级：APPLICATION";
            } else {
                Map<String, String> allConfigs = configManager.getAllConfigs();
                StringBuilder sb = new StringBuilder("以下为可重置的应用层配置：\n");
                for (Map.Entry<String, String> entry : allConfigs.entrySet()) {
                    sb.append("  ").append(entry.getKey()).append("\n");
                }
                sb.append("\n使用 reset <key> 重置指定配置");
                return sb.toString();
            }
        });
    }

    /**
     * 解析并校验文件路径，防止路径穿越攻击
     * <p>仅允许解析到用户主目录或当前工作目录下的相对路径，
     * 一旦解析后的绝对路径穿越到上级目录则拒绝</p>
     *
     * @param filePath 用户输入的路径
     * @return 解析后的安全 Path
     * @throws IOException 当路径不安全或无法解析时
     */
    private Path resolveSafePath(String filePath) throws IOException {
        Path rawPath = Paths.get(filePath);
        Path baseDir = rawPath.isAbsolute()
                ? Paths.get(System.getProperty("user.home"))
                : Paths.get(System.getProperty("user.dir"));
        Path resolved = baseDir.resolve(rawPath).normalize();
        // 校验 1：必须在 baseDir 之下
        if (!resolved.startsWith(baseDir.normalize())) {
            throw new IOException("不允许的路径：必须位于 " + baseDir + " 之下");
        }
        // 校验 2：仅允许 .json 后缀
        if (!resolved.getFileName().toString().toLowerCase().endsWith(".json")) {
            throw new IOException("仅允许 .json 配置文件");
        }
        return resolved;
    }

    /**
     * 获取 LayeredConfigManager 实例
     * 
     * @return LayeredConfigManager 实例
     */
    public LayeredConfigManager getConfigManager() {
        return configManager;
    }
}
