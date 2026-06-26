package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Firejail 沙箱实现
 * 使用 Firejail 提供安全沙箱隔离
 */
public class FirejailSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(FirejailSandbox.class);

    private SandboxConfig config = SandboxConfig.defaultConfig();

    @Override
    public SandboxType getType() {
        return SandboxType.FIREJAIL;
    }

    @Override
    public boolean isAvailable() {
        try {
            Process process = new ProcessBuilder("firejail", "--version")
                    .redirectErrorStream(true)
                    .start();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            log.debug("Firejail 不可用: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment, long timeoutMs) {
        List<String> firejailCmd = buildFirejailCommand(command, workingDirectory, environment);
        return executeFirejail(firejailCmd, timeoutMs);
    }

    private List<String> buildFirejailCommand(List<String> command, Path workingDirectory, 
                                              Map<String, String> environment) {
        List<String> cmd = new ArrayList<>();
        cmd.add("firejail");
        
        // 网络隔离
        if (!config.isNetworkAllowed()) {
            cmd.add("--net=none");
        }
        
        // 内存限制
        cmd.add("--rlimit-as=" + (config.getMemoryLimitMb() * 1024 * 1024));
        
        // CPU 时间限制
        cmd.add("--rlimit-cpu=" + config.getCpuTimeLimitSec());
        
        // 文件大小限制
        cmd.add("--rlimit-fsize=" + (config.getMaxFileSizeMb() * 1024 * 1024));
        
        // 只读目录
        for (Path path : config.getReadOnlyPaths()) {
            cmd.add("--ro-bind=" + path + "," + path);
        }
        
        // 读写目录
        for (Path path : config.getReadWritePaths()) {
            cmd.add("--bind=" + path + "," + path);
        }
        
        // 工作目录
        if (workingDirectory != null) {
            cmd.add("--private=" + workingDirectory);
            cmd.add("--cwd=" + workingDirectory);
        }
        
        // 环境变量
        if (environment != null) {
            for (Map.Entry<String, String> entry : environment.entrySet()) {
                cmd.add("--env=" + entry.getKey() + "=" + entry.getValue());
            }
        }
        
        // 执行命令
        cmd.add("--");
        cmd.addAll(command);
        
        return cmd;
    }

    private SandboxResult executeFirejail(List<String> command, long timeoutMs) {
        log.debug("执行 Firejail 命令: {}", command);
        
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
            log.error("Firejail 执行失败: {}", e.getMessage(), e);
            return SandboxResult.failure(-1, "", e.getMessage(), 0);
        }
    }

    @Override
    public Path createTempDirectory() {
        try {
            return java.nio.file.Files.createTempDirectory("firejail-sandbox-");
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
