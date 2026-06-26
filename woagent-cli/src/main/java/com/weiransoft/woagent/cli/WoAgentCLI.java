package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.ui.OutputRenderer;
import com.weiransoft.woagent.cli.ui.REPL;

import java.util.Arrays;

/**
 * WoAgent CLI 统一启动类
 * 
 * 支持两种运行模式：
 * 
 * 1. 独立模式 (Standalone) - 默认
 *    java -jar woagent-cli.jar
 *    不连接任何后端服务，仅用于测试 CLI UI 和基本功能
 * 
 * 2. Spring 嵌入式模式 (Spring Boot Embedded)
 *    java -jar woagent-cli.jar --spring
 *    启动完整 Spring Boot 容器（不启动 Web 服务器），
 *    提供 R2DBC、JPA、Agent、Swarm 等所有服务能力
 * 
 * 3. Spring 嵌入式模式 + 指定配置文件
 *    java -jar woagent-cli.jar --spring --profile=production
 * 
 * @since 1.0.0
 */
public class WoAgentCLI {

    private static final String ARG_SPRING = "--spring";
    private static final String ARG_PROFILE_PREFIX = "--profile=";

    public static void main(String[] args) {
        // 检查运行模式
        boolean springMode = Arrays.asList(args).contains(ARG_SPRING);
        String profile = extractProfile(args);

        if (springMode) {
            // Spring 嵌入式模式
            runSpringEmbeddedMode(profile);
        } else {
            // 独立模式
            runStandaloneMode();
        }
    }

    /**
     * Spring 嵌入式模式
     * 启动 Spring Boot 容器并加载所有服务
     */
    private static void runSpringEmbeddedMode(String profile) {
        // 构建启动参数
        String[] springArgs;
        if (profile != null && !profile.isEmpty()) {
            springArgs = new String[]{"--spring.profiles.active=" + profile + ",cli"};
        } else {
            springArgs = new String[]{"--spring.profiles.active=cli"};
        }

        // 委托给 SpringCLIApplication
        SpringCLIApplication.main(springArgs);
    }

    /**
     * 独立模式
     * 不启动 Spring 容器，仅测试 CLI UI 和基本功能
     */
    private static void runStandaloneMode() {
        System.out.println();
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║                                                        ║");
        System.out.println("║              WoAgent CLI - 对话式命令行工具            ║");
        System.out.println("║              Version: 1.0.0                            ║");
        System.out.println("║                                                        ║");
        System.out.println("║  模式: 独立运行 (Standalone Mode)                      ║");
        System.out.println("║                                                        ║");
        System.out.println("║  提示: 使用 --spring 参数启用 Spring 嵌入式模式        ║");
        System.out.println("║  示例: java -jar woagent-cli.jar --spring              ║");
        System.out.println("║                                                        ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");
        System.out.println();

        OutputRenderer renderer = new OutputRenderer();
        renderer.renderInfo("WoAgent CLI 独立模式启动中...");
        renderer.renderInfo("");

        try {
            REPL repl = new REPL(null, new com.weiransoft.woagent.cli.config.CLIProperties());
            renderer.renderSuccess("CLI 初始化完成！");
            renderer.renderInfo("");

            System.out.println();
            renderer.renderInfo("按 Enter 开始交互式会话...");
            System.in.read();

            repl.start();

        } catch (Exception e) {
            renderer.renderError("CLI 启动失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 从命令行参数中提取 profile 值
     * 
     * @param args 命令行参数
     * @return profile 名称，如果没有指定则返回 null
     */
    private static String extractProfile(String[] args) {
        for (String arg : args) {
            if (arg.startsWith(ARG_PROFILE_PREFIX)) {
                return arg.substring(ARG_PROFILE_PREFIX.length());
            }
        }
        return null;
    }
}