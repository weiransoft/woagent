package com.weiransoft.woagent.core.workspace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import com.weiransoft.woagent.core.git.GitManager;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 工作空间管理器
 * 负责管理每个对话的独立工作空间
 * 
 * 核心功能：
 * 1. 基于项目名称的工作空间路径管理
 * 2. 独立的上传和输出目录
 * 3. 虚拟路径隔离访问
 * 4. 双重持久化（内存 + 文件系统）
 * 5. 自动 git 版本管理
 */
@Component
public class WorkspaceManager {

    /**
     * 构造方法
     * @param gitManager Git 管理器
     */
    public WorkspaceManager(GitManager gitManager) {
        this.gitManager = gitManager;
    }

    private static final Logger log = LoggerFactory.getLogger(WorkspaceManager.class);

    /**
     * 基础工作空间路径
     */
    private static final String BASE_WORKSPACE_PATH = ".WoAgent/workspaces";

    /**
     * Git 管理器
     */
    private GitManager gitManager;

    /**
     * 获取工作空间路径（基于项目名称）
     * @param projectName 项目名称
     * @return 工作空间路径
     */
    public String getWorkspacePath(String projectName) {
        String userHome = System.getProperty("user.home");
        return userHome + File.separator + BASE_WORKSPACE_PATH + File.separator + projectName;
    }

    /**
     * 获取上传路径（基于项目名称）
     * @param projectName 项目名称
     * @return 上传路径
     */
    public String getUploadsPath(String projectName) {
        return getWorkspacePath(projectName) + File.separator + "uploads";
    }

    /**
     * 获取输出路径（基于项目名称）
     * @param projectName 项目名称
     * @return 输出路径
     */
    public String getOutputsPath(String projectName) {
        return getWorkspacePath(projectName) + File.separator + "outputs";
    }

    /**
     * 初始化工作空间（基于项目名称）
     * @param projectName 项目名称
     * @return 完成信号
     */
    public Mono<Void> initializeWorkspace(String projectName) {
        return Mono.fromRunnable(() -> {
            String workspacePath = getWorkspacePath(projectName);
            String uploadsPath = getUploadsPath(projectName);
            String outputsPath = getOutputsPath(projectName);

            // 创建目录
            createDirectory(workspacePath);
            createDirectory(uploadsPath);
            createDirectory(outputsPath);
        }).then(Mono.fromRunnable(() -> {
            // 初始化 git 仓库
            String workspacePath = getWorkspacePath(projectName);
            gitManager.initializeGitRepository(workspacePath).block();
        }));
    }

    /**
     * 创建目录
     * @param path 目录路径
     */
    private void createDirectory(String path) {
        Path directory = Paths.get(path);
        try {
            if (!Files.exists(directory)) {
                Files.createDirectories(directory);
                log.debug("创建目录: {}", path);
            }
        } catch (IOException e) {
            log.error("创建目录失败: {}", e.getMessage());
            throw new RuntimeException("创建目录失败: " + e.getMessage());
        }
    }

    /**
     * 清理工作空间（基于项目名称）
     * @param projectName 项目名称
     * @return 完成信号
     */
    public Mono<Void> cleanupWorkspace(String projectName) {
        return Mono.fromRunnable(() -> {
            String workspacePath = getWorkspacePath(projectName);
            deleteDirectory(new File(workspacePath));
        });
    }

    /**
     * 删除目录
     * @param directory 目录文件
     */
    private void deleteDirectory(File directory) {
        if (directory.exists()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        file.delete();
                    }
                }
            }
            directory.delete();
            log.debug("删除目录: {}", directory.getPath());
        }
    }

    /**
     * 检查工作空间是否存在（基于项目名称）
     * @param projectName 项目名称
     * @return 是否存在
     */
    public boolean workspaceExists(String projectName) {
        String workspacePath = getWorkspacePath(projectName);
        return Files.exists(Paths.get(workspacePath));
    }

    /**
     * 获取工作空间大小（基于项目名称）
     * @param projectName 项目名称
     * @return 工作空间大小（字节）
     */
    public Mono<Long> getWorkspaceSize(String projectName) {
        return Mono.fromCallable(() -> {
            String workspacePath = getWorkspacePath(projectName);
            Path directory = Paths.get(workspacePath);
            if (!Files.exists(directory)) {
                return 0L;
            }
            return Files.walk(directory)
                .filter(Files::isRegularFile)
                .mapToLong(path -> {
                    try {
                        return Files.size(path);
                    } catch (IOException e) {
                        log.error("获取文件大小失败: {}", e.getMessage());
                        return 0L;
                    }
                })
                .sum();
        });
    }

    /**
     * 清理所有工作空间
     * @return 完成信号
     */
    public Mono<Void> cleanupAllWorkspaces() {
        return Mono.fromRunnable(() -> {
            String userHome = System.getProperty("user.home");
            String basePath = userHome + File.separator + BASE_WORKSPACE_PATH;
            File baseDirectory = new File(basePath);
            if (baseDirectory.exists() && baseDirectory.isDirectory()) {
                File[] workspaces = baseDirectory.listFiles();
                if (workspaces != null) {
                    for (File workspace : workspaces) {
                        if (workspace.isDirectory()) {
                            deleteDirectory(workspace);
                        }
                    }
                }
            }
        });
    }

    /**
     * 获取工作空间数量
     * @return 工作空间数量
     */
    public Mono<Integer> getWorkspaceCount() {
        return Mono.fromCallable(() -> {
            String userHome = System.getProperty("user.home");
            String basePath = userHome + File.separator + BASE_WORKSPACE_PATH;
            File baseDirectory = new File(basePath);
            if (!baseDirectory.exists() || !baseDirectory.isDirectory()) {
                return 0;
            }
            File[] workspaces = baseDirectory.listFiles();
            return workspaces != null ? workspaces.length : 0;
        });
    }
}
