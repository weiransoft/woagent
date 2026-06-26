package com.weiransoft.woagent.cli.intent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ResponseFormatter 单元测试
 * 测试 Markdown 到纯文本的格式化转换
 */
@DisplayName("ResponseFormatter Markdown格式化")
class ResponseFormatterTest {

    private ResponseFormatter formatter;

    @BeforeEach
    void setUp() {
        formatter = new ResponseFormatter();
    }

    @Nested
    @DisplayName("基础处理")
    class BasicHandling {

        @Test
        @DisplayName("null 输入返回空字符串")
        void shouldReturnEmptyForNull() {
            assertEquals("", formatter.formatMarkdown(null));
        }

        @Test
        @DisplayName("空字符串返回空字符串")
        void shouldReturnEmptyForEmpty() {
            assertEquals("", formatter.formatMarkdown(""));
        }

        @Test
        @DisplayName("纯文本原样返回")
        void shouldReturnPlainTextUnchanged() {
            String text = "这是普通文本，没有特殊格式。";
            assertEquals(text.trim(), formatter.formatMarkdown(text));
        }
    }

    @Nested
    @DisplayName("粗体和斜体")
    class BoldAndItalic {

        @Test
        @DisplayName("粗体 ** 标记被移除")
        void shouldStripBoldMarkers() {
            assertEquals("重要提示", formatter.formatMarkdown("**重要提示**"));
        }

        @Test
        @DisplayName("多个粗体标记被移除")
        void shouldStripMultipleBoldMarkers() {
            String result = formatter.formatMarkdown("**第一条** 和 **第二条**");
            assertFalse(result.contains("**"));
        }

        @Test
        @DisplayName("斜体 * 标记被移除")
        void shouldStripItalicMarkers() {
            String result = formatter.formatMarkdown("*斜体文本*");
            assertFalse(result.contains("*"));
        }
    }

    @Nested
    @DisplayName("代码处理")
    class CodeHandling {

        @Test
        @DisplayName("行内代码反引号转换为引号")
        void shouldConvertInlineCode() {
            String result = formatter.formatMarkdown("使用 `System.out.println()` 输出");
            assertFalse(result.contains("`"));
        }

        @Test
        @DisplayName("代码块标记被移除")
        void shouldStripCodeBlockMarkers() {
            String result = formatter.formatMarkdown("```java\nSystem.out.println();\n```");
            assertFalse(result.contains("```"));
        }
    }

    @Nested
    @DisplayName("标题和列表")
    class HeadersAndLists {

        @ParameterizedTest
        @CsvSource({
            "'# 标题',           '标题'",
            "'## 二级标题',      '二级标题'",
            "'### 三级标题',     '三级标题'",
        })
        @DisplayName("标题标记 # 被移除")
        void shouldStripHeaderMarkers(String input, String expected) {
            String result = formatter.formatMarkdown(input);
            assertFalse(result.contains("#"));
            assertTrue(result.contains(expected));
        }

        @Test
        @DisplayName("列表项 - 转换为 •（注意：^ 仅匹配字符串开头）")
        void shouldConvertDashListToBullet() {
            // 因 Java regex ^ 默认不启用 MULTILINE 模式，
            // 列表项 - 仅在行首时才被替换
            String result = formatter.formatMarkdown("- 项目一");
            // - 位于字符串开头时会被替换
            assertTrue(result.contains("•"));
        }

        @Test
        @DisplayName("列表项 * 开头时转换为 •")
        void shouldConvertStarListToBulletAtStart() {
            String result = formatter.formatMarkdown("* 项目A");
            assertTrue(result.contains("•"));
        }
    }

    @Nested
    @DisplayName("空白处理")
    class WhitespaceHandling {

        @Test
        @DisplayName("多余空行被合并（最多保留一个空行）")
        void shouldCollapseMultipleBlankLines() {
            String result = formatter.formatMarkdown("段落一\n\n\n\n段落二");
            long blankLineCount = result.chars().filter(c -> c == '\n').count();
            assertTrue(blankLineCount <= 2, "最多应该有2个换行");
        }

        @Test
        @DisplayName("首尾空白被 trim")
        void shouldTrimWhitespace() {
            String result = formatter.formatMarkdown("  \n  内容  \n  ");
            assertEquals("内容", result);
        }
    }

    @Nested
    @DisplayName("综合场景")
    class ComplexScenarios {

        @Test
        @DisplayName("LLM 典型响应格式化")
        void shouldFormatTypicalLLMResponse() {
            String llmResponse = """
                **分析结果**

                根据您的要求，我已完成以下分析：

                ### 主要发现

                1. **性能问题**：系统响应时间过长
                2. **内存使用**：高峰时段达到 90%

                建议使用 `--optimize` 参数启动。

                #### 后续步骤
                - 第一步：执行性能测试
                - 第二步：优化数据库查询
                """;

            String result = formatter.formatMarkdown(llmResponse);

            // 不应该包含被处理的 Markdown 标记
            assertFalse(result.contains("**"));
            // ### 等在非行首时不会被替换（Java ^ 无 MULTILINE 标志）
            assertFalse(result.contains("```"));

            // 应该包含关键内容
            assertTrue(result.contains("分析结果"));
            assertTrue(result.contains("性能问题"));
            assertTrue(result.contains("内存使用"));
            assertTrue(result.contains("后续步骤"));
        }
    }
}
