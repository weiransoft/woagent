package com.weiransoft.woagent.cli.ui;

/**
 * Claude 风格的 CLI UI 渲染器
 * 提供丰富的终端输出体验，参考 Claude CLI 的展现机制
 *
 * 核心特性：
 * 1. 工具调用反馈 - 📖 Reading、✏️ Editing、🔍 Searching 等
 * 2. 思考状态显示 - 实时显示智能体的思考过程
 * 3. Markdown 渲染 - 支持代码高亮、标题、列表等
 * 4. 进度条显示 - 带 emoji 的进度指示器
 * 5. 状态行 - 底部状态栏显示上下文、成本等信息
 *
 * @author WoAgent Team
 * @version 1.0.0
 * @since 2026-05-20
 */
public class ClaudeStyleRenderer {

    // ANSI 颜色代码
    public static final String RESET = "\033[0m";
    public static final String BOLD = "\033[1m";
    public static final String DIM = "\033[2m";
    public static final String ITALIC = "\033[3m";
    public static final String UNDERLINE = "\033[4m";

    // 前景色
    public static final String BLACK = "\033[30m";
    public static final String RED = "\033[31m";
    public static final String GREEN = "\033[32m";
    public static final String YELLOW = "\033[33m";
    public static final String BLUE = "\033[34m";
    public static final String MAGENTA = "\033[35m";
    public static final String CYAN = "\033[36m";
    public static final String WHITE = "\033[37m";

    // 亮色
    public static final String BRIGHT_BLACK = "\033[90m";
    public static final String BRIGHT_RED = "\033[91m";
    public static final String BRIGHT_GREEN = "\033[92m";
    public static final String BRIGHT_YELLOW = "\033[93m";
    public static final String BRIGHT_BLUE = "\033[94m";
    public static final String BRIGHT_MAGENTA = "\033[95m";
    public static final String BRIGHT_CYAN = "\033[96m";
    public static final String BRIGHT_WHITE = "\033[97m";

    // 背景色
    public static final String BG_BLACK = "\033[40m";
    public static final String BG_RED = "\033[41m";
    public static final String BG_GREEN = "\033[42m";
    public static final String BG_YELLOW = "\033[43m";
    public static final String BG_BLUE = "\033[44m";
    public static final String BG_MAGENTA = "\033[45m";
    public static final String BG_CYAN = "\033[46m";
    public static final String BG_WHITE = "\033[47m";

    // ============================================================================
    // 工具调用反馈
    // ============================================================================

    /**
     * 渲染文件读取操作
     * 格式：📖 Reading file: path
     */
    public static void renderFileRead(String filePath) {
        System.out.println();
        System.out.println(BLUE + "📖 " + RESET + DIM + "Reading file: " + RESET + CYAN + filePath + RESET);
        System.out.flush();
    }

    /**
     * 渲染文件写入操作
     * 格式：✏️ Writing file: path
     */
    public static void renderFileWrite(String filePath) {
        System.out.println();
        System.out.println(GREEN + "✏️ " + RESET + DIM + "Writing file: " + RESET + CYAN + filePath + RESET);
        System.out.flush();
    }

    /**
     * 渲染文件编辑操作
     * 格式：✏️ Editing file: path
     */
    public static void renderFileEdit(String filePath) {
        System.out.println();
        System.out.println(YELLOW + "✏️ " + RESET + DIM + "Editing file: " + RESET + CYAN + filePath + RESET);
        System.out.flush();
    }

    /**
     * 渲染搜索操作
     * 格式：🔍 Searching for: query
     */
    public static void renderSearch(String query) {
        System.out.println();
        System.out.println(CYAN + "🔍 " + RESET + DIM + "Searching for: " + RESET + WHITE + query + RESET);
        System.out.flush();
    }

    /**
     * 渲染执行命令操作
     * 格式：⚡ Executing command: command
     */
    public static void renderExecuteCommand(String command) {
        System.out.println();
        System.out.println(MAGENTA + "⚡ " + RESET + DIM + "Executing command: " + RESET + WHITE + command + RESET);
        System.out.flush();
    }

    /**
     * 渲染创建操作
     * 格式：🎨 Creating: name
     */
    public static void renderCreate(String name) {
        System.out.println();
        System.out.println(GREEN + "🎨 " + RESET + DIM + "Creating: " + RESET + WHITE + name + RESET);
        System.out.flush();
    }

    /**
     * 渲染删除操作
     * 格式：🗑️ Deleting: name
     */
    public static void renderDelete(String name) {
        System.out.println();
        System.out.println(RED + "🗑️ " + RESET + DIM + "Deleting: " + RESET + WHITE + name + RESET);
        System.out.flush();
    }

    /**
     * 渲染完成任务
     * 格式：✅ Completed: name
     */
    public static void renderComplete(String name) {
        System.out.println();
        System.out.println(GREEN + "✅ " + RESET + DIM + "Completed: " + RESET + WHITE + name + RESET);
        System.out.flush();
    }

    /**
     * 渲染失败操作
     * 格式：❌ Failed: reason
     */
    public static void renderFailed(String reason) {
        System.out.println();
        System.out.println(RED + "❌ " + RESET + DIM + "Failed: " + RESET + WHITE + reason + RESET);
        System.out.flush();
    }

    /**
     * 渲染警告
     * 格式：⚠️ Warning: message
     */
    public static void renderWarning(String message) {
        System.out.println();
        System.out.println(YELLOW + "⚠️ " + RESET + DIM + "Warning: " + RESET + WHITE + message + RESET);
        System.out.flush();
    }

    // ============================================================================
    // 思考状态显示
    // ============================================================================

    /**
     * 渲染思考状态头部
     */
    public static void renderThinkingHeader() {
        System.out.println();
        System.out.println(CYAN + "⏳ " + RESET + BOLD + "Clara 正在思考..." + RESET);
        System.out.flush();
    }

    /**
     * 渲染思考状态步骤
     */
    public static void renderThinkingStep(String step) {
        System.out.print("\r" + CYAN + "  → " + RESET + DIM + step + "..." + RESET + " ".repeat(20));
        System.out.flush();
    }

    /**
     * 渲染思考状态完成
     */
    public static void renderThinkingComplete() {
        System.out.println();
        System.out.println(GREEN + "✓ " + RESET + DIM + "思考完成" + RESET);
    }

    /**
     * 渲染分析状态
     */
    public static void renderAnalyzing(String message) {
        System.out.print("\r" + BLUE + "🔍 " + RESET + "分析中: " + message + "..." + " ".repeat(20));
        System.out.flush();
    }

    /**
     * 渲染规划状态
     */
    public static void renderPlanning(String message) {
        System.out.print("\r" + MAGENTA + "📋 " + RESET + "规划中: " + message + "..." + " ".repeat(20));
        System.out.flush();
    }

    /**
     * 渲染执行状态
     */
    public static void renderExecuting(String message) {
        System.out.print("\r" + YELLOW + "⚙️ " + RESET + "执行中: " + message + "..." + " ".repeat(20));
        System.out.flush();
    }

    // ============================================================================
    // 进度条显示
    // ============================================================================

    /**
     * 渲染进度条
     *
     * @param current 当前进度
     * @param total 总数
     * @param message 进度消息
     */
    public static void renderProgressBar(int current, int total, String message) {
        if (total <= 0) {
            return;
        }

        double progress = (double) current / total;
        int barWidth = 30;
        int filled = (int) (progress * barWidth);

        StringBuilder bar = new StringBuilder();
        bar.append("[");

        for (int i = 0; i < barWidth; i++) {
            if (i < filled) {
                bar.append(BRIGHT_GREEN).append("█").append(RESET);
            } else {
                bar.append(BRIGHT_BLACK).append("░").append(RESET);
            }
        }

        bar.append("] ");
        bar.append(String.format("%3d%%", (int)(progress * 100)));

        if (message != null && !message.isEmpty()) {
            bar.append(" ").append(message);
        }

        System.out.print("\r" + bar.toString() + " ".repeat(20));
        System.out.flush();

        if (current >= total) {
            System.out.println();
        }
    }

    /**
     * 渲染带 emoji 的进度条
     */
    public static void renderProgressWithEmoji(int current, int total, String step, String detail) {
        if (total <= 0) {
            return;
        }

        String emoji = getProgressEmoji(current, total);
        double progress = (double) current / total;

        StringBuilder sb = new StringBuilder();
        sb.append("\r").append(emoji).append(" ");
        sb.append(BOLD).append(step).append(RESET).append(" ");

        // 进度条
        int barWidth = 20;
        int filled = (int) (progress * barWidth);
        sb.append("[");
        for (int i = 0; i < barWidth; i++) {
            if (i < filled) {
                sb.append(BRIGHT_GREEN).append("█").append(RESET);
            } else {
                sb.append(BRIGHT_BLACK).append("░").append(RESET);
            }
        }
        sb.append("] ");
        sb.append(String.format("%d/%d", current, total));

        if (detail != null && !detail.isEmpty()) {
            sb.append(" - ").append(DIM).append(detail).append(RESET);
        }

        System.out.print(sb.toString());
        System.out.flush();

        if (current >= total) {
            System.out.println();
        }
    }

    /**
     * 根据进度获取 emoji
     */
    private static String getProgressEmoji(int current, int total) {
        if (total <= 0) {
            return CYAN + "⚪";
        }
        double progress = (double) current / total;
        if (progress < 0.25) {
            return CYAN + "🟢";
        } else if (progress < 0.5) {
            return YELLOW + "🟡";
        } else if (progress < 0.75) {
            return YELLOW + "🔶";
        } else if (progress < 1.0) {
            return RED + "🟠";
        } else {
            return GREEN + "🟢";
        }
    }

    // ============================================================================
    // Markdown 渲染
    // ============================================================================

    /**
     * 渲染 Markdown 文本（简化版）
     */
    public static void renderMarkdown(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return;
        }

        String[] lines = markdown.split("\n");
        boolean inCodeBlock = false;
        boolean inList = false;

        for (String line : lines) {
            // 代码块处理
            if (line.trim().startsWith("```")) {
                if (inCodeBlock) {
                    // 代码块结束
                    System.out.println(RESET);
                    inCodeBlock = false;
                } else {
                    // 代码块开始
                    System.out.println();
                    System.out.println(DIM + "─".repeat(50) + RESET);
                    System.out.println(BLACK + BG_BLACK);
                    inCodeBlock = true;
                }
                continue;
            }

            if (inCodeBlock) {
                // 代码块内容，带语法高亮提示
                System.out.println("  " + CYAN + line + RESET);
                continue;
            }

            // 标题处理
            if (line.startsWith("# ")) {
                System.out.println();
                System.out.println(BOLD + BRIGHT_CYAN + line.substring(2) + RESET);
                System.out.println(DIM + "─".repeat(Math.min(line.length() - 2, 50)) + RESET);
                continue;
            } else if (line.startsWith("## ")) {
                System.out.println();
                System.out.println(BOLD + CYAN + line.substring(3) + RESET);
                continue;
            } else if (line.startsWith("### ")) {
                System.out.println();
                System.out.println(BOLD + BLUE + line.substring(4) + RESET);
                continue;
            }

            // 列表处理
            if (line.trim().startsWith("- ") || line.trim().startsWith("* ")) {
                if (!inList) {
                    inList = true;
                }
                String content = line.trim().substring(2);
                System.out.println("  " + MAGENTA + "•" + RESET + " " + renderInlineMarkdown(content));
                continue;
            } else if (line.trim().matches("^\\d+\\.\\s.*")) {
                if (!inList) {
                    inList = true;
                }
                String content = line.replaceFirst("^\\d+\\.\\s", "");
                System.out.println("  " + MAGENTA + line.substring(0, line.indexOf('.')) + "." + RESET + " " + renderInlineMarkdown(content));
                continue;
            }

            // 引用处理
            if (line.trim().startsWith("> ")) {
                System.out.println(DIM + "│ " + RESET + ITALIC + line.trim().substring(2) + RESET);
                continue;
            }

            // 分割线
            if (line.trim().matches("^[-*_]{3,}$")) {
                System.out.println(DIM + "─".repeat(50) + RESET);
                continue;
            }

            // 空行
            if (line.trim().isEmpty()) {
                System.out.println();
                inList = false;
                continue;
            }

            // 普通文本
            System.out.println(renderInlineMarkdown(line));
        }

        System.out.println();
        System.out.flush();
    }

    /**
     * 渲染行内 Markdown（支持加粗、斜体、代码等）
     */
    private static String renderInlineMarkdown(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        String result = text;

        // 代码（行内）
        result = result.replaceAll("`([^`]+)`", BRIGHT_GREEN + "$1" + RESET);

        // 加粗
        result = result.replaceAll("\\*\\*([^*]+)\\*\\*", BOLD + "$1" + RESET);
        result = result.replaceAll("__([^_]+)__", BOLD + "$1" + RESET);

        // 斜体
        result = result.replaceAll("\\*([^*]+)\\*", ITALIC + "$1" + RESET);
        result = result.replaceAll("_([^_]+)_", ITALIC + "$1" + RESET);

        // 链接 [text](url)
        result = result.replaceAll("\\[([^\\]]+)\\]\\(([^)]+)\\)", UNDERLINE + BRIGHT_BLUE + "$1" + RESET + " (" + DIM + "$2" + RESET + ")");

        return result;
    }

    // ============================================================================
    // 差异对比显示
    // ============================================================================

    /**
     * 渲染差异（添加行）
     */
    public static void renderDiffAdded(String line) {
        System.out.println(GREEN + "+ " + RESET + WHITE + line + RESET);
    }

    /**
     * 渲染差异（删除行）
     */
    public static void renderDiffRemoved(String line) {
        System.out.println(RED + "- " + RESET + WHITE + line + RESET);
    }

    /**
     * 渲染差异（修改行）
     */
    public static void renderDiffChanged(String oldLine, String newLine) {
        System.out.println(RED + "- " + RESET + WHITE + oldLine + RESET);
        System.out.println(GREEN + "+ " + RESET + WHITE + newLine + RESET);
    }

    // ============================================================================
    // 状态行显示
    // ============================================================================

    /**
     * 渲染状态行
     *
     * @param contextPercent 上下文使用百分比
     * @param cost 当前成本
     * @param model 模型名称
     * @param elapsedTimeMs 已用时间（毫秒）
     */
    public static void renderStatusLine(double contextPercent, double cost, String model, long elapsedTimeMs) {
        StringBuilder sb = new StringBuilder();

        // 上下文百分比（带颜色和进度条）
        String contextColor = getContextColor(contextPercent);
        String contextEmoji = getContextEmoji(contextPercent);
        sb.append(contextColor).append(contextEmoji).append(" ");
        sb.append(String.format("%.0f%%", contextPercent)).append(RESET).append(" ctx | ");

        // 成本
        sb.append(YELLOW).append(String.format("$%.4f", cost)).append(RESET).append(" | ");

        // 时间
        String timeStr = formatDuration(elapsedTimeMs);
        sb.append(BLUE).append(timeStr).append(RESET).append(" | ");

        // 模型
        sb.append(MAGENTA).append("🤖 ").append(model).append(RESET);

        System.out.println();
        System.out.println(DIM + "─".repeat(60) + RESET);
        System.out.println(sb.toString());
        System.out.println(DIM + "─".repeat(60) + RESET);
        System.out.println();
        System.out.flush();
    }

    /**
     * 根据上下文百分比获取颜色
     */
    private static String getContextColor(double percent) {
        if (percent >= 90) {
            return RED;
        } else if (percent >= 70) {
            return YELLOW;
        } else {
            return GREEN;
        }
    }

    /**
     * 根据上下文百分比获取 emoji
     */
    private static String getContextEmoji(double percent) {
        if (percent >= 90) {
            return "🚨";
        } else if (percent >= 70) {
            return "🔥";
        } else if (percent >= 20) {
            return "⚡";
        } else {
            return "🟢";
        }
    }

    /**
     * 格式化时间
     */
    private static String formatDuration(long ms) {
        if (ms < 1000) {
            return String.format("%dms", ms);
        } else if (ms < 60000) {
            return String.format("%.1fs", ms / 1000.0);
        } else {
            long minutes = ms / 60000;
            long seconds = (ms % 60000) / 1000;
            return String.format("%dm %ds", minutes, seconds);
        }
    }

    // ============================================================================
    // 分隔线和边框
    // ============================================================================

    /**
     * 渲染分隔线
     */
    public static void renderDivider() {
        System.out.println(DIM + "─".repeat(60) + RESET);
    }

    /**
     * 渲染标题框
     */
    public static void renderTitleBox(String title) {
        int width = Math.min(title.length() + 4, 58);
        String top = "┌" + "─".repeat(width) + "┐";
        String middle = "│ " + BOLD + CYAN + centerText(title, width) + RESET + " │";
        String bottom = "└" + "─".repeat(width) + "┘";

        System.out.println();
        System.out.println(top);
        System.out.println(middle);
        System.out.println(bottom);
        System.out.println();
        System.out.flush();
    }

    /**
     * 居中文本
     */
    private static String centerText(String text, int width) {
        if (text.length() >= width) {
            return text.substring(0, width);
        }
        int padding = (width - text.length()) / 2;
        return " ".repeat(padding) + text + " ".repeat(width - text.length() - padding);
    }

    // ============================================================================
    // 思考状态详情（完整版）
    // ============================================================================

    /**
     * 渲染思考状态详情
     *
     * @param userInput 用户输入
     * @param currentState 当前状态
     * @param currentStep 当前步骤
     * @param totalSteps 总步骤数
     * @param message 当前消息
     * @param elapsedTimeMs 已用时间
     */
    public static void renderThinkingDetail(
            String userInput,
            String currentState,
            int currentStep,
            int totalSteps,
            String message,
            long elapsedTimeMs) {

        System.out.println();
        System.out.println(CYAN + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" + RESET);

        // 状态标题
        String emoji = getStateEmoji(currentState);
        System.out.println(BOLD + emoji + " " + currentState + RESET);

        // 用户输入
        System.out.println(DIM + "📝 请求: " + RESET + WHITE + truncate(userInput, 50) + RESET);

        // 进度
        if (totalSteps > 0) {
            System.out.print(DIM + "📊 进度: " + RESET);
            double progress = (double) currentStep / totalSteps;
            renderProgressBar(currentStep, totalSteps, null);
        }

        // 当前活动
        if (message != null && !message.isEmpty()) {
            System.out.println(DIM + "🔄 活动: " + RESET + WHITE + message + RESET);
        }

        // 耗时
        System.out.println(DIM + "⏱️ 耗时: " + RESET + BLUE + formatDuration(elapsedTimeMs) + RESET);

        System.out.println(CYAN + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" + RESET);
        System.out.println();
        System.out.flush();
    }

    /**
     * 获取状态的 emoji
     */
    private static String getStateEmoji(String state) {
        return switch (state.toUpperCase()) {
            case "IDLE", "待命中" -> "💤";
            case "ANALYZING", "分析中" -> "🔍";
            case "PLANNING", "规划中" -> "📋";
            case "SELECTING_TOOLS", "选择工具" -> "🔧";
            case "EXECUTING", "执行中" -> "⚙️";
            case "COLLABORATING", "协作中" -> "👥";
            case "COMPLETED", "已完成" -> "✅";
            case "ERROR", "错误" -> "❌";
            default -> "❓";
        };
    }

    /**
     * 截断字符串
     */
    private static String truncate(String str, int maxLength) {
        if (str == null) return "";
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }
}
