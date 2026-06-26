package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Docker 沙箱实现
 * 使用 Docker 容器提供完整的隔离环境
 */
public class DockerSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(DockerSandbox.class);

    private SandboxConfig config = SandboxConfig.defaultConfig();
    private String defaultImage = "alpine:latest";

    @Override
    public SandboxType getType() {
        return SandboxType.DOCKER;
    }

    @Override
    public boolean isAvailable() {
        try {
            Process process = new ProcessBuilder("docker", "version")
                    .redirectErrorStream(true)
                    .start();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            log.debug("Docker 不可用: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment, long timeoutMs) {
        List<String> dockerCmd = buildDockerCommand(command, workingDirectory, environment);
        return executeDocker(dockerCmd, timeoutMs);
    }

    /**
     * 构建 Docker 命令
     */
    private List<String> buildDockerCommand(List<String> command, Path workingDirectory, 
                                            Map<String, String> environment) {
        List<String> cmd = new ArrayList<>();
        cmd.add("docker");
        cmd.add("run");
        cmd.add("--rm");
        
        // 网络隔离
        if (!config.isNetworkAllowed()) {
            cmd.add("--network=none");
        }
        
        // 内存限制
        cmd.add("--memory=" + config.getMemoryLimitMb() + "m");
        
        // CPU 限制
        cmd.add("--cpus=1");
        
        // 进程数限制
        cmd.add("--pids-limit=" + config.getMaxProcesses());
        
        // 工作目录挂载
        if (workingDirectory != null) {
            cmd.add("-v");
            cmd.add(workingDirectory + ":/workspace");
            cmd.add("-w");
            cmd.add("/workspace");
        }
        
        // 只读目录挂载
        for (Path path : config.getReadOnlyPaths()) {
            cmd.add("-v");
            cmd.add(path + ":" + path + ":ro");
        }
        
        // 读写目录挂载
        for (Path path : config.getReadWritePaths()) {
            cmd.add("-v");
            cmd.add(path + ":" + path);
        }
        
        // 环境变量
        if (environment != null) {
            for (Map.Entry<String, String> entry : environment.entrySet()) {
                cmd.add("-e");
                cmd.add(entry.getKey() + "=" + entry.getValue());
            }
        }
        
        // 安全选项
        cmd.add("--security-opt=no-new-privileges");
        cmd.add("--cap-drop=ALL");
        
        // 镜像
        cmd.add(defaultImage);
        
        // 执行命令
        cmd.addAll(command);
        
        return cmd;
    }

    /**
     * 执行 Docker 命令
     */
    private SandboxResult executeDocker(List<String> command, long timeoutMs) {
        log.debug("执行 Docker 命令: {}", command);
        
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
                // 尝试删除容器
                cleanupContainer();
                return SandboxResult.timeout(stdout.toString(), stderr.toString(), executionTime);
            }
            
            int exitCode = process.exitValue();
            return new SandboxResult(exitCode, stdout.toString(), stderr.toString(), 
                    executionTime, false, exitCode == 0);
            
        } catch (Exception e) {
            log.error("Docker 执行失败: {}", e.getMessage(), e);
            return SandboxResult.failure(-1, "", e.getMessage(), 0);
        }
    }

    /**
     * 清理可能的残留容器
     */
    private void cleanupContainer() {
        try {
            Process process = new ProcessBuilder("docker", "container", "prune", "-f").start();
            process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("清理容器失败: {}", e.getMessage());
        }
    }

    @Override
    public Path createTempDirectory() {
        try {
            return java.nio.file.Files.createTempDirectory("docker-sandbox-");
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

    /**
     * 设置默认镜像
     */
    public void setDefaultImage(String defaultImage) {
        this.defaultImage = defaultImage;
    }

    /**
     * 获取默认镜像
     */
    public String getDefaultImage() {
        return defaultImage;
    }
}
