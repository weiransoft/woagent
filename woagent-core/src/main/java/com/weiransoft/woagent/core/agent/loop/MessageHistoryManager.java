package com.weiransoft.woagent.core.agent.loop;

import org.springframework.ai.chat.messages.Message;

import java.util.List;
import java.util.function.Consumer;

/**
 * 消息历史管理器接口
 *
 * 核心职责：统一管理对话历史，作为Agent Loop的唯一可信状态源
 *
 * 设计原则：
 * 1. 线程安全：支持并发访问
 * 2. 可持久化：支持断点恢复
 * 3. 可压缩：自动摘要旧消息
 * 4. 可追溯：完整记录Tool调用链路
 *
 * 该接口是隐式状态Agent Loop的核心，所有对话状态都通过此接口管理，
 * 不再依赖字符串解析或正则表达式匹配
 *
 * @author woagent
 * @since 2026-04-11
 */
public interface MessageHistoryManager {

    // ==================== 消息添加操作 ====================

    /**
     * 添加用户消息
     *
     * @param content 用户消息内容
     */
    void addUserMessage(String content);

    /**
     * 添加助手消息
     *
     * @param content 助手消息内容
     */
    void addAssistantMessage(String content);

    /**
     * 添加工具调用结果
     *
     * @param toolName 工具名称
     * @param result 执行结果
     * @param toolCallId 工具调用ID（用于关联ToolCall和ToolResult）
     */
    void addToolMessage(String toolName, String result, String toolCallId);

    /**
     * 添加系统消息
     *
     * @param content 系统消息内容
     */
    void addSystemMessage(String content);

    // ==================== 消息查询操作 ====================

    /**
     * 获取完整历史（用于LLM调用）
     *
     * @return 消息列表
     */
    List<Message> getMessages();

    /**
     * 获取最近N条消息
     *
     * @param count 消息数量
     * @return 最近的消息列表
     */
    List<Message> getRecentMessages(int count);

    /**
     * 获取当前消息数量
     *
     * @return 消息数量
     */
    int size();

    /**
     * 检查历史是否为空
     *
     * @return 是否为空
     */
    boolean isEmpty();

    // ==================== 会话管理操作 ====================

    /**
     * 获取消息历史会话ID
     *
     * @return 会话ID
     */
    String getSessionId();

    /**
     * 设置会话ID
     *
     * @param sessionId 会话ID
     */
    void setSessionId(String sessionId);

    // ==================== 历史压缩操作 ====================

    /**
     * 压缩历史（使用LLM摘要）
     *
     * 当消息数量超过阈值时，自动压缩旧消息
     * 压缩后的消息会保留关键信息，用于后续对话
     *
     * @param summaryPrompt 摘要提示词模板
     * @return 压缩后的摘要内容
     */
    String compress(String summaryPrompt);

    /**
     * 清空历史
     */
    void clear();

    // ==================== 事件订阅操作 ====================

    /**
     * 订阅消息变化事件
     *
     * 当有新消息添加时，通知订阅者
     * 可用于日志记录、监控等场景
     *
     * @param consumer 消息消费者
     * @return 取消订阅的回调
     */
    Consumer<Boolean> subscribeToChanges(Consumer<Message> consumer);

    // ==================== 持久化操作 ====================

    /**
     * 导出历史用于持久化
     *
     * 将当前消息历史导出为列表，用于断点恢复等场景
     *
     * @return 导出的消息列表
     */
    List<Message> export();

    /**
     * 从持久化恢复历史
     *
     * 从之前导出的消息列表恢复历史状态
     *
     * @param messages 消息列表
     */
    void importHistory(List<Message> messages);

    // ==================== 工具调用相关 ====================

    /**
     * 获取最近的ToolCall关联信息
     *
     * 用于追踪ToolCall和ToolResult的对应关系
     *
     * @param toolCallId 工具调用ID
     * @return 关联的工具调用信息，如果没有找到返回null
     */
    default ToolCallInfo getToolCallInfo(String toolCallId) {
        return null;
    }

    /**
     * 记录ToolCall信息
     *
     * @param toolCallId 工具调用ID
     * @param toolName 工具名称
     * @param arguments 调用参数
     */
    default void recordToolCall(String toolCallId, String toolName, String arguments) {
    }

    /**
     * 工具调用信息
     * 用于追踪ToolCall和ToolResult的关联
     */
    record ToolCallInfo(String toolCallId, String toolName, String arguments, long timestamp) {
    }
}