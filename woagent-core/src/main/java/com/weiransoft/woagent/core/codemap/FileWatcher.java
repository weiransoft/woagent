package com.weiransoft.woagent.core.codemap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static java.nio.file.StandardWatchEventKinds.*;

/**
 * 文件变更监听器
 *
 * 监听项目文件变更，触发增量更新
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Component("woagentFileWatcher")
public class FileWatcher {

    private static final Logger logger = LoggerFactory.getLogger(FileWatcher.class);

    private WatchService watchService;
    private final ConcurrentMap<WatchKey, Path> watchKeys;
    private final List<FileChangeListener> listeners;
    private volatile boolean running;
    private Thread watchThread;

    public FileWatcher() {
        this.watchKeys = new ConcurrentHashMap<>();
        this.listeners = new ArrayList<>();
        logger.info("FileWatcher 初始化完成");
    }

    /**
     * 启动文件监听
     *
     * @param rootPath 根目录
     */
    public void start(Path rootPath) throws IOException {
        if (running) {
            logger.warn("FileWatcher 已在运行");
            return;
        }

        this.watchService = FileSystems.getDefault().newWatchService();
        registerDirectory(rootPath);

        running = true;
        watchThread = new Thread(this::watchLoop, "FileWatcher-Thread");
        watchThread.setDaemon(true);
        watchThread.start();

        logger.info("FileWatcher 已启动: rootPath={}", rootPath);
    }

    /**
     * 停止文件监听
     */
    public void stop() {
        running = false;
        if (watchThread != null) {
            watchThread.interrupt();
        }
        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException e) {
                logger.error("关闭 WatchService 失败", e);
            }
        }
        logger.info("FileWatcher 已停止");
    }

    /**
     * 注册目录监听
     */
    private void registerDirectory(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return;
        }

        WatchKey key = dir.register(
                watchService,
                ENTRY_CREATE,
                ENTRY_DELETE,
                ENTRY_MODIFY
        );
        watchKeys.put(key, dir);

        // 递归注册子目录
        try (var stream = Files.walk(dir, 1)) {
            stream.filter(Files::isDirectory)
                    .filter(p -> !p.equals(dir))
                    .filter(p -> !isIgnoredDirectory(p))
                    .forEach(subDir -> {
                        try {
                            registerDirectory(subDir);
                        } catch (IOException e) {
                            logger.warn("注册子目录失败: {}", subDir, e);
                        }
                    });
        }
    }

    /**
     * 监听循环
     */
    private void watchLoop() {
        while (running) {
            WatchKey key;
            try {
                key = watchService.take();
            } catch (InterruptedException e) {
                logger.info("FileWatcher 被中断");
                break;
            }

            Path dir = watchKeys.get(key);
            if (dir == null) {
                continue;
            }

            for (WatchEvent<?> event : key.pollEvents()) {
                WatchEvent.Kind<?> kind = event.kind();

                if (kind == OVERFLOW) {
                    continue;
                }

                @SuppressWarnings("unchecked")
                WatchEvent<Path> ev = (WatchEvent<Path>) event;
                Path filename = ev.context();
                Path fullPath = dir.resolve(filename);

                handleFileChange(kind, fullPath);
            }

            boolean valid = key.reset();
            if (!valid) {
                watchKeys.remove(key);
                if (watchKeys.isEmpty()) {
                    break;
                }
            }
        }
    }

    /**
     * 处理文件变更
     */
    private void handleFileChange(WatchEvent.Kind<?> kind, Path path) {
        if (isIgnoredFile(path)) {
            return;
        }

        FileChangeEvent event = new FileChangeEvent();
        event.setPath(path);

        if (kind == ENTRY_CREATE) {
            event.setType(FileChangeEvent.ChangeType.CREATED);
            logger.debug("文件创建: {}", path);
        } else if (kind == ENTRY_DELETE) {
            event.setType(FileChangeEvent.ChangeType.DELETED);
            logger.debug("文件删除: {}", path);
        } else if (kind == ENTRY_MODIFY) {
            event.setType(FileChangeEvent.ChangeType.MODIFIED);
            logger.debug("文件修改: {}", path);
        }

        notifyListeners(event);
    }

    /**
     * 通知监听器
     */
    private void notifyListeners(FileChangeEvent event) {
        for (FileChangeListener listener : listeners) {
            try {
                listener.onFileChange(event);
            } catch (Exception e) {
                logger.error("通知监听器失败", e);
            }
        }
    }

    /**
     * 添加监听器
     */
    public void addListener(FileChangeListener listener) {
        listeners.add(listener);
    }

    /**
     * 移除监听器
     */
    public void removeListener(FileChangeListener listener) {
        listeners.remove(listener);
    }

    /**
     * 是否忽略目录
     */
    private boolean isIgnoredDirectory(Path path) {
        String name = path.getFileName().toString();
        return name.equals(".git") ||
                name.equals(".idea") ||
                name.equals("target") ||
                name.equals("build") ||
                name.equals("node_modules");
    }

    /**
     * 是否忽略文件
     */
    private boolean isIgnoredFile(Path path) {
        String name = path.getFileName().toString();
        return name.startsWith(".") ||
                name.endsWith(".class") ||
                name.endsWith(".log");
    }

    /**
     * 文件变更监听器接口
     */
    public interface FileChangeListener {
        void onFileChange(FileChangeEvent event);
    }

    /**
     * 文件变更事件
     */
    public static class FileChangeEvent {
        private Path path;
        private ChangeType type;

        public enum ChangeType {
            CREATED, MODIFIED, DELETED
        }

        public Path getPath() {
            return path;
        }

        public void setPath(Path path) {
            this.path = path;
        }

        public ChangeType getType() {
            return type;
        }

        public void setType(ChangeType type) {
            this.type = type;
        }
    }
}
