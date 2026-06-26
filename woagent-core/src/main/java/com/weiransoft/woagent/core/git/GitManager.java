package com.weiransoft.woagent.core.git;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

/**
 * Git 管理器
 * 负责为每个工作空间提供 git 版本管理能力
 * 
 * 核心功能：
 * 1. 工作空间 git 仓库初始化
 * 2. 文件变更检测和提交
 * 3. 分支管理
 * 4. 版本历史查询
 * 5. 回滚操作
 */
@Component
public class GitManager {

    private static final Logger log = LoggerFactory.getLogger(GitManager.class);

    /**
     * 初始化工作空间的 git 仓库
     * @param workspacePath 工作空间路径
     * @return 是否成功
     */
    public Mono<Boolean> initializeGitRepository(String workspacePath) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    log.error("工作空间不存在: {}", workspacePath);
                    return false;
                }

                // 检查是否已经是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (Files.exists(gitDir)) {
                    log.info("工作空间已经是 git 仓库: {}", workspacePath);
                    return true;
                }

                // 初始化 git 仓库
                ProcessBuilder pb = new ProcessBuilder("git", "init");
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    // 配置 git 用户信息
                    configureGitUser(workspacePath);
                    log.info("Git 仓库初始化成功: {}", workspacePath);
                    return true;
                } else {
                    log.error("Git 仓库初始化失败: {}", workspacePath);
                    return false;
                }
            } catch (Exception e) {
                log.error("初始化 git 仓库时发生错误: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * 配置 git 用户信息
     * @param workspacePath 工作空间路径
     */
    private void configureGitUser(String workspacePath) {
        try {
            // 配置用户名
            ProcessBuilder pb1 = new ProcessBuilder("git", "config", "user.name", "WoAgent Agent");
            pb1.directory(new File(workspacePath));
            pb1.start().waitFor();

            // 配置邮箱
            ProcessBuilder pb2 = new ProcessBuilder("git", "config", "user.email", "agent@WoAgent.local");
            pb2.directory(new File(workspacePath));
            pb2.start().waitFor();
        } catch (Exception e) {
            log.error("配置 git 用户信息失败: {}", e.getMessage());
        }
    }

    /**
     * 提交工作空间的变更
     * @param workspacePath 工作空间路径
     * @param commitMessage 提交信息
     * @return 提交结果
     */
    public Mono<GitCommitResult> commitChanges(String workspacePath, String commitMessage) {
        return Mono.fromCallable(() -> {
            GitCommitResult result = new GitCommitResult();
            
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    result.setSuccess(false);
                    result.setMessage("工作空间不存在");
                    return result;
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    result.setSuccess(false);
                    result.setMessage("工作空间不是 git 仓库");
                    return result;
                }

                // 添加所有变更
                ProcessBuilder pbAdd = new ProcessBuilder("git", "add", ".");
                pbAdd.directory(new File(workspacePath));
                int addExitCode = pbAdd.start().waitFor();

                if (addExitCode != 0) {
                    result.setSuccess(false);
                    result.setMessage("添加变更失败");
                    return result;
                }

                // 提交变更
                ProcessBuilder pbCommit = new ProcessBuilder("git", "commit", "-m", commitMessage);
                pbCommit.directory(new File(workspacePath));
                Process commitProcess = pbCommit.start();
                int commitExitCode = commitProcess.waitFor();

                if (commitExitCode == 0) {
                    // 获取提交 ID
                    ProcessBuilder pbRev = new ProcessBuilder("git", "rev-parse", "HEAD");
                    pbRev.directory(new File(workspacePath));
                    Process revProcess = pbRev.start();
                    String commitId = new String(revProcess.getInputStream().readAllBytes()).trim();

                    result.setSuccess(true);
                    result.setMessage("提交成功");
                    result.setCommitId(commitId);
                    log.info("Git 提交成功: {} - {}", commitId, commitMessage);
                } else {
                    result.setSuccess(false);
                    result.setMessage("提交失败，可能没有变更");
                }
            } catch (Exception e) {
                log.error("提交变更时发生错误: {}", e.getMessage());
                result.setSuccess(false);
                result.setMessage("提交时发生错误: " + e.getMessage());
            }

            return result;
        });
    }

    /**
     * 获取工作空间的 git 状态
     * @param workspacePath 工作空间路径
     * @return git 状态
     */
    public Mono<String> getGitStatus(String workspacePath) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    return "工作空间不存在";
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    return "工作空间不是 git 仓库";
                }

                // 获取 git 状态
                ProcessBuilder pb = new ProcessBuilder("git", "status");
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    return new String(process.getInputStream().readAllBytes());
                } else {
                    return "获取 git 状态失败";
                }
            } catch (Exception e) {
                log.error("获取 git 状态时发生错误: {}", e.getMessage());
                return "获取 git 状态时发生错误: " + e.getMessage();
            }
        });
    }

    /**
     * 获取工作空间的 git 日志
     * @param workspacePath 工作空间路径
     * @param limit 限制条数
     * @return git 日志
     */
    public Mono<String> getGitLog(String workspacePath, int limit) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    return "工作空间不存在";
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    return "工作空间不是 git 仓库";
                }

                // 获取 git 日志
                ProcessBuilder pb = new ProcessBuilder("git", "log", "--oneline", "-n", String.valueOf(limit));
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    return new String(process.getInputStream().readAllBytes());
                } else {
                    return "获取 git 日志失败";
                }
            } catch (Exception e) {
                log.error("获取 git 日志时发生错误: {}", e.getMessage());
                return "获取 git 日志时发生错误: " + e.getMessage();
            }
        });
    }

    /**
     * 回滚到指定提交
     * @param workspacePath 工作空间路径
     * @param commitId 提交 ID
     * @return 是否成功
     */
    public Mono<Boolean> rollbackToCommit(String workspacePath, String commitId) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    log.error("工作空间不存在: {}", workspacePath);
                    return false;
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    log.error("工作空间不是 git 仓库: {}", workspacePath);
                    return false;
                }

                // 回滚到指定提交
                ProcessBuilder pb = new ProcessBuilder("git", "reset", "--hard", commitId);
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    log.info("Git 回滚成功: {} 到 {}", workspacePath, commitId);
                    return true;
                } else {
                    log.error("Git 回滚失败: {} 到 {}", workspacePath, commitId);
                    return false;
                }
            } catch (Exception e) {
                log.error("回滚到指定提交时发生错误: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * 创建新分支
     * @param workspacePath 工作空间路径
     * @param branchName 分支名称
     * @return 是否成功
     */
    public Mono<Boolean> createBranch(String workspacePath, String branchName) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    log.error("工作空间不存在: {}", workspacePath);
                    return false;
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    log.error("工作空间不是 git 仓库: {}", workspacePath);
                    return false;
                }

                // 创建新分支
                ProcessBuilder pb = new ProcessBuilder("git", "checkout", "-b", branchName);
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    log.info("Git 分支创建成功: {} - {}", workspacePath, branchName);
                    return true;
                } else {
                    log.error("Git 分支创建失败: {} - {}", workspacePath, branchName);
                    return false;
                }
            } catch (Exception e) {
                log.error("创建分支时发生错误: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * 切换分支
     * @param workspacePath 工作空间路径
     * @param branchName 分支名称
     * @return 是否成功
     */
    public Mono<Boolean> switchBranch(String workspacePath, String branchName) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    log.error("工作空间不存在: {}", workspacePath);
                    return false;
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    log.error("工作空间不是 git 仓库: {}", workspacePath);
                    return false;
                }

                // 切换分支
                ProcessBuilder pb = new ProcessBuilder("git", "checkout", branchName);
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    log.info("Git 分支切换成功: {} - {}", workspacePath, branchName);
                    return true;
                } else {
                    log.error("Git 分支切换失败: {} - {}", workspacePath, branchName);
                    return false;
                }
            } catch (Exception e) {
                log.error("切换分支时发生错误: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * 合并分支
     * @param workspacePath 工作空间路径
     * @param branchName 要合并的分支名称
     * @return 是否成功
     */
    public Mono<Boolean> mergeBranch(String workspacePath, String branchName) {
        return Mono.fromCallable(() -> {
            try {
                // 检查工作空间是否存在
                Path workspace = Paths.get(workspacePath);
                if (!Files.exists(workspace)) {
                    log.error("工作空间不存在: {}", workspacePath);
                    return false;
                }

                // 检查是否是 git 仓库
                Path gitDir = workspace.resolve(".git");
                if (!Files.exists(gitDir)) {
                    log.error("工作空间不是 git 仓库: {}", workspacePath);
                    return false;
                }

                // 合并分支
                ProcessBuilder pb = new ProcessBuilder("git", "merge", branchName);
                pb.directory(new File(workspacePath));
                Process process = pb.start();
                int exitCode = process.waitFor();

                if (exitCode == 0) {
                    log.info("Git 分支合并成功: {} - {}", workspacePath, branchName);
                    return true;
                } else {
                    log.error("Git 分支合并失败: {} - {}", workspacePath, branchName);
                    return false;
                }
            } catch (Exception e) {
                log.error("合并分支时发生错误: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * Git 提交结果
     */
    public static class GitCommitResult {
        private boolean success;
        private String message;
        private String commitId;

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public String getCommitId() {
            return commitId;
        }

        public void setCommitId(String commitId) {
            this.commitId = commitId;
        }
    }
}
