package com.weiransoft.woagent.business.swarm.context;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 上下文快照
 * 保存上下文的不可变快照
 */
public class ContextSnapshot {

    private final String contextId;
    private final String agentId;
    private final String agentType;
    private final Map<String, Object> variables;
    private final List<ContextMessage> messages;
    private final AgentContext.ExecutionState state;
    private final Instant snapshotTime;

    /**
     * 构造方法
     * 
     * @param context 原始上下文
     */
    public ContextSnapshot(AgentContext context) {
        this.contextId = context.getContextId();
        this.agentId = context.getAgentId();
        this.agentType = context.getAgentType();
        this.variables = new HashMap<>(context.getVariables());
        this.messages = new ArrayList<>(context.getMessages());
        this.state = context.getState();
        this.snapshotTime = Instant.now();
    }

    // Getters

    public String getContextId() {
        return contextId;
    }

    public String getAgentId() {
        return agentId;
    }

    public String getAgentType() {
        return agentType;
    }

    public Map<String, Object> getVariables() {
        return new HashMap<>(variables);
    }

    public List<ContextMessage> getMessages() {
        return new ArrayList<>(messages);
    }

    public AgentContext.ExecutionState getState() {
        return state;
    }

    public Instant getSnapshotTime() {
        return snapshotTime;
    }
}
