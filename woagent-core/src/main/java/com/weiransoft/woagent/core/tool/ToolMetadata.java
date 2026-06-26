package com.weiransoft.woagent.core.tool;

import java.util.Objects;

/**
 * 工具元数据
 * 封装工具的基本元数据信息
 */
public class ToolMetadata {

    /**
     * 工具 ID
     */
    private final String toolId;

    /**
     * 工具名称
     */
    private final String name;

    /**
     * 工具描述
     */
    private final String description;

    /**
     * 工具类型
     */
    private final String type;

    /**
     * 工具版本
     */
    private final String version;

    /**
     * 工具类别
     */
    private final String category;

    /**
     * 是否危险工具
     */
    private final boolean dangerous;

    /**
     * 超时时间（毫秒）
     */
    private final long timeoutMs;

    /**
     * 构造方法
     */
    public ToolMetadata(String toolId, String name, String description, String type,
                        String version, String category, boolean dangerous, long timeoutMs) {
        this.toolId = Objects.requireNonNull(toolId, "工具ID不能为空");
        this.name = Objects.requireNonNull(name, "工具名称不能为空");
        this.description = description != null ? description : "";
        this.type = type != null ? type : "general";
        this.version = version != null ? version : "1.0.0";
        this.category = category != null ? category : "general";
        this.dangerous = dangerous;
        this.timeoutMs = timeoutMs > 0 ? timeoutMs : 30000;
    }

    // ========== Getters ==========

    public String getToolId() {
        return toolId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getType() {
        return type;
    }

    public String getVersion() {
        return version;
    }

    public String getCategory() {
        return category;
    }

    public boolean isDangerous() {
        return dangerous;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    @Override
    public String toString() {
        return String.format("ToolMetadata{toolId='%s', name='%s', type='%s', version='%s'}",
                toolId, name, type, version);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ToolMetadata that = (ToolMetadata) o;
        return Objects.equals(toolId, that.toolId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(toolId);
    }
}
