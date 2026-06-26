package com.weiransoft.woagent.core.cost.enums;

/**
 * 货币类型枚举
 * 支持多种货币
 */
public enum Currency {
    /**
     * 美元
     */
    USD("USD", "美元", "$"),
    
    /**
     * 人民币
     */
    CNY("CNY", "人民币", "¥"),
    
    /**
     * 欧元
     */
    EUR("EUR", "欧元", "€"),
    
    /**
     * 日元
     */
    JPY("JPY", "日元", "¥"),
    
    /**
     * 英镑
     */
    GBP("GBP", "英镑", "£"),
    
    /**
     * 港币
     */
    HKD("HKD", "港币", "HK$");
    
    private final String code;
    private final String name;
    private final String symbol;
    
    Currency(String code, String name, String symbol) {
        this.code = code;
        this.name = name;
        this.symbol = symbol;
    }
    
    public String getCode() {
        return code;
    }
    
    public String getName() {
        return name;
    }
    
    public String getSymbol() {
        return symbol;
    }
    
    /**
     * 根据代码获取货币类型
     * @param code 货币代码
     * @return 货币类型
     */
    public static Currency fromCode(String code) {
        for (Currency currency : values()) {
            if (currency.code.equals(code)) {
                return currency;
            }
        }
        throw new IllegalArgumentException("Unknown currency: " + code);
    }
}
