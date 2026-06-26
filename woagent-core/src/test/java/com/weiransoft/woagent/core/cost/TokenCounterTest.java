package com.weiransoft.woagent.core.cost;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import com.weiransoft.woagent.core.cost.service.TokenCounter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TokenCounter 单元测试
 * 测试 Token 计数功能
 */
@DisplayName("TokenCounter 单元测试")
public class TokenCounterTest extends AbstractCoreIntegrationTest {

    @Autowired
    private TokenCounter tokenCounter;

    @Test
    @DisplayName("TOKEN-001: 输入Token计数 - 正常文本")
    void testCountInputTokens_NormalText() {
        String text = "Hello, this is a test message.";
        int tokens = tokenCounter.countInputTokens(text, "gpt-4");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
        assertTrue(tokens >= 7 && tokens <= 10, "预期Token数量在7-10之间，实际: " + tokens);
    }

    @Test
    @DisplayName("TOKEN-002: 输入Token计数 - 空文本")
    void testCountInputTokens_EmptyText() {
        int tokens = tokenCounter.countInputTokens("", "gpt-4");
        assertEquals(0, tokens, "空文本的Token数量应该为0");
        
        tokens = tokenCounter.countInputTokens(null, "gpt-4");
        assertEquals(0, tokens, "null文本的Token数量应该为0");
    }

    @Test
    @DisplayName("TOKEN-003: 输入Token计数 - GPT-4模型")
    void testCountInputTokens_GPT4Model() {
        String text = "This is a longer test message with more words.";
        int tokens = tokenCounter.countInputTokens(text, "gpt-4");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-004: 输入Token计数 - GPT-3.5模型")
    void testCountInputTokens_GPT35Model() {
        String text = "This is a test message.";
        int tokens = tokenCounter.countInputTokens(text, "gpt-3.5-turbo");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-005: 输入Token计数 - Claude模型")
    void testCountInputTokens_ClaudeModel() {
        String text = "This is a test message.";
        int tokens = tokenCounter.countInputTokens(text, "claude-3-opus");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-006: 输入Token计数 - Llama模型")
    void testCountInputTokens_LlamaModel() {
        String text = "This is a test message.";
        int tokens = tokenCounter.countInputTokens(text, "llama-3");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-007: 输入Token计数 - 未知模型(使用默认比率)")
    void testCountInputTokens_UnknownModel() {
        String text = "This is a test message.";
        int tokens = tokenCounter.countInputTokens(text, "unknown-model");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-008: 输入Token计数 - null模型(使用默认比率)")
    void testCountInputTokens_NullModel() {
        String text = "This is a test message.";
        int tokens = tokenCounter.countInputTokens(text, null);
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-009: 输出Token计数 - 正常文本")
    void testCountOutputTokens_NormalText() {
        String text = "This is a response from the AI model.";
        int tokens = tokenCounter.countOutputTokens(text, "gpt-4");
        
        assertTrue(tokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-010: 输出Token计数 - 空文本")
    void testCountOutputTokens_EmptyText() {
        int tokens = tokenCounter.countOutputTokens("", "gpt-4");
        assertEquals(0, tokens, "空文本的Token数量应该为0");
        
        tokens = tokenCounter.countOutputTokens(null, "gpt-4");
        assertEquals(0, tokens, "null文本的Token数量应该为0");
    }

    @Test
    @DisplayName("TOKEN-011: 输入输出Token计数 - 中文本")
    void testCountTokens_ChineseText() {
        String text = "你好，这是一个测试消息。";
        int inputTokens = tokenCounter.countInputTokens(text, "gpt-4");
        int outputTokens = tokenCounter.countOutputTokens(text, "gpt-4");
        
        assertTrue(inputTokens > 0, "输入Token数量应该大于0");
        assertTrue(outputTokens > 0, "输出Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-012: 输入输出Token计数 - 特殊字符")
    void testCountTokens_SpecialCharacters() {
        String text = "Hello! @#$%^&*()_+-=[]{}|;':\",./<>?";
        int inputTokens = tokenCounter.countInputTokens(text, "gpt-4");
        int outputTokens = tokenCounter.countOutputTokens(text, "gpt-4");
        
        assertTrue(inputTokens > 0, "输入Token数量应该大于0");
        assertTrue(outputTokens > 0, "输出Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-013: 输入输出Token计数 - 换行符")
    void testCountTokens_Newlines() {
        String text = "Line 1\nLine 2\nLine 3";
        int inputTokens = tokenCounter.countInputTokens(text, "gpt-4");
        
        assertTrue(inputTokens > 0, "Token数量应该大于0");
    }

    @Test
    @DisplayName("TOKEN-014: 输入输出Token计数 - 长文本")
    void testCountTokens_LongText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            sb.append("This is test sentence number ").append(i).append(". ");
        }
        String text = sb.toString();
        
        int inputTokens = tokenCounter.countInputTokens(text, "gpt-4");
        
        assertTrue(inputTokens > 50, "Token数量应该大于50");
    }

    @Test
    @DisplayName("TOKEN-015: Token计数一致性 - 相同文本相同模型")
    void testCountTokens_Consistency() {
        String text = "Consistency test message";
        int tokens1 = tokenCounter.countInputTokens(text, "gpt-4");
        int tokens2 = tokenCounter.countInputTokens(text, "gpt-4");
        
        assertEquals(tokens1, tokens2, "相同文本相同模型的Token数量应该一致");
    }
}
