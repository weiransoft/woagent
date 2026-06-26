package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 思考上下文管理器
 * 在多次思考之间保持上下文一致性
 * 
 * 核心功能：
 * 1. 创建思考上下文
 * 2. 更新思考上下文
 * 3. 构建思考提示
 * 4. 管理上下文窗口
 */
@Component
public class ThoughtContextManager {

    private static final Logger log = LoggerFactory.getLogger(ThoughtContextManager.class);

    /**
     * 创建思考上下文
     * @param taskId 任务ID
     * @return 思考上下文
     */
    public ThoughtContext createThoughtContext(String taskId) {
        log.info("创建思考上下文，任务ID: {}", taskId);
        
        ThoughtContext context = new ThoughtContext();
        context.setTaskId(taskId);
        context.setContextId(generateContextId());
        context.setCreatedAt(Instant.now());
        context.setVersion(1);
        
        ContextWindow contextWindow = new ContextWindow();
        contextWindow.setMaxTokens(4000);
        contextWindow.setCurrentTokens(0);
        contextWindow.setWindow(new ArrayList<>());
        context.setContextWindow(contextWindow);
        
        context.setThoughtChain(new ArrayList<>());
        
        log.debug("思考上下文创建完成，上下文ID: {}", context.getContextId());
        return context;
    }

    /**
     * 更新思考上下文
     * @param context 思考上下文
     * @param thought 思考记录
     */
    public void updateThoughtContext(ThoughtContext context, ThoughtRecord thought) {
        log.info("更新思考上下文，上下文ID: {}", context.getContextId());
        
        if (context.getThoughtChain() == null) {
            context.setThoughtChain(new ArrayList<>());
        }
        
        context.getThoughtChain().add(thought);
        
        updateContextWindow(context, thought);
        
        context.setVersion(context.getVersion() + 1);
        
        saveThoughtContext(context);
        
        log.debug("思考上下文更新完成");
    }

    /**
     * 构建思考提示
     * @param context 思考上下文
     * @param currentInput 当前输入
     * @return 思考提示
     */
    public String buildThoughtPrompt(ThoughtContext context, String currentInput) {
        log.debug("构建思考提示，上下文ID: {}", context.getContextId());
        
        StringBuilder prompt = new StringBuilder();
        
        prompt.append(buildContextSummary(context));
        
        prompt.append(buildRelevantThoughtHistory(context));
        
        prompt.append("\n\n当前输入:\n");
        prompt.append(currentInput);
        
        log.debug("思考提示构建完成");
        return prompt.toString();
    }

    /**
     * 更新上下文窗口
     * @param context 思考上下文
     * @param thought 思考记录
     */
    private void updateContextWindow(ThoughtContext context, ThoughtRecord thought) {
        log.debug("更新上下文窗口");
        
        if (context.getContextWindow() == null) {
            context.setContextWindow(new ContextWindow());
        }
        
        ContextWindow window = context.getContextWindow();
        
        int thoughtTokens = estimateTokens(thought.getOutput());
        window.setCurrentTokens(window.getCurrentTokens() + thoughtTokens);
        
        while (window.getCurrentTokens() > window.getMaxTokens() && !window.getWindow().isEmpty()) {
            ThoughtRecord removed = window.getWindow().remove(0);
            int removedTokens = estimateTokens(removed.getOutput());
            window.setCurrentTokens(window.getCurrentTokens() - removedTokens);
        }
        
        window.getWindow().add(thought);
        
        log.debug("上下文窗口更新完成，当前Token数: {}", window.getCurrentTokens());
    }

    /**
     * 构建上下文摘要
     * @param context 思考上下文
     * @return 上下文摘要
     */
    private String buildContextSummary(ThoughtContext context) {
        StringBuilder summary = new StringBuilder();
        
        summary.append("## 上下文摘要\n");
        summary.append("任务ID: ").append(context.getTaskId()).append("\n");
        summary.append("思考次数: ").append(context.getThoughtChain().size()).append("\n");
        summary.append("上下文版本: ").append(context.getVersion()).append("\n");
        
        return summary.toString();
    }

    /**
     * 构建相关思考历史
     * @param context 思考上下文
     * @return 相关思考历史
     */
    private String buildRelevantThoughtHistory(ThoughtContext context) {
        StringBuilder history = new StringBuilder();
        
        if (context.getThoughtChain() != null && !context.getThoughtChain().isEmpty()) {
            history.append("\n## 相关思考历史\n");
            
            int recentCount = Math.min(3, context.getThoughtChain().size());
            for (int i = context.getThoughtChain().size() - recentCount; 
                 i < context.getThoughtChain().size(); i++) {
                
                ThoughtRecord record = context.getThoughtChain().get(i);
                history.append("\n### 思考 ").append(i + 1).append("\n");
                history.append("输入: ").append(record.getInput()).append("\n");
                history.append("输出: ").append(record.getOutput()).append("\n");
            }
        }
        
        return history.toString();
    }

    /**
     * 估计Token数量
     * @param text 文本
     * @return Token数量
     */
    private int estimateTokens(String text) {
        if (text == null) {
            return 0;
        }
        return text.length() / 4;
    }

    /**
     * 生成上下文ID
     * @return 上下文ID
     */
    private String generateContextId() {
        return "CTX-" + UUID.randomUUID().toString();
    }

    /**
     * 保存思考上下文
     * @param context 思考上下文
     */
    private void saveThoughtContext(ThoughtContext context) {
        log.debug("保存思考上下文，上下文ID: {}", context.getContextId());
    }

    /**
     * 获取思考上下文
     * @param contextId 上下文ID
     * @return 思考上下文
     */
    public ThoughtContext getThoughtContext(String contextId) {
        log.debug("获取思考上下文，上下文ID: {}", contextId);
        return null;
    }

    /**
     * 删除思考上下文
     * @param contextId 上下文ID
     */
    public void deleteThoughtContext(String contextId) {
        log.info("删除思考上下文，上下文ID: {}", contextId);
    }
}

/**
 * 思考上下文
 */
class ThoughtContext {
    private String contextId;
    private String taskId;
    private List<ThoughtRecord> thoughtChain;
    private ContextWindow contextWindow;
    private long version;
    private Instant createdAt;
    private Instant lastUpdatedAt;

    public String getContextId() {
        return contextId;
    }

    public void setContextId(String contextId) {
        this.contextId = contextId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public List<ThoughtRecord> getThoughtChain() {
        return thoughtChain;
    }

    public void setThoughtChain(List<ThoughtRecord> thoughtChain) {
        this.thoughtChain = thoughtChain;
    }

    public ContextWindow getContextWindow() {
        return contextWindow;
    }

    public void setContextWindow(ContextWindow contextWindow) {
        this.contextWindow = contextWindow;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
}

/**
 * 上下文窗口
 */
class ContextWindow {
    private int maxTokens;
    private int currentTokens;
    private List<ThoughtRecord> window;

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public int getCurrentTokens() {
        return currentTokens;
    }

    public void setCurrentTokens(int currentTokens) {
        this.currentTokens = currentTokens;
    }

    public List<ThoughtRecord> getWindow() {
        return window;
    }

    public void setWindow(List<ThoughtRecord> window) {
        this.window = window;
    }
}
