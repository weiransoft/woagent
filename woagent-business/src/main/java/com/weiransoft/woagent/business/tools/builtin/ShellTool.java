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
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Shell 命令执行工具
 * 执行系统命令并返回结果，包含安全防护机制
 * 
 * 根据工具系统模块 PRD，ShellTool 提供：
 * - 执行系统命令
 * - 支持超时设置
 * - 返回命令输出和退出码
 * 
 * 安全特性：
 * - 命令白名单检查
 * - 危险字符过滤
 * - 工作目录限制
 * - 输出大小限制
 */
@Component
@RegisterTool(
    name = "shell",
    description = "执行系统命令并返回结果，包含安全防护机制",
    category = "builtin",
    version = "1.0.0"
)
public class ShellTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(ShellTool.class);

    /**
     * 默认超时时间（毫秒）
     */
    private static final long DEFAULT_TIMEOUT_MS = 60000;

    /**
     * 最大输出大小（字节）
     */
    private static final int MAX_OUTPUT_SIZE = 1024 * 1024; // 1MB

    /**
     * 工具 ID
     */
    private static final String TOOL_ID = "shell_tool";

    /**
     * 允许执行的命令白名单
     * 可通过配置文件扩展
     */
    private static final List<String> ALLOWED_COMMANDS = Arrays.asList(
            "ls", "cat", "pwd", "echo", "grep", "find", "wc", "head", "tail",
            "git", "npm", "node", "java", "mvn", "gradle", "python", "pip",
            "docker", "kubectl", "curl", "wget"
    );

    /**
     * 危险字符模式
     * 用于检测命令注入攻击
     */
    private static final Pattern DANGEROUS_PATTERNS = Pattern.compile(
            ".*(\\|\\||&&|\\|\\s|;\\s|`|\\$\\(|\\$\\{|>|>>|<|<<).*",
            Pattern.MULTILINE
    );

    /**
     * 允许的工作目录列表
     * 为空表示不限制
     */
    private List<String> allowedWorkingDirectories = new ArrayList<>();

    public String getToolId() {
        return TOOL_ID;
    }

    @Override
    public String getName() {
        return "shell";
    }

    @Override
    public String getDescription() {
        return "执行系统命令并返回输出结果（包含安全防护）";
    }

    public String getType() {
        return "system";
    }

    @Override
    public String getVersion() {
        return "2.0.0";
    }

    @Override
    public String getCategory() {
        return "system";
    }

    @Override
    public boolean isDangerous() {
        return true; // Shell 命令执行是危险操作
    }

    @Override
    public long getTimeoutMs() {
        return DEFAULT_TIMEOUT_MS;
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("command", "要执行的命令", true));
        params.add(ToolParameter.string("cwd", "工作目录", false));
        params.add(ToolParameter.integer("timeout", "超时时间（毫秒）", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 获取参数
            String command = context.getStringParameter("command");
            String cwd = context.getStringParameter("cwd");
            Integer timeoutMs = context.getIntegerParameter("timeout");

            if (command == null || command.trim().isEmpty()) {
                return ToolResult.invalidInput(getToolId(), getName(), "命令不能为空");
            }

            // 安全验证
            String securityError = validateCommandSecurity(command, cwd);
            if (securityError != null) {
                logger.warn("命令安全验证失败: {} - {}", command, securityError);
                return ToolResult.securityViolation(getToolId(), getName(), securityError);
            }

            // 设置超时时间
            long timeout = timeoutMs != null ? timeoutMs : DEFAULT_TIMEOUT_MS;

            try {
                // 构建进程
                ProcessBuilder pb = buildProcess(command, cwd);
                pb.redirectErrorStream(true); // 合并标准输出和错误输出

                logger.info("执行命令: {} (工作目录: {})", sanitizeForLog(command), cwd);

                // 启动进程
                Process process = pb.start();

                // 读取输出
                StringBuilder output = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (output.length() > 0) {
                            output.append("\n");
                        }
                        output.append(line);

                        // 检查输出大小
                        if (output.length() > MAX_OUTPUT_SIZE) {
                            process.destroyForcibly();
                            return ToolResult.failure(getToolId(), getName(),
                                    String.format("输出超过最大限制 (%d bytes)", MAX_OUTPUT_SIZE),
                                    System.currentTimeMillis() - startTime);
                        }
                    }
                }

                // 等待进程完成
                boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    return ToolResult.timeout(getToolId(), getName(), timeout);
                }

                int exitCode = process.exitValue();
                long executionTime = System.currentTimeMillis() - startTime;

                // 构建结果
                CommandResult result = new CommandResult();
                result.setCommand(sanitizeForLog(command));
                result.setOutput(output.toString());
                result.setExitCode(exitCode);
                result.setExecutionTimeMs(executionTime);

                if (exitCode == 0) {
                    logger.debug("命令执行成功: {} (退出码: {}, 耗时: {}ms)",
                            sanitizeForLog(command), exitCode, executionTime);
                    return ToolResult.success(getToolId(), getName(), result, executionTime);
                } else {
                    logger.warn("命令执行失败: {} (退出码: {})", sanitizeForLog(command), exitCode);
                    return ToolResult.failure(getToolId(), getName(),
                            String.format("命令退出码: %d, 输出: %s", exitCode, output),
                            executionTime);
                }

            } catch (IOException | InterruptedException e) {
                logger.error("命令执行异常: {} - {}", sanitizeForLog(command), e.getMessage());
                return ToolResult.failure(getToolId(), getName(),
                        "命令执行异常: " + e.getMessage(),
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 验证命令安全性
     * 
     * @param command 命令
     * @param cwd 工作目录
     * @return 错误信息，null 表示验证通过
     */
    private String validateCommandSecurity(String command, String cwd) {
        // 1. 检查命令是否为空
        if (command == null || command.trim().isEmpty()) {
            return "命令不能为空";
        }

        // 2. 提取基础命令
        String baseCommand = extractBaseCommand(command);
        if (baseCommand == null || baseCommand.isEmpty()) {
            return "无法解析命令";
        }

        // 3. 检查命令白名单
        if (!ALLOWED_COMMANDS.contains(baseCommand.toLowerCase())) {
            return String.format("命令 '%s' 不在允许列表中。允许的命令: %s",
                    baseCommand, ALLOWED_COMMANDS);
        }

        // 4. 检查危险字符
        if (DANGEROUS_PATTERNS.matcher(command).matches()) {
            return "命令包含危险字符（命令注入风险）";
        }

        // 5. 检查工作目录限制
        if (cwd != null && !cwd.trim().isEmpty() && !allowedWorkingDirectories.isEmpty()) {
            Path workingDir = Paths.get(cwd).toAbsolutePath().normalize();
            boolean isAllowed = allowedWorkingDirectories.stream()
                    .anyMatch(allowed -> workingDir.startsWith(Paths.get(allowed).toAbsolutePath().normalize()));
            if (!isAllowed) {
                return "工作目录不在允许范围内";
            }
        }

        return null;
    }

    /**
     * 提取基础命令
     * 
     * @param command 完整命令
     * @return 基础命令
     */
    private String extractBaseCommand(String command) {
        String trimmed = command.trim();
        int spaceIndex = trimmed.indexOf(' ');
        return spaceIndex > 0 ? trimmed.substring(0, spaceIndex) : trimmed;
    }

    /**
     * 构建进程
     * 
     * @param command 命令
     * @param cwd 工作目录
     * @return 进程构建器
     */
    private ProcessBuilder buildProcess(String command, String cwd) {
        String os = System.getProperty("os.name").toLowerCase();
        
        ProcessBuilder pb;
        if (os.contains("win")) {
            // Windows
            pb = new ProcessBuilder("cmd.exe", "/c", command);
        } else {
            // Unix/Linux/Mac
            pb = new ProcessBuilder("/bin/sh", "-c", command);
        }

        if (cwd != null && !cwd.trim().isEmpty()) {
            pb.directory(new java.io.File(cwd));
        }

        return pb;
    }

    /**
     * 清理日志输出，防止日志注入
     * 
     * @param input 输入字符串
     * @return 清理后的字符串
     */
    private String sanitizeForLog(String input) {
        if (input == null) {
            return "null";
        }
        // 移除控制字符和换行符
        return input.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    /**
     * 设置允许的工作目录列表
     * 
     * @param directories 目录列表
     */
    public void setAllowedWorkingDirectories(List<String> directories) {
        this.allowedWorkingDirectories = directories != null ? new ArrayList<>(directories) : new ArrayList<>();
    }

    /**
     * 添加允许的命令到白名单
     * 
     * @param command 命令名称
     */
    public void addAllowedCommand(String command) {
        if (command != null && !command.trim().isEmpty() && !ALLOWED_COMMANDS.contains(command.toLowerCase())) {
            ALLOWED_COMMANDS.add(command.toLowerCase());
        }
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"command\": \"ls -la\",\n" +
               "  \"cwd\": \"/home/user\",\n" +
               "  \"timeout\": 30000\n" +
               "}";
    }

    /**
     * 命令执行结果
     */
    public static class CommandResult {
        private String command;
        private String output;
        private int exitCode;
        private long executionTimeMs;

        public String getCommand() { return command; }
        public void setCommand(String command) { this.command = command; }
        public String getOutput() { return output; }
        public void setOutput(String output) { this.output = output; }
        public int getExitCode() { return exitCode; }
        public void setExitCode(int exitCode) { this.exitCode = exitCode; }
        public long getExecutionTimeMs() { return executionTimeMs; }
        public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
    }
}
