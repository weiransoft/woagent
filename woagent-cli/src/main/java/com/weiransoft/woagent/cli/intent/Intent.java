package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 意图基类
 *
 * @since 1.0.0
 */
public abstract class Intent {

    /** 置信度（0.0 - 1.0） */
    protected double confidence;

    /** 原始输入 */
    protected String rawInput;

    /**
     * 获取意图名称
     */
    public abstract String getIntentName();

    /**
     * 执行意图
     *
     * @param bridge 服务桥接器
     * @return 执行结果 Mono
     */
    public abstract Mono<Object> execute(ServiceBridge bridge);

    /**
     * 验证意图参数
     *
     * @return 验证后的意图
     */
    public Intent validate() {
        return this;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public String getRawInput() {
        return rawInput;
    }

    public void setRawInput(String rawInput) {
        this.rawInput = rawInput;
    }
}
