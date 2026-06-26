package com.weiransoft.woagent.core.memory;

/**
 * 内存使用情况
 */
public class MemoryUsage {

    private final long totalSize;
    private final long usedSize;

    /**
     * 构造方法
     * @param totalSize 总大小
     * @param usedSize 已使用大小
     */
    public MemoryUsage(long totalSize, long usedSize) {
        this.totalSize = totalSize;
        this.usedSize = usedSize;
    }

    /**
     * 获取总大小
     * @return 总大小
     */
    public long getTotalSize() {
        return totalSize;
    }

    /**
     * 获取已使用大小
     * @return 已使用大小
     */
    public long getUsedSize() {
        return usedSize;
    }

    /**
     * 获取剩余大小
     * @return 剩余大小
     */
    public long getFreeSize() {
        return totalSize - usedSize;
    }

    /**
     * 获取使用百分比
     * @return 使用百分比
     */
    public double getUsagePercentage() {
        if (totalSize == 0) {
            return 0;
        }
        return (double) usedSize / totalSize * 100;
    }

    /**
     * 是否内存不足
     * @param threshold 阈值
     * @return 是否内存不足
     */
    public boolean isLowMemory(double threshold) {
        return getUsagePercentage() > threshold;
    }

    /**
     * 是否内存不足（默认80%阈值）
     * @return 是否内存不足
     */
    public boolean isLowMemory() {
        return isLowMemory(80.0);
    }
}
