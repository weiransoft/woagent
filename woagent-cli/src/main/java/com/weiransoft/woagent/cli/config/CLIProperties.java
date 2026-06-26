package com.weiransoft.woagent.cli.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * CLI 运行时配置属性
 * 存储 CLI 运行时的配置项
 *
 * @since 1.0.0
 */
@ConfigurationProperties(prefix = "woagent.cli")
public class CLIProperties {

    private static final String WOAGENT_DIR = ".woagent";
    private static final String DEFAULT_HISTORY_FILE = "cli-history.txt";

    private String historyFile = System.getProperty("user.home") + "/.woagent/cli-history.txt";
    private boolean verbose = false;

    public CLIProperties() {
    }

    /**
     * 获取历史文件路径（经过安全验证）
     */
    public String getHistoryFile() {
        return validateAndCanonicalizeHistoryPath(historyFile);
    }

    /**
     * 设置历史文件路径
     */
    public void setHistoryFile(String historyFile) {
        this.historyFile = historyFile;
    }

    /**
     * 验证并规范化历史文件路径
     * 防止路径遍历攻击，确保文件只能在 .woagent 目录下
     */
    private String validateAndCanonicalizeHistoryPath(String path) {
        try {
            // 获取用户主目录下的 .woagent 目录
            Path woagentDir = Paths.get(System.getProperty("user.home"), WOAGENT_DIR);
            File woagentDirFile = woagentDir.toFile();

            // 确保 .woagent 目录存在
            if (!woagentDirFile.exists()) {
                woagentDirFile.mkdirs();
            }

            // 规范化目标路径
            Path targetPath = Paths.get(path).toAbsolutePath().normalize();
            File targetFile = targetPath.toFile();
            String canonicalTargetPath = targetFile.getCanonicalPath();

            // 规范化 .woagent 目录路径
            String canonicalWoagentPath = woagentDirFile.getCanonicalPath();

            // 验证目标路径必须在 .woagent 目录下
            if (!canonicalTargetPath.startsWith(canonicalWoagentPath)) {
                // 路径遍历攻击检测，使用默认路径
                return Paths.get(canonicalWoagentPath, DEFAULT_HISTORY_FILE).toString();
            }

            return canonicalTargetPath;

        } catch (IOException e) {
            // 发生异常时使用默认安全路径
            return Paths.get(System.getProperty("user.home"), WOAGENT_DIR, DEFAULT_HISTORY_FILE).toString();
        }
    }

    /**
     * 是否为 verbose 模式
     */
    public boolean isVerbose() {
        return verbose;
    }

    /**
     * 设置 verbose 模式
     */
    public void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }
}