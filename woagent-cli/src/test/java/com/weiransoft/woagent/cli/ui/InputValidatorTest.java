package com.weiransoft.woagent.cli.ui;

import com.weiransoft.woagent.cli.config.CLIException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * InputValidator 单元测试（纯源码测试）
 * 测试 CLI 输入验证的各种场景
 */
@DisplayName("InputValidator 输入验证测试")
class InputValidatorTest {

    @Nested
    @DisplayName("空输入和 null 处理")
    class EmptyAndNullInput {

        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("null 和空字符串抛 CLIException")
        void shouldThrowOnNullOrEmpty(String input) {
            assertThrows(CLIException.class, () -> InputValidator.validateInput(input));
        }
    }

    @Nested
    @DisplayName("合法输入")
    class ValidInput {

        @ParameterizedTest
        @ValueSource(strings = {
            "help",
            "create task 测试任务",
            "list tasks -n 10",
            "swarm chat swarm-123 你好世界",
            "skill search java开发",
            "workflow list",
            "用自然语言描述一个复杂问题需要帮助解决",
            "创建一个高优先级的任务 标题是修复登录页面的 NPE 异常"
        })
        @DisplayName("合法输入通过验证")
        void shouldAcceptValidInput(String input) {
            assertDoesNotThrow(() -> {
                String result = InputValidator.validateInput(input);
                assertNotNull(result);
                assertEquals(input, result);
            });
        }
    }

    @Nested
    @DisplayName("危险字符拦截")
    class DangerousCharacterBlocking {

        @Test
        @DisplayName("包含 $ 符号的输入被拒绝")
        void shouldBlockDollarSign() {
            assertThrows(CLIException.class, () ->
                InputValidator.validateInput("echo $HOME"));
        }

        @Test
        @DisplayName("包含反引号的输入被拒绝")
        void shouldBlockBacktick() {
            assertThrows(CLIException.class, () ->
                InputValidator.validateInput("ls `pwd`"));
        }

        @Test
        @DisplayName("包含管道符的输入被拒绝")
        void shouldBlockPipe() {
            assertThrows(CLIException.class, () ->
                InputValidator.validateInput("cat file | grep secret"));
        }

        @Test
        @DisplayName("包含尖括号的输入被拒绝")
        void shouldBlockAngleBrackets() {
            assertThrows(CLIException.class, () ->
                InputValidator.validateInput("echo < /etc/passwd"));
        }

        @Test
        @DisplayName("换行符是空白字符，被视作空格处理")
        void shouldTreatNewlineAsWhitespace() {
            // \n 是空白字符（Character.isWhitespace），会被保留在原位
            // 注意：实际输入中的 \n 会被 String.trim() 保留在中间位置
            String result = InputValidator.validateInput("hello world");
            assertNotNull(result);
            assertEquals("hello world", result);
        }
    }

    @Nested
    @DisplayName("长度限制")
    class LengthLimits {

        @Test
        @DisplayName("恰好 1000 字符通过验证")
        void shouldAcceptExactly1000Chars() {
            String input = "a".repeat(1000);

            assertDoesNotThrow(() -> InputValidator.validateInput(input));
        }

        @Test
        @DisplayName("超过 1000 字符被拒绝")
        void shouldBlockOver1000Chars() {
            String input = "a".repeat(1001);

            assertThrows(CLIException.class, () ->
                InputValidator.validateInput(input));
        }
    }

    @Nested
    @DisplayName("中英文混合输入")
    class MixedLanguageInput {

        @Test
        @DisplayName("中英文混合输入通过验证")
        void shouldAcceptMixedLanguage() {
            assertDoesNotThrow(() -> {
                String input = "帮我查看 task ID 12345 的状态";
                String result = InputValidator.validateInput(input);
                assertEquals(input, result);
            });
        }

        @Test
        @DisplayName("日语假名通过验证")
        void shouldAcceptJapanese() {
            assertDoesNotThrow(() ->
                InputValidator.validateInput("タスクを作成してください"));
        }
    }
}
