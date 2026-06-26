package com.weiransoft.woagent.test;

import com.weiransoft.woagent.core.llm.OpenAILLMService;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import reactor.core.publisher.Mono;

public class ZhipuTest {
    public static void main(String[] args) {
        System.out.println("测试智谱 AI 连接...");
        
        try {
            // 智谱 AI 配置
            String apiKey = "REPLACED_ZHIPU_API_KEY";
            String baseUrl = "https://open.bigmodel.cn/api/paas/v4/chat/completions";
            String model = "glm-4";
            
            System.out.println("API Key: " + apiKey);
            System.out.println("Base URL: " + baseUrl);
            System.out.println("Model: " + model);
            
            // 创建 OpenAILLMService（智谱 AI 兼容 OpenAI API）
            OpenAILLMService service = new OpenAILLMService(apiKey, baseUrl, model);
            
            // 测试服务是否可用
            System.out.println("测试服务可用性...");
            boolean available = service.isAvailable().block();
            System.out.println("服务可用: " + available);
            
            // 测试聊天功能
            System.out.println("测试聊天功能...");
            String systemPrompt = "你是一个专业的助手，善于回答用户的问题。请用中文回答。";
            String userMessage = "你好，你是谁？";
            
            Mono<LLMResponse> responseMono = service.chat(systemPrompt, userMessage);
            LLMResponse response = responseMono.block();
            
            if (response != null && response.success()) {
                System.out.println("响应成功:");
                System.out.println("内容: " + response.content());
                System.out.println("模型: " + response.model());
                System.out.println("Token 使用: " + response.promptTokens() + " + " + response.completionTokens() + " = " + response.totalTokens());
                System.out.println("成本: " + response.cost());
            } else {
                System.out.println("响应失败: " + (response != null ? response.errorMessage() : "无响应"));
            }
            
        } catch (Exception e) {
            System.err.println("测试失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
}