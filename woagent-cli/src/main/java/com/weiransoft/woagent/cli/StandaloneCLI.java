package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.ui.OutputRenderer;

/**
 * WoAgent CLI 独立启动类
 *
 * 此模式不依赖完整的 Spring 上下文，可用于：
 * - 测试 CLI 基本功能
 * - 查看帮助信息
 * - 验证 CLI 框架可用性
 *
 * 【独立模式功能限制说明】
 * 独立模式下以下功能不可用（需要 Spring Boot 完整模式）：
 * 1. 智能体交互：Clara 对话、LLM 推理、动态规划
 * 2. 任务管理：创建/列出/完成任务、任务列表查看
 * 3. 团队协作：创建团队、加入团队、团队对话、成员查看
 * 4. 技能执行：技能列表、技能搜索、技能调用
 * 5. 工具调用：工具列表、工具搜索、工具执行
 * 6. 工作流管理：工作流列表、启动工作流、查看详情
 * 7. 持久化存储：数据库操作、会话管理、配置持久化
 * 8. 网络服务：API 接口调用、Web 搜索、外部集成
 *
 * 【独立模式下可用的命令】
 * 1. help / ? - 查看帮助信息
 * 2. exit / quit / bye - 退出程序
 * 3. clear - 清除屏幕
 *
 * 完整功能需要通过 Spring Boot 完整模式启动
 *
 * @since 1.0.0
 */
public class StandaloneCLI {

    /**
     * 独立模式下不可用的功能列表（用于显示）
     */
    private static final String[] LIMITED_FEATURES = {
        "智能体交互（Clara 对话、LLM 推理）",
        "任务管理（创建/列出/完成任务）",
        "团队协作（创建团队、团队对话）",
        "技能执行（技能列表、技能调用）",
        "工具调用（工具列表、工具执行）",
        "工作流管理（工作流列表、启动工作流）",
        "持久化存储（数据库操作、会话管理）",
        "网络服务（API 接口、Web 搜索）"
    };

    /**
     * 独立模式下可用的命令列表
     */
    private static final String[] AVAILABLE_COMMANDS = {
        "help / ? - 查看帮助信息",
        "exit / quit / bye - 退出程序",
        "clear - 清除屏幕"
    };

    public static void main(String[] args) {
        System.out.println();
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║                                                        ║");
        System.out.println("║              WoAgent CLI - 对话式命令行工具            ║");
        System.out.println("║              独立模式 (Standalone)                    ║");
        System.out.println("║                                                        ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");
        System.out.println();

        OutputRenderer renderer = new OutputRenderer();
        renderer.renderWarning("╔══════════════════════════════════════════════════════════╗");
        renderer.renderWarning("║  [警告] CLI 运行在独立模式，以下功能不可用：            ║");
        renderer.renderWarning("╠══════════════════════════════════════════════════════════╣");
        for (String feature : LIMITED_FEATURES) {
            renderer.renderWarning("║  ✗ " + padRight(feature, 46) + " ║");
        }
        renderer.renderWarning("╠══════════════════════════════════════════════════════════╣");
        renderer.renderWarning("║  [可用命令]                                             ║");
        for (String cmd : AVAILABLE_COMMANDS) {
            renderer.renderWarning("║  ✓ " + padRight(cmd, 46) + " ║");
        }
        renderer.renderWarning("╚══════════════════════════════════════════════════════════╝");
        renderer.renderInfo("");

        if (args.length > 0 && args[0].equals("--help")) {
            renderer.renderHelp();
        } else {
            renderer.renderInfo("可用命令:");
            renderer.renderHelp();
        }

        renderer.renderInfo("");
        renderer.renderWarning("如需完整功能，请使用 Spring Boot 模式启动:");
        System.out.println("  mvn spring-boot:run -pl woagent-app -Dspring-boot.run.profiles=cli");
    }

    /**
     * 右侧填充空格，用于对齐输出
     *
     * @param text 原始文本
     * @param length 目标长度
     * @return 填充后的文本
     */
    private static String padRight(String text, int length) {
        if (text == null) {
            text = "";
        }
        // 中文字符显示宽度约为英文字符的2倍，需要额外处理
        StringBuilder padded = new StringBuilder(text);
        int visualLength = getVisualLength(text);
        int paddingNeeded = length - visualLength;
        while (paddingNeeded-- > 0) {
            padded.append(" ");
        }
        return padded.toString();
    }

    /**
     * 获取文本的视觉显示宽度（中文约占2个字符宽度）
     *
     * @param text 原始文本
     * @return 视觉宽度
     */
    private static int getVisualLength(String text) {
        if (text == null) {
            return 0;
        }
        int length = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS) {
                length += 2;
            } else {
                length += 1;
            }
        }
        return length;
    }
}