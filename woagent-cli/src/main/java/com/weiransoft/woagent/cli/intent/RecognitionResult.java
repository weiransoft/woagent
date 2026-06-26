package com.weiransoft.woagent.cli.intent;

/**
 * 识别结果
 *
 * @since 1.0.0
 */
public class RecognitionResult {

    private final boolean success;
    private final Intent intent;
    private final MatchMode matchMode;
    private final String errorMessage;

    private RecognitionResult(boolean success, Intent intent, MatchMode matchMode, String errorMessage) {
        this.success = success;
        this.intent = intent;
        this.matchMode = matchMode;
        this.errorMessage = errorMessage;
    }

    public static RecognitionResult success(Intent intent, MatchMode matchMode) {
        return new RecognitionResult(true, intent, matchMode, null);
    }

    public static RecognitionResult failure(String errorMessage) {
        return new RecognitionResult(false, null, null, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public Intent getIntent() {
        return intent;
    }

    public MatchMode getMatchMode() {
        return matchMode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * 匹配模式
     */
    public enum MatchMode {
        /** 快速路径匹配 */
        FAST,
        /** 规则匹配 */
        RULE,
        /** LLM 匹配 */
        LLM
    }
}
