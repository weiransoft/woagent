package com.weiransoft.woagent.cli.ui;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.config.CLIProperties;
import com.weiransoft.woagent.cli.intent.ClaraIntent;
import com.weiransoft.woagent.cli.intent.Intent;
import com.weiransoft.woagent.cli.intent.IntentRecognizer;
import com.weiransoft.woagent.cli.intent.RecognitionResult;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.reader.EndOfFileException;
import org.jline.reader.ParsedLine;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * REPL (Read-Eval-Print Loop) 主循环
 * CLI 交互式解释器
 *
 * 设计参考: Claude CLI REPL + JLine3
 *
 * 特性:
 * - 友好的错误提示，不暴露堆栈信息
 * - 异步错误日志写入
 * - 自动化思考状态显示
 *
 * 【独立模式功能限制】
 * 当 serviceBridge 为 null（独立模式）时，以下功能不可用：
 * - 智能体交互：Clara 对话、LLM 推理
 * - 任务管理：创建/列出/完成任务
 * - 团队协作：创建团队、团队对话、成员管理
 * - 技能执行：技能列表、技能搜索、技能调用
 * - 工具调用：工具列表、工具搜索、工具执行
 * - 工作流管理：启动工作流、查看详情
 * - 持久化存储：数据库操作、会话管理
 * - 网络服务：API 接口、Web 搜索
 * 仅可用：help、exit、clear 等本地命令
 *
 * @since 1.0.0
 */
public class REPL implements AutoCloseable {

    /**
     * 独立模式下不可用的功能描述（用于显示警告）
     */
    private static final String[] STANDALONE_LIMITED_FEATURES = {
        "智能体交互（Clara 对话、LLM 推理、动态规划）",
        "任务管理（创建/列出/完成任务）",
        "团队协作（创建团队、团队对话、成员管理）",
        "技能执行（技能列表、技能搜索、技能调用）",
        "工具调用（工具列表、工具搜索、工具执行）",
        "工作流管理（启动工作流、查看详情）",
        "持久化存储（数据库操作、会话管理）",
        "网络服务（API 接口、Web 搜索）"
    };

    private final ServiceBridge serviceBridge;
    private final IntentRecognizer intentRecognizer;
    private final OutputRenderer renderer;
    private final REPLStateMachine stateMachine;
    private final CLIProperties properties;

    private LineReader lineReader;
    private volatile boolean running = true;

    /** 对话模式下消息的最大长度限制（字符数） */
    private static final int MAX_CHAT_MESSAGE_LENGTH = 4000;

    /** 通用命令输入的最大长度限制（字符数） */
    private static final int MAX_COMMAND_INPUT_LENGTH = 2000;

    private static final String LOG_DIR = "logs/cli";
    private static final DateTimeFormatter LOG_DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final BlockingQueue<LogEntry> errorLogQueue = new LinkedBlockingQueue<>();
    private final ExecutorService logWriterExecutor = Executors.newSingleThreadExecutor();

    /**
     * 构造函数
     *
     * @param serviceBridge 服务桥接器（可以为 null，独立模式下）
     * @param properties CLI 配置属性
     */
    public REPL(ServiceBridge serviceBridge, CLIProperties properties) {
        this.serviceBridge = serviceBridge;
        this.intentRecognizer = new IntentRecognizer();
        this.renderer = new OutputRenderer();
        this.stateMachine = new REPLStateMachine();
        this.properties = properties;

        // 如果是独立模式（serviceBridge 为 null），显示详细的功能限制警告
        if (serviceBridge == null) {
            displayStandaloneModeWarning();
        }

        startAsyncLogWriter();
    }

    /**
     * 显示独立模式功能限制警告
     * 详细列出不可用的功能和可用的命令，帮助用户理解受限范围
     */
    private void displayStandaloneModeWarning() {
        System.err.println();
        System.err.println("╔══════════════════════════════════════════════════════════╗");
        System.err.println("║  [警告] CLI 运行在独立模式，以下功能不可用：            ║");
        System.err.println("╠══════════════════════════════════════════════════════════╣");
        for (String feature : STANDALONE_LIMITED_FEATURES) {
            System.err.println("║  ✗ " + padRightForDisplay(feature, 46) + " ║");
        }
        System.err.println("╠══════════════════════════════════════════════════════════╣");
        System.err.println("║  [可用命令] help, exit, clear                           ║");
        System.err.println("║  使用完整模式: mvn spring-boot:run                     ║");
        System.err.println("╚══════════════════════════════════════════════════════════╝");
        System.err.println();
    }

    /**
     * 右侧填充空格，用于对齐显示
     *
     * @param text 原始文本
     * @param targetLength 目标视觉宽度
     * @return 填充后的文本
     */
    private static String padRightForDisplay(String text, int targetLength) {
        if (text == null) {
            text = "";
        }
        StringBuilder sb = new StringBuilder(text);
        int visualLen = getDisplayWidth(text);
        int padding = targetLength - visualLen;
        while (padding-- > 0) {
            sb.append(" ");
        }
        return sb.toString();
    }

    /**
     * 获取文本的显示宽度（中文字符约占2个字符宽度）
     *
     * @param text 原始文本
     * @return 显示宽度
     */
    private static int getDisplayWidth(String text) {
        if (text == null) {
            return 0;
        }
        int width = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
                Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION) {
                width += 2;
            } else {
                width += 1;
            }
        }
        return width;
    }

    /**
     * 启动 REPL
     */
    public void start() {
        try {
            Terminal terminal = TerminalBuilder.builder()
                .jna(true)
                .jansi(true)
                .dumb(true)
                .build();

            lineReader = LineReaderBuilder.builder()
                .terminal(terminal)
                .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                .variable(LineReader.HISTORY_FILE, properties.getHistoryFile())
                .completer(new CLICompleter())
                .build();

            printBanner();
            enterLoop();

        } catch (IOException e) {
            logError("REPL初始化", e);
            renderer.renderError("抱歉，终端初始化失败，请检查终端配置");
        }
    }

    /**
     * 主循环
     */
    private void enterLoop() {
        while (running) {
            try {
                String prompt = stateMachine.getPrompt();
                String input = lineReader.readLine(prompt);

                if (input == null) {
                    break;
                }

                processInput(input);

            } catch (UserInterruptException e) {
                handleInterrupt();
            } catch (EndOfFileException e) {
                handleEOF();
            } catch (Exception e) {
                handleException("处理输入", e);
            }
        }
    }

    /**
     * 处理输入
     *
     * @param input 用户输入
     */
    private void processInput(String input) {
        try {
            input = InputValidator.validateInput(input);

            if (isExitCommand(input)) {
                running = false;
                renderer.renderSuccess("再见！");
                return;
            }

            if (isClearCommand(input)) {
                clearScreen();
                return;
            }

            if (isHelpCommand(input)) {
                renderer.renderHelp();
                return;
            }

            if (stateMachine.isInSwarmChat()) {
                processSwarmChatInput(input);
                return;
            }

            RecognitionResult result = intentRecognizer.recognize(input);

            if (result.isSuccess()) {
                executeIntent(result);
            } else {
                handleFallback(input);
            }
        } catch (Exception e) {
            handleException("处理命令", e);
        }
    }

    /**
     * 处理 Swarm 对话输入
     *
     * @param input 输入
     */
    private void processSwarmChatInput(String input) {
        if (input == null || input.trim().isEmpty()) {
            return;
        }

        // 限制 Swarm 对话消息的最大长度，防止过长的输入导致性能问题
        if (input.length() > MAX_CHAT_MESSAGE_LENGTH) {
            renderer.renderError("消息长度超过限制（最大 " + MAX_CHAT_MESSAGE_LENGTH + " 个字符），"
                + "当前 " + input.length() + " 个字符，请缩短后重试");
            return;
        }

        if (input.equalsIgnoreCase("back") || input.equalsIgnoreCase("exit")) {
            stateMachine.exitCurrentMode();
            renderer.renderSuccess("已退出 Swarm 对话模式");
            return;
        }

        // 检查 serviceBridge 是否可用
        if (serviceBridge == null) {
            renderer.renderError("Swarm 功能在独立模式下不可用，请使用完整模式启动");
            return;
        }

        String swarmId = stateMachine.getCurrentSwarmId().orElse(null);
        if (swarmId != null) {
            try {
                renderer.renderThinking("正在发送消息到 Swarm...");
                var result = serviceBridge.getSwarmBridge()
                    .sendMessage(swarmId, input, "cli-user")
                    .block();

                renderer.renderSuccess("✓ 消息已发送");
                if (result != null) {
                    renderer.renderMessage(result);
                }
            } catch (Exception e) {
                handleException("发送Swarm消息", e);
            }
        }
    }

    /**
     * 执行意图
     * 使用同步阻塞方式确保命令执行顺序正确，
     * 避免异步 subscribe() 导致下一条提示符提前出现的时序问题
     *
     * @param result 识别结果
     */
    private void executeIntent(RecognitionResult result) {
        long startTime = System.currentTimeMillis();

        try {
            Intent intent = result.getIntent();

            // 检查 serviceBridge 是否可用（独立模式检查）
            if (serviceBridge == null && requiresServiceBridge(intent)) {
                renderer.renderError("此功能需要完整模式，请使用 Spring Boot 模式启动");
                return;
            }

            // 显示处理中
            if (intent instanceof ClaraIntent) {
                // 聊天模式下不显示思考过程，直接等待结果
            } else {
                renderer.renderThinking("正在处理您的请求...");
            }

            // 使用 block() 同步执行，确保命令按顺序完成后再显示下一条提示符
            Object resultObj = intent.execute(serviceBridge)
                .doOnError(error -> {
                    handleException("执行命令", (Exception) error);
                })
                .block();

            long duration = System.currentTimeMillis() - startTime;

            String res = resultObj != null ? resultObj.toString() : null;

            // Clara 意图使用 Claude 风格渲染
            if (intent instanceof ClaraIntent) {
                // 聊天模式下不显示"思考完成"，直接输出结果
                renderer.renderClaudeStyleResult(res);
            } else if (res != null) {
                renderer.renderResult(res);
            }

            if (properties != null && properties.isVerbose()) {
                renderer.renderExecutionTime(duration);
            }

        } catch (Exception e) {
            handleException("执行命令", e);
        }
    }

    /**
     * 检查意图是否需要 ServiceBridge
     *
     * @param intent 意图
     * @return 是否需要 ServiceBridge
     */
    private boolean requiresServiceBridge(Intent intent) {
        // HelpIntent, ExitIntent, ClearIntent 不需要 ServiceBridge
        return !(intent instanceof com.weiransoft.woagent.cli.intent.HelpIntent ||
                 intent instanceof com.weiransoft.woagent.cli.intent.ExitIntent ||
                 intent instanceof com.weiransoft.woagent.cli.intent.ClearIntent);
    }

    /**
     * 处理无法识别的情况
     *
     * @param input 输入
     */
    private void handleFallback(String input) {
        renderer.renderInfo("💡 您可以:");
        renderer.renderInfo("  • 使用自然语言描述您的需求，Clara 会帮您理解");
        renderer.renderInfo("  • 输入 'help' 查看所有可用命令");
        renderer.renderInfo("  • 使用 'list tasks' 查看任务列表");
    }

    /**
     * 处理中断信号 (Ctrl+C)
     */
    private void handleInterrupt() {
        if (stateMachine.isInSwarmChat()) {
            renderer.renderInfo("📌 输入 'back' 退出 Swarm 对话模式");
        } else {
            renderer.renderInfo("📌 按 Ctrl+D 退出，或输入 'exit'");
        }
    }

    /**
     * 处理 EOF 信号 (Ctrl+D)
     */
    private void handleEOF() {
        running = false;
        renderer.renderSuccess("再见！");
    }

    /**
     * 统一异常处理
     *
     * @param context 异常上下文
     * @param e 异常
     */
    private void handleException(String context, Exception e) {
        logError(context, e);

        String friendlyMessage = getFriendlyErrorMessage(e);
        renderer.renderError("抱歉，" + friendlyMessage);

        renderer.renderInfo("如果问题持续存在，请查看错误日志: " + LOG_DIR);
    }

    /**
     * 获取友好的错误消息
     * 避免泄露内部实现细节
     *
     * @param e 异常
     * @return 友好错误消息
     */
    private String getFriendlyErrorMessage(Exception e) {
        String message = e.getMessage();

        if (message == null || message.isEmpty()) {
            return "发生了未知错误";
        }

        // 连接相关错误
        if (message.contains("Connection") || message.contains("connect") ||
            message.contains("ConnectException") || message.contains("UnknownHost")) {
            return "无法连接到服务，请检查网络";
        }

        // 超时错误
        if (message.contains("Timeout") || message.contains("timeout") ||
            message.contains("timed out")) {
            return "请求超时，请稍后重试";
        }

        // 空指针或服务不可用
        if (message.contains("NullPointer") || message.contains("null") ||
            e instanceof NullPointerException) {
            return "服务暂时不可用，请稍后重试";
        }

        // 认证相关错误
        if (message.contains("Authentication") || message.contains("auth") ||
            message.contains("Unauthorized") || message.contains("401")) {
            return "认证失败，请检查配置";
        }

        // 权限相关错误
        if (message.contains("Permission") || message.contains("Forbidden") ||
            message.contains("403") || message.contains("Access denied")) {
            return "权限不足，请联系管理员";
        }

        // 数据库相关错误
        if (message.contains("Database") || message.contains("JDBC") ||
            message.contains("SQL") || message.contains("SQLException")) {
            return "数据库操作失败，请稍后重试";
        }

        // 参数错误
        if (message.contains("IllegalArgument") || message.contains("Invalid") ||
            e instanceof IllegalArgumentException) {
            return "输入参数无效，请检查命令格式";
        }

        // 资源不存在
        if (message.contains("NotFound") || message.contains("not found") ||
            message.contains("404") || message.contains("does not exist")) {
            return "请求的资源不存在";
        }

        // 服务器错误
        if (message.contains("500") || message.contains("Internal Server Error") ||
            message.contains("ServerError")) {
            return "服务器内部错误，请稍后重试";
        }

        // 限流错误
        if (message.contains("Too Many Requests") || message.contains("429") ||
            message.contains("Rate limit")) {
            return "请求过于频繁，请稍后重试";
        }

        // 默认错误消息（不暴露具体异常信息）
        return "处理您的请求时遇到问题";
    }

    /**
     * 打印横幅
     */
    private void printBanner() {
        String buildTime = getBuildTimestamp();

        System.out.println();
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║                                                        ║");
        System.out.println("║              WoAgent CLI - 智能命令行助手              ║");
        System.out.println("║              由 Clara 智能体驱动                       ║");
        System.out.println("║              Version: 1.0.0                            ║");
        System.out.println("║              Build: " + buildTime + "          ║");
        System.out.println("║                                                        ║");
        System.out.println("║  可用命令示例:                                       ║");
        System.out.println("║  • '帮我创建一个任务'                                 ║");
        System.out.println("║  • '列出所有任务'                                     ║");
        System.out.println("║  • '创建一个团队'                                     ║");
        System.out.println("║  • 'help' 查看更多命令                               ║");
        System.out.println("║                                                        ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");
        System.out.println();
    }

    /**
     * 获取构建时间戳
     */
    private String getBuildTimestamp() {
        try {
            java.io.InputStream inputStream = getClass().getClassLoader().getResourceAsStream("META-INF/build-info.properties");
            if (inputStream != null) {
                java.util.Properties properties = new java.util.Properties();
                properties.load(inputStream);
                String buildTime = properties.getProperty("build.time", "");
                if (!buildTime.isEmpty()) {
                    return buildTime;
                }
            }
        } catch (Exception e) {
            // 忽略
        }
        return java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    /**
     * 清除屏幕
     */
    private void clearScreen() {
        System.out.print("\033[2J\033[H");
        System.out.flush();
    }

    /**
     * 检查是否为退出命令
     */
    private boolean isExitCommand(String input) {
        String lower = input.trim().toLowerCase();
        return lower.equals("exit") || lower.equals("quit") || lower.equals("bye");
    }

    /**
     * 检查是否为清除命令
     */
    private boolean isClearCommand(String input) {
        return input.trim().toLowerCase().equals("clear");
    }

    /**
     * 检查是否为帮助命令
     */
    private boolean isHelpCommand(String input) {
        String lower = input.trim().toLowerCase();
        return lower.equals("help") || lower.equals("?");
    }

    /**
     * 进入 Swarm 对话模式
     *
     * @param swarmId Swarm ID
     */
    public void enterSwarmChat(String swarmId) {
        stateMachine.enterSwarmChat(swarmId);
    }

    /**
     * 关闭 REPL
     */
    @Override
    public void close() {
        running = false;

        // 等待日志队列清空并关闭日志写入器
        try {
            // 等待队列中的日志写入完成
            logWriterExecutor.shutdown();
            if (!logWriterExecutor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                // 如果超时，强制关闭
                logWriterExecutor.shutdownNow();
                System.err.println("[警告] 部分日志可能未写入完成");
            }
        } catch (InterruptedException e) {
            logWriterExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 启动异步日志写入器
     */
    private void startAsyncLogWriter() {
        File logDir = new File(LOG_DIR);
        if (!logDir.exists()) {
            logDir.mkdirs();
        }

        logWriterExecutor.submit(() -> {
            File logFile = new File(logDir, "cli-errors-" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".log");

            while (running || !errorLogQueue.isEmpty()) {
                try {
                    // 使用阻塞队列的 take() 方法替代忙等待
                    LogEntry entry = errorLogQueue.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (entry != null) {
                        writeLogEntry(logFile, entry);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    System.err.println("写入日志失败: " + e.getMessage());
                }
            }
        });
    }

    /**
     * 记录错误到队列
     *
     * @param context 上下文
     * @param e 异常
     */
    private void logError(String context, Exception e) {
        StringBuilder sb = new StringBuilder();
        sb.append("【").append(LocalDateTime.now().format(LOG_DATE_FORMAT)).append("】\n");
        sb.append("上下文: ").append(sanitizeSensitiveData(context)).append("\n");
        sb.append("异常类型: ").append(e.getClass().getName()).append("\n");
        sb.append("异常消息: ").append(sanitizeSensitiveData(e.getMessage())).append("\n");
        sb.append("堆栈跟踪:\n");

        for (StackTraceElement element : e.getStackTrace()) {
            if (element.getClassName().startsWith("com.weiransoft.woagent")) {
                sb.append("  at ").append(element.toString()).append("\n");
            }
        }

        errorLogQueue.offer(new LogEntry(sb.toString(), e));
    }

    /**
     * 脱敏敏感数据
     * 检测并替换密码、API密钥、令牌等敏感信息
     */
    private String sanitizeSensitiveData(String text) {
        if (text == null) {
            return "";
        }

        String sanitized = text;

        // 脱敏密码相关
        sanitized = sanitized.replaceAll("(?i)(password|pwd|passwd)\\s*[=:]\\s*[^\\s]+", "$1=***");

        // 脱敏 API 密钥
        sanitized = sanitized.replaceAll("(?i)(api[_-]?key|apikey|access[_-]?key)\\s*[=:]\\s*[^\\s]+", "$1=***");

        // 脱敏令牌
        sanitized = sanitized.replaceAll("(?i)(token|auth|authorization|bearer)\\s*[=:]\\s*[^\\s]+", "$1=***");

        // 脱敏密钥
        sanitized = sanitized.replaceAll("(?i)(secret|private[_-]?key)\\s*[=:]\\s*[^\\s]+", "$1=***");

        // 脱敏 JWT 令牌（eyJ 开头的长字符串）
        sanitized = sanitized.replaceAll("eyJ[A-Za-z0-9_-]{20,}", "eyJ***");

        // 脱敏看起来像密钥的长字符串（32+ 个字母数字字符）
        sanitized = sanitized.replaceAll("\\b[A-Za-z0-9]{32,}\\b", "***");

        // 脱敏 URL 中的凭证 (https://user:pass@example.com)
        sanitized = sanitized.replaceAll("(https?://)[^:@\\s]+:[^@\\s]+@", "$1***:***@");

        // 脱敏环境变量格式 (export API_KEY=xxx, set API_KEY=xxx)
        sanitized = sanitized.replaceAll("(?i)(export|set)\\s+(\\w*(?:key|token|secret|password|pwd)\\w*)\\s*=\\s*[^\\s]+", "$1 $2=***");

        // 脱敏 JSON 格式 ({"apiKey": "xxx"}, "password":"xxx")
        sanitized = sanitized.replaceAll("(?i)([\"'](?:api[_-]?key|password|pwd|token|secret|auth)[\"']\\s*:\\s*[\"'])[^\"']+([\"'])", "$1***$2");

        // 脱敏 XML/HTML 属性 (password="xxx")
        sanitized = sanitized.replaceAll("(?i)((?:password|token|key|secret)\\s*=\\s*[\"'])[^\"']+([\"'])", "$1***$2");

        // 脱敏 Base64 编码的凭证（通常很长）
        sanitized = sanitized.replaceAll("(?i)(basic|bearer)\\s+[A-Za-z0-9+/]{40,}={0,2}", "$1 ***");

        return sanitized;
    }

    /**
     * 写入日志条目到文件
     *
     * @param file 日志文件
     * @param entry 日志条目
     */
    private synchronized void writeLogEntry(File file, LogEntry entry) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(file, true))) {
            writer.println(entry.message);
            writer.println("=".repeat(60));
            writer.println();
        } catch (IOException e) {
            System.err.println("无法写入日志文件: " + e.getMessage());
        }
    }

    /**
     * 日志条目
     */
    private static class LogEntry {
        final String message;

        LogEntry(String message, Exception exception) {
            this.message = message;
        }
    }

    /**
     * REPL 内部类：CLI 自动补全器
     */
    private class CLICompleter implements Completer {
        @Override
        public void complete(LineReader reader, ParsedLine line, java.util.List<Candidate> candidates) {
            String current = line.word();

            String[] commands = {"help", "exit", "clear", "create task", "list tasks",
                "swarm chat", "swarm list", "skill list", "workflow list"};

            for (String cmd : commands) {
                if (cmd.startsWith(current.toLowerCase())) {
                    candidates.add(new Candidate(cmd, cmd, "WoAgent CLI 命令", null, null, null, true));
                }
            }
        }
    }
}