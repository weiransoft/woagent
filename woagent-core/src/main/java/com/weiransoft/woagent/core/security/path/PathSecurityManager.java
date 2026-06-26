package com.weiransoft.woagent.core.security.path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 路径安全管理器
 * 防止路径遍历攻击，保护文件系统安全
 *
 * 根据安全模块 PRD：
 * - 实现路径规范化
 * - 实现白名单检查
 * - 实现验证结果返回
 */
public class PathSecurityManager {

    private static final Logger logger = LoggerFactory.getLogger(PathSecurityManager.class);

    /**
     * 路径白名单
     */
    private final List<Path> whitelistPaths;

    /**
     * 构造方法
     */
    public PathSecurityManager() {
        this.whitelistPaths = new ArrayList<>();
        // 默认添加一些安全路径
        addWhitelistPath(Paths.get("/tmp"));
        addWhitelistPath(Paths.get(System.getProperty("java.io.tmpdir")));
    }

    /**
     * 添加白名单路径
     *
     * @param path 路径
     */
    public void addWhitelistPath(Path path) {
        if (path != null && !whitelistPaths.contains(path)) {
            whitelistPaths.add(path.toAbsolutePath().normalize());
            logger.info("添加白名单路径: {}", path);
        }
    }

    /**
     * 添加白名单路径
     *
     * @param path 路径字符串
     */
    public void addWhitelistPath(String path) {
        if (path != null) {
            addWhitelistPath(Paths.get(path));
        }
    }

    /**
     * 验证路径安全性
     *
     * @param path 路径
     * @param basePath 基础路径（可选）
     * @return 是否安全
     */
    public Mono<Boolean> validatePath(String path, String basePath) {
        return Mono.fromCallable(() -> {
            Objects.requireNonNull(path, "路径不能为空");

            // 清理路径
            String sanitizedPath = sanitizePath(path).block();
            Path targetPath;

            if (basePath != null) {
                // 如果提供了基础路径，将目标路径解析为相对于基础路径的路径
                Path base = Paths.get(basePath).toAbsolutePath().normalize();
                targetPath = base.resolve(sanitizedPath).normalize();
            } else {
                // 否则，直接解析目标路径
                targetPath = Paths.get(sanitizedPath).toAbsolutePath().normalize();
            }

            // 检查路径是否在白名单中
            boolean inWhitelist = whitelistPaths.stream()
                    .anyMatch(whitelistPath -> targetPath.startsWith(whitelistPath));

            if (!inWhitelist) {
                logger.warn("路径不在白名单中: {}", targetPath);
                return false;
            }

            // 检查路径是否存在（可选）
            boolean exists = Files.exists(targetPath);
            if (!exists) {
                logger.debug("路径不存在: {}", targetPath);
                // 路径不存在不影响安全性检查
            }

            logger.debug("路径验证通过: {}", targetPath);
            return true;
        });
    }

    /**
     * 清理路径
     *
     * @param path 路径
     * @return 清理后的路径
     */
    public Mono<String> sanitizePath(String path) {
        final String originalPath = path;
        return Mono.fromCallable(() -> {
            Objects.requireNonNull(originalPath, "路径不能为空");

            // 移除路径中的空字符
            String cleanedPath = originalPath.trim();

            // 处理Windows路径分隔符
            cleanedPath = cleanedPath.replace('\\', File.separatorChar);

            // 解析路径并规范化
            Path normalizedPath = Paths.get(cleanedPath).normalize();

            // 检查是否包含路径遍历攻击模式
            if (normalizedPath.toString().contains("..")) {
                logger.warn("路径包含遍历攻击模式: {}", originalPath);
                // 移除所有..
                String[] parts = normalizedPath.toString().split(File.separator);
                List<String> cleanParts = new ArrayList<>();
                for (String part : parts) {
                    if (!part.equals("..")) {
                        cleanParts.add(part);
                    } else if (!cleanParts.isEmpty()) {
                        cleanParts.remove(cleanParts.size() - 1);
                    }
                }
                normalizedPath = Paths.get(String.join(File.separator, cleanParts));
            }

            String sanitized = normalizedPath.toString();
            logger.debug("清理路径: {} -> {}", originalPath, sanitized);
            return sanitized;
        });
    }

    /**
     * 获取白名单路径
     *
     * @return 白名单路径列表
     */
    public List<Path> getWhitelistPaths() {
        return new ArrayList<>(whitelistPaths);
    }

    /**
     * 清空白名单路径
     */
    public void clearWhitelistPaths() {
        whitelistPaths.clear();
        logger.info("清空白名单路径");
    }

    /**
     * 检查路径是否在白名单中
     *
     * @param path 路径
     * @return 是否在白名单中
     */
    public boolean isInWhitelist(String path) {
        try {
            Path targetPath = Paths.get(path).toAbsolutePath().normalize();
            return whitelistPaths.stream()
                    .anyMatch(whitelistPath -> targetPath.startsWith(whitelistPath));
        } catch (Exception e) {
            logger.error("检查白名单失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 验证文件访问权限
     *
     * @param path 路径
     * @param operation 操作类型（READ, WRITE, EXECUTE）
     * @return 是否有权限
     */
    public Mono<Boolean> validateFileAccess(String path, String operation) {
        return Mono.fromCallable(() -> {
            Objects.requireNonNull(path, "路径不能为空");
            Objects.requireNonNull(operation, "操作类型不能为空");

            // 首先验证路径安全性
            boolean isSecure = validatePath(path, null).block();
            if (!isSecure) {
                return false;
            }

            Path targetPath = Paths.get(path).toAbsolutePath().normalize();

            // 检查文件是否存在
            if (!Files.exists(targetPath)) {
                logger.debug("文件不存在: {}", targetPath);
                // 文件不存在，对于写入操作是允许的
                return "WRITE".equals(operation);
            }

            // 检查文件权限
            switch (operation.toUpperCase()) {
                case "READ":
                    return Files.isReadable(targetPath);
                case "WRITE":
                    return Files.isWritable(targetPath);
                case "EXECUTE":
                    return Files.isExecutable(targetPath);
                default:
                    logger.warn("未知操作类型: {}", operation);
                    return false;
            }
        });
    }
}