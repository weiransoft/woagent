package com.weiransoft.woagent.business.swarm.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 上下文构建器
 * 为智能体构建执行上下文
 * 
 * 根据智能代理集群模块 PRD，ContextBuilder 负责：
 * - 收集任务相关信息
 * - 构建智能体上下文
 * - 管理上下文变量
 * - 支持上下文继承
 */
@Component
public class ContextBuilder {

    private static final Logger logger = LoggerFactory.getLogger(ContextBuilder.class);

    /**
     * 上下文模板存储
     */
    private final Map<String, ContextTemplate> templates;

    /**
     * 上下文缓存
     */
    private final Map<String, AgentContext> contextCache;

    /**
     * 构造方法
     */
    public ContextBuilder() {
        this.templates = new ConcurrentHashMap<>();
        this.contextCache = new ConcurrentHashMap<>();

        // 初始化默认模板
        initializeDefaultTemplates();
    }

    /**
     * 初始化默认模板
     */
    private void initializeDefaultTemplates() {
        // 工作者模板
        ContextTemplate workerTemplate = new ContextTemplate("worker");
        workerTemplate.addRequiredVariable("task", "任务描述");
        workerTemplate.addRequiredVariable("deadline", "截止时间");
        workerTemplate.addOptionalVariable("resources", "可用资源");
        templates.put("worker", workerTemplate);

        // 管理者模板
        ContextTemplate managerTemplate = new ContextTemplate("manager");
        managerTemplate.addRequiredVariable("objective", "目标");
        managerTemplate.addRequiredVariable("team", "团队成员");
        managerTemplate.addOptionalVariable("constraints", "约束条件");
        templates.put("manager", managerTemplate);

        // 评审者模板
        ContextTemplate reviewerTemplate = new ContextTemplate("reviewer");
        reviewerTemplate.addRequiredVariable("deliverable", "待评审交付物");
        reviewerTemplate.addRequiredVariable("criteria", "评审标准");
        reviewerTemplate.addOptionalVariable("previous_feedback", "历史反馈");
        templates.put("reviewer", reviewerTemplate);
    }

    /**
     * 构建智能体上下文
     * 
     * @param agentId 智能体 ID
     * @param agentType 智能体类型
     * @param variables 变量映射
     * @return 智能体上下文 Mono
     */
    public Mono<AgentContext> buildContext(String agentId, String agentType, 
                                            Map<String, Object> variables) {
        return Mono.fromCallable(() -> {
            logger.debug("构建上下文: {} (类型: {})", agentId, agentType);

            // 获取模板
            ContextTemplate template = templates.get(agentType);
            if (template == null) {
                template = templates.get("worker"); // 默认使用工作者模板
            }

            // 验证必需变量
            List<String> missingVars = template.validateVariables(variables);
            if (!missingVars.isEmpty()) {
                throw new IllegalArgumentException("缺少必需变量: " + String.join(", ", missingVars));
            }

            // 创建上下文
            AgentContext context = new AgentContext(agentId, agentType);
            context.setCreatedAt(Instant.now());

            // 设置变量
            for (Map.Entry<String, Object> entry : variables.entrySet()) {
                context.setVariable(entry.getKey(), entry.getValue());
            }

            // 添加系统变量
            addSystemVariables(context);

            // 缓存上下文
            contextCache.put(agentId, context);

            return context;
        });
    }

    /**
     * 构建子智能体上下文
     * 
     * @param parentContext 父上下文
     * @param childAgentId 子智能体 ID
     * @param childType 子智能体类型
     * @param additionalVariables 额外变量
     * @return 子智能体上下文 Mono
     */
    public Mono<AgentContext> buildChildContext(AgentContext parentContext, 
                                                 String childAgentId, String childType,
                                                 Map<String, Object> additionalVariables) {
        return Mono.fromCallable(() -> {
            logger.debug("构建子上下文: {} (父: {})", childAgentId, parentContext.getAgentId());

            // 创建子上下文
            AgentContext childContext = new AgentContext(childAgentId, childType);
            childContext.setParentId(parentContext.getAgentId());
            childContext.setRunId(parentContext.getRunId());
            childContext.setCreatedAt(Instant.now());

            // 继承父上下文变量
            for (Map.Entry<String, Object> entry : parentContext.getVariables().entrySet()) {
                childContext.setVariable(entry.getKey(), entry.getValue());
            }

            // 添加额外变量
            if (additionalVariables != null) {
                for (Map.Entry<String, Object> entry : additionalVariables.entrySet()) {
                    childContext.setVariable(entry.getKey(), entry.getValue());
                }
            }

            // 添加系统变量
            addSystemVariables(childContext);

            // 缓存上下文
            contextCache.put(childAgentId, childContext);

            return childContext;
        });
    }

    /**
     * 获取上下文
     * 
     * @param agentId 智能体 ID
     * @return 智能体上下文 Mono
     */
    public Mono<AgentContext> getContext(String agentId) {
        return Mono.justOrEmpty(contextCache.get(agentId));
    }

    /**
     * 更新上下文变量
     * 
     * @param agentId 智能体 ID
     * @param key 变量键
     * @param value 变量值
     * @return 是否成功 Mono
     */
    public Mono<Boolean> updateVariable(String agentId, String key, Object value) {
        return Mono.fromCallable(() -> {
            AgentContext context = contextCache.get(agentId);
            if (context == null) {
                return false;
            }
            context.setVariable(key, value);
            context.setUpdatedAt(Instant.now());
            return true;
        });
    }

    /**
     * 添加上下文消息
     * 
     * @param agentId 智能体 ID
     * @param role 角色
     * @param content 内容
     * @return 是否成功 Mono
     */
    public Mono<Boolean> addMessage(String agentId, String role, String content) {
        return Mono.fromCallable(() -> {
            AgentContext context = contextCache.get(agentId);
            if (context == null) {
                return false;
            }
            context.addMessage(new ContextMessage(role, content));
            return true;
        });
    }

    /**
     * 构建提示词
     * 
     * @param agentId 智能体 ID
     * @param promptTemplate 提示词模板
     * @return 构建的提示词 Mono
     */
    public Mono<String> buildPrompt(String agentId, String promptTemplate) {
        return Mono.fromCallable(() -> {
            AgentContext context = contextCache.get(agentId);
            if (context == null) {
                throw new IllegalArgumentException("上下文不存在: " + agentId);
            }

            String prompt = promptTemplate;

            // 替换变量
            for (Map.Entry<String, Object> entry : context.getVariables().entrySet()) {
                String placeholder = "{{" + entry.getKey() + "}}";
                String value = entry.getValue() != null ? entry.getValue().toString() : "";
                prompt = prompt.replace(placeholder, value);
            }

            // 添加消息历史
            if (!context.getMessages().isEmpty()) {
                StringBuilder historyBuilder = new StringBuilder("\n\n历史消息:\n");
                for (ContextMessage msg : context.getMessages()) {
                    historyBuilder.append(String.format("[%s]: %s\n", msg.getRole(), msg.getContent()));
                }
                prompt += historyBuilder.toString();
            }

            return prompt;
        });
    }

    /**
     * 清理上下文
     * 
     * @param agentId 智能体 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> clearContext(String agentId) {
        return Mono.fromCallable(() -> {
            AgentContext removed = contextCache.remove(agentId);
            if (removed != null) {
                logger.debug("清理上下文: {}", agentId);
                return true;
            }
            return false;
        });
    }

    /**
     * 注册模板
     * 
     * @param template 上下文模板
     */
    public void registerTemplate(ContextTemplate template) {
        templates.put(template.getType(), template);
        logger.info("注册上下文模板: {}", template.getType());
    }

    /**
     * 添加系统变量
     */
    private void addSystemVariables(AgentContext context) {
        context.setVariable("_timestamp", Instant.now().toString());
        context.setVariable("_agent_id", context.getAgentId());
        context.setVariable("_agent_type", context.getAgentType());
    }

    /**
     * 获取缓存的上下文数量
     * 
     * @return 上下文数量
     */
    public int getContextCount() {
        return contextCache.size();
    }

    /**
     * 获取所有缓存的智能体 ID
     * 
     * @return 智能体 ID 列表
     */
    public List<String> getCachedAgentIds() {
        return new ArrayList<>(contextCache.keySet());
    }
}
