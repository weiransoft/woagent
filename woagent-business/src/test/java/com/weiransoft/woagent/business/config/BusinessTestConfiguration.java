package com.weiransoft.woagent.business.config;

import com.weiransoft.woagent.business.observability.analysis.LLMResponseParser;
import com.weiransoft.woagent.business.observability.analysis.utils.LogSanitizer;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.skill.SkillRegistry;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus;
import com.weiransoft.woagent.business.support.support.StubChatModel;
import com.weiransoft.woagent.business.support.support.StubLLMService;
import com.weiransoft.woagent.business.support.reranker.StubQwen3RerankerService;
import com.weiransoft.woagent.business.swarm.communication.AgentCommunication;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.WorkflowExecutionHistory;
import com.weiransoft.woagent.business.workflow.WorkflowManager;
import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.security.tools.ToolPermissionChecker;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 业务层测试专用配置
 * 用于替换生产环境的 Bean，提供测试桩实现
 */
@TestConfiguration
public class BusinessTestConfiguration {

    @Bean
    @Primary
    public ChatModel chatModel() {
        return new StubChatModel();
    }

    @Bean
    @Qualifier("openAiChatModel")
    public ChatModel openAiChatModel() {
        return new StubChatModel();
    }

    @Bean
    @Primary
    public LLMService llmService() {
        return new StubLLMService();
    }

    @Bean
    @Primary
    public ModelProviderManager modelProviderManager() {
        return new ModelProviderManager();
    }

    @Bean
    @Primary
    public StubQwen3RerankerService stubQwen3RerankerService() {
        return new StubQwen3RerankerService();
    }

    @Bean
    @Primary
    public RerankerManager rerankerManager(StubQwen3RerankerService qwen3RerankerService) {
        return new RerankerManager(qwen3RerankerService);
    }

    @Bean
    @Primary
    public SkillRegistry skillRegistry(RerankerManager rerankerManager) {
        return new SkillRegistry(rerankerManager);
    }

    @Bean
    @Primary
    public ToolPermissionChecker toolPermissionChecker() {
        return new ToolPermissionChecker();
    }

    @Bean
    @Primary
    public ToolRegistry toolRegistry() {
        return new ToolRegistry();
    }

    @Bean
    @Primary
    public ToolExecutor toolExecutor(ToolRegistry toolRegistry, ToolPermissionChecker toolPermissionChecker) {
        return new ToolExecutor(toolRegistry, toolPermissionChecker);
    }

    @Bean
    @Primary
    public SkillExecutor skillExecutor(SkillRegistry skillRegistry, ToolExecutor toolExecutor, LLMService llmService) {
        return new SkillExecutor(skillRegistry, toolExecutor, llmService);
    }

    @Bean
    @Primary
    public EventBus eventBus(org.springframework.context.ApplicationEventPublisher applicationEventPublisher) {
        return new EventBus(applicationEventPublisher);
    }

    @Bean
    @Primary
    public WorkflowExecutionHistory workflowExecutionHistory(EventBus eventBus) {
        return new WorkflowExecutionHistory(eventBus);
    }

    @Bean
    @Primary
    public WorkflowEngine workflowEngine(EventBus eventBus, WorkflowExecutionHistory workflowExecutionHistory) {
        return new WorkflowEngine(eventBus, workflowExecutionHistory);
    }

    @Bean
    @Primary
    public WorkflowManager workflowManager(EventBus eventBus, WorkflowExecutionHistory workflowExecutionHistory) {
        WorkflowManager workflowManager = new WorkflowManager();
        workflowManager.setWorkflowEngine(new WorkflowEngine(eventBus, workflowExecutionHistory));
        return workflowManager;
    }

    @Bean
    @Primary
    public AgentCommunication agentCommunication() {
        return new AgentCommunication();
    }
    
    @Bean
    @Primary
    public LLMResponseParser llmResponseParser() {
        return new LLMResponseParser();
    }
    
    @Bean
    @Primary
    public LogSanitizer logSanitizer() {
        return new LogSanitizer();
    }
    
    @Bean
    @Primary
    public VotingConsensus votingConsensus() {
        return new VotingConsensus();
    }
}
