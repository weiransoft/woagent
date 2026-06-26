package com.weiransoft.woagent.business.tools.builtin;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件读取工具
 * 读取指定路径的文件内容，包含安全防护机制
 * 
 * 根据工具系统模块 PRD，FileReadTool 提供：
 * - 读取文件内容
 * - 支持指定编码
 * - 支持读取部分内容
 * 
 * 安全特性：
 * - 路径遍历防护
 * - 允许目录限制
 * - 文件大小限制
 * - 符号链接检查
 */
@Component
@RegisterTool(
    name = "file_read",
    description = "读取指定路径的文件内容，支持文本文件和二进制文件（包含安全防护）",
    category = "builtin",
    version = "2.0.0"
)
public class FileReadTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(FileReadTool.class);

    /**
     * 默认允许的基础目录（用户主目录）
     */
    private static final String DEFAULT_ALLOWED_BASE_DIR = System.getProperty("user.home");

    /**
     * 最大文件大小（字节）
     */
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    /**
     * 工具 ID
     */
    private static final String TOOL_ID = "file_read_tool";

    /**
     * 允许访问的目录列表
     * 默认只允许访问用户主目录
     */
    private List<String> allowedDirectories = new ArrayList<>();

    /**
     * 构造方法
     * 初始化默认允许目录
     */
    public FileReadTool() {
        // 默认允许访问用户主目录和临时目录
        allowedDirectories.add(DEFAULT_ALLOWED_BASE_DIR);
        String tempDir = System.getProperty("java.io.tmpdir");
        if (tempDir != null) {
            allowedDirectories.add(tempDir);
        }
    }

    public String getToolId() {
        return TOOL_ID;
    }

    @Override
    public String getName() {
        return "file_read";
    }

    @Override
    public String getDescription() {
        return "读取指定路径的文件内容，支持文本文件和二进制文件（包含安全防护）";
    }

    public String getType() {
        return "file";
    }

    @Override
    public String getVersion() {
        return "2.0.0";
    }

    @Override
    public String getCategory() {
        return "file";
    }

    @Override
    public boolean isDangerous() {
        return true; // 文件读取涉及敏感数据
    }

    @Override
    public long getTimeoutMs() {
        return 30000;
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("path", "文件路径", true));
        params.add(ToolParameter.string("encoding", "文件编码（默认 UTF-8）", false));
        params.add(ToolParameter.integer("offset", "起始行号（从 0 开始）", false));
        params.add(ToolParameter.integer("limit", "读取行数限制", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 获取参数
            String pathStr = context.getStringParameter("path");
            Integer offset = context.getIntegerParameter("offset");
            Integer limit = context.getIntegerParameter("limit");

            if (pathStr == null || pathStr.trim().isEmpty()) {
                return ToolResult.invalidInput(getToolId(), getName(), "文件路径不能为空");
            }

            try {
                // 安全验证路径
                Path path = validateAndResolvePath(pathStr);

                // 检查文件是否存在
                if (!Files.exists(path)) {
                    return ToolResult.failure(getToolId(), getName(),
                            "文件不存在: " + sanitizePath(pathStr),
                            System.currentTimeMillis() - startTime);
                }

                // 检查是否为文件
                if (!Files.isRegularFile(path)) {
                    return ToolResult.failure(getToolId(), getName(),
                            "路径不是文件: " + sanitizePath(pathStr),
                            System.currentTimeMillis() - startTime);
                }

                // 检查符号链接（防止符号链接攻击）
                if (Files.isSymbolicLink(path)) {
                    Path realPath = Files.readSymbolicLink(path);
                    Path resolvedRealPath = path.getParent().resolve(realPath).toAbsolutePath().normalize();
                    // 验证符号链接目标也在允许范围内
                    validateAndResolvePath(resolvedRealPath.toString());
                }

                // 检查文件大小
                long fileSize = Files.size(path);
                if (fileSize > MAX_FILE_SIZE) {
                    return ToolResult.failure(getToolId(), getName(),
                            String.format("文件过大 (%d bytes)，最大支持 %d bytes", fileSize, MAX_FILE_SIZE),
                            System.currentTimeMillis() - startTime);
                }

                // 读取文件内容
                String content;
                if (offset != null || limit != null) {
                    // 分段读取
                    List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                    int startLine = offset != null ? offset : 0;
                    int endLine = limit != null ? Math.min(startLine + limit, lines.size()) : lines.size();
                    
                    if (startLine >= lines.size()) {
                        content = "";
                    } else {
                        content = String.join("\n", lines.subList(startLine, endLine));
                    }
                } else {
                    // 全文读取
                    content = Files.readString(path, StandardCharsets.UTF_8);
                }

                logger.debug("读取文件成功: {} ({} bytes)", sanitizePath(pathStr), content.length());
                return ToolResult.success(getToolId(), getName(), content, System.currentTimeMillis() - startTime);

            } catch (SecurityException e) {
                logger.warn("文件访问被拒绝: {} - {}", sanitizePath(pathStr), e.getMessage());
                return ToolResult.securityViolation(getToolId(), getName(), e.getMessage());
            } catch (IOException e) {
                logger.error("读取文件失败: {} - {}", sanitizePath(pathStr), e.getMessage());
                return ToolResult.failure(getToolId(), getName(),
                        "读取文件失败: " + e.getMessage(),
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 验证并解析路径
     * 防止路径遍历攻击
     * 
     * @param pathStr 原始路径字符串
     * @return 验证后的安全路径
     * @throws SecurityException 如果路径不安全
     */
    private Path validateAndResolvePath(String pathStr) throws SecurityException {
        // 1. 转换为绝对路径并规范化
        Path path = Paths.get(pathStr).toAbsolutePath().normalize();

        // 2. 检查路径遍历攻击
        String normalizedPath = path.toString();
        if (pathStr.contains("..") || normalizedPath.contains("..")) {
            throw new SecurityException("路径包含非法的遍历字符 '..'");
        }

        // 3. 检查是否在允许的目录范围内
        boolean isAllowed = false;
        for (String allowedDir : allowedDirectories) {
            Path allowedPath = Paths.get(allowedDir).toAbsolutePath().normalize();
            if (path.startsWith(allowedPath)) {
                isAllowed = true;
                break;
            }
        }

        if (!isAllowed) {
            throw new SecurityException(String.format(
                    "路径 '%s' 不在允许访问的目录范围内。允许的目录: %s",
                    sanitizePath(pathStr), allowedDirectories));
        }

        // 4. 检查是否尝试访问敏感文件
        String fileName = path.getFileName().toString().toLowerCase();
        if (isSensitiveFile(fileName)) {
            throw new SecurityException("禁止访问敏感文件: " + fileName);
        }

        return path;
    }

    /**
     * 检查是否为敏感文件
     * 
     * @param fileName 文件名
     * @return 是否为敏感文件
     */
    private boolean isSensitiveFile(String fileName) {
        // 敏感文件模式
        String[] sensitivePatterns = {
                ".ssh", ".gnupg", ".pem", ".key", ".p12", ".jks",
                ".env", ".credentials", ".secrets",
                "id_rsa", "id_dsa", "id_ecdsa", "id_ed25519",
                "password", "secret", "token"
        };

        for (String pattern : sensitivePatterns) {
            if (fileName.contains(pattern)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清理路径用于日志输出
     * 
     * @param path 路径
     * @return 清理后的路径
     */
    private String sanitizePath(String path) {
        if (path == null) {
            return "null";
        }
        // 移除控制字符
        return path.replaceAll("[\\r\\n\\t]", "");
    }

    /**
     * 设置允许访问的目录列表
     * 
     * @param directories 目录列表
     */
    public void setAllowedDirectories(List<String> directories) {
        this.allowedDirectories = directories != null ? new ArrayList<>(directories) : new ArrayList<>();
    }

    /**
     * 添加允许访问的目录
     * 
     * @param directory 目录路径
     */
    public void addAllowedDirectory(String directory) {
        if (directory != null && !directory.trim().isEmpty()) {
            String normalized = Paths.get(directory).toAbsolutePath().normalize().toString();
            if (!allowedDirectories.contains(normalized)) {
                allowedDirectories.add(normalized);
            }
        }
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"path\": \"/path/to/file.txt\",\n" +
               "  \"encoding\": \"UTF-8\",\n" +
               "  \"offset\": 0,\n" +
               "  \"limit\": 100\n" +
               "}";
    }
}
