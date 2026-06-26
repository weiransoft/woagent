package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 子任务上下文
 * 子智能体执行子任务时的上下文
 * 
 * 核心功能：
 * 1. 继承的上下文：从父任务继承的上下文
 * 2. 本地上下文：子任务本地的上下文
 * 3. 共享上下文：与其他子任务共享的上下文
 * 4. 输出上下文：子任务的输出上下文
 */
public class SubtaskContext {
    
    /**
     * 子任务ID
     */
    private String subtaskId;
    
    /**
     * 父任务ID
     */
    private String parentTaskId;
    
    /**
     * 子任务定义
     */
    private SubtaskDefinition subtaskDefinition;
    
    /**
     * 继承的上下文
     */
    private InheritedContext inheritedContext;
    
    /**
     * 本地上下文
     */
    private LocalContext localContext;
    
    /**
     * 共享上下文
     */
    private SharedContext sharedContext;
    
    /**
     * 输出上下文
     */
    private OutputContext outputContext;
    
    /**
     * 上下文版本
     */
    private long version;
    
    /**
     * 最后更新时间
     */
    private Instant lastUpdatedAt;
    
    /**
     * 构造函数
     */
    public SubtaskContext() {
        this.version = 1;
        this.lastUpdatedAt = Instant.now();
    }
    
    /**
     * 获取子任务ID
     */
    public String getSubtaskId() {
        return subtaskId;
    }
    
    /**
     * 设置子任务ID
     */
    public void setSubtaskId(String subtaskId) {
        this.subtaskId = subtaskId;
    }
    
    /**
     * 获取父任务ID
     */
    public String getParentTaskId() {
        return parentTaskId;
    }
    
    /**
     * 设置父任务ID
     */
    public void setParentTaskId(String parentTaskId) {
        this.parentTaskId = parentTaskId;
    }
    
    /**
     * 获取子任务定义
     */
    public SubtaskDefinition getSubtaskDefinition() {
        return subtaskDefinition;
    }
    
    /**
     * 设置子任务定义
     */
    public void setSubtaskDefinition(SubtaskDefinition subtaskDefinition) {
        this.subtaskDefinition = subtaskDefinition;
    }
    
    /**
     * 获取继承的上下文
     */
    public InheritedContext getInheritedContext() {
        return inheritedContext;
    }
    
    /**
     * 设置继承的上下文
     */
    public void setInheritedContext(InheritedContext inheritedContext) {
        this.inheritedContext = inheritedContext;
    }
    
    /**
     * 获取本地上下文
     */
    public LocalContext getLocalContext() {
        return localContext;
    }
    
    /**
     * 设置本地上下文
     */
    public void setLocalContext(LocalContext localContext) {
        this.localContext = localContext;
    }
    
    /**
     * 获取共享上下文
     */
    public SharedContext getSharedContext() {
        return sharedContext;
    }
    
    /**
     * 设置共享上下文
     */
    public void setSharedContext(SharedContext sharedContext) {
        this.sharedContext = sharedContext;
    }
    
    /**
     * 获取输出上下文
     */
    public OutputContext getOutputContext() {
        return outputContext;
    }
    
    /**
     * 设置输出上下文
     */
    public void setOutputContext(OutputContext outputContext) {
        this.outputContext = outputContext;
    }
    
    /**
     * 获取上下文版本
     */
    public long getVersion() {
        return version;
    }
    
    /**
     * 设置上下文版本
     */
    public void setVersion(long version) {
        this.version = version;
    }
    
    /**
     * 获取最后更新时间
     */
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    /**
     * 设置最后更新时间
     */
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    /**
     * 递增版本号
     */
    public void incrementVersion() {
        this.version++;
        this.lastUpdatedAt = Instant.now();
    }
}

/**
 * 子任务定义
 */
class SubtaskDefinition {
    private String subtaskId;
    private String subtaskType;
    private String subtaskGoal;
    private List<String> requirements;
    private Map<String, Object> constraints;
    private Integer priority;
    private Instant deadline;
    
    public String getSubtaskId() {
        return subtaskId;
    }
    
    public void setSubtaskId(String subtaskId) {
        this.subtaskId = subtaskId;
    }
    
    public String getSubtaskType() {
        return subtaskType;
    }
    
    public void setSubtaskType(String subtaskType) {
        this.subtaskType = subtaskType;
    }
    
    public String getSubtaskGoal() {
        return subtaskGoal;
    }
    
    public void setSubtaskGoal(String subtaskGoal) {
        this.subtaskGoal = subtaskGoal;
    }
    
    public List<String> getRequirements() {
        return requirements;
    }
    
    public void setRequirements(List<String> requirements) {
        this.requirements = requirements;
    }
    
    public Map<String, Object> getConstraints() {
        return constraints;
    }
    
    public void setConstraints(Map<String, Object> constraints) {
        this.constraints = constraints;
    }
    
    public Integer getPriority() {
        return priority;
    }
    
    public void setPriority(Integer priority) {
        this.priority = priority;
    }
    
    public Instant getDeadline() {
        return deadline;
    }
    
    public void setDeadline(Instant deadline) {
        this.deadline = deadline;
    }
}

/**
 * 继承的上下文
 */
class InheritedContext {
    private GlobalContext globalContext;
    private TaskDefinition taskDefinition;
    private List<IntermediateResult> relevantIntermediateResults;
    private Map<String, Object> sharedData;
    
    public GlobalContext getGlobalContext() {
        return globalContext;
    }
    
    public void setGlobalContext(GlobalContext globalContext) {
        this.globalContext = globalContext;
    }
    
    public TaskDefinition getTaskDefinition() {
        return taskDefinition;
    }
    
    public void setTaskDefinition(TaskDefinition taskDefinition) {
        this.taskDefinition = taskDefinition;
    }
    
    public List<IntermediateResult> getRelevantIntermediateResults() {
        return relevantIntermediateResults;
    }
    
    public void setRelevantIntermediateResults(List<IntermediateResult> relevantIntermediateResults) {
        this.relevantIntermediateResults = relevantIntermediateResults;
    }
    
    public Map<String, Object> getSharedData() {
        return sharedData;
    }
    
    public void setSharedData(Map<String, Object> sharedData) {
        this.sharedData = sharedData;
    }
}

/**
 * 本地上下文
 */
class LocalContext {
    private Map<String, Object> workingMemory;
    private List<ThoughtRecord> thoughtHistory;
    private Map<String, Object> contextWindow;
    private Map<String, Object> localData;
    
    public Map<String, Object> getWorkingMemory() {
        return workingMemory;
    }
    
    public void setWorkingMemory(Map<String, Object> workingMemory) {
        this.workingMemory = workingMemory;
    }
    
    public List<ThoughtRecord> getThoughtHistory() {
        return thoughtHistory;
    }
    
    public void setThoughtHistory(List<ThoughtRecord> thoughtHistory) {
        this.thoughtHistory = thoughtHistory;
    }
    
    public Map<String, Object> getContextWindow() {
        return contextWindow;
    }
    
    public void setContextWindow(Map<String, Object> contextWindow) {
        this.contextWindow = contextWindow;
    }
    
    public Map<String, Object> getLocalData() {
        return localData;
    }
    
    public void setLocalData(Map<String, Object> localData) {
        this.localData = localData;
    }
}

/**
 * 共享上下文
 */
class SharedContext {
    private String sharedContextId;
    private Map<String, Object> sharedData;
    private List<String> participants;
    private Map<String, Instant> lastAccessTimes;
    
    public String getSharedContextId() {
        return sharedContextId;
    }
    
    public void setSharedContextId(String sharedContextId) {
        this.sharedContextId = sharedContextId;
    }
    
    public Map<String, Object> getSharedData() {
        return sharedData;
    }
    
    public void setSharedData(Map<String, Object> sharedData) {
        this.sharedData = sharedData;
    }
    
    public List<String> getParticipants() {
        return participants;
    }
    
    public void setParticipants(List<String> participants) {
        this.participants = participants;
    }
    
    public Map<String, Instant> getLastAccessTimes() {
        return lastAccessTimes;
    }
    
    public void setLastAccessTimes(Map<String, Instant> lastAccessTimes) {
        this.lastAccessTimes = lastAccessTimes;
    }
}

/**
 * 输出上下文
 */
class OutputContext {
    private String result;
    private List<IntermediateResult> intermediateResults;
    private List<ThoughtRecord> thoughtHistory;
    private Map<String, Object> metadata;
    private String status;
    private String errorMessage;
    
    public String getResult() {
        return result;
    }
    
    public void setResult(String result) {
        this.result = result;
    }
    
    public List<IntermediateResult> getIntermediateResults() {
        return intermediateResults;
    }
    
    public void setIntermediateResults(List<IntermediateResult> intermediateResults) {
        this.intermediateResults = intermediateResults;
    }
    
    public List<ThoughtRecord> getThoughtHistory() {
        return thoughtHistory;
    }
    
    public void setThoughtHistory(List<ThoughtRecord> thoughtHistory) {
        this.thoughtHistory = thoughtHistory;
    }
    
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
