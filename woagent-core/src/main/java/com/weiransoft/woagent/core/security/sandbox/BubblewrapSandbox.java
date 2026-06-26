package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bubblewrap 沙箱实现
 * 使用 Bubblewrap (bwrap) 提供轻量级容器隔离
 * 
 * Bubblewrap 是 Flatpak 项目的一部分，提供：
 * - 用户命名空间隔离
 * - 挂载命名空间隔离
 * - PID 命名空间隔离
 * - 网络隔离
 */
public class BubblewrapSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(BubblewrapSandbox.class);

    private SandboxConfig config = SandboxConfig.defaultConfig();

    @Override
    public SandboxType getType() {
        return SandboxType.BUBBLEWRAP;
    }

    @Override
    public boolean isAvailable() {
        try {
            Process process = new ProcessBuilder("bwrap", "--version")
                    .redirectErrorStream(true)
                    .start();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            log.debug("Bubblewrap 不可用: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment, long timeoutMs) {
        List<String> bwrapCommand = buildBwrapCommand(command, workingDirectory, environment);
        return executeBwrap(bwrapCommand, timeoutMs);
    }

    /**
     * 构建 bwrap 命令
     */
    private List<String> buildBwrapCommand(List<String> command, Path workingDirectory, 
                                           Map<String, String> environment) {
        List<String> bwrapCmd = new ArrayList<>();
        bwrapCmd.add("bwrap");
        
        // 基本隔离
        bwrapCmd.add("--unshare-all");
        
        // 网络访问
        if (config.isNetworkAllowed()) {
            bwrapCmd.add("--share-net");
        }
        
        // 挂载 proc
        bwrapCmd.add("--proc");
        bwrapCmd.add("/proc");
        
        // 挂载 dev
        bwrapCmd.add("--dev");
        bwrapCmd.add("/dev");
        
        // 只读目录
        for (Path path : config.getReadOnlyPaths()) {
            bwrapCmd.add("--ro-bind");
            bwrapCmd.add(path.toString());
            bwrapCmd.add(path.toString());
        }
        
        // 读写目录
        for (Path path : config.getReadWritePaths()) {
            bwrapCmd.add("--bind");
            bwrapCmd.add(path.toString());
            bwrapCmd.add(path.toString());
        }
        
        // 工作目录
        if (workingDirectory != null) {
            bwrapCmd.add("--bind");
            bwrapCmd.add(workingDirectory.toString());
            bwrapCmd.add("/workspace");
            bwrapCmd.add("--chdir");
            bwrapCmd.add("/workspace");
        }
        
        // 环境变量
        if (environment != null) {
            for (Map.Entry<String, String> entry : environment.entrySet()) {
                bwrapCmd.add("--setenv");
                bwrapCmd.add(entry.getKey());
                bwrapCmd.add(entry.getValue());
            }
        }
        
        // 执行命令
        bwrapCmd.add("--");
        bwrapCmd.addAll(command);
        
        return bwrapCmd;
    }

    /**
     * 执行 bwrap 命令
     */
    private SandboxResult executeBwrap(List<String> command, long timeoutMs) {
        log.debug("执行 Bubblewrap 命令: {}", command);
        
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(false);
            
            Process process = pb.start();
            
            StringBuilder stdout = new StringBuilder();
            StringBuilder stderr = new StringBuilder();
            
            Thread stdoutThread = new Thread(() -> {
                try (var reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stdout.append(line).append("\n");
                    }
                } catch (Exception e) {
                    log.warn("读取标准输出失败: {}", e.getMessage());
                }
            });
            
            Thread stderrThread = new Thread(() -> {
                try (var reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stderr.append(line).append("\n");
                    }
                } catch (Exception e) {
                    log.warn("读取标准错误失败: {}", e.getMessage());
                }
            });
            
            stdoutThread.start();
            stderrThread.start();
            
            long startTime = System.currentTimeMillis();
            boolean finished = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
            long executionTime = System.currentTimeMillis() - startTime;
            
            stdoutThread.join(1000);
            stderrThread.join(1000);
            
            if (!finished) {
                process.destroyForcibly();
                return SandboxResult.timeout(stdout.toString(), stderr.toString(), executionTime);
            }
            
            int exitCode = process.exitValue();
            return new SandboxResult(exitCode, stdout.toString(), stderr.toString(), 
                    executionTime, false, exitCode == 0);
            
        } catch (Exception e) {
            log.error("Bubblewrap 执行失败: {}", e.getMessage(), e);
            return SandboxResult.failure(-1, "", e.getMessage(), 0);
        }
    }

    @Override
    public Path createTempDirectory() {
        try {
            return java.nio.file.Files.createTempDirectory("bwrap-sandbox-");
        } catch (Exception e) {
            throw new RuntimeException("创建临时目录失败", e);
        }
    }

    @Override
    public void cleanupTempDirectory(Path path) {
        try {
            java.nio.file.Files.walk(path)
                    .sorted((a, b) -> -a.compareTo(b))
                    .forEach(p -> {
                        try {
                            java.nio.file.Files.deleteIfExists(p);
                        } catch (Exception e) {
                            // 忽略删除失败
                        }
                    });
        } catch (Exception e) {
            log.warn("清理临时目录失败: {}", e.getMessage());
        }
    }

    @Override
    public SandboxConfig getConfig() {
        return config;
    }

    @Override
    public void setConfig(SandboxConfig config) {
        this.config = config;
    }
}
