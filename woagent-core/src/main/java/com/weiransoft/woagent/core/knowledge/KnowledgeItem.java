package com.weiransoft.woagent.core.knowledge;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 知识项
 */
public class KnowledgeItem {

    private final String itemId;
    private final String title;
    private final String content;
    private final String type;
    private final String source;
    private final Map<String, String> tags;
    private final Map<String, Object> metadata;
    private final long createdAt;
    private long lastModified;
    private byte[] embedding;

    /**
     * 构造方法
     * @param itemId 知识项ID
     * @param title 标题
     * @param content 内容
     * @param type 类型
     * @param source 来源
     */
    public KnowledgeItem(String itemId, String title, String content, String type, String source) {
        this.itemId = itemId;
        this.title = title;
        this.content = content;
        this.type = type;
        this.source = source;
        this.tags = new ConcurrentHashMap<>();
        this.metadata = new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 构造方法
     * @param itemId 知识项 ID
     * @param title 标题
     * @param content 内容
     * @param type 类型
     * @param source 来源
     * @param tags 标签
     * @param metadata 元数据
     */
    public KnowledgeItem(String itemId, String title, String content, String type, String source, 
                       Map<String, String> tags, Map<String, Object> metadata) {
        this.itemId = itemId;
        this.title = title;
        this.content = content;
        this.type = type;
        this.source = source;
        this.tags = tags != null ? tags : new ConcurrentHashMap<>();
        this.metadata = metadata != null ? metadata : new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
    }
    
    /**
     * 构造方法（包含嵌入向量）
     * @param itemId 知识项 ID
     * @param title 标题
     * @param content 内容
     * @param type 类型
     * @param source 来源
     * @param tags 标签
     * @param metadata 元数据
     * @param embedding 嵌入向量
     */
    public KnowledgeItem(String itemId, String title, String content, String type, String source, 
                       Map<String, String> tags, Map<String, Object> metadata, byte[] embedding) {
        this.itemId = itemId;
        this.title = title;
        this.content = content;
        this.type = type;
        this.source = source;
        this.tags = tags != null ? tags : new ConcurrentHashMap<>();
        this.metadata = metadata != null ? metadata : new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
        this.embedding = embedding;
    }

    /**
     * 获取知识项ID
     * @return 知识项ID
     */
    public String getItemId() {
        return itemId;
    }

    /**
     * 获取标题
     * @return 标题
     */
    public String getTitle() {
        return title;
    }

    /**
     * 获取内容
     * @return 内容
     */
    public String getContent() {
        return content;
    }

    /**
     * 获取类型
     * @return 类型
     */
    public String getType() {
        return type;
    }

    /**
     * 获取来源
     * @return 来源
     */
    public String getSource() {
        return source;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后修改时间
     * @return 最后修改时间
     */
    public long getLastModified() {
        return lastModified;
    }

    /**
     * 更新最后修改时间
     */
    public void updateLastModified() {
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 添加标签
     * @param tag 标签
     * @param value 值
     */
    public void addTag(String tag, String value) {
        updateLastModified();
        tags.put(tag, value);
    }

    /**
     * 移除标签
     * @param tag 标签
     */
    public void removeTag(String tag) {
        updateLastModified();
        tags.remove(tag);
    }

    /**
     * 获取标签
     * @param tag 标签
     * @return 标签值
     */
    public String getTag(String tag) {
        return tags.get(tag);
    }

    /**
     * 获取所有标签
     * @return 标签映射
     */
    public Map<String, String> getTags() {
        return tags;
    }

    /**
     * 添加元数据
     * @param key 键
     * @param value 值
     */
    public void addMetadata(String key, Object value) {
        updateLastModified();
        metadata.put(key, value);
    }

    /**
     * 移除元数据
     * @param key 键
     */
    public void removeMetadata(String key) {
        updateLastModified();
        metadata.remove(key);
    }

    /**
     * 获取元数据
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * 获取所有元数据
     * @return 元数据映射
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }

    /**
     * 获取嵌入向量
     * @return 嵌入向量
     */
    public byte[] getEmbedding() {
        return embedding;
    }

    /**
     * 设置嵌入向量
     * @param embedding 嵌入向量
     */
    public void setEmbedding(byte[] embedding) {
        this.embedding = embedding;
    }

    /**
     * 是否包含标签
     * @param tag 标签
     * @return 是否包含
     */
    public boolean hasTag(String tag) {
        return tags.containsKey(tag);
    }

    /**
     * 获取所有标签值
     * @return 标签值列表
     */
    public List<String> getTagValues() {
        return new java.util.ArrayList<>(tags.values());
    }

    /**
     * 获取知识项摘要
     * @return 摘要
     */
    public String getSummary() {
        if (content.length() <= 100) {
            return content;
        }
        return content.substring(0, 100) + "...";
    }
}
