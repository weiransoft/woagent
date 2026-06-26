package com.weiransoft.woagent.cli.ui;

import com.weiransoft.woagent.cli.config.CLIException;
import com.weiransoft.woagent.cli.config.ErrorCode;

/**
 * 输入验证工具
 *
 * @since 1.0.0
 */
public class InputValidator {

    /** 最大输入长度 */
    public static final int MAX_INPUT_LENGTH = 1000;

    /** 最大消息长度 */
    public static final int MAX_MESSAGE_LENGTH = 10000;

    /**
     * 验证输入
     *
     * @param input 输入
     * @return 验证后的输入
     */
    public static String validateInput(String input) {
        if (input == null) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR, "输入不能为空");
        }

        String trimmed = input.trim();

        if (trimmed.isEmpty()) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR, "输入不能为空");
        }

        if (trimmed.length() > MAX_INPUT_LENGTH) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR,
                "输入过长，最大 " + MAX_INPUT_LENGTH + " 字符");
        }

        // 危险字符检查
        if (containsDangerousChars(trimmed)) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR,
                "输入包含危险字符");
        }

        return trimmed;
    }

    /**
     * 检查危险字符 - 使用黑名单验证
     * 只禁止命令注入相关字符，允许 emoji、Unicode 符号等
     */
    private static boolean containsDangerousChars(String input) {
        // 黑名单模式：只禁止命令注入相关字符
        // 禁止：$、`、|、<、>、\、换行符、回车符、null 字符等
        for (char c : input.toCharArray()) {
            if (isDangerousChar(c)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否为危险字符（命令注入相关）
     * 仅禁止可能用于命令注入的字符，允许 emoji 和其他 Unicode 符号
     */
    private static boolean isDangerousChar(char c) {
        // null 字符
        if (c == '\0') return true;
        // 换行符和回车符（防止命令注入）
        if (c == '\n' || c == '\r') return true;
        // Shell 命令注入相关字符
        if (c == '$' || c == '`' || c == '|' || c == '<' || c == '>' || c == '\\') return true;
        return false;
    }

    /**
     * 判断是否为中文字符
     */
    private static boolean isChinese(char c) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
               block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
               block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B ||
               block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
               block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION;
    }

    /**
     * 判断是否为安全的标点符号
     */
    private static boolean isSafePunctuation(char c) {
        // 只允许常见的安全标点符号
        String safePunctuation = ".,!?;:'\"()[]{}@#%&*+-=/\u3001\u3002\uff01\uff1f\uff1b\uff1a\u2018\u2019\u201c\u201d\uff08\uff09\u3010\u3011\u3001";
        return safePunctuation.indexOf(c) >= 0;
    }

    /**
     * 验证消息长度
     *
     * @param message 消息
     * @return 验证后的消息
     */
    public static String validateMessage(String message) {
        if (message == null) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR, "消息不能为空");
        }

        if (message.length() > MAX_MESSAGE_LENGTH) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR,
                "消息过长，最大 " + MAX_MESSAGE_LENGTH + " 字符");
        }

        return message;
    }
}
