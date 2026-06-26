package com.weiransoft.woagent.core.cost.enums;

/**
 * 计费模式枚举
 * 定义不同的计费方式
 */
public enum BillingMode {
    /**
     * 按 Token 计费
     * 根据输入和输出的 token 数量计算成本
     */
    TOKEN_BASED("token_based", "按 Token 计费"),
    
    /**
     * 按次数计费
     * 每次调用固定费用
     */
    REQUEST_BASED("request_based", "按次数计费"),
    
    /**
     * 包月计费
     * 固定月费，包含一定额度的使用量
     */
    MONTHLY_SUBSCRIPTION("monthly_subscription", "包月计费"),
    
    /**
     * 混合计费
     * 结合多种计费方式
     */
    HYBRID("hybrid", "混合计费");
    
    private final String code;
    private final String description;
    
    BillingMode(String code, String description) {
        this.code = code;
        this.description = description;
    }
    
    public String getCode() {
        return code;
    }
    
    public String getDescription() {
        return description;
    }
    
    /**
     * 根据代码获取计费模式
     * @param code 计费模式代码
     * @return 计费模式
     */
    public static BillingMode fromCode(String code) {
        for (BillingMode mode : values()) {
            if (mode.code.equals(code)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("Unknown billing mode: " + code);
    }
}
