package com.weiransoft.woagent.cli.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REPL 状态机
 * 管理 REPL 的各种交互模式
 *
 * @since 1.0.0
 */
public class REPLStateMachine {

    /** 当前状态 */
    private REPLState currentState = REPLState.NORMAL;

    /** 状态上下文 */
    private final Map<String, Object> context = new HashMap<>();

    /**
     * REPL 状态枚举
     */
    public enum REPLState {
        /** 普通模式 */
        NORMAL,
        /** Swarm 对话模式 */
        SWARM_CHAT,
        /** 确认模式 */
        CONFIRMATION
    }

    /**
     * 进入 Swarm 对话模式
     *
     * @param swarmId Swarm ID
     */
    public void enterSwarmChat(String swarmId) {
        this.currentState = REPLState.SWARM_CHAT;
        this.context.put("swarmId", swarmId);
        this.context.put("chatHistory", new ArrayList<>());
    }

    /**
     * 退出当前模式
     *
     * @return 之前的状态
     */
    public REPLState exitCurrentMode() {
        REPLState previous = this.currentState;
        this.currentState = REPLState.NORMAL;
        this.context.remove("swarmId");
        this.context.remove("chatHistory");
        return previous;
    }

    /**
     * 进入确认模式
     *
     * @param intent 待确认的意图
     */
    public void enterConfirmationMode(Object intent) {
        this.currentState = REPLState.CONFIRMATION;
        this.context.put("pendingIntent", intent);
    }

    /**
     * 退出确认模式
     */
    public void exitConfirmationMode() {
        this.currentState = REPLState.NORMAL;
        this.context.remove("pendingIntent");
    }

    /**
     * 获取当前状态
     *
     * @return 当前状态
     */
    public REPLState getCurrentState() {
        return currentState;
    }

    /**
     * 检查是否在 Swarm 对话模式
     *
     * @return 是否在 Swarm 对话模式
     */
    public boolean isInSwarmChat() {
        return currentState == REPLState.SWARM_CHAT;
    }

    /**
     * 检查是否在确认模式
     *
     * @return 是否在确认模式
     */
    public boolean isInConfirmation() {
        return currentState == REPLState.CONFIRMATION;
    }

    /**
     * 获取当前 Swarm ID（如果在 Swarm 模式）
     *
     * @return Swarm ID
     */
    public Optional<String> getCurrentSwarmId() {
        if (this.currentState == REPLState.SWARM_CHAT) {
            return Optional.ofNullable((String) context.get("swarmId"));
        }
        return Optional.empty();
    }

    /**
     * 获取待确认的意图
     *
     * @return 意图
     */
    public Optional<Object> getPendingIntent() {
        if (this.currentState == REPLState.CONFIRMATION) {
            return Optional.ofNullable(context.get("pendingIntent"));
        }
        return Optional.empty();
    }

    /**
     * 添加聊天历史
     *
     * @param message 消息
     */
    public void addChatHistory(Object message) {
        if (context.containsKey("chatHistory")) {
            @SuppressWarnings("unchecked")
            List<Object> history = (List<Object>) context.get("chatHistory");
            history.add(message);
        }
    }

    /**
     * 获取聊天历史
     *
     * @return 聊天历史
     */
    @SuppressWarnings("unchecked")
    public List<Object> getChatHistory() {
        if (context.containsKey("chatHistory")) {
            return new ArrayList<>((List<Object>) context.get("chatHistory"));
        }
        return new ArrayList<>();
    }

    /**
     * 获取提示符
     *
     * @return 提示符
     */
    public String getPrompt() {
        return switch (currentState) {
            case NORMAL -> "woagent> ";
            case SWARM_CHAT -> "[Swarm " + context.get("swarmId") + "]> ";
            case CONFIRMATION -> "[确认] ";
        };
    }
}
