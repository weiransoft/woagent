package com.weiransoft.woagent.core.workspace;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作空间类
 */
public class Workspace {

    private final String workspaceId;
    private final String workspaceName;
    private final String ownerId;
    private final long createdAt;
    private long lastModified;
    private final Map<String, Object> attributes;
    private final Map<String, String> members;

    /**
     * 构造方法
     * @param workspaceId 工作空间ID
     * @param workspaceName 工作空间名称
     * @param ownerId 所有者ID
     */
    public Workspace(String workspaceId, String workspaceName, String ownerId) {
        this.workspaceId = workspaceId;
        this.workspaceName = workspaceName;
        this.ownerId = ownerId;
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
        this.attributes = new ConcurrentHashMap<>();
        this.members = new ConcurrentHashMap<>();
        this.members.put(ownerId, "OWNER");
    }

    /**
     * 获取工作空间ID
     * @return 工作空间ID
     */
    public String getWorkspaceId() {
        return workspaceId;
    }

    /**
     * 获取工作空间名称
     * @return 工作空间名称
     */
    public String getWorkspaceName() {
        return workspaceName;
    }

    /**
     * 获取所有者ID
     * @return 所有者ID
     */
    public String getOwnerId() {
        return ownerId;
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
     * 获取属性
     * @param name 属性名
     * @return 属性值
     */
    public Object getAttribute(String name) {
        return attributes.get(name);
    }

    /**
     * 设置属性
     * @param name 属性名
     * @param value 属性值
     */
    public void setAttribute(String name, Object value) {
        updateLastModified();
        attributes.put(name, value);
    }

    /**
     * 删除属性
     * @param name 属性名
     */
    public void removeAttribute(String name) {
        updateLastModified();
        attributes.remove(name);
    }

    /**
     * 获取所有属性
     * @return 属性映射
     */
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    /**
     * 添加成员
     * @param userId 用户ID
     * @param role 角色
     */
    public void addMember(String userId, String role) {
        updateLastModified();
        members.put(userId, role);
    }

    /**
     * 移除成员
     * @param userId 用户ID
     */
    public void removeMember(String userId) {
        updateLastModified();
        members.remove(userId);
    }

    /**
     * 获取成员角色
     * @param userId 用户ID
     * @return 角色
     */
    public String getMemberRole(String userId) {
        return members.get(userId);
    }

    /**
     * 获取所有成员
     * @return 成员映射
     */
    public Map<String, String> getMembers() {
        return members;
    }

    /**
     * 检查用户是否是成员
     * @param userId 用户ID
     * @return 是否是成员
     */
    public boolean isMember(String userId) {
        return members.containsKey(userId);
    }

    /**
     * 检查用户是否是所有者
     * @param userId 用户ID
     * @return 是否是所有者
     */
    public boolean isOwner(String userId) {
        return ownerId.equals(userId);
    }
}
