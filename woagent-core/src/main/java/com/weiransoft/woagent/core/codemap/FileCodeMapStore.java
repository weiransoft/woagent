package com.weiransoft.woagent.core.codemap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * 文件代码地图存储
 *
 * 简化设计：直接读写 AGENTS.md 文件，无数据库依赖
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Component
public class FileCodeMapStore {

    private static final Logger log = LoggerFactory.getLogger(FileCodeMapStore.class);

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private volatile String cachedContent;
    private volatile long lastReadTime = 0;
    private static final long CACHE_TTL_MS = 5000;

    @Value("${woagent.codemap.file-path:${WORKSPACE:./AGENTS.md}}")
    private String filePath;

    /**
     * 读取代码地图内容
     * 使用缓存，TTL 5秒
     */
    public String read() {
        long now = System.currentTimeMillis();
        if (cachedContent != null && (now - lastReadTime) < CACHE_TTL_MS) {
            return cachedContent;
        }

        lock.readLock().lock();
        try {
            Path path = Path.of(filePath);
            if (!Files.exists(path)) {
                log.info("CodeMap file not found, will be generated: {}", filePath);
                return null;
            }
            cachedContent = Files.readString(path);
            lastReadTime = System.currentTimeMillis();
            return cachedContent;
        } catch (IOException e) {
            log.error("Failed to read CodeMap file: {}", filePath, e);
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 写入代码地图内容
     * 原子性写入，先写临时文件再重命名
     */
    public void write(String content) {
        lock.writeLock().lock();
        try {
            Path path = Path.of(filePath);
            Path tempPath = Path.of(filePath + ".tmp");

            Files.createDirectories(path.getParent());

            Files.writeString(tempPath, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING);

            cachedContent = content;
            lastReadTime = System.currentTimeMillis();

            log.info("CodeMap file written successfully: {}", filePath);
        } catch (IOException e) {
            log.error("Failed to write CodeMap file: {}", filePath, e);
            throw new RuntimeException("Failed to write CodeMap", e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 增量更新特定模块内容
     * 替换 ## MODULES 和 ## CLASSES 中的指定模块
     */
    public void updateModule(String moduleName, String moduleSection, String classesSection) {
        String current = read();
        if (current == null) {
            write("# " + moduleName + "\n\n" + moduleSection + "\n\n" + classesSection);
            return;
        }

        String updated = current;

        updated = updateModuleSection(updated, moduleName, moduleSection);
        updated = updateClassesSection(updated, moduleName, classesSection);

        write(updated);
    }

    /**
     * 更新模块段落
     */
    private String updateModuleSection(String content, String moduleName, String moduleSection) {
        String markerStart = "## MODULES";
        String markerEnd = "## CLASSES";

        int startIdx = content.indexOf(markerStart);
        int endIdx = content.indexOf(markerEnd);

        if (startIdx == -1 || endIdx == -1) {
            return content + "\n\n" + markerStart + "\n\n" + moduleSection;
        }

        String before = content.substring(0, startIdx + markerStart.length());
        String after = content.substring(endIdx);

        return before + "\n\n" + moduleSection + "\n" + after;
    }

    /**
     * 更新类段落
     */
    private String updateClassesSection(String content, String moduleName, String classesSection) {
        if (classesSection == null || classesSection.isEmpty()) {
            return content;
        }

        String markerStart = "## CLASSES";
        int startIdx = content.indexOf(markerStart);

        if (startIdx == -1) {
            return content + "\n\n" + markerStart + "\n\n" + classesSection;
        }

        String before = content.substring(0, startIdx + markerStart.length() + 2);
        String after = content.substring(before.length());

        int nextSection = after.indexOf("## ");
        if (nextSection > 0) {
            after = after.substring(nextSection);
        } else {
            after = "";
        }

        return before + classesSection + "\n" + after;
    }

    /**
     * 清除缓存，强制下次读取文件
     */
    public void invalidateCache() {
        lock.writeLock().lock();
        try {
            cachedContent = null;
            lastReadTime = 0;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 获取文件路径
     */
    public String getFilePath() {
        return filePath;
    }

    /**
     * 检查文件是否存在
     */
    public boolean exists() {
        return Files.exists(Path.of(filePath));
    }
}
