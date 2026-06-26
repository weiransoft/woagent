package com.weiransoft.woagent.core.document;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.repository.KnowledgeItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 文档加载器
 * 负责初始加载项目文档到知识库
 * 
 * 支持的路径类型：
 * - 本地文件系统路径（绝对路径、相对路径）
 * - URL（HTTP/HTTPS）
 * - 家目录路径（~）
 * - 项目路径（project://）
 */
@Component
public class DocumentLoader {

    private static final Logger log = LoggerFactory.getLogger(DocumentLoader.class);

    /**
     * 文档同步管理器
     */
    private final DocumentSyncManager documentSyncManager;

    /**
     * 知识项仓储
     */
    private final KnowledgeItemRepository knowledgeItemRepository;

    /**
     * 文档路径解析器
     */
    private final DocumentPathResolver pathResolver;

    /**
     * 默认知识库 ID
     */
    private String defaultKnowledgeBaseId = "project_docs";

    /**
     * 构造函数，通过构造器注入依赖
     * @param documentSyncManager 文档同步管理器
     * @param knowledgeItemRepository 知识项仓储
     * @param pathResolver 文档路径解析器
     */
    public DocumentLoader(DocumentSyncManager documentSyncManager, 
                         KnowledgeItemRepository knowledgeItemRepository,
                         DocumentPathResolver pathResolver) {
        this.documentSyncManager = documentSyncManager;
        this.knowledgeItemRepository = knowledgeItemRepository;
        this.pathResolver = pathResolver;
    }

    /**
     * 设置默认知识库 ID
     * 
     * @param knowledgeBaseId 知识库 ID
     */
    public void setDefaultKnowledgeBaseId(String knowledgeBaseId) {
        this.defaultKnowledgeBaseId = knowledgeBaseId;
        log.info("设置默认知识库 ID: {}", knowledgeBaseId);
    }

    /**
     * 加载目录中的所有文档到知识库（支持多种路径类型）
     * 
     * @param directoryPath 目录路径（支持 URL、本地路径、项目路径等）
     * @param recursive 是否递归加载
     * @return 加载的文档数量
     */
    public Mono<Integer> loadDocuments(String directoryPath, boolean recursive) {
        return Mono.fromCallable(() -> {
            int count = 0;
            List<String> filePaths = new ArrayList<>();

            try {
                // 解析路径类型
                DocumentPathResolver.PathType pathType = pathResolver.resolvePathType(directoryPath);
                
                if (pathType == DocumentPathResolver.PathType.URL_HTTP) {
                    // URL 类型，作为单个文档下载
                    log.info("检测到 URL 路径，作为单个文档处理：{}", directoryPath);
                    Boolean success = downloadAndLoadUrl(directoryPath).block();
                    return success ? 1 : 0;
                }
                
                // 解析为文件系统路径
                Path path = pathResolver.parsePath(directoryPath);
                
                if (!Files.exists(path)) {
                    log.error("目录不存在：{}", directoryPath);
                    return 0;
                }

                if (!Files.isDirectory(path)) {
                    log.error("路径不是目录：{}", directoryPath);
                    return 0;
                }

                // 收集所有文档文件
                try (Stream<Path> stream = recursive ? Files.walk(path) : Files.list(path)) {
                    stream.filter(Files::isRegularFile)
                          .filter(p -> pathResolver.isSupportedDocument(p))
                          .forEach(filePath -> filePaths.add(filePath.toString()));
                }

                log.info("发现 {} 个文档文件", filePaths.size());

                // 逐个加载文档
                for (String filePath : filePaths) {
                    try {
                        documentSyncManager.syncDocumentManually(filePath).block();
                        count++;
                    } catch (Exception e) {
                        log.error("加载文档失败：{}, error: {}", filePath, e.getMessage(), e);
                    }
                }

                log.info("成功加载 {} 个文档到知识库", count);
                return count;

            } catch (Exception e) {
                log.error("加载文档失败：{}, error: {}", directoryPath, e.getMessage(), e);
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * 加载指定文档到知识库（支持 URL 和本地路径）
     * 
     * @param filePath 文件路径（支持 URL、本地路径、项目路径等）
     * @return 是否成功
     */
    public Mono<Boolean> loadDocument(String filePath) {
        try {
            // 解析路径类型
            DocumentPathResolver.PathType pathType = pathResolver.resolvePathType(filePath);
            
            if (pathType == DocumentPathResolver.PathType.URL_HTTP) {
                // HTTP/HTTPS URL，需要先下载
                log.info("检测到 HTTP URL，开始下载：{}", filePath);
                return downloadAndLoadUrl(filePath);
            }
            
            // 其他类型直接解析路径并加载
            Path resolvedPath = pathResolver.parsePath(filePath);
            return documentSyncManager.syncDocumentManually(resolvedPath.toString())
                .doOnSuccess(success -> {
                    if (success) {
                        log.info("文档加载成功：{}", filePath);
                    } else {
                        log.warn("文档加载失败：{}", filePath);
                    }
                })
                .onErrorResume(e -> {
                    log.error("文档加载异常：{}, error: {}", filePath, e.getMessage(), e);
                    return Mono.just(false);
                });
                
        } catch (Exception e) {
            log.error("文档加载失败：{}, error: {}", filePath, e.getMessage(), e);
            return Mono.just(false);
        }
    }

    /**
     * 下载 URL 并加载到知识库
     * 
     * @param urlStr URL 字符串
     * @return 是否成功
     */
    private Mono<Boolean> downloadAndLoadUrl(String urlStr) {
        return Mono.fromCallable(() -> {
            try {
                // 下载 URL 到临时文件
                Path tempFile = pathResolver.downloadUrl(urlStr);
                
                // 加载临时文件到知识库
                Boolean success = documentSyncManager.syncDocumentManually(tempFile.toString()).block();
                
                if (success) {
                    log.info("URL 文档加载成功：url={}, tempFile={}", urlStr, tempFile);
                } else {
                    log.warn("URL 文档加载失败：url={}", urlStr);
                }
                
                return success;
                
            } catch (IOException e) {
                log.error("下载 URL 失败：url={}, error={}", urlStr, e.getMessage(), e);
                return false;
            } catch (Exception e) {
                log.error("加载 URL 文档失败：url={}, error={}", urlStr, e.getMessage(), e);
                return false;
            }
        });
    }

    /**
     * 批量加载文档到知识库
     * 
     * @param filePaths 文件路径列表
     * @return 加载的文档数量
     */
    public Mono<Integer> loadDocuments(List<String> filePaths) {
        return Mono.fromCallable(() -> {
            int count = 0;

            for (String filePath : filePaths) {
                try {
                    Boolean success = loadDocument(filePath).block();
                    if (success) {
                        count++;
                    }
                } catch (Exception e) {
                    log.error("加载文档失败：{}, error: {}", filePath, e.getMessage(), e);
                }
            }

            log.info("批量加载文档完成：成功 {}/{}", count, filePaths.size());
            return count;
        });
    }

    /**
     * 重新加载知识库中的所有文档
     * 
     * @param knowledgeBaseId 知识库 ID
     * @return 重新加载的文档数量
     */
    public Mono<Integer> reloadKnowledgeBase(String knowledgeBaseId) {
        return Mono.fromCallable(() -> {
            // 查找知识库中的所有文档类型知识项
            List<KnowledgeItem> items = knowledgeItemRepository.findByWorkspaceIdAndKnowledgeType(
                knowledgeBaseId, "GENERAL");

            int count = 0;
            for (KnowledgeItem item : items) {
                if ("DOCUMENT".equals(item.getSource()) && item.getSourceUrl() != null) {
                    try {
                        documentSyncManager.syncDocumentManually(item.getSourceUrl()).block();
                        count++;
                    } catch (Exception e) {
                        log.error("重新加载文档失败：{}, error: {}", 
                            item.getSourceUrl(), e.getMessage(), e);
                    }
                }
            }

            log.info("重新加载知识库完成：knowledgeBaseId={}, 重新加载数量={}", 
                knowledgeBaseId, count);
            return count;
        });
    }

    /**
     * 清理知识库中不存在的文档
     * 
     * @param knowledgeBaseId 知识库 ID
     * @param directoryPath 目录路径
     * @return 清理的文档数量
     */
    public Mono<Integer> cleanupOrphanDocuments(String knowledgeBaseId, String directoryPath) {
        return Mono.fromCallable(() -> {
            // 查找知识库中的所有文档类型知识项
            List<KnowledgeItem> items = knowledgeItemRepository.findByWorkspaceIdAndKnowledgeType(
                knowledgeBaseId, "GENERAL");

            int count = 0;
            for (KnowledgeItem item : items) {
                if ("DOCUMENT".equals(item.getSource()) && item.getSourceUrl() != null) {
                    // 检查文件是否存在
                    try {
                        Path path = pathResolver.parsePath(item.getSourceUrl());
                        if (!Files.exists(path)) {
                            knowledgeItemRepository.delete(item);
                            count++;
                            log.info("清理孤立文档：id={}, path={}", 
                                item.getId(), item.getSourceUrl());
                        }
                    } catch (Exception e) {
                        log.error("清理文档失败：{}, error: {}", 
                            item.getSourceUrl(), e.getMessage(), e);
                    }
                }
            }

            log.info("清理孤立文档完成：knowledgeBaseId={}, 清理数量={}", 
                knowledgeBaseId, count);
            return count;
        });
    }

    /**
     * 获取知识库统计信息
     * 
     * @param knowledgeBaseId 知识库 ID
     * @return 统计信息
     */
    public Mono<DocumentStatistics> getStatistics(String knowledgeBaseId) {
        return Mono.fromCallable(() -> {
            List<KnowledgeItem> items = knowledgeItemRepository.findByWorkspaceId(knowledgeBaseId);
            
            DocumentStatistics stats = new DocumentStatistics();
            stats.setKnowledgeBaseId(knowledgeBaseId);
            stats.setTotalCount(items.size());
            
            int docCount = 0;
            int configCount = 0;
            int textCount = 0;
            int dataSize = 0;
            
            for (KnowledgeItem item : items) {
                if ("DOCUMENTATION".equals(item.getCategory())) {
                    docCount++;
                } else if ("CONFIGURATION".equals(item.getCategory())) {
                    configCount++;
                } else if ("TEXT".equals(item.getCategory())) {
                    textCount++;
                } else if ("DATA".equals(item.getCategory())) {
                    dataSize++;
                }
            }
            
            stats.setDocumentationCount(docCount);
            stats.setConfigurationCount(configCount);
            stats.setTextCount(textCount);
            stats.setDataCount(dataSize);
            
            // 计算总大小
            long totalSize = items.stream()
                .filter(item -> item.getContent() != null)
                .mapToLong(item -> item.getContent().length())
                .sum();
            stats.setTotalSize(totalSize);
            
            return stats;
        });
    }

    /**
     * 文档统计信息
     */
    public static class DocumentStatistics {
        private String knowledgeBaseId;
        private int totalCount;
        private int documentationCount;
        private int configurationCount;
        private int textCount;
        private int dataCount;
        private long totalSize;

        public String getKnowledgeBaseId() {
            return knowledgeBaseId;
        }

        public void setKnowledgeBaseId(String knowledgeBaseId) {
            this.knowledgeBaseId = knowledgeBaseId;
        }

        public int getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(int totalCount) {
            this.totalCount = totalCount;
        }

        public int getDocumentationCount() {
            return documentationCount;
        }

        public void setDocumentationCount(int documentationCount) {
            this.documentationCount = documentationCount;
        }

        public int getConfigurationCount() {
            return configurationCount;
        }

        public void setConfigurationCount(int configurationCount) {
            this.configurationCount = configurationCount;
        }

        public int getTextCount() {
            return textCount;
        }

        public void setTextCount(int textCount) {
            this.textCount = textCount;
        }

        public int getDataCount() {
            return dataCount;
        }

        public void setDataCount(int dataSize) {
            this.dataCount = dataSize;
        }

        public long getTotalSize() {
            return totalSize;
        }

        public void setTotalSize(long totalSize) {
            this.totalSize = totalSize;
        }

        @Override
        public String toString() {
            return "DocumentStatistics{" +
                    "knowledgeBaseId='" + knowledgeBaseId + '\'' +
                    ", totalCount=" + totalCount +
                    ", documentationCount=" + documentationCount +
                    ", configurationCount=" + configurationCount +
                    ", textCount=" + textCount +
                    ", dataCount=" + dataCount +
                    ", totalSize=" + totalSize +
                    '}';
        }
    }
}
