package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.core.context.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话历史管理器
 * 管理 CLI 会话中的对话历史，包括加载、保存和截断
 * 通过 SessionBridge 直接访问会话，避免依赖 SessionManager 类型
 *
 * @since 1.0.0
 */
public class ConversationManager {

    private static final Logger log = LoggerFactory.getLogger(ConversationManager.class);

    private static final int MAX_HISTORY_ENTRIES = 20;
    private static final int MAX_MESSAGE_LENGTH = 2000;
    private static final String SESSION_ID = "cli-session";
    private static final String HISTORY_KEY = "conversationHistory";

    /**
     * 从 Session 加载对话历史
     * 直接通过 SessionBridge 获取会话，无需访问 SessionManager
     *
     * @param bridge 服务桥接器
     * @return 对话历史列表
     */
    @SuppressWarnings("unchecked")
    public List<String> getConversationHistory(ServiceBridge bridge) {
        try {
            var sessionBridge = bridge.getSessionBridge();
            if (sessionBridge != null) {
                Session session = sessionBridge.getSession(SESSION_ID).block();
                if (session != null) {
                    Object history = session.getAttribute(HISTORY_KEY);
                    if (history instanceof List) {
                        return (List<String>) history;
                    }
                }
            }
        } catch (Exception e) {
            // 忽略错误
        }
        return new ArrayList<>();
    }

    /**
     * 保存对话历史到 Session
     * 限制单条消息长度和总条数，防止内存溢出
     * 直接通过 SessionBridge 获取会话，无需访问 SessionManager
     *
     * @param bridge 服务桥接器
     * @param userInput 用户输入
     * @param llmResponse LLM 响应
     */
    public void saveConversationHistory(ServiceBridge bridge, String userInput, String llmResponse) {
        try {
            var sessionBridge = bridge.getSessionBridge();
            if (sessionBridge != null) {
                Session session = sessionBridge.getSession(SESSION_ID).block();
                if (session != null) {
                    @SuppressWarnings("unchecked")
                    List<String> history = (List<String>) session.getAttribute(HISTORY_KEY);
                    if (history == null) {
                        history = new ArrayList<>();
                    }

                    history.add("用户：" + truncateMessage(userInput, MAX_MESSAGE_LENGTH));
                    history.add("Clara: " + truncateMessage(llmResponse, MAX_MESSAGE_LENGTH));

                    // 限制历史记录条数
                    while (history.size() > MAX_HISTORY_ENTRIES) {
                        history.remove(0);
                    }

                    session.setAttribute(HISTORY_KEY, history);
                }
            }
        } catch (Exception e) {
            log.warn("保存对话历史失败: {}", e.getMessage());
        }
    }

    /**
     * 截断消息到指定长度
     *
     * @param message 原始消息
     * @param maxLength 最大长度
     * @return 截断后的消息
     */
    public String truncateMessage(String message, int maxLength) {
        if (message == null) {
            return "";
        }
        if (message.length() <= maxLength) {
            return message;
        }
        return message.substring(0, maxLength - 3) + "...";
    }
}
