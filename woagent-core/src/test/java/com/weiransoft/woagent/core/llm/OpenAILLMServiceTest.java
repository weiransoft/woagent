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

@DisplayName("OpenAILLMService 单元测试")
class OpenAILLMServiceTest {

    private StubChatModel chatModel;
    private OpenAILLMService openAILLMService;

    @BeforeEach
    void setUp() {
        chatModel = new StubChatModel();
        openAILLMService = new OpenAILLMService(chatModel, "gpt-4o");
    }

    @Test
    @DisplayName("Chat - 成功")
    void testChat_Success() {
        // Prepare stub behavior
        String expectedContent = "Hello from OpenAI";
        
        Usage usage = new Usage() {
            @Override public Long getPromptTokens() { return 10L; }
            @Override public Long getGenerationTokens() { return 20L; }
            @Override public Long getTotalTokens() { return 30L; }
        };
        
        ChatResponseMetadata metadata = ChatResponseMetadata.builder().withUsage(usage).build();
        Generation generation = new Generation(new AssistantMessage(expectedContent));
        ChatResponse response = new ChatResponse(List.of(generation), metadata);
        
        chatModel.setResponse(response);

        StepVerifier.create(openAILLMService.chat("Hello"))
                .assertNext(res -> {
                    assertTrue(res.success());
                    assertEquals(expectedContent, res.content());
                    assertEquals("gpt-4o", res.model());
                    assertEquals(10, res.promptTokens());
                    assertEquals(20, res.completionTokens());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("Chat - 失败")
    void testChat_Failure() {
        chatModel.setException(new RuntimeException("API Error"));

        StepVerifier.create(openAILLMService.chat("Hello"))
                .assertNext(res -> {
                    assertFalse(res.success());
                    assertEquals("API Error", res.errorMessage());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("ChatStream - 成功")
    void testChatStream_Success() {
        ChatResponse response1 = new ChatResponse(List.of(new Generation(new AssistantMessage("Hello"))));
        ChatResponse response2 = new ChatResponse(List.of(new Generation(new AssistantMessage(" World"))));
        
        chatModel.setStreamResponses(List.of(response1, response2));

        StepVerifier.create(openAILLMService.chatStream("Hello"))
                .expectNext("Hello")
                .expectNext(" World")
                .verifyComplete();
    }

    @Test
    @DisplayName("Count Tokens")
    void testCountTokens() {
        String text = "Hello World";
        // 11 chars, 0 chinese. 11/4 = 2.75 -> 3
        StepVerifier.create(openAILLMService.countTokens(text))
                .expectNext(3)
                .verifyComplete();
        
        String chinese = "你好世界";
        // 4 chars, 4 chinese. 4/2 = 2. -> 2
        StepVerifier.create(openAILLMService.countTokens(chinese))
                .expectNext(2)
                .verifyComplete();
    }

    // Stub implementation of ChatModel
    static class StubChatModel implements ChatModel {
        private ChatResponse response;
        private List<ChatResponse> streamResponses;
        private RuntimeException exception;

        public void setResponse(ChatResponse response) {
            this.response = response;
        }

        public void setStreamResponses(List<ChatResponse> streamResponses) {
            this.streamResponses = streamResponses;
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
            if (exception != null) {
                return Flux.error(exception);
            }
            return Flux.fromIterable(streamResponses);
        }
    }
}
