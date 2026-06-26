package com.weiransoft.woagent.cli.ui;

import com.weiransoft.woagent.business.agent.planning.ThinkingState;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * CLI 任务模式状态显示器
 * 在后台线程中实时显示任务执行的思考状态
 *
 * 功能：
 * 1. 监听思考状态变化事件
 * 2. 定时刷新显示进度
 * 3. 提供可中断的显示循环
 * 4. 支持流式输出模式
 *
 * @author WoAgent Team
 * @version 1.0.0
 * @since 2026-05-20
 */
public class CLITaskDisplay {

    private final ThinkingState thinkingState;
    private final String sessionId;
    private final AtomicBoolean running;
    private final Instant startTime;
    private final String userInput;

    private static final Duration REFRESH_INTERVAL = Duration.ofMillis(200);

    /**
     * 构造方法
     *
     * @param thinkingState 思考状态实例
     * @param sessionId 会话ID
     * @param userInput 用户输入
     */
    public CLITaskDisplay(ThinkingState thinkingState, String sessionId, String userInput) {
        this.thinkingState = thinkingState;
        this.sessionId = sessionId;
        this.userInput = userInput;
        this.running = new AtomicBoolean(true);
        this.startTime = Instant.now();
    }

    /**
     * 启动状态显示循环
     * 在独立线程中运行，定期刷新显示
     */
    public void startDisplayLoop() {
        Thread displayThread = new Thread(this::runDisplayLoop, "CLI-TaskDisplay");
        displayThread.setDaemon(true);
        displayThread.start();
    }

    /**
     * 停止状态显示
     */
    public void stop() {
        running.set(false);
        clearLine();
    }

    /**
     * 显示循环主体
     */
    private void runDisplayLoop() {
        ClaudeStyleRenderer.renderThinkingHeader();

        while (running.get()) {
            try {
                // 获取当前会话
                ThinkingState.ThinkingSession session = thinkingState.getSession(sessionId);

                if (session == null) {
                    // 会话不存在或已完成，退出显示循环
                    break;
                }

                // 计算已用时间
                long elapsedMs = Duration.between(startTime, Instant.now()).toMillis();

                // 获取当前状态
                ThinkingState.State state = session.getCurrentState();
                String stateName = state != null ? state.getDisplayName() : "未知";

                // 获取进度
                int totalSteps = session.getTotalSteps();
                int completedSteps = session.getCompletedSteps();

                // 获取当前活动
                String currentActivity = "";
                if (!session.getEvents().isEmpty()) {
                    ThinkingState.ThinkingEvent lastEvent =
                        session.getEvents().get(session.getEvents().size() - 1);
                    currentActivity = lastEvent.getMessage();
                }

                // 渲染状态详情
                renderCurrentState(stateName, completedSteps, totalSteps, currentActivity, elapsedMs);

                // 检查是否完成
                if (state == ThinkingState.State.COMPLETED ||
                    state == ThinkingState.State.ERROR) {
                    // 短暂延迟后退出，确保最终状态已显示
                    Thread.sleep(300);
                    clearLine();
                    break;
                }

                // 等待下次刷新
                Thread.sleep(REFRESH_INTERVAL.toMillis());

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                // 忽略显示错误
                break;
            }
        }
    }

    /**
     * 渲染当前状态
     */
    private void renderCurrentState(
            String stateName,
            int completedSteps,
            int totalSteps,
            String currentActivity,
            long elapsedMs) {

        // 清除当前行
        clearLine();

        // 构建状态字符串
        StringBuilder sb = new StringBuilder();

        // 状态 emoji 和名称
        sb.append(getStateEmoji(stateName));
        sb.append(" ").append(ClaudeStyleRenderer.BOLD).append(stateName).append(ClaudeStyleRenderer.RESET);

        // 进度条
        if (totalSteps > 0) {
            sb.append(" ");
            double progress = (double) completedSteps / totalSteps;
            int barWidth = 20;
            int filled = (int) (progress * barWidth);

            sb.append("[");
            for (int i = 0; i < barWidth; i++) {
                if (i < filled) {
                    sb.append(ClaudeStyleRenderer.BRIGHT_GREEN).append("█").append(ClaudeStyleRenderer.RESET);
                } else {
                    sb.append(ClaudeStyleRenderer.BRIGHT_BLACK).append("░").append(ClaudeStyleRenderer.RESET);
                }
            }
            sb.append("]");
            sb.append(String.format(" %d/%d", completedSteps, totalSteps));
        }

        // 当前活动
        if (currentActivity != null && !currentActivity.isEmpty()) {
            sb.append(" | ").append(ClaudeStyleRenderer.DIM);
            if (currentActivity.length() > 30) {
                sb.append(currentActivity, 0, 27).append("...");
            } else {
                sb.append(currentActivity);
            }
            sb.append(ClaudeStyleRenderer.RESET);
        }

        // 耗时
        sb.append(" | ").append(ClaudeStyleRenderer.BLUE);
        sb.append(formatDuration(elapsedMs));
        sb.append(ClaudeStyleRenderer.RESET);

        // 输出到控制台
        System.out.print("\r" + sb.toString());
        System.out.flush();
    }

    /**
     * 获取状态的 emoji
     */
    private String getStateEmoji(String state) {
        return switch (state.toUpperCase()) {
            case "待命中", "IDLE" -> ClaudeStyleRenderer.CYAN + "💤" + ClaudeStyleRenderer.RESET;
            case "分析中", "ANALYZING" -> ClaudeStyleRenderer.BLUE + "🔍" + ClaudeStyleRenderer.RESET;
            case "规划中", "PLANNING" -> ClaudeStyleRenderer.MAGENTA + "📋" + ClaudeStyleRenderer.RESET;
            case "选择工具", "SELECTING_TOOLS" -> ClaudeStyleRenderer.YELLOW + "🔧" + ClaudeStyleRenderer.RESET;
            case "执行中", "EXECUTING" -> ClaudeStyleRenderer.YELLOW + "⚙️" + ClaudeStyleRenderer.RESET;
            case "协作中", "COLLABORATING" -> ClaudeStyleRenderer.CYAN + "👥" + ClaudeStyleRenderer.RESET;
            case "已完成", "COMPLETED" -> ClaudeStyleRenderer.GREEN + "✅" + ClaudeStyleRenderer.RESET;
            case "错误", "ERROR" -> ClaudeStyleRenderer.RED + "❌" + ClaudeStyleRenderer.RESET;
            default -> ClaudeStyleRenderer.WHITE + "❓" + ClaudeStyleRenderer.RESET;
        };
    }

    /**
     * 格式化时间
     */
    private String formatDuration(long ms) {
        if (ms < 1000) {
            return String.format("%dms", ms);
        } else if (ms < 60000) {
            return String.format("%.1fs", ms / 1000.0);
        } else {
            long minutes = ms / 60000;
            long seconds = (ms % 60000) / 1000;
            return String.format("%dm%ds", minutes, seconds);
        }
    }

    /**
     * 清除当前行
     */
    private void clearLine() {
        System.out.print("\r");
        System.out.print(" ".repeat(80));
        System.out.print("\r");
        System.out.flush();
    }

    /**
     * 显示最终结果
     */
    public void showFinalResult(boolean success, long totalElapsedMs) {
        clearLine();

        if (success) {
            System.out.println(ClaudeStyleRenderer.GREEN + "✅ " + ClaudeStyleRenderer.RESET +
                ClaudeStyleRenderer.BOLD + "任务完成" + ClaudeStyleRenderer.RESET +
                " - " + ClaudeStyleRenderer.DIM + "耗时: " +
                ClaudeStyleRenderer.BLUE + formatDuration(totalElapsedMs) +
                ClaudeStyleRenderer.RESET);
        } else {
            System.out.println(ClaudeStyleRenderer.RED + "❌ " + ClaudeStyleRenderer.RESET +
                ClaudeStyleRenderer.BOLD + "任务失败" + ClaudeStyleRenderer.RESET +
                " - " + ClaudeStyleRenderer.DIM + "耗时: " +
                ClaudeStyleRenderer.BLUE + formatDuration(totalElapsedMs) +
                ClaudeStyleRenderer.RESET);
        }

        System.out.flush();
    }
}
