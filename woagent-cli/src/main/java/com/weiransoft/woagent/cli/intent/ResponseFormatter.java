package com.weiransoft.woagent.cli.intent;

/**
 * 响应格式化器
 * 将 Markdown 格式的 LLM 响应转换为终端友好的纯文本
 *
 * @since 1.0.0
 */
public class ResponseFormatter {

    /**
     * 格式化 Markdown 文本，使其在终端中更易读
     *
     * @param text 原始 Markdown 文本
     * @return 格式化后的纯文本
     */
    public String formatMarkdown(String text) {
        if (text == null) {
            return "";
        }

        String formatted = text;

        // 粗体 **text** -> 移除标记
        formatted = formatted.replaceAll("\\*\\*([^*]+)\\*\\*", "$1");

        // 斜体 *text* -> 移除标记
        formatted = formatted.replaceAll("\\*([^*]+)\\*", "$1");

        // 代码块 ```language ... ``` -> 用缩进表示
        formatted = formatted.replaceAll("```[a-zA-Z]*\\n", "\n  ");
        formatted = formatted.replaceAll("```", "");

        // 行内代码 `code` -> 用引号
        formatted = formatted.replaceAll("`([^`]+)`", "'$1'");

        // 标题 ### text -> 用空行
        formatted = formatted.replaceAll("^###\\s+", "\n");
        formatted = formatted.replaceAll("^##\\s+", "\n");
        formatted = formatted.replaceAll("^#\\s+", "\n");

        // 列表项 - text 或 * text -> 用 • 符号
        formatted = formatted.replaceAll("^[\\-\\*]\\s+", "• ");

        // 移除多余空行
        formatted = formatted.replaceAll("\\n{3,}", "\n\n");

        return formatted.trim();
    }
}
