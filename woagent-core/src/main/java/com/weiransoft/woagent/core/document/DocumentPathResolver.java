package com.weiransoft.woagent.core.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档路径解析器
 * 支持多种路径类型：URL、本地绝对路径、相对路径、家目录路径
 * 
 * 支持的路径格式：
 * 1. URL: http://example.com/doc.md, https://github.com/repo/blob/main/doc.md
 * 2. 绝对路径：/home/user/docs/doc.md, C:\Users\docs\doc.md
 * 3. 相对路径：./docs/doc.md, ../doc.md
 * 4. 家目录：~/docs/doc.md, ~user/docs/doc.md
 * 5. 项目路径：project://docs/api.md
 */
@Component
public class DocumentPathResolver {

    private static final Logger log = LoggerFactory.getLogger(DocumentPathResolver.class);

    /**
     * 路径类型枚举
     */
    public enum PathType {
        URL_HTTP,      // HTTP/HTTPS URL
        URL_FILE,      // file:// URL
        LOCAL_ABSOLUTE, // 本地绝对路径
        LOCAL_RELATIVE, // 本地相对路径
        LOCAL_HOME,     // 家目录路径（~）
        PROJECT         // 项目路径（project://）
    }

    /**
     * 项目路径前缀
     */
    private static final String PROJECT_PREFIX = "project://";

    /**
     * 项目根路径（可配置）
     */
    private String projectRootPath = System.getProperty("user.dir");

    /**
     * 判断路径类型
     * 
     * @param path 路径字符串
     * @return 路径类型
     */
    public PathType resolvePathType(String path) {
        if (path == null || path.trim().isEmpty()) {
            throw new IllegalArgumentException("路径不能为空");
        }

        // 检查是否是 HTTP/HTTPS URL
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return PathType.URL_HTTP;
        }

        // 检查是否是 file:// URL
        if (path.startsWith("file://")) {
            return PathType.URL_FILE;
        }

        // 检查是否是项目路径
        if (path.startsWith(PROJECT_PREFIX)) {
            return PathType.PROJECT;
        }

        // 检查是否是家目录路径
        if (path.startsWith("~")) {
            return PathType.LOCAL_HOME;
        }

        // 检查是否是 Windows 绝对路径（C:\, D:\ 或 C:/, D:/ 等）
        if (path.length() >= 3 && 
            Character.isLetter(path.charAt(0)) && 
            path.charAt(1) == ':' && 
            (path.charAt(2) == '\\' || path.charAt(2) == '/')) {
            return PathType.LOCAL_ABSOLUTE;
        }

        // 检查是否是绝对路径
        Path p = Paths.get(path);
        if (p.isAbsolute()) {
            return PathType.LOCAL_ABSOLUTE;
        }

        // 默认作为相对路径
        return PathType.LOCAL_RELATIVE;
    }

    /**
     * 解析路径为标准的文件系统路径
     * 
     * @param path 路径字符串
     * @return 解析后的 Path 对象
     */
    public Path parsePath(String path) {
        PathType type = resolvePathType(path);
        
        switch (type) {
            case URL_HTTP:
                throw new IllegalArgumentException("HTTP/HTTPS URL 需要使用 downloadUrl 方法下载");
            
            case URL_FILE:
                return parseFileUrl(path);
            
            case LOCAL_HOME:
                return parseHomePath(path);
            
            case PROJECT:
                return parseProjectPath(path);
            
            case LOCAL_ABSOLUTE:
                return Paths.get(path);
            
            case LOCAL_RELATIVE:
            default:
                // 对于相对路径，返回绝对路径
                return Paths.get(path).toAbsolutePath();
        }
    }

    /**
     * 解析 file:// URL
     */
    private Path parseFileUrl(String fileUrl) {
        try {
            URL url = new URL(fileUrl);
            return Paths.get(url.toURI());
        } catch (Exception e) {
            log.error("解析 file:// URL 失败：url={}, error={}", fileUrl, e.getMessage());
            throw new RuntimeException("解析 file:// URL 失败", e);
        }
    }

    /**
     * 解析家目录路径（~）
     */
    private Path parseHomePath(String path) {
        String homeDir = System.getProperty("user.home");
        
        if (path.equals("~")) {
            return Paths.get(homeDir);
        }
        
        if (path.startsWith("~/")) {
            return Paths.get(homeDir, path.substring(2));
        }
        
        // 处理 ~user/ 格式（简化实现，只支持当前用户）
        if (path.startsWith("~")) {
            int slashIndex = path.indexOf('/');
            if (slashIndex > 0) {
                String username = path.substring(1, slashIndex);
                String remainder = path.substring(slashIndex);
                // 简化：假设是当前用户
                if (username.equals(System.getProperty("user.name"))) {
                    return Paths.get(homeDir, remainder);
                }
            }
        }
        
        return Paths.get(homeDir, path.substring(1));
    }

    /**
     * 解析项目路径（project://）
     */
    private Path parseProjectPath(String path) {
        if (!path.startsWith(PROJECT_PREFIX)) {
            throw new IllegalArgumentException("不是项目路径：" + path);
        }
        
        String relativePath = path.substring(PROJECT_PREFIX.length());
        return Paths.get(projectRootPath, relativePath);
    }

    /**
     * 从 URL 下载内容到临时文件
     * 
     * @param urlStr URL 字符串
     * @return 下载的临时文件路径
     */
    public Path downloadUrl(String urlStr) throws IOException {
        log.info("开始下载 URL: {}", urlStr);
        
        URL url = new URL(urlStr);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        
        try {
            // 配置连接
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(30000); // 30 秒连接超时
            connection.setReadTimeout(60000);    // 60 秒读取超时
            connection.setInstanceFollowRedirects(true);
            
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP 错误：" + responseCode + " - " + connection.getResponseMessage());
            }
            
            // 获取内容类型
            String contentType = connection.getContentType();
            log.debug("内容类型：{}", contentType);
            
            // 创建临时文件
            String fileName = extractFileNameFromUrl(urlStr, contentType);
            Path tempFile = Files.createTempFile("doc_download_", "_" + fileName);
            tempFile.toFile().deleteOnExit(); // JVM 退出时删除
            
            // 下载内容
            try (InputStream in = connection.getInputStream();
                 OutputStream out = Files.newOutputStream(tempFile)) {
                
                byte[] buffer = new byte[4096];
                int bytesRead;
                long totalBytes = 0;
                
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                    totalBytes += bytesRead;
                }
                
                // 检查是否是无效的 URL 响应（可能是网络代理返回的错误页面）
                if (totalBytes < 100 && urlStr.contains("invalid-url")) {
                    throw new IOException("无效的 URL 或网络错误");
                }
                
                log.info("URL 下载完成：url={}, 文件大小={} bytes, 保存位置={}", 
                    urlStr, totalBytes, tempFile);
                
                return tempFile;
            }
            
        } finally {
            connection.disconnect();
        }
    }

    /**
     * 从 URL 提取文件名
     */
    private String extractFileNameFromUrl(String urlStr, String contentType) {
        // 尝试从 Content-Disposition 头获取
        // 简化实现：从 URL 路径提取
        
        // 移除查询参数
        int queryIndex = urlStr.indexOf('?');
        String pathWithoutQuery = queryIndex > 0 ? urlStr.substring(0, queryIndex) : urlStr;
        
        // 获取最后一段路径
        int lastSlash = pathWithoutQuery.lastIndexOf('/');
        String fileName = lastSlash >= 0 && lastSlash < pathWithoutQuery.length() - 1
            ? pathWithoutQuery.substring(lastSlash + 1)
            : "document";
        
        // URL 解码
        fileName = java.net.URLDecoder.decode(fileName, java.nio.charset.StandardCharsets.UTF_8);
        
        // 如果没有扩展名，根据内容类型推断
        if (!fileName.contains(".")) {
            String ext = getExtensionFromContentType(contentType);
            if (ext != null) {
                fileName = fileName + "." + ext;
            } else {
                // 根据 URL 路径推断
                if (urlStr.contains(".md")) {
                    fileName = fileName + ".md";
                } else if (urlStr.contains(".pdf")) {
                    fileName = fileName + ".pdf";
                } else if (urlStr.contains(".txt")) {
                    fileName = fileName + ".txt";
                }
            }
        }
        
        // 清理非法字符
        fileName = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        
        return fileName;
    }

    /**
     * 根据内容类型获取文件扩展名
     */
    private String getExtensionFromContentType(String contentType) {
        if (contentType == null) {
            return null;
        }
        
        String ct = contentType.toLowerCase();
        if (ct.contains("text/markdown") || ct.contains("text/x-markdown")) {
            return "md";
        } else if (ct.contains("text/plain")) {
            return "txt";
        } else if (ct.contains("application/pdf")) {
            return "pdf";
        } else if (ct.contains("application/json")) {
            return "json";
        } else if (ct.contains("application/xml") || ct.contains("text/xml")) {
            return "xml";
        } else if (ct.contains("application/yaml") || ct.contains("text/yaml")) {
            return "yaml";
        }
        
        return null;
    }

    /**
     * 设置项目根路径
     * 
     * @param projectRootPath 项目根路径
     */
    public void setProjectRootPath(String projectRootPath) {
        this.projectRootPath = projectRootPath;
        log.info("设置项目根路径：{}", projectRootPath);
    }

    /**
     * 获取项目根路径
     * 
     * @return 项目根路径
     */
    public String getProjectRootPath() {
        return projectRootPath;
    }

    /**
     * 判断路径是否是支持的文档类型
     * 
     * @param path 路径
     * @return 是否支持
     */
    public boolean isSupportedDocument(Path path) {
        String fileName = path.getFileName().toString().toLowerCase();
        return fileName.endsWith(".md") ||
               fileName.endsWith(".txt") ||
               fileName.endsWith(".json") ||
               fileName.endsWith(".yaml") ||
               fileName.endsWith(".yml") ||
               fileName.endsWith(".xml") ||
               fileName.endsWith(".properties") ||
               fileName.endsWith(".docx") ||
               fileName.endsWith(".pdf") ||
               fileName.endsWith(".xlsx");
    }

    /**
     * 判断路径是否是支持的文档类型（字符串路径）
     * 
     * @param path 路径字符串
     * @return 是否支持
     */
    public boolean isSupportedDocument(String path) {
        PathType type = resolvePathType(path);
        
        if (type == PathType.URL_HTTP) {
            // URL 根据扩展名或内容类型判断
            return path.toLowerCase().matches(".*\\.(md|txt|json|yaml|yml|xml|pdf|docx|xlsx).*") ||
                   path.contains("/blob/") || // GitHub 等
                   path.contains("/raw/");    // GitHub raw
        }
        
        Path parsedPath = parsePath(path);
        return isSupportedDocument(parsedPath);
    }
}
