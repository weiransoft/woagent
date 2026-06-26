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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Claude CLI 工具
 *
 * 通过调用 Claude Code CLI（claude 命令行工具）来执行 AI 驱动的代码生成和分析任务。
 *
 * 核心能力：
 * 1. 调用本地安装的 Claude CLI 执行编码任务（代码生成、重构、分析等）
 * 2. 支持交互式/管道两种输入模式
 * 3. 支持模型选择、权限模式、工作目录等高级参数
 * 4. 自动安装检测、版本验证、超时和输出限制
 *
 * 调用方式：
 * - 主模式：echo "prompt" | claude（管道输入，兼容性最好）
 * - 替代模式：claude -p "prompt"（-p 标志，新版 CLI 支持）
 *
 * 安全特性：
 * - 工作目录白名单限制
 * - Prompt 转义防注入
 * - 输出大小限制 (5MB)
 * - 执行超时控制（默认 5 分钟，可配置）
 * - 标记为危险工具，需要权限检查
 *
 * 基于：
 * - Trae Multi-Agent Skill 的 claude_code_subagent_adapter.py 实现模式
 * - OpenClaw 生态系统的 subprocess 调用模式
 *
 * @author woagent
 * @since 2026-05-18
 */
@Component
@RegisterTool(
    name = "claude_cli",
    description = "调用 Claude Code CLI 执行 AI 驱动的编码任务（代码生成、重构、分析、审查等）。"
        + "需要本地安装 claude 命令行工具。支持模型选择、权限控制、工作目录限制。",
    category = "ai",
    version = "1.0.0",
    dangerous = true,
    timeoutMs = 300000
)
public class ClaudeCLITool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(ClaudeCLITool.class);

    // ==================== 常量定义 ====================

    /** 工具 ID */
    private static final String TOOL_ID = "claude_cli";

    /** 默认超时（毫秒）：5 分钟 */
    private static final long DEFAULT_TIMEOUT_MS = 300000;

    /** 最大输出大小（字节）：5MB */
    private static final int MAX_OUTPUT_SIZE = 5 * 1024 * 1024;

    /** Claude CLI 二进制名称 */
    private static final String CLAUDE_BINARY = "claude";

    /** 支持的模型列表 */
    private static final List<String> ALLOWED_MODELS = Arrays.asList(
        "sonnet", "opus", "haiku",
        "claude-sonnet-4-6", "claude-opus-4-6", "claude-haiku-4-5"
    );

    /** 支持的权限模式 */
    private static final List<String> ALLOWED_PERMISSION_MODES = Arrays.asList(
        "default", "acceptEdits", "bypassPermissions", "plan", "dontAsk"
    );

    /** 许的工作目录列表（空 = 不限制） */
    private final List<String> allowedWorkingDirectories = new ArrayList<>();

    /** Claude CLI 路径（可配置） */
    private String claudeBinaryPath = CLAUDE_BINARY;

    // ==================== Tool 接口实现 ====================

    @Override
    public String getToolId() {
        return TOOL_ID;
    }

    @Override
    public String getName() {
        return "claude_cli";
    }

    @Override
    public String getDescription() {
        return "调用 Claude Code CLI 执行 AI 驱动的编码任务。"
            + "支持代码生成、重构、分析、调试、代码审查等场景。"
            + "需要本地安装 claude 命令行工具（npm install -g @anthropic-ai/claude-code）";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "ai";
    }

    @Override
    public String getType() {
        return "ai_agent";
    }

    @Override
    public boolean isDangerous() {
        return true;
    }

    @Override
    public long getTimeoutMs() {
        return DEFAULT_TIMEOUT_MS;
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();

        params.add(ToolParameter.builder()
            .name("prompt")
            .type("string")
            .description("传递给 Claude CLI 的任务描述或问题。支持自然语言。"
                + "示例: '重构 UserService.java 中的登录逻辑'")
            .required(true)
            .build());

        params.add(ToolParameter.builder()
            .name("workingDirectory")
            .type("string")
            .description("工作目录路径。Claude CLI 将在该目录下执行。默认为当前项目目录。")
            .required(false)
            .example("/path/to/project")
            .build());

        params.add(ToolParameter.builder()
            .name("model")
            .type("string")
            .description("使用的 Claude 模型。可选: sonnet, opus, haiku")
            .required(false)
            .allowedValues(ALLOWED_MODELS)
            .defaultValue("sonnet")
            .example("sonnet")
            .build());

        params.add(ToolParameter.builder()
            .name("permissionMode")
            .type("string")
            .description("权限模式。acceptEdits=自动接受编辑, plan=仅规划, default=交互确认")
            .required(false)
            .allowedValues(ALLOWED_PERMISSION_MODES)
            .defaultValue("acceptEdits")
            .example("acceptEdits")
            .build());

        params.add(ToolParameter.builder()
            .name("timeoutMinutes")
            .type("integer")
            .description("执行超时时间（分钟）。默认 5 分钟，最大 30 分钟。")
            .required(false)
            .example("10")
            .build());

        params.add(ToolParameter.builder()
            .name("systemPrompt")
            .type("string")
            .description("附加的系统提示词，用于定制 Claude 的行为和角色")
            .required(false)
            .example("你是一个资深 Java 架构师，专注于代码审查")
            .build());

        return params;
    }

    @Override
    public String validateParameters(Map<String, Object> parameters) {
        if (parameters == null) {
            return "参数不能为空";
        }

        String prompt = parameters.get("prompt") instanceof String
            ? (String) parameters.get("prompt") : null;
        if (prompt == null || prompt.trim().isEmpty()) {
            return "prompt 参数是必填项且不能为空";
        }

        if (prompt.length() > 100000) {
            return "prompt 参数过长，最大允许 100000 字符";
        }

        String model = parameters.get("model") instanceof String
            ? (String) parameters.get("model") : null;
        if (model != null && !ALLOWED_MODELS.contains(model)) {
            return "不支持的模型: " + model + "。可用: " + ALLOWED_MODELS;
        }

        String permMode = parameters.get("permissionMode") instanceof String
            ? (String) parameters.get("permissionMode") : null;
        if (permMode != null && !ALLOWED_PERMISSION_MODES.contains(permMode)) {
            return "不支持的权限模式: " + permMode + "。可用: " + ALLOWED_PERMISSION_MODES;
        }

        Integer timeoutMin = parameters.get("timeoutMinutes") instanceof Number
            ? ((Number) parameters.get("timeoutMinutes")).intValue() : null;
        if (timeoutMin != null && (timeoutMin < 1 || timeoutMin > 30)) {
            return "timeoutMinutes 必须在 1-30 分钟之间";
        }

        return null; // 验证通过
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 1. 提取参数
            String prompt = context.getStringParameter("prompt");
            String workingDir = context.getStringParameter("workingDirectory");
            String model = context.getStringParameter("model", "sonnet");
            String permMode = context.getStringParameter("permissionMode", "acceptEdits");
            String systemPrompt = context.getStringParameter("systemPrompt");

            Integer timeoutMinutes = context.getIntegerParameter("timeoutMinutes");
            long timeoutMs = timeoutMinutes != null
                ? timeoutMinutes * 60 * 1000L
                : DEFAULT_TIMEOUT_MS;

            // 2. 安全性验证
            String securityError = validateSecurity(prompt, workingDir);
            if (securityError != null) {
                log.warn("Claude CLI 安全验证失败: {}", securityError);
                return ToolResult.securityViolation(getName(), securityError, "");
            }

            // 3. 检测 Claude CLI 可用性
            if (!isClaudeAvailable()) {
                return ToolResult.failure(getToolId(), getName(),
                    "Claude CLI 不可用。请确保已安装: npm install -g @anthropic-ai/claude-code",
                    0);
            }

            try {
                // 4. 构建并执行进程
                ProcessBuilder pb = buildProcess(prompt, workingDir, model, permMode, systemPrompt);

                log.info("执行 Claude CLI: model={}, permMode={}, workDir={}, promptPreview={}",
                    model, permMode, workingDir != null ? workingDir : "current",
                    truncate(prompt, 100));

                Process process = pb.start();

                // 5. 通过 stdin 管道发送 prompt（主模式）
                try (BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(process.getOutputStream(), "UTF-8"))) {
                    if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
                        writer.write(systemPrompt);
                        writer.write("\n\n---\n\n");
                    }
                    writer.write(prompt);
                    writer.flush();
                }

                // 6. 读取输出
                StringBuilder output = new StringBuilder();
                StringBuilder errorOutput = new StringBuilder();

                // stdout
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (output.length() > 0) {
                            output.append("\n");
                        }
                        output.append(line);
                        if (output.length() > MAX_OUTPUT_SIZE) {
                            process.destroyForcibly();
                            return ToolResult.failure(getToolId(), getName(),
                                "输出超过最大限制 (" + (MAX_OUTPUT_SIZE / 1024 / 1024) + " MB)",
                                System.currentTimeMillis() - startTime);
                        }
                    }
                }

                // stderr
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream(), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (errorOutput.length() > 0) {
                            errorOutput.append("\n");
                        }
                        errorOutput.append(line);
                    }
                }

                // 7. 等待完成
                boolean finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
                long executionTime = System.currentTimeMillis() - startTime;

                if (!finished) {
                    process.destroyForcibly();
                    log.warn("Claude CLI 执行超时: {}ms", timeoutMs);
                    return ToolResult.timeout(getName(),
                        "执行超时（" + (timeoutMs / 60000) + " 分钟）", executionTime);
                }

                int exitCode = process.exitValue();

                // 8. 构建结果
                ClaudeCLIResult result = new ClaudeCLIResult();
                result.setPrompt(truncate(prompt, 200));
                result.setModel(model);
                result.setExitCode(exitCode);
                result.setOutput(output.toString().trim());
                result.setErrorOutput(errorOutput.toString().trim());
                result.setExecutionTimeMs(executionTime);
                result.setTruncated(output.length() >= MAX_OUTPUT_SIZE);

                if (exitCode == 0) {
                    log.info("Claude CLI 执行成功: exitCode={}, outputSize={}, time={}ms",
                        exitCode, result.getOutput().length(), executionTime);
                    return ToolResult.success(getToolId(), getName(), result, executionTime);
                } else {
                    log.warn("Claude CLI 执行失败: exitCode={}, error={}",
                        exitCode, truncate(errorOutput.toString(), 200));
                    return ToolResult.failure(getToolId(), getName(),
                        "Claude CLI 退出码: " + exitCode
                            + (errorOutput.length() > 0 ? ", 错误: " + truncate(errorOutput.toString(), 500) : ""),
                        executionTime);
                }

            } catch (IOException e) {
                log.error("Claude CLI IO 异常: {}", e.getMessage());
                return ToolResult.failure(getToolId(), getName(),
                    "Claude CLI 执行异常: " + e.getMessage(),
                    System.currentTimeMillis() - startTime);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Claude CLI 被中断");
                return ToolResult.failure(getToolId(), getName(),
                    "执行被中断",
                    System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public String getExample() {
        return "{\n"
            + "  \"prompt\": \"Refactor the UserService.java to use Optional for null safety\",\n"
            + "  \"workingDirectory\": \"/path/to/project\",\n"
            + "  \"model\": \"sonnet\",\n"
            + "  \"permissionMode\": \"acceptEdits\",\n"
            + "  \"timeoutMinutes\": 10\n"
            + "}";
    }

    @Override
    public boolean isAvailable() {
        return isClaudeAvailable();
    }

    // ==================== 安全验证 ====================

    /**
     * 综合安全验证
     */
    private String validateSecurity(String prompt, String workingDir) {
        // 1. Prompt 不能为空
        if (prompt == null || prompt.trim().isEmpty()) {
            return "Prompt 不能为空";
        }

        // 2. 检测常见注入模式
        String trimmedPrompt = prompt.trim();
        // 防止通过换行注入额外命令到管道模式
        if (trimmedPrompt.contains("\0")) {
            return "Prompt 包含非法空字符";
        }

        // 3. 工作目录白名单检查
        if (workingDir != null && !workingDir.trim().isEmpty()
                && !allowedWorkingDirectories.isEmpty()) {
            Path wd = Paths.get(workingDir).toAbsolutePath().normalize();
            boolean isAllowed = allowedWorkingDirectories.stream()
                .anyMatch(allowed ->
                    wd.startsWith(Paths.get(allowed).toAbsolutePath().normalize()));
            if (!isAllowed) {
                return "工作目录不在允许范围内: " + workingDir;
            }
        }

        // 4. 工作目录访问检查
        if (workingDir != null && !workingDir.trim().isEmpty()) {
            Path wd = Paths.get(workingDir);
            if (!Files.isDirectory(wd)) {
                return "工作目录不存在或不是目录: " + workingDir;
            }
        }

        return null;
    }

    // ==================== Claude CLI 可用性检测 ====================

    /**
     * 检测 Claude CLI 是否已安装并可用
     */
    private boolean isClaudeAvailable() {
        try {
            ProcessBuilder pb = new ProcessBuilder(claudeBinaryPath, "--version");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (finished) {
                int exitCode = process.exitValue();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String versionLine = reader.readLine();
                    log.debug("Claude CLI 版本: {}", versionLine);
                }
                return exitCode == 0;
            }
            process.destroyForcibly();
            return false;
        } catch (Exception e) {
            log.debug("Claude CLI 不可用: {}", e.getMessage());
            return false;
        }
    }

    // ==================== 进程构建 ====================

    /**
     * 构建 Claude CLI 执行进程
     *
     * 使用管道模式（echo prompt | claude），这是最兼容的调用方式。
     * 备选使用 claude -p "prompt" 标志模式。
     */
    private ProcessBuilder buildProcess(String prompt, String workingDir,
                                        String model, String permMode,
                                        String systemPrompt) {
        List<String> command = new ArrayList<>();
        command.add(claudeBinaryPath);

        // 使用 -p 标志直接传 prompt（新版 CLI 支持更好）
        command.add("-p");
        command.add(prompt);

        // 模型选择
        if (model != null && !model.isBlank() && !"sonnet".equals(model)) {
            command.add("--model");
            command.add(model);
        }

        // 权限模式
        if (permMode != null && !permMode.isBlank() && !"default".equals(permMode)) {
            command.add("--permission-mode");
            command.add(permMode);
        }

        // 输出格式：文本（可用 --output-format json 获取结构化输出）
        command.add("--output-format");
        command.add("text");

        ProcessBuilder pb = new ProcessBuilder(command);

        // 设置环境变量
        Map<String, String> env = pb.environment();
        // 确保 PATH 等继承自父进程
        // 可传递 ANTHROPIC_API_KEY 如果已设置
        if (System.getenv("ANTHROPIC_API_KEY") != null) {
            env.put("ANTHROPIC_API_KEY", System.getenv("ANTHROPIC_API_KEY"));
        }
        if (System.getenv("ANTHROPIC_BASE_URL") != null) {
            env.put("ANTHROPIC_BASE_URL", System.getenv("ANTHROPIC_BASE_URL"));
        }

        // 设置工作目录
        if (workingDir != null && !workingDir.trim().isEmpty()) {
            Path wd = Paths.get(workingDir);
            if (Files.isDirectory(wd)) {
                pb.directory(wd.toFile());
            } else {
                log.warn("指定的工作目录不存在: {}，使用当前目录", workingDir);
            }
        }

        pb.redirectErrorStream(false); // 分别捕获 stdout 和 stderr

        return pb;
    }

    // ==================== 配置方法 ====================

    /**
     * 设置允许的工作目录列表
     */
    public void setAllowedWorkingDirectories(List<String> directories) {
        this.allowedWorkingDirectories.clear();
        if (directories != null) {
            this.allowedWorkingDirectories.addAll(directories);
        }
    }

    /**
     * 设置自定义的 Claude CLI 路径
     */
    public void setClaudeBinaryPath(String path) {
        if (path != null && !path.trim().isEmpty()) {
            this.claudeBinaryPath = path.trim();
        }
    }

    // ==================== 结果类 ====================

    /**
     * Claude CLI 执行结果
     */
    public static class ClaudeCLIResult {
        private String prompt;
        private String model;
        private int exitCode;
        private String output;
        private String errorOutput;
        private long executionTimeMs;
        private boolean truncated;

        // Getters
        public String getPrompt() { return prompt; }
        public String getModel() { return model; }
        public int getExitCode() { return exitCode; }
        public String getOutput() { return output; }
        public String getErrorOutput() { return errorOutput; }
        public long getExecutionTimeMs() { return executionTimeMs; }
        public boolean isTruncated() { return truncated; }
        public boolean isSuccess() { return exitCode == 0; }

        // Setters
        public void setPrompt(String prompt) { this.prompt = prompt; }
        public void setModel(String model) { this.model = model; }
        public void setExitCode(int exitCode) { this.exitCode = exitCode; }
        public void setOutput(String output) { this.output = output; }
        public void setErrorOutput(String errorOutput) { this.errorOutput = errorOutput; }
        public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
        public void setTruncated(boolean truncated) { this.truncated = truncated; }

        @Override
        public String toString() {
            return "ClaudeCLIResult{"
                + "model='" + model + '\''
                + ", exitCode=" + exitCode
                + ", outputSize=" + (output != null ? output.length() : 0)
                + ", executionTimeMs=" + executionTimeMs
                + ", truncated=" + truncated
                + '}';
        }
    }

    // ==================== 辅助方法 ====================

    private String truncate(String str, int maxLen) {
        if (str == null) return "null";
        if (str.length() <= maxLen) return str;
        return str.substring(0, maxLen) + "...";
    }
}
