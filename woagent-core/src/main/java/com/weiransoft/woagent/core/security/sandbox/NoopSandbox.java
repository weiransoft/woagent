package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 无操作沙箱实现
 * 直接在主机环境中执行命令，不提供隔离
 * 仅用于开发测试环境，生产环境应使用真正的沙箱
 */
public class NoopSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(NoopSandbox.class);

    private SandboxConfig config = SandboxConfig.defaultConfig();

    @Override
    public SandboxType getType() {
        return SandboxType.NOOP;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment, long timeoutMs) {
        log.warn("使用无沙箱模式执行命令，不提供隔离保护: {}", command);
        
        long startTime = System.currentTimeMillis();
        
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            
            // 设置工作目录
            if (workingDirectory != null) {
                pb.directory(workingDirectory.toFile());
            }
            
            // 设置环境变量
            if (environment != null) {
                pb.environment().putAll(environment);
            }
            
            // 合并错误流
            pb.redirectErrorStream(false);
            
            Process process = pb.start();
            
            // 读取输出
            StringBuilder stdout = new StringBuilder();
            StringBuilder stderr = new StringBuilder();
            
            Thread stdoutThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stdout.append(line).append("\n");
                    }
                } catch (IOException e) {
                    log.warn("读取标准输出失败: {}", e.getMessage());
                }
            });
            
            Thread stderrThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stderr.append(line).append("\n");
                    }
                } catch (IOException e) {
                    log.warn("读取标准错误失败: {}", e.getMessage());
                }
            });
            
            stdoutThread.start();
            stderrThread.start();
            
            // 等待进程完成
            boolean finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            
            stdoutThread.join(1000);
            stderrThread.join(1000);
            
            long executionTime = System.currentTimeMillis() - startTime;
            
            if (!finished) {
                process.destroyForcibly();
                log.warn("命令执行超时，已强制终止: {}", command);
                return SandboxResult.timeout(stdout.toString(), stderr.toString(), executionTime);
            }
            
            int exitCode = process.exitValue();
            boolean success = exitCode == 0;
            
            log.debug("命令执行完成: exitCode={}, time={}ms", exitCode, executionTime);
            
            return new SandboxResult(exitCode, stdout.toString(), stderr.toString(), 
                    executionTime, false, success);
            
        } catch (IOException e) {
            log.error("命令执行失败: {}", e.getMessage(), e);
            return SandboxResult.failure(-1, "", e.getMessage(), System.currentTimeMillis() - startTime);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return SandboxResult.failure(-1, "", "执行被中断", System.currentTimeMillis() - startTime);
        }
    }

    @Override
    public Path createTempDirectory() {
        try {
            Path tempDir = Files.createTempDirectory("WoAgent-sandbox-");
            log.debug("创建临时目录: {}", tempDir);
            return tempDir;
        } catch (IOException e) {
            throw new RuntimeException("创建临时目录失败", e);
        }
    }

    @Override
    public void cleanupTempDirectory(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        
        try {
            Files.walk(path)
                    .sorted((a, b) -> -a.compareTo(b))
                    .map(Path::toFile)
                    .forEach(File::delete);
            log.debug("清理临时目录: {}", path);
        } catch (IOException e) {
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
