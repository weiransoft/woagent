package com.weiransoft.woagent.core.security.sandbox;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 沙箱接口
 * 定义代码执行隔离环境的基本操作
 * 
 * 沙箱用于安全地执行不可信代码，提供：
 * - 文件系统隔离
 * - 网络访问控制
 * - 资源限制
 * - 进程隔离
 */
public interface Sandbox {

    /**
     * 获取沙箱类型
     * @return 沙箱类型
     */
    SandboxType getType();

    /**
     * 检查沙箱是否可用
     * @return 是否可用
     */
    boolean isAvailable();

    /**
     * 执行命令
     * @param command 命令及参数
     * @param workingDirectory 工作目录
     * @param environment 环境变量
     * @param timeoutMs 超时时间（毫秒）
     * @return 执行结果
     */
    SandboxResult execute(List<String> command, Path workingDirectory, 
                          Map<String, String> environment, long timeoutMs);

    /**
     * 执行命令（默认超时）
     */
    default SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment) {
        return execute(command, workingDirectory, environment, 60000);
    }

    /**
     * 创建隔离的临时目录
     * @return 临时目录路径
     */
    Path createTempDirectory();

    /**
     * 清理临时目录
     * @param path 临时目录路径
     */
    void cleanupTempDirectory(Path path);

    /**
     * 获取沙箱配置
     * @return 配置
     */
    SandboxConfig getConfig();

    /**
     * 设置沙箱配置
     * @param config 配置
     */
    void setConfig(SandboxConfig config);

    /**
     * 沙箱类型枚举
     */
    enum SandboxType {
        NOOP("无沙箱"),
        BUBBLEWRAP("Bubblewrap"),
        FIREJAIL("Firejail"),
        LANDLOCK("Landlock"),
        DOCKER("Docker"),
        APP_SANDBOX("应用沙箱");

        private final String displayName;

        SandboxType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 沙箱执行结果
     */
    record SandboxResult(
        int exitCode,
        String stdout,
        String stderr,
        long executionTimeMs,
        boolean timedOut,
        boolean success
    ) {
        /**
         * 创建成功结果
         */
        public static SandboxResult success(String stdout, String stderr, long executionTimeMs) {
            return new SandboxResult(0, stdout, stderr, executionTimeMs, false, true);
        }

        /**
         * 创建失败结果
         */
        public static SandboxResult failure(int exitCode, String stdout, String stderr, long executionTimeMs) {
            return new SandboxResult(exitCode, stdout, stderr, executionTimeMs, false, false);
        }

        /**
         * 创建超时结果
         */
        public static SandboxResult timeout(String stdout, String stderr, long executionTimeMs) {
            return new SandboxResult(-1, stdout, stderr, executionTimeMs, true, false);
        }

        /**
         * 完整构造函数
         */
        public SandboxResult(int exitCode, String stdout, String stderr, 
                            long executionTimeMs, boolean timedOut, boolean success) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
            this.executionTimeMs = executionTimeMs;
            this.timedOut = timedOut;
            this.success = success;
        }
    }
}
