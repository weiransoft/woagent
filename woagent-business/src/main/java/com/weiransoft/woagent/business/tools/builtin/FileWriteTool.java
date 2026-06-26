package com.weiransoft.woagent.business.tools.builtin;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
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
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件写入工具
 * 将内容写入指定路径的文件
 * 
 * 根据工具系统模块 PRD，FileWriteTool 提供：
 * - 写入文件内容
 * - 支持追加模式
 * - 支持创建目录
 */
@Component
@RegisterTool(
    name = "file_write",
    description = "将内容写入指定路径的文件，支持追加模式和创建目录",
    category = "builtin",
    version = "1.0.0"
)
public class FileWriteTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(FileWriteTool.class);

    /**
     * 最大内容大小（字节）
     */
    private static final long MAX_CONTENT_SIZE = 10 * 1024 * 1024; // 10MB

    public String getToolId() {
        return "file_write";
    }

    @Override
    public String getName() {
        return "file_write";
    }

    @Override
    public String getDescription() {
        return "将内容写入指定路径的文件，支持覆盖和追加模式";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "file";
    }

    @Override
    public boolean isDangerous() {
        return true; // 文件写入是危险操作
    }

    @Override
    public long getTimeoutMs() {
        return 30000;
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("path", "文件路径", true));
        params.add(ToolParameter.string("content", "写入内容", true));
        params.add(ToolParameter.bool("append", "是否追加模式（默认 false）", false));
        params.add(ToolParameter.bool("createDirs", "是否创建父目录（默认 true）", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 从上下文获取参数
            String pathStr = context.getStringParameter("path");
            String content = context.getStringParameter("content");
            boolean append = context.getBooleanParameter("append", false);
            boolean createDirs = context.getBooleanParameter("createDirs", true);

            try {
                // 验证内容大小
                if (content == null) {
                    content = "";
                }
                
                if (content.getBytes(StandardCharsets.UTF_8).length > MAX_CONTENT_SIZE) {
                    return ToolResult.failure(getName(), 
                            String.format("内容过大，最大支持 %d bytes", MAX_CONTENT_SIZE), 
                            System.currentTimeMillis() - startTime);
                }

                Path path = Paths.get(pathStr);

                // 创建父目录
                if (createDirs) {
                    Path parent = path.getParent();
                    if (parent != null && !Files.exists(parent)) {
                        Files.createDirectories(parent);
                        logger.debug("创建目录: {}", parent);
                    }
                }

                // 写入文件
                if (append && Files.exists(path)) {
                    Files.writeString(path, content, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
                } else {
                    Files.writeString(path, content, StandardCharsets.UTF_8, 
                            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                }

                long bytesWritten = content.getBytes(StandardCharsets.UTF_8).length;
                logger.debug("写入文件成功: {} ({} bytes)", pathStr, bytesWritten);

                return ToolResult.success(getName(), 
                        String.format("成功写入 %d bytes 到 %s", bytesWritten, pathStr), 
                        System.currentTimeMillis() - startTime);

            } catch (IOException e) {
                logger.error("写入文件失败: {} - {}", pathStr, e.getMessage());
                return ToolResult.failure(getName(), "写入文件失败: " + e.getMessage(), 
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"path\": \"/path/to/file.txt\",\n" +
               "  \"content\": \"Hello, World!\",\n" +
               "  \"append\": false,\n" +
               "  \"createDirs\": true\n" +
               "}";
    }
}
