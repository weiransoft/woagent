package com.weiransoft.woagent.business.task;

/**
 * 任务优先级枚举
 * 
 * @author WoAgent Team
 * @version 1.0
 */
public enum TaskPriority {
    /**
     * 低优先级
     */
    LOW(0),
    /**
     * 中优先级
     */
    MEDIUM(1),
    /**
     * 高优先级
     */
    HIGH(2);
    
    /**
     * 优先级数值
     */
    private final int level;
    
    /**
     * 构造方法
     * 
     * @param level 优先级数值
     */
    TaskPriority(int level) {
        this.level = level;
    }
    
    /**
     * 获取优先级数值
     * 
     * @return 优先级数值
     */
    public int getLevel() {
        return level;
    }
    
    /**
     * 从数值转换为 TaskPriority
     * 
     * @param level 优先级数值
     * @return TaskPriority 枚举
     */
    public static TaskPriority fromLevel(int level) {
        if (level >= 2) {
            return HIGH;
        } else if (level == 1) {
            return MEDIUM;
        } else {
            return LOW;
        }
    }
}
