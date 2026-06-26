package com.weiransoft.woagent.api.cli;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import reactor.core.publisher.Mono;

/**
 * CLI 应用
 */
@Component
@Command(name = "WoAgent", mixinStandardHelpOptions = true, version = "WoAgent 1.0.0",
        description = "WoAgent - Intelligent Agent Collaboration Platform")
public class CLIApplication implements Runnable {

    @Option(names = {"-v", "--verbose"}, description = "Verbose mode")
    private boolean verbose;

    @Option(names = {"-d", "--debug"}, description = "Debug mode")
    private boolean debug;

    private final SkillCommand skillCommand;

    /**
     * 构造函数，通过构造器注入依赖
     * @param skillCommand 技能命令
     */
    public CLIApplication(SkillCommand skillCommand) {
        this.skillCommand = skillCommand;
    }

    /**
     * 运行 CLI 应用
     */
    @Override
    public void run() {
        System.out.println("WoAgent - Intelligent Agent Collaboration Platform");
        System.out.println("Version: 1.0.0");
        System.out.println();
        
        if (verbose) {
            System.out.println("Verbose mode enabled");
        }
        
        if (debug) {
            System.out.println("Debug mode enabled");
        }
        
        System.out.println();
        System.out.println("Use --help for more information");
    }

    /**
     * 执行命令
     * @param args 命令行参数
     * @return 执行结果
     */
    public Mono<Integer> execute(String[] args) {
        return Mono.fromCallable(() -> {
            CommandLine cmd = new CommandLine(this);
            cmd.addSubcommand(skillCommand);
            return cmd.execute(args);
        });
    }
}
