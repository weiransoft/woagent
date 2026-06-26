package com.weiransoft.woagent.core.skill;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能执行上下文
 * 提供技能执行所需的环境信息
 */
public class SkillExecutionContext {
    /**
     * 用户 ID
     */
    private String userId;
    
    /**
     * 对话线程 ID
     */
    private String threadId;
    
    /**
     * 技能参数
     */
    private Map<String, Object> parameters = new ConcurrentHashMap<>();
    
    /**
     * 工作空间路径
     */
    private String workspacePath;
    
    /**
     * 上传路径
     */
    private String uploadsPath;
    
    /**
     * 输出路径
     */
    private String outputsPath;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getThreadId() {
        return threadId;
    }

    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }

    public String getWorkspacePath() {
        return workspacePath;
    }

    public void setWorkspacePath(String workspacePath) {
        this.workspacePath = workspacePath;
    }

    public String getUploadsPath() {
        return uploadsPath;
    }

    public void setUploadsPath(String uploadsPath) {
        this.uploadsPath = uploadsPath;
    }

    public String getOutputsPath() {
        return outputsPath;
    }

    public void setOutputsPath(String outputsPath) {
        this.outputsPath = outputsPath;
    }
}
