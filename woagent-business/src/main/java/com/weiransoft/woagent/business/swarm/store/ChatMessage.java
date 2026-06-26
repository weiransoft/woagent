package com.weiransoft.woagent.business.swarm.store;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 聊天消息
 * 表示智能体间的通信消息
 * 
 * 根据智能代理集群模块 PRD，ChatMessage 用于：
 * - 任务分配
 * - 状态更新
 * - 共识请求
 * - 澄清请求
 */
public class ChatMessage {

    /**
     * 消息 ID
     */
    private final String messageId;

    /**
     * 运行 ID
     */
    private final String runId;

    /**
     * 任务 ID
     */
    private final String taskId;

    /**
     * 作者
     */
    private final String author;

    /**
     * 作者类型
     */
    private final String authorType;

    /**
     * 消息类型
     */
    private final ChatMessageType messageType;

    /**
     * 消息内容
     */
    private final String content;

    /**
     * 语言
     */
    private final String lang;

    /**
     * 时间戳
     */
    private final Instant timestamp;

    /**
     * 父消息 ID
     */
    private final String parentId;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 消息类型枚举
     */
    public enum ChatMessageType {
        TASK_ASSIGNMENT("任务分配", "分配任务给智能体"),
        TASK_STATUS("任务状态", "更新任务状态"),
        TASK_PROGRESS("任务进度", "报告任务进度"),
        TASK_COMPLETION("任务完成", "报告任务完成"),
        TASK_FAILURE("任务失败", "报告任务失败"),
        CONSENSUS_REQUEST("共识请求", "请求共识"),
        CONSENSUS_RESPONSE("共识响应", "响应共识请求"),
        DISAGREEMENT("异议报告", "报告异议"),
        CLARIFICATION("澄清请求", "请求澄清"),
        CORRECTION("纠正", "提供纠正"),
        INFO("信息", "一般信息"),
        BOSS_APPROVAL_REQUEST("Boss审批请求", "请求Boss审批"),
        BOSS_APPROVAL_RESPONSE("Boss审批响应", "响应Boss审批");

        private final String displayName;
        private final String description;

        ChatMessageType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造方法
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param authorType 作者类型
     * @param messageType 消息类型
     * @param content 消息内容
     * @param lang 语言
     * @param parentId 父消息 ID
     */
    public ChatMessage(String runId, String taskId, String author, String authorType,
                       ChatMessageType messageType, String content, String lang, String parentId) {
        this.messageId = UUID.randomUUID().toString();
        this.runId = runId;
        this.taskId = taskId;
        this.author = author;
        this.authorType = authorType;
        this.messageType = messageType;
        this.content = content;
        this.lang = lang != null ? lang : "en";
        this.timestamp = Instant.now();
        this.parentId = parentId;
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建任务分配消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param taskDescription 任务描述
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage taskAssignment(String runId, String taskId, 
                                              String author, String taskDescription, String lang) {
        return new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.TASK_ASSIGNMENT, taskDescription, lang, null);
    }

    /**
     * 创建任务状态消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param status 状态
     * @param details 详情
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage taskStatus(String runId, String taskId,
                                          String author, String status, String details, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.TASK_STATUS, status, lang, null);
        msg.setMetadata("details", details);
        return msg;
    }

    /**
     * 创建任务进度消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param progress 进度
     * @param total 总量
     * @param message 消息
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage taskProgress(String runId, String taskId, String author,
                                            double progress, double total, String message, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.TASK_PROGRESS, message, lang, null);
        msg.setMetadata("progress", progress);
        msg.setMetadata("total", total);
        return msg;
    }

    /**
     * 创建任务完成消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param result 结果
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage taskCompletion(String runId, String taskId,
                                              String author, String result, String lang) {
        return new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.TASK_COMPLETION, result, lang, null);
    }

    /**
     * 创建任务失败消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param error 错误信息
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage taskFailure(String runId, String taskId,
                                           String author, String error, String lang) {
        return new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.TASK_FAILURE, error, lang, null);
    }

    /**
     * 创建共识请求消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param question 问题
     * @param options 选项
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage consensusRequest(String runId, String taskId, String author,
                                                String question, String[] options, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.CONSENSUS_REQUEST, question, lang, null);
        msg.setMetadata("options", options);
        return msg;
    }

    /**
     * 创建共识响应消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param response 响应
     * @param parentId 父消息 ID
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage consensusResponse(String runId, String taskId, String author,
                                                 String response, String parentId, String lang) {
        return new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.CONSENSUS_RESPONSE, response, lang, parentId);
    }

    /**
     * 创建异议报告消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param issue 问题
     * @param suggestion 建议
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage disagreement(String runId, String taskId, String author,
                                            String issue, String suggestion, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.DISAGREEMENT, issue, lang, null);
        msg.setMetadata("suggestion", suggestion);
        return msg;
    }

    /**
     * 创建澄清请求消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param question 问题
     * @param parentId 父消息 ID
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage clarification(String runId, String taskId, String author,
                                             String question, String parentId, String lang) {
        return new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.CLARIFICATION, question, lang, parentId);
    }

    /**
     * 创建 Boss 审批请求消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param issue 问题
     * @param options 选项
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage bossApprovalRequest(String runId, String taskId, String author,
                                                   String issue, String[] options, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "agent",
                ChatMessageType.BOSS_APPROVAL_REQUEST, issue, lang, null);
        msg.setMetadata("options", options);
        return msg;
    }

    /**
     * 创建 Boss 审批响应消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param author 作者
     * @param approved 是否批准
     * @param decision 决定
     * @param parentId 父消息 ID
     * @param lang 语言
     * @return 消息实例
     */
    public static ChatMessage bossApprovalResponse(String runId, String taskId, String author,
                                                    boolean approved, String decision, 
                                                    String parentId, String lang) {
        ChatMessage msg = new ChatMessage(runId, taskId, author, "boss",
                ChatMessageType.BOSS_APPROVAL_RESPONSE, decision, lang, parentId);
        msg.setMetadata("approved", approved);
        return msg;
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    // Getters

    public String getMessageId() {
        return messageId;
    }

    public String getRunId() {
        return runId;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getAuthor() {
        return author;
    }

    public String getAuthorType() {
        return authorType;
    }

    public ChatMessageType getMessageType() {
        return messageType;
    }

    public String getContent() {
        return content;
    }

    public String getLang() {
        return lang;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getParentId() {
        return parentId;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
