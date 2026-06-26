package com.weiransoft.woagent.core.security.sandbox;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 沙箱配置
 * 定义沙箱的安全策略和资源限制
 */
public class SandboxConfig {

    /**
     * 是否允许网络访问
     */
    private boolean networkAllowed = false;

    /**
     * 允许访问的目录列表（只读）
     */
    private List<Path> readOnlyPaths = new ArrayList<>();

    /**
     * 允许访问的目录列表（读写）
     */
    private List<Path> readWritePaths = new ArrayList<>();

    /**
     * 内存限制（MB）
     */
    private int memoryLimitMb = 512;

    /**
     * CPU 时间限制（秒）
     */
    private int cpuTimeLimitSec = 30;

    /**
     * 最大文件大小（MB）
     */
    private int maxFileSizeMb = 10;

    /**
     * 最大进程数
     */
    private int maxProcesses = 10;

    /**
     * 是否允许执行新程序
     */
    private boolean execAllowed = true;

    /**
     * 环境变量
     */
    private List<String> environmentVars = new ArrayList<>();

    /**
     * 创建默认配置
     */
    public static SandboxConfig defaultConfig() {
        return new SandboxConfig();
    }

    /**
     * 创建严格配置（无网络，受限资源）
     */
    public static SandboxConfig strictConfig() {
        SandboxConfig config = new SandboxConfig();
        config.setNetworkAllowed(false);
        config.setMemoryLimitMb(256);
        config.setCpuTimeLimitSec(10);
        config.setMaxFileSizeMb(5);
        config.setMaxProcesses(5);
        config.setExecAllowed(false);
        return config;
    }

    /**
     * 创建宽松配置（允许网络，更多资源）
     */
    public static SandboxConfig permissiveConfig() {
        SandboxConfig config = new SandboxConfig();
        config.setNetworkAllowed(true);
        config.setMemoryLimitMb(1024);
        config.setCpuTimeLimitSec(60);
        config.setMaxFileSizeMb(50);
        config.setMaxProcesses(20);
        return config;
    }

    public boolean isNetworkAllowed() {
        return networkAllowed;
    }

    public void setNetworkAllowed(boolean networkAllowed) {
        this.networkAllowed = networkAllowed;
    }

    public List<Path> getReadOnlyPaths() {
        return readOnlyPaths;
    }

    public void setReadOnlyPaths(List<Path> readOnlyPaths) {
        this.readOnlyPaths = readOnlyPaths;
    }

    public void addReadOnlyPath(Path path) {
        this.readOnlyPaths.add(path);
    }

    public List<Path> getReadWritePaths() {
        return readWritePaths;
    }

    public void setReadWritePaths(List<Path> readWritePaths) {
        this.readWritePaths = readWritePaths;
    }

    public void addReadWritePath(Path path) {
        this.readWritePaths.add(path);
    }

    public int getMemoryLimitMb() {
        return memoryLimitMb;
    }

    public void setMemoryLimitMb(int memoryLimitMb) {
        this.memoryLimitMb = memoryLimitMb;
    }

    public int getCpuTimeLimitSec() {
        return cpuTimeLimitSec;
    }

    public void setCpuTimeLimitSec(int cpuTimeLimitSec) {
        this.cpuTimeLimitSec = cpuTimeLimitSec;
    }

    public int getMaxFileSizeMb() {
        return maxFileSizeMb;
    }

    public void setMaxFileSizeMb(int maxFileSizeMb) {
        this.maxFileSizeMb = maxFileSizeMb;
    }

    public int getMaxProcesses() {
        return maxProcesses;
    }

    public void setMaxProcesses(int maxProcesses) {
        this.maxProcesses = maxProcesses;
    }

    public boolean isExecAllowed() {
        return execAllowed;
    }

    public void setExecAllowed(boolean execAllowed) {
        this.execAllowed = execAllowed;
    }

    public List<String> getEnvironmentVars() {
        return environmentVars;
    }

    public void setEnvironmentVars(List<String> environmentVars) {
        this.environmentVars = environmentVars;
    }

    public void addEnvironmentVar(String name, String value) {
        this.environmentVars.add(name + "=" + value);
    }
}
