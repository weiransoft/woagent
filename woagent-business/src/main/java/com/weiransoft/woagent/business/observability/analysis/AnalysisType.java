package com.weiransoft.woagent.business.observability.analysis;

/**
 * 分析类型枚举
 */
public enum AnalysisType {
    /**
     * 根因分析
     */
    ROOT_CAUSE("根因分析"),
    
    /**
     * 性能分析
     */
    PERFORMANCE("性能分析"),
    
    /**
     * 成本分析
     */
    COST("成本分析"),
    
    /**
     * 异常分析
     */
    ANOMALY("异常分析"),
    
    /**
     * 趋势分析
     */
    TREND("趋势分析");

    private final String displayName;

    /**
     * 构造方法
     * 
     * @param displayName 显示名称
     */
    AnalysisType(String displayName) {
        this.displayName = displayName;
    }

    /**
     * 获取显示名称
     * 
     * @return 显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
}
