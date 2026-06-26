package com.weiransoft.woagent.core.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 文档监控器
 * 监控项目文档的变化，自动触发文档加载和更新
 */
@Component
public class DocumentWatcher {

    private static final Logger log = LoggerFactory.getLogger(DocumentWatcher.class);

    /**
     * 监控的路径列表
     */
    private final Map<String, WatchService> watchedPaths = new ConcurrentHashMap<>();

    /**
     * 监控的文件列表
     */
    private final Map<String, Set<Path>> watchedFiles = new ConcurrentHashMap<>();

    /**
     * 文档变化监听器列表
     */
    private final List<DocumentChangeListener> listeners = new ArrayList<>();

    /**
     * 线程池
     */
    private final ExecutorService executorService = Executors.newCachedThreadPool();

    /**
     * 是否正在运行
     */
    private volatile boolean running = false;

    /**
     * 添加文档变化监听器
     * 
     * @param listener 监听器
     */
    public void addListener(DocumentChangeListener listener) {
        listeners.add(listener);
        log.info("添加文档变化监听器: {}", listener.getClass().getSimpleName());
    }

    /**
     * 移除文档变化监听器
     * 
     * @param listener 监听器
     */
    public void removeListener(DocumentChangeListener listener) {
        listeners.remove(listener);
        log.info("移除文档变化监听器: {}", listener.getClass().getSimpleName());
    }

    /**
     * 监控目录
     * 
     * @param directoryPath 目录路径
     * @param recursive 是否递归监控
     * @return 是否成功
     */
    public boolean watchDirectory(String directoryPath, boolean recursive) {
        try {
            Path path = Paths.get(directoryPath);
            if (!Files.exists(path)) {
                log.error("目录不存在: {}", directoryPath);
                return false;
            }

            if (!Files.isDirectory(path)) {
                log.error("路径不是目录: {}", directoryPath);
                return false;
            }

            WatchService watchService = FileSystems.getDefault().newWatchService();
            watchedPaths.put(directoryPath, watchService);

            // 注册监控事件
            path.register(watchService,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE);

            // 记录监控的文件
            Set<Path> files = new HashSet<>();
            if (recursive) {
                Files.walk(path)
                    .filter(Files::isRegularFile)
                    .forEach(files::add);
            } else {
                Files.list(path)
                    .filter(Files::isRegularFile)
                    .forEach(files::add);
            }
            watchedFiles.put(directoryPath, files);

            // 启动监控线程
            executorService.submit(() -> startWatching(directoryPath, watchService, recursive));

            log.info("开始监控目录: {}, 递归: {}, 文件数: {}", 
                directoryPath, recursive, files.size());
            return true;

        } catch (IOException e) {
            log.error("监控目录失败: {}, error: {}", directoryPath, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 停止监控目录
     * 
     * @param directoryPath 目录路径
     * @return 是否成功
     */
    public boolean unwatchDirectory(String directoryPath) {
        try {
            WatchService watchService = watchedPaths.remove(directoryPath);
            if (watchService != null) {
                watchService.close();
            }

            watchedFiles.remove(directoryPath);

            log.info("停止监控目录: {}", directoryPath);
            return true;

        } catch (IOException e) {
            log.error("停止监控目录失败: {}, error: {}", directoryPath, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 启动监控
     * 
     * @param directoryPath 目录路径
     * @param watchService 监控服务
     * @param recursive 是否递归
     */
    private void startWatching(String directoryPath, WatchService watchService, boolean recursive) {
        try {
            Path path = Paths.get(directoryPath);

            while (running && !Thread.currentThread().isInterrupted()) {
                WatchKey key;
                try {
                    key = watchService.take();
                } catch (InterruptedException e) {
                    log.info("监控线程被中断: {}", directoryPath);
                    break;
                }

                if (key == null) {
                    continue;
                }

                // 处理事件
                for (WatchEvent<?> event : key.pollEvents()) {
                    handleEvent(directoryPath, path, event, recursive);
                }

                // 重置key
                boolean valid = key.reset();
                if (!valid) {
                    log.warn("监控key失效，停止监控: {}", directoryPath);
                    break;
                }
            }

        } catch (Exception e) {
            log.error("监控异常: {}, error: {}", directoryPath, e.getMessage(), e);
        }
    }

    /**
     * 处理文件事件
     * 
     * @param directoryPath 目录路径
     * @param basePath 基础路径
     * @param event 事件
     * @param recursive 是否递归
     */
    private void handleEvent(String directoryPath, Path basePath, 
                          WatchEvent<?> event, boolean recursive) {
        WatchEvent.Kind<?> kind = event.kind();

        if (kind == StandardWatchEventKinds.OVERFLOW) {
            log.warn("文件监控事件溢出: {}", directoryPath);
            return;
        }

        @SuppressWarnings("unchecked")
        WatchEvent<Path> ev = (WatchEvent<Path>) event;
        Path filename = ev.context();
        Path fullPath = basePath.resolve(filename);

        // 检查是否是支持的文档类型
        if (!isSupportedDocument(fullPath)) {
            return;
        }

        DocumentChangeEvent changeEvent = new DocumentChangeEvent();
        changeEvent.setEventType(kind.name());
        changeEvent.setFilePath(fullPath.toString());
        changeEvent.setFileName(filename.toString());
        changeEvent.setDirectoryPath(directoryPath);
        changeEvent.setTimestamp(System.currentTimeMillis());

        // 更新监控的文件列表
        Set<Path> files = watchedFiles.get(directoryPath);
        if (files != null) {
            if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
                files.add(fullPath);
            } else if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
                files.remove(fullPath);
            }
        }

        // 通知监听器
        notifyListeners(changeEvent);

        log.debug("文档变化事件: {}, 文件: {}", kind.name(), fullPath);
    }

    /**
     * 检查是否是支持的文档类型
     * 
     * @param path 文件路径
     * @return 是否支持
     */
    private boolean isSupportedDocument(Path path) {
        String fileName = path.getFileName().toString().toLowerCase();
        
        // 支持的文档扩展名
        return fileName.endsWith(".md") ||
               fileName.endsWith(".txt") ||
               fileName.endsWith(".json") ||
               fileName.endsWith(".yaml") ||
               fileName.endsWith(".yml") ||
               fileName.endsWith(".xml") ||
               fileName.endsWith(".properties") ||
               fileName.endsWith(".docx") ||
               fileName.endsWith(".doc") ||
               fileName.endsWith(".pdf") ||
               fileName.endsWith(".xlsx") ||
               fileName.endsWith(".xls") ||
               fileName.endsWith(".pptx") ||
               fileName.endsWith(".ppt");
    }

    /**
     * 通知所有监听器
     * 
     * @param event 变化事件
     */
    private void notifyListeners(DocumentChangeEvent event) {
        for (DocumentChangeListener listener : listeners) {
            try {
                listener.onDocumentChange(event);
            } catch (Exception e) {
                log.error("通知监听器失败: {}, error: {}", 
                    listener.getClass().getSimpleName(), e.getMessage(), e);
            }
        }
    }

    /**
     * 获取监控的目录列表
     * 
     * @return 目录列表
     */
    public Set<String> getWatchedDirectories() {
        return new HashSet<>(watchedPaths.keySet());
    }

    /**
     * 获取监控的文件列表
     * 
     * @param directoryPath 目录路径
     * @return 文件列表
     */
    public Set<Path> getWatchedFiles(String directoryPath) {
        Set<Path> files = watchedFiles.get(directoryPath);
        return files != null ? new HashSet<>(files) : new HashSet<>();
    }

    /**
     * 启动监控器
     */
    public void start() {
        if (!running) {
            running = true;
            log.info("文档监控器已启动");
        }
    }

    /**
     * 停止监控器
     */
    public void stop() {
        if (running) {
            running = false;
            
            // 关闭所有监控服务
            for (Map.Entry<String, WatchService> entry : watchedPaths.entrySet()) {
                try {
                    entry.getValue().close();
                } catch (IOException e) {
                    log.error("关闭监控服务失败: {}, error: {}", 
                        entry.getKey(), e.getMessage(), e);
                }
            }
            
            watchedPaths.clear();
            watchedFiles.clear();
            
            // 关闭线程池
            executorService.shutdown();
            
            log.info("文档监控器已停止");
        }
    }

    /**
     * 是否正在运行
     * 
     * @return 是否运行
     */
    public boolean isRunning() {
        return running;
    }
}
