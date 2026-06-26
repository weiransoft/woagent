package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.ui.OutputRenderer;
import com.weiransoft.woagent.cli.ui.REPL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;

/**
 * WoAgent CLI Spring Boot 嵌入式启动类
 * 
 * 以嵌入式 Spring Boot 模式启动 CLI，提供完整的 Spring 依赖注入和服务能力。
 * 
 * 特性：
 * - 不启动 Web 服务器（NONE 模式）
 * - 加载完整的 Spring 容器（包括 R2DBC、JPA、Agent、Swarm 等服务）
 * - CLI REPL 可访问所有注入的服务
 * - 支持生产环境配置文件
 * 
 * 使用方式：
 *   java -jar woagent-cli.jar
 * 
 * 指定配置文件：
 *   java -jar woagent-cli.jar --spring.profiles.active=production
 * 
 * @since 1.0.0
 */
@SpringBootApplication
@ComponentScan(basePackages = {
    "com.weiransoft.woagent.cli",
    "com.weiransoft.woagent.core",
    "com.weiransoft.woagent.business"
})
public class SpringCLIApplication {

    private static final Logger logger = LoggerFactory.getLogger(SpringCLIApplication.class);

    /**
     * 主入口
     * 
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 构建 Spring 应用上下文（不启动 Web 服务器）
        ConfigurableApplicationContext context = new SpringApplicationBuilder(SpringCLIApplication.class)
                .web(WebApplicationType.NONE)
                .headless(true)
                .run(args);

        logger.info("Spring CLI 应用上下文启动完成");

        OutputRenderer renderer = new OutputRenderer();
        printBanner(renderer);

        try {
            // 从 Spring 上下文获取 REPL 实例
            REPL repl = context.getBean(REPL.class);
            
            renderer.renderSuccess("Spring 嵌入式 CLI 初始化完成！");
            renderer.renderInfo("已加载 " + context.getBeanDefinitionCount() + " 个 Spring Bean");
            renderer.renderInfo("");

            // 启动交互式 REPL
            repl.start();

        } catch (Exception e) {
            logger.error("CLI 启动失败", e);
            renderer.renderError("CLI 启动失败: " + e.getMessage());
        } finally {
            // 优雅关闭 Spring 上下文
            context.close();
            logger.info("CLI 已关闭");
        }
    }

    /**
     * 打印启动横幅
     */
    private static void printBanner(OutputRenderer renderer) {
        renderer.renderInfo("");
        renderer.renderInfo("╔════════════════════════════════════════════════════════╗");
        renderer.renderInfo("║                                                        ║");
        renderer.renderInfo("║              WoAgent CLI - 对话式命令行工具            ║");
        renderer.renderInfo("║              Version: 1.0.0                            ║");
        renderer.renderInfo("║                                                        ║");
        renderer.renderInfo("║  模式: Spring 嵌入式 (Spring Boot Embedded)            ║");
        renderer.renderInfo("║  特性: 完整服务能力 | R2DBC | JPA | Agent | Swarm      ║");
        renderer.renderInfo("║                                                        ║");
        renderer.renderInfo("╚════════════════════════════════════════════════════════╝");
        renderer.renderInfo("");
    }
}