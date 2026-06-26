package com.weiransoft.woagent.business.store;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 存储项
 * 表示存储中的一个数据项
 * 
 * 根据存储模块 PRD，StoreItem 用于：
 * - 封装存储的数据
 * - 支持元数据管理
 * - 支持版本控制
 */
public class StoreItem {

    /**
     * 项 ID
     */
    private final String itemId;

    /**
     * 项键
     */
    private final String key;

    /**
     * 项值
     */
    private Object value;

    /**
     * 数据类型
     */
    private final String dataType;

    /**
     * 命名空间
     */
    private final String namespace;

    /**
     * 版本号
     */
    private long version;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 更新时间
     */
    private Instant updatedAt;

    /**
     * 过期时间
     */
    private Instant expiresAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 标签
     */
    private final Map<String, String> tags;

    /**
     * 构造方法
     * 
     * @param key 项键
     * @param value 项值
     * @param dataType 数据类型
     * @param namespace 命名空间
     */
    public StoreItem(String key, Object value, String dataType, String namespace) {
        this.itemId = UUID.randomUUID().toString();
        this.key = key;
        this.value = value;
        this.dataType = dataType;
        this.namespace = namespace != null ? namespace : "default";
        this.version = 1;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
        this.tags = new ConcurrentHashMap<>();
    }

    /**
     * 创建存储项
     * 
     * @param key 项键
     * @param value 项值
     * @return 存储项
     */
    public static StoreItem create(String key, Object value) {
        String dataType = value != null ? value.getClass().getSimpleName() : "null";
        return new StoreItem(key, value, dataType, "default");
    }

    /**
     * 创建带命名空间的存储项
     * 
     * @param key 项键
     * @param value 项值
     * @param namespace 命名空间
     * @return 存储项
     */
    public static StoreItem create(String key, Object value, String namespace) {
        String dataType = value != null ? value.getClass().getSimpleName() : "null";
        return new StoreItem(key, value, dataType, namespace);
    }

    /**
     * 更新值
     * 
     * @param newValue 新值
     */
    public void updateValue(Object newValue) {
        this.value = newValue;
        this.version++;
        this.updatedAt = Instant.now();
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
        this.updatedAt = Instant.now();
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * 设置标签
     * 
     * @param key 键
     * @param value 值
     */
    public void setTag(String key, String value) {
        tags.put(key, value);
    }

    /**
     * 获取标签
     * 
     * @param key 键
     * @return 值
     */
    public String getTag(String key) {
        return tags.get(key);
    }

    /**
     * 设置过期时间
     * 
     * @param expiresAt 过期时间
     */
    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    /**
     * 检查是否过期
     * 
     * @return 是否过期
     */
    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }

    /**
     * 获取完整键（包含命名空间）
     * 
     * @return 完整键
     */
    public String getFullKey() {
        return namespace + ":" + key;
    }

    // Getters

    public String getItemId() {
        return itemId;
    }

    public String getKey() {
        return key;
    }

    public Object getValue() {
        return value;
    }

    public String getDataType() {
        return dataType;
    }

    public String getNamespace() {
        return namespace;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Map<String, String> getTags() {
        return tags;
    }
}
