package com.weiransoft.woagent.core.security.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 沙箱工厂
 * 根据系统环境自动选择合适的沙箱实现
 */
@Component
public class SandboxFactory {

    private static final Logger log = LoggerFactory.getLogger(SandboxFactory.class);

    /**
     * 已创建的沙箱实例缓存
     */
    private final Map<Sandbox.SandboxType, Sandbox> sandboxCache = new ConcurrentHashMap<>();

    /**
     * 默认沙箱类型
     */
    private Sandbox.SandboxType defaultType = Sandbox.SandboxType.NOOP;

    /**
     * 获取默认沙箱
     * @return 沙箱实例
     */
    public Sandbox getSandbox() {
        return getSandbox(defaultType);
    }

    /**
     * 获取指定类型的沙箱
     * @param type 沙箱类型
     * @return 沙箱实例
     */
    public Sandbox getSandbox(Sandbox.SandboxType type) {
        return sandboxCache.computeIfAbsent(type, this::createSandbox);
    }

    /**
     * 创建沙箱实例
     * @param type 沙箱类型
     * @return 沙箱实例
     */
    private Sandbox createSandbox(Sandbox.SandboxType type) {
        Sandbox sandbox = switch (type) {
            case NOOP -> new NoopSandbox();
            case BUBBLEWRAP -> createBubblewrapSandbox();
            case FIREJAIL -> createFirejailSandbox();
            case LANDLOCK -> createLandlockSandbox();
            case DOCKER -> createDockerSandbox();
            case APP_SANDBOX -> new LandlockSandbox();
            default -> new NoopSandbox();
        };
        
        if (sandbox.isAvailable()) {
            log.info("创建沙箱: type={}, available=true", type);
        } else {
            log.warn("创建沙箱: type={}, available=false, 回退到 NOOP", type);
            return new NoopSandbox();
        }
        
        return sandbox;
    }

    /**
     * 创建 Bubblewrap 沙箱
     */
    private Sandbox createBubblewrapSandbox() {
        // 检查 bwrap 是否可用
        try {
            Process process = new ProcessBuilder("bwrap", "--version").start();
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                return new BubblewrapSandbox();
            }
        } catch (Exception e) {
            log.debug("Bubblewrap 不可用: {}", e.getMessage());
        }
        return new NoopSandbox();
    }

    /**
     * 创建 Firejail 沙箱
     */
    private Sandbox createFirejailSandbox() {
        // 检查 firejail 是否可用
        try {
            Process process = new ProcessBuilder("firejail", "--version").start();
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                return new FirejailSandbox();
            }
        } catch (Exception e) {
            log.debug("Firejail 不可用: {}", e.getMessage());
        }
        return new NoopSandbox();
    }

    /**
     * 创建 Landlock 沙箱
     */
    private Sandbox createLandlockSandbox() {
        // Landlock 是 Linux 内核特性，需要检查内核版本
        String osName = System.getProperty("os.name", "").toLowerCase();
        if (!osName.contains("linux")) {
            log.debug("Landlock 仅支持 Linux 系统");
            return new NoopSandbox();
        }
        return new LandlockSandbox();
    }

    /**
     * 创建 Docker 沙箱
     */
    private Sandbox createDockerSandbox() {
        // 检查 docker 是否可用
        try {
            Process process = new ProcessBuilder("docker", "--version").start();
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                return new DockerSandbox();
            }
        } catch (Exception e) {
            log.debug("Docker 不可用: {}", e.getMessage());
        }
        return new NoopSandbox();
    }

    /**
     * 自动检测最佳沙箱类型
     * @return 可用的最佳沙箱类型
     */
    public Sandbox.SandboxType detectBestSandboxType() {
        // 按优先级尝试
        Sandbox.SandboxType[] types = {
            Sandbox.SandboxType.BUBBLEWRAP,
            Sandbox.SandboxType.FIREJAIL,
            Sandbox.SandboxType.DOCKER,
            Sandbox.SandboxType.LANDLOCK,
            Sandbox.SandboxType.NOOP
        };
        
        for (Sandbox.SandboxType type : types) {
            Sandbox sandbox = createSandbox(type);
            if (sandbox.isAvailable() && sandbox.getType() != Sandbox.SandboxType.NOOP) {
                return type;
            }
        }
        
        return Sandbox.SandboxType.NOOP;
    }

    /**
     * 设置默认沙箱类型
     */
    public void setDefaultType(Sandbox.SandboxType defaultType) {
        this.defaultType = defaultType;
    }

    /**
     * 获取默认沙箱类型
     */
    public Sandbox.SandboxType getDefaultType() {
        return defaultType;
    }
}
