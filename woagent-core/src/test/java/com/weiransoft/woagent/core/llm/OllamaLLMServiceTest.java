package com.weiransoft.woagent.core.llm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OllamaLLMService 单元测试")
class OllamaLLMServiceTest {

    private StubChatModel chatModel;
    private OllamaLLMService ollamaLLMService;

    @BeforeEach
    void setUp() {
        chatModel = new StubChatModel();
        ollamaLLMService = new OllamaLLMService(chatModel, "llama3.2");
    }

    @Test
    @DisplayName("Chat - 成功")
    void testChat_Success() {
        // Mock ChatResponse
        String expectedContent = "Hello from Ollama";
        Generation generation = new Generation(new AssistantMessage(expectedContent));
        
        // Mock Usage
        Usage usage = new Usage() {
            @Override public Long getPromptTokens() { return 10L; }
            @Override public Long getGenerationTokens() { return 20L; }
            @Override public Long getTotalTokens() { return 30L; }
        };
        
        // Mock Metadata
        ChatResponseMetadata mockMetadata = ChatResponseMetadata.builder().withUsage(usage).build();
        
        ChatResponse responseWithMetadata = new ChatResponse(List.of(generation), mockMetadata);

        chatModel.setResponse(responseWithMetadata);

        StepVerifier.create(ollamaLLMService.chat("Hello"))
                .assertNext(response -> {
                    assertTrue(response.success());
                    assertEquals(expectedContent, response.content());
                    assertEquals("llama3.2", response.model());
                    assertEquals(10, response.promptTokens());
                    assertEquals(20, response.completionTokens());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("Chat - 失败")
    void testChat_Failure() {
        chatModel.setException(new RuntimeException("API Error"));

        StepVerifier.create(ollamaLLMService.chat("Hello"))
                .assertNext(response -> {
                    assertFalse(response.success());
                    assertTrue(response.errorMessage().contains("API Error"));
                })
                .verifyComplete();
    }

    // Stub implementation of ChatModel
    static class StubChatModel implements ChatModel {
        private ChatResponse response;
        private RuntimeException exception;

        public void setResponse(ChatResponse response) {
            this.response = response;
        }

        public void setException(RuntimeException exception) {
            this.exception = exception;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            if (exception != null) {
                throw exception;
            }
            return response;
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return null;
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            // Not implemented for this test
            return Flux.empty();
        }
    }
}
