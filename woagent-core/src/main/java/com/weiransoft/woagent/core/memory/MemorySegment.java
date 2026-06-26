package com.weiransoft.woagent.core.memory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存段
 */
public class MemorySegment {

    private final String segmentId;
    private final String name;
    private final String type;
    private final long capacity;
    private final Map<String, Object> data;

    /**
     * 构造方法
     * @param segmentId 内存段ID
     * @param name 内存段名称
     * @param type 内存段类型
     */
    public MemorySegment(String segmentId, String name, String type) {
        this.segmentId = segmentId;
        this.name = name;
        this.type = type;
        this.capacity = 1024 * 1024 * 100; // 默认100MB
        this.data = new ConcurrentHashMap<>();
    }

    /**
     * 构造方法
     * @param segmentId 内存段ID
     * @param name 内存段名称
     * @param type 内存段类型
     * @param capacity 容量
     */
    public MemorySegment(String segmentId, String name, String type, long capacity) {
        this.segmentId = segmentId;
        this.name = name;
        this.type = type;
        this.capacity = capacity;
        this.data = new ConcurrentHashMap<>();
    }

    /**
     * 获取内存段ID
     * @return 内存段ID
     */
    public String getSegmentId() {
        return segmentId;
    }

    /**
     * 获取内存段名称
     * @return 内存段名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取内存段类型
     * @return 内存段类型
     */
    public String getType() {
        return type;
    }

    /**
     * 获取容量
     * @return 容量
     */
    public long getCapacity() {
        return capacity;
    }

    /**
     * 获取已使用大小
     * @return 已使用大小
     */
    public long getUsedSize() {
        // 简单估算
        return data.size() * 1024;
    }

    /**
     * 获取数据
     * @param key 键
     * @return 数据
     */
    public Object getData(String key) {
        return data.get(key);
    }

    /**
     * 设置数据
     * @param key 键
     * @param value 值
     */
    public void setData(String key, Object value) {
        data.put(key, value);
    }

    /**
     * 删除数据
     * @param key 键
     */
    public void removeData(String key) {
        data.remove(key);
    }

    /**
     * 获取所有数据
     * @return 数据映射
     */
    public Map<String, Object> getAllData() {
        return data;
    }

    /**
     * 清理数据
     */
    public void clear() {
        data.clear();
    }

    /**
     * 检查键是否存在
     * @param key 键
     * @return 是否存在
     */
    public boolean containsKey(String key) {
        return data.containsKey(key);
    }

    /**
     * 获取数据数量
     * @return 数据数量
     */
    public int size() {
        return data.size();
    }
}
