package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.workspace.WorkspaceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 任务执行器
 * 负责执行任务并创建文件/文档
 * 
 * 核心功能：
 * 1. 执行任务并调用工具
 * 2. 集成 WorkspaceManager 管理文件路径
 * 3. 支持创建代码文件和文档
 * 4. 记录任务执行结果
 */
@Component("WoAgentTaskExecutor")
public class TaskExecutor {

    private static final Logger logger = LoggerFactory.getLogger(TaskExecutor.class);

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * 工作空间管理器
     */
    private final WorkspaceManager workspaceManager;

    /**
     * 构造方法
     * @param toolExecutor 工具执行器
     * @param workspaceManager 工作空间管理器
     */
    public TaskExecutor(ToolExecutor toolExecutor, WorkspaceManager workspaceManager) {
        this.toolExecutor = toolExecutor;
        this.workspaceManager = workspaceManager;
    }

    /**
     * 执行任务
     * @param task 任务
     * @param projectName 项目名称
     * @param agentId 智能体ID
     * @return 执行结果
     */
    public Mono<TaskExecutionResult> executeTask(Task task, String projectName, String agentId) {
        logger.info("开始执行任务: {} (任务ID: {}, Agent: {}, Project: {})", task.getTitle(), task.getId(), agentId, projectName);

        // 获取项目名称（优先使用任务中的项目名称）
        String finalProjectName = projectName != null ? projectName : (task.getProjectName() != null ? task.getProjectName() : "default");

        // 初始化工作空间（基于项目名称）
        return workspaceManager.initializeWorkspace(finalProjectName)
                .then(Mono.fromCallable(() -> {
                    // 获取任务类型
                    String taskType = task.getBusinessTypeEnum() != null ? task.getBusinessTypeEnum().name() : "OTHER";
                    String taskTitle = task.getTitle();
                    String taskDescription = task.getDescription();

                    // 根据任务类型决定如何执行
                    TaskExecutionResult result = new TaskExecutionResult();
                    result.setTaskId(task.getId());
                    result.setAgentId(agentId);
                    result.setSuccess(false);

                    try {
                        // 检查任务是否需要创建文件/文档
                        if (needsFileCreation(taskType, taskTitle, taskDescription)) {
                            // 执行文件创建任务
                            executeFileCreationTask(task, finalProjectName, result);
                        } else {
                            // 执行普通任务
                            executeNormalTask(task, finalProjectName, agentId, result);
                        }

                        result.setSuccess(true);
                        result.setMessage("任务执行成功");

                    } catch (Exception e) {
                        logger.error("任务执行失败: {}", e.getMessage(), e);
                        result.setMessage("任务执行失败: " + e.getMessage());
                    }

                    return result;
                }));
    }

    /**
     * 判断任务是否需要创建文件/文档
     * @param taskType 任务类型
     * @param taskTitle 任务标题
     * @param taskDescription 任务描述
     * @return 是否需要创建文件
     */
    private boolean needsFileCreation(String taskType, String taskTitle, String taskDescription) {
        // 检查任务类型
        if (taskType != null) {
            if (taskType.contains("CODE") || taskType.contains("DOCUMENT") || taskType.contains("DESIGN")) {
                return true;
            }
        }

        // 检查任务标题和描述
        String combined = (taskTitle + " " + taskDescription).toLowerCase();
        String[] keywords = {"代码", "文件", "文档", "设计", "创建", "生成", "编写", "开发"};
        for (String keyword : keywords) {
            if (combined.contains(keyword)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 执行文件创建任务
     * @param task 任务
     * @param projectName 项目名称
     * @param result 执行结果
     */
    private void executeFileCreationTask(Task task, String projectName, TaskExecutionResult result) {
        String taskTitle = task.getTitle();
        String filePath = task.getFilePath();

        // 构建文件路径 - 使用 workspace 根目录 + 项目名称 + 相对路径
        String workspacePath = workspaceManager.getWorkspacePath(projectName);
        
        // 如果任务中指定了文件路径，则使用该路径
        if (filePath != null && !filePath.isEmpty()) {
            // 移除路径开头的斜杠，避免绝对路径问题
            filePath = filePath.startsWith("/") ? filePath.substring(1) : filePath;
            String fullPath = workspacePath + "/" + filePath;
            
            // 确保文件名存在
            String fileName = generateFileNameFromPath(fullPath);
            if (!fullPath.endsWith(".md")) {
                fullPath = fullPath + "/" + fileName;
            }
            
            filePath = fullPath;
        } else {
            // 如果没有指定路径，使用默认文件名
            String fileName = generateFileName(taskTitle);
            filePath = workspacePath + "/" + fileName;
        }

        // 构建文件内容
        String fileContent = buildFileContent(task, projectName);

        // 使用 FileWriteTool 创建文件
        Map<String, Object> parameters = Map.of(
                "path", filePath,
                "content", fileContent,
                "createDirs", true
        );

        // 同步等待工具执行结果
        ToolResult toolResult = toolExecutor.execute("file_write", parameters).block();
        
        if (toolResult != null && toolResult.isSuccess()) {
            logger.info("文件创建成功: {}", filePath);
            result.setDeliverables(Map.of(
                    "type", "file",
                    "path", filePath,
                    "name", new java.io.File(filePath).getName(),
                    "size", fileContent.length()
            ));
        } else {
            String errorMsg = toolResult != null ? toolResult.getError() : "未知错误";
            logger.error("文件创建失败: {}", errorMsg);
            result.setMessage("文件创建失败: " + errorMsg);
        }
    }

    /**
     * 从路径中提取文件名
     * @param fullPath 完整路径
     * @return 文件名
     */
    private String generateFileNameFromPath(String fullPath) {
        java.io.File file = new java.io.File(fullPath);
        String fileName = file.getName();
        
        // 如果是目录，生成默认文件名
        if (fileName.isEmpty() || fileName.equals(fullPath)) {
            return "untitled_" + System.currentTimeMillis() + ".md";
        }
        
        // 如果没有扩展名，添加 .md
        if (!fileName.contains(".")) {
            return fileName + ".md";
        }
        
        return fileName;
    }

    /**
     * 执行普通任务
     * @param task 任务
     * @param projectName 项目名称
     * @param agentId 智能体ID
     * @param result 执行结果
     */
    private void executeNormalTask(Task task, String projectName, String agentId, TaskExecutionResult result) {
        // 对于普通任务，使用 LLM 生成响应
        // 实际项目中应该调用 LLM 服务
        result.setDeliverables(Map.of(
                "type", "response",
                "content", "任务执行完成",
                "agentId", agentId
        ));
    }

    /**
     * 生成文件名
     * @param taskTitle 任务标题
     * @return 文件名
     */
    private String generateFileName(String taskTitle) {
        // 移除特殊字符
        String cleanTitle = taskTitle.replaceAll("[^a-zA-Z0-9\\u4e00-\\u9fff]", "_");
        // 生成文件名
        return cleanTitle + "_" + System.currentTimeMillis() + ".md";
    }

    /**
     * 构建文件内容
     * @param task 任务
     * @param projectName 项目名称
     * @return 文件内容
     */
    private String buildFileContent(Task task, String projectName) {
        StringBuilder content = new StringBuilder();
        content.append("# ").append(task.getTitle()).append("\n\n");

        content.append("## 任务信息\n\n");
        content.append("- **任务ID**: ").append(task.getId()).append("\n");
        content.append("- **任务标题**: ").append(task.getTitle()).append("\n");
        content.append("- **任务描述**: ").append(task.getDescription()).append("\n");
        content.append("- **任务类型**: ").append(task.getBusinessTypeEnum() != null ? task.getBusinessTypeEnum().name() : "OTHER").append("\n");
        content.append("- **任务优先级**: ").append(task.getBusinessPriorityEnum() != null ? task.getBusinessPriorityEnum().name() : "MEDIUM").append("\n");
        content.append("- **项目名称**: ").append(projectName).append("\n");
        content.append("- **创建时间**: ").append(java.time.Instant.now()).append("\n\n");

        content.append("## 任务详情\n\n");
        content.append(task.getDescription()).append("\n\n");

        content.append("## 执行结果\n\n");
        content.append("- **状态**: 待执行\n");
        content.append("- **执行时间**: ").append(java.time.Instant.now()).append("\n\n");

        content.append("---\n\n");
        content.append("*此文件由 WoAgent 任务系统自动生成*\n");

        return content.toString();
    }
}
