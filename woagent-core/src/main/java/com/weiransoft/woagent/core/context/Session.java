package com.weiransoft.woagent.core.context;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话类
 */
public class Session {

    private final String sessionId;
    private final String userId;
    private final long createdAt;
    private long lastAccessed;
    private final Map<String, Object> attributes;

    /**
     * 构造方法
     * @param sessionId 会话ID
     * @param userId 用户ID
     */
    public Session(String sessionId, String userId) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.createdAt = System.currentTimeMillis();
        this.lastAccessed = System.currentTimeMillis();
        this.attributes = new ConcurrentHashMap<>();
    }

    /**
     * 获取会话ID
     * @return 会话ID
     */
    public String getSessionId() {
        return sessionId;
    }

    /**
     * 获取用户ID
     * @return 用户ID
     */
    public String getUserId() {
        return userId;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后访问时间
     * @return 最后访问时间
     */
    public long getLastAccessed() {
        return lastAccessed;
    }

    /**
     * 更新最后访问时间
     */
    public void updateLastAccessed() {
        this.lastAccessed = System.currentTimeMillis();
    }

    /**
     * 获取属性
     * @param name 属性名
     * @return 属性值
     */
    public Object getAttribute(String name) {
        updateLastAccessed();
        return attributes.get(name);
    }

    /**
     * 设置属性
     * @param name 属性名
     * @param value 属性值
     */
    public void setAttribute(String name, Object value) {
        updateLastAccessed();
        attributes.put(name, value);
    }

    /**
     * 删除属性
     * @param name 属性名
     */
    public void removeAttribute(String name) {
        updateLastAccessed();
        attributes.remove(name);
    }

    /**
     * 获取所有属性
     * @return 属性映射
     */
    public Map<String, Object> getAttributes() {
        updateLastAccessed();
        return attributes;
    }

    /**
     * 检查属性是否存在
     * @param name 属性名
     * @return 是否存在
     */
    public boolean hasAttribute(String name) {
        updateLastAccessed();
        return attributes.containsKey(name);
    }

    /**
     * 检查会话是否过期
     * @param now 当前时间
     * @return 是否过期
     */
    public boolean isExpired(long now) {
        // 默认30分钟过期
        return now - lastAccessed > 30 * 60 * 1000;
    }

    /**
     * 检查会话是否过期
     * @return 是否过期
     */
    public boolean isExpired() {
        return isExpired(System.currentTimeMillis());
    }
}
