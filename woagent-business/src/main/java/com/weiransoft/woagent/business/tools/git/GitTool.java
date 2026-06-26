package com.weiransoft.woagent.business.tools.git;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.git.GitManager;
import com.weiransoft.woagent.core.workspace.WorkspaceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * Git 工具
 * 为 agent 提供 git 版本管理能力
 * 
 * 核心功能：
 * 1. 提交代码变更
 * 2. 查看 git 状态
 * 3. 查看 git 日志
 * 4. 回滚到指定提交
 * 5. 分支管理（创建、切换、合并）
 */
@Component
public class GitTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(GitTool.class);

    /**
     * Git 管理器
     */
    @Resource
    private GitManager gitManager;

    /**
     * 工作空间管理器
     */
    @Resource
    private WorkspaceManager workspaceManager;

    public String getToolId() {
        return "git_tool";
    }

    @Override
    public String getName() {
        return "git_tool";
    }

    @Override
    public String getDescription() {
        return "提供 git 版本管理能力，包括提交代码、查看状态、查看日志、回滚、分支管理等操作";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();

        // 操作类型参数
        ToolParameter operationParam = ToolParameter.string(
            "operation", 
            "Git 操作类型，可选值：commit, status, log, rollback, create_branch, switch_branch, merge_branch", 
            true
        );
        parameters.add(operationParam);

        // 工作空间 ID 参数
        ToolParameter workspaceIdParam = ToolParameter.string(
            "workspace_id", 
            "工作空间 ID（通常是对话线程 ID）", 
            true
        );
        parameters.add(workspaceIdParam);

        // 提交信息参数（仅 commit 操作需要）
        ToolParameter commitMessageParam = ToolParameter.string(
            "commit_message", 
            "提交信息（仅 commit 操作需要）", 
            false
        );
        parameters.add(commitMessageParam);

        // 提交 ID 参数（仅 rollback 操作需要）
        ToolParameter commitIdParam = ToolParameter.string(
            "commit_id", 
            "提交 ID（仅 rollback 操作需要）", 
            false
        );
        parameters.add(commitIdParam);

        // 分支名称参数（仅分支操作需要）
        ToolParameter branchNameParam = ToolParameter.string(
            "branch_name", 
            "分支名称（仅 create_branch、switch_branch、merge_branch 操作需要）", 
            false
        );
        parameters.add(branchNameParam);

        // 日志限制条数参数（仅 log 操作需要）
        ToolParameter logLimitParam = ToolParameter.integer(
            "log_limit", 
            "日志限制条数（仅 log 操作需要，默认 10）", 
            false
        );
        parameters.add(logLimitParam);

        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            // 获取操作类型
            String operation = context.getStringParameter("operation");
            if (operation == null) {
                return ToolResult.invalidInput(getToolId(), getName(), "缺少操作类型参数");
            }

            // 获取工作空间 ID
            String workspaceId = context.getStringParameter("workspace_id");
            if (workspaceId == null) {
                return ToolResult.invalidInput(getToolId(), getName(), "缺少工作空间 ID 参数");
            }

            // 获取工作空间路径
            String workspacePath = workspaceManager.getWorkspacePath(workspaceId);

            // 记录执行开始时间
            long startTime = System.currentTimeMillis();

            // 根据操作类型执行不同的 git 命令
            ToolResult result;
            switch (operation) {
                case "commit":
                    result = handleCommit(context, workspacePath, startTime);
                    break;
                case "status":
                    result = handleStatus(workspacePath, startTime);
                    break;
                case "log":
                    result = handleLog(context, workspacePath, startTime);
                    break;
                case "rollback":
                    result = handleRollback(context, workspacePath, startTime);
                    break;
                case "create_branch":
                    result = handleCreateBranch(context, workspacePath, startTime);
                    break;
                case "switch_branch":
                    result = handleSwitchBranch(context, workspacePath, startTime);
                    break;
                case "merge_branch":
                    result = handleMergeBranch(context, workspacePath, startTime);
                    break;
                default:
                    result = ToolResult.invalidInput(getToolId(), getName(), "不支持的操作类型: " + operation);
                    break;
            }

            return result;
        }).onErrorResume(e -> {
            log.error("执行 Git 操作时发生错误: {}", e.getMessage());
            return Mono.just(ToolResult.failure(getToolId(), getName(), "执行 Git 操作时发生错误: " + e.getMessage(), 0));
        });
    }

    private ToolResult handleCommit(ToolExecutionContext context, String workspacePath, long startTime) {
        String commitMessage = context.getStringParameter("commit_message");
        if (commitMessage == null) {
            return ToolResult.invalidInput(getToolId(), getName(), "缺少提交信息参数");
        }

        com.weiransoft.woagent.core.git.GitManager.GitCommitResult commitResult = gitManager.commitChanges(workspacePath, commitMessage).block();

        long executionTime = System.currentTimeMillis() - startTime;

        if (commitResult != null && commitResult.isSuccess()) {
            return ToolResult.success(getName(), commitResult, executionTime);
        } else {
            return ToolResult.failure(getToolId(), getName(), "提交失败: " + (commitResult != null ? commitResult.getMessage() : "未知错误"), executionTime);
        }
    }

    private ToolResult handleStatus(String workspacePath, long startTime) {
        String status = gitManager.getGitStatus(workspacePath).block();
        long executionTime = System.currentTimeMillis() - startTime;
        return ToolResult.success(getName(), status, executionTime);
    }

    private ToolResult handleLog(ToolExecutionContext context, String workspacePath, long startTime) {
        int logLimit = context.getIntegerParameter("log_limit", 10);

        String log = gitManager.getGitLog(workspacePath, logLimit).block();
        long executionTime = System.currentTimeMillis() - startTime;
        return ToolResult.success(getName(), log, executionTime);
    }

    private ToolResult handleRollback(ToolExecutionContext context, String workspacePath, long startTime) {
        String commitId = context.getStringParameter("commit_id");
        if (commitId == null) {
            return ToolResult.invalidInput(getToolId(), getName(), "缺少提交 ID 参数");
        }

        boolean success = gitManager.rollbackToCommit(workspacePath, commitId).block();
        long executionTime = System.currentTimeMillis() - startTime;

        if (success) {
            return ToolResult.success(getName(), "回滚成功到提交: " + commitId, executionTime);
        } else {
            return ToolResult.failure(getToolId(), getName(), "回滚失败", executionTime);
        }
    }

    private ToolResult handleCreateBranch(ToolExecutionContext context, String workspacePath, long startTime) {
        String branchName = context.getStringParameter("branch_name");
        if (branchName == null) {
            return ToolResult.invalidInput(getToolId(), getName(), "缺少分支名称参数");
        }

        boolean success = gitManager.createBranch(workspacePath, branchName).block();
        long executionTime = System.currentTimeMillis() - startTime;

        if (success) {
            return ToolResult.success(getName(), "分支创建成功: " + branchName, executionTime);
        } else {
            return ToolResult.failure(getToolId(), getName(), "分支创建失败", executionTime);
        }
    }

    private ToolResult handleSwitchBranch(ToolExecutionContext context, String workspacePath, long startTime) {
        String branchName = context.getStringParameter("branch_name");
        if (branchName == null) {
            return ToolResult.invalidInput(getToolId(), getName(), "缺少分支名称参数");
        }

        boolean success = gitManager.switchBranch(workspacePath, branchName).block();
        long executionTime = System.currentTimeMillis() - startTime;

        if (success) {
            return ToolResult.success(getName(), "分支切换成功: " + branchName, executionTime);
        } else {
            return ToolResult.failure(getToolId(), getName(), "分支切换失败", executionTime);
        }
    }

    private ToolResult handleMergeBranch(ToolExecutionContext context, String workspacePath, long startTime) {
        String branchName = context.getStringParameter("branch_name");
        if (branchName == null) {
            return ToolResult.invalidInput(getToolId(), getName(), "缺少分支名称参数");
        }

        boolean success = gitManager.mergeBranch(workspacePath, branchName).block();
        long executionTime = System.currentTimeMillis() - startTime;

        if (success) {
            return ToolResult.success(getName(), "分支合并成功: " + branchName, executionTime);
        } else {
            return ToolResult.failure(getToolId(), getName(), "分支合并失败", executionTime);
        }
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"git_tool\", \"arguments\": {\"operation\": \"status\", \"workspace_id\": \"ws-123\"}}";
    }
}
