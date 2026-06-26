package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Landlock 沙箱实现
 * 使用 Linux Landlock LSM 提供文件系统访问控制
 * 
 * 实现说明：
 * 1. 通过 JNI 调用 Linux 内核的 Landlock API
 * 2. 支持 Landlock V1 和 V2 版本
 * 3. 提供文件系统访问控制能力
 * 4. 仅在 Linux 系统上可用
 * 5. 在 Mac 系统上使用 App Sandbox
 */
public class LandlockSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(LandlockSandbox.class);

    private SandboxConfig config = SandboxConfig.defaultConfig();
    private boolean initialized = false;

    static {
        // 加载 Landlock JNI 库
        try {
            System.loadLibrary("landlock_jni");
            log.debug("Landlock JNI 库加载成功");
        } catch (UnsatisfiedLinkError e) {
            log.warn("Landlock JNI 库加载失败: {}", e.getMessage());
        }
    }

    @Override
    public SandboxType getType() {
        String osName = System.getProperty("os.name", "").toLowerCase();
        if (osName.contains("mac")) {
            return SandboxType.APP_SANDBOX;
        }
        return SandboxType.LANDLOCK;
    }

    @Override
    public boolean isAvailable() {
        String osName = System.getProperty("os.name", "").toLowerCase();
        if (osName.contains("mac")) {
            // Mac 系统使用 App Sandbox
            log.debug("Mac 系统使用 App Sandbox");
            return true;
        }
        
        if (!osName.contains("linux")) {
            log.debug("Landlock 仅在 Linux 系统上可用");
            return false;
        }
        
        // 检查 Landlock 是否可用
        try {
            boolean landlockAvailable = isLandlockAvailable();
            if (!landlockAvailable) {
                log.debug("Landlock 不可用，可能需要内核 5.13+");
                return false;
            }
            
            // 检查 JNI 库是否加载
            getLandlockVersion();
            return true;
        } catch (UnsatisfiedLinkError e) {
            log.debug("Landlock JNI 库不可用: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public SandboxResult execute(List<String> command, Path workingDirectory, 
                                  Map<String, String> environment, long timeoutMs) {
        String osName = System.getProperty("os.name", "").toLowerCase();
        
        if (osName.contains("mac")) {
            // Mac 系统使用 App Sandbox
            log.debug("使用 App Sandbox 执行命令");
            return executeWithAppSandbox(command, workingDirectory, environment, timeoutMs);
        }
        
        if (!isAvailable()) {
            log.warn("Landlock 沙箱不可用，回退到无沙箱模式");
            return new NoopSandbox().execute(command, workingDirectory, environment, timeoutMs);
        }
        
        try {
            // 初始化 Landlock
            if (!initialized) {
                initializeLandlock();
                initialized = true;
            }
            
            // 设置 Landlock 规则
            setupLandlockRules();
            
            // 执行命令
            return executeWithLandlock(command, workingDirectory, environment, timeoutMs);
        } catch (Exception e) {
            log.error("Landlock 执行失败: {}", e.getMessage(), e);
            // 失败时回退到无沙箱模式
            return new NoopSandbox().execute(command, workingDirectory, environment, timeoutMs);
        }
    }

    @Override
    public Path createTempDirectory() {
        try {
            return java.nio.file.Files.createTempDirectory("landlock-sandbox-");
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
     * 检查 Landlock 是否可用
     * @return Landlock 是否可用
     */
    private native boolean isLandlockAvailable();

    /**
     * 获取 Landlock 版本
     * @return Landlock 版本
     */
    private native int getLandlockVersion();

    /**
     * 初始化 Landlock
     */
    private native void initializeLandlock();

    /**
     * 设置 Landlock 规则
     */
    private void setupLandlockRules() {
        // 设置基本的文件系统访问规则
        // 允许访问工作目录和临时目录
        String workingDir = System.getProperty("user.dir");
        String tempDir = System.getProperty("java.io.tmpdir");
        
        // 允许读取必要的系统文件
        String[] allowedPaths = {
            workingDir,
            tempDir,
            "/usr/bin",
            "/bin",
            "/lib",
            "/lib64"
        };
        
        for (String path : allowedPaths) {
            try {
                addReadAccess(path);
                if (path.equals(workingDir) || path.equals(tempDir)) {
                    addWriteAccess(path);
                }
            } catch (Exception e) {
                log.warn("设置 Landlock 规则失败 for {}: {}", path, e.getMessage());
            }
        }
    }

    /**
     * 添加读取访问权限
     * @param path 路径
     */
    private native void addReadAccess(String path);

    /**
     * 添加写入访问权限
     * @param path 路径
     */
    private native void addWriteAccess(String path);

    /**
     * 使用 Landlock 执行命令
     * @param command 命令
     * @param workingDirectory 工作目录
     * @param environment 环境变量
     * @param timeoutMs 超时时间
     * @return 执行结果
     */
    private native SandboxResult executeWithLandlock(List<String> command, Path workingDirectory, 
                                                  Map<String, String> environment, long timeoutMs);

    /**
     * 使用 App Sandbox 执行命令
     * @param command 命令
     * @param workingDirectory 工作目录
     * @param environment 环境变量
     * @param timeoutMs 超时时间
     * @return 执行结果
     */
    private SandboxResult executeWithAppSandbox(List<String> command, Path workingDirectory, 
                                              Map<String, String> environment, long timeoutMs) {
        try {
            long startTime = System.currentTimeMillis();
            // 构建完整的命令
            StringBuilder cmdBuilder = new StringBuilder();
            cmdBuilder.append("sandbox-exec -f /dev/stdin bash -c '");
            
            // 添加环境变量
            for (Map.Entry<String, String> entry : environment.entrySet()) {
                cmdBuilder.append(entry.getKey()).append("='").append(entry.getValue()).append("' ");
            }
            
            // 添加命令
            for (String arg : command) {
                cmdBuilder.append("'").append(arg.replace("'", "\\'"));
                cmdBuilder.append("' ");
            }
            
            cmdBuilder.append("'");
            
            // 构建沙箱配置
            String sandboxProfile = "(version 1)\n" +
                                  "(allow default)\n" +
                                  "(deny network-outbound)\n" +
                                  "(allow network-outbound (remote tcp \"80\"))\n" +
                                  "(allow network-outbound (remote tcp \"443\"))\n" +
                                  "(allow file-read* (subpath \"" + workingDirectory + "\"))\n" +
                                  "(allow file-write* (subpath \"" + workingDirectory + "\"))\n" +
                                  "(allow file-read* (subpath \"" + System.getProperty("java.io.tmpdir") + "\"))\n" +
                                  "(allow file-write* (subpath \"" + System.getProperty("java.io.tmpdir") + "\"))\n" +
                                  "(allow file-read* (subpath \"/usr/bin\"))\n" +
                                  "(allow file-read* (subpath \"/bin\"))\n" +
                                  "(allow file-read* (subpath \"/lib\"))\n" +
                                  "(allow file-read* (subpath \"/lib64\"))\n";
            
            // 执行命令
            ProcessBuilder processBuilder = new ProcessBuilder("bash", "-c", cmdBuilder.toString());
            processBuilder.directory(workingDirectory.toFile());
            processBuilder.environment().putAll(environment);
            
            Process process = processBuilder.start();
            
            // 等待进程完成或超时
            boolean completed = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (!completed) {
                process.destroyForcibly();
                return new SandboxResult(-1, "", "Command timed out", timeoutMs, true, false);
            }
            
            // 读取输出
            String stdout = new String(process.getInputStream().readAllBytes());
            String stderr = new String(process.getErrorStream().readAllBytes());
            int exitCode = process.exitValue();
            long executionTime = System.currentTimeMillis() - startTime;
            
            return new SandboxResult(exitCode, stdout, stderr, executionTime, false, exitCode == 0);
        } catch (Exception e) {
            log.error("App Sandbox 执行失败: {}", e.getMessage(), e);
            // 失败时回退到无沙箱模式
            return new NoopSandbox().execute(command, workingDirectory, environment, timeoutMs);
        }
    }
}
