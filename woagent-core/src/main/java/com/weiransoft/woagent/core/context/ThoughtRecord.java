package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.Map;

/**
 * 思考记录
 * 记录模型的一次思考过程
 * 
 * 核心功能：
 * 1. 思考ID：唯一标识每次思考
 * 2. 输入输出：记录思考的输入和输出
 * 3. 时间戳：记录思考时间
 * 4. 元数据：存储额外信息
 */
public class ThoughtRecord {
    
    /**
     * 思考ID
     */
    private String thoughtId;
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 思考输入
     */
    private String input;
    
    /**
     * 思考输出
     */
    private String output;
    
    /**
     * 思考时间戳
     */
    private Instant timestamp;
    
    /**
     * 元数据
     */
    private Map<String, Object> metadata;
    
    /**
     * 默认构造方法
     */
    public ThoughtRecord() {
        this.timestamp = java.time.Instant.now();
    }
    
    /**
     * 获取思考ID
     * @return 思考ID
     */
    public String getThoughtId() {
        return thoughtId;
    }
    
    /**
     * 设置思考ID
     * @param thoughtId 思考ID
     */
    public void setThoughtId(String thoughtId) {
        this.thoughtId = thoughtId;
    }
    
    /**
     * 获取任务ID
     * @return 任务ID
     */
    public String getTaskId() {
        return taskId;
    }
    
    /**
     * 设置任务ID
     * @param taskId 任务ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    /**
     * 获取思考输入
     * @return 思考输入
     */
    public String getInput() {
        return input;
    }
    
    /**
     * 设置思考输入
     * @param input 思考输入
     */
    public void setInput(String input) {
        this.input = input;
    }
    
    /**
     * 获取思考输出
     * @return 思考输出
     */
    public String getOutput() {
        return output;
    }
    
    /**
     * 设置思考输出
     * @param output 思考输出
     */
    public void setOutput(String output) {
        this.output = output;
    }
    
    /**
     * 获取思考时间戳
     * @return 思考时间戳
     */
    public Instant getTimestamp() {
        return timestamp;
    }
    
    /**
     * 设置思考时间戳
     * @param timestamp 思考时间戳
     */
    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
    
    /**
     * 获取元数据
     * @return 元数据
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    /**
     * 设置元数据
     * @param metadata 元数据
     */
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
}
