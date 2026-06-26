package com.weiransoft.woagent.business.toolmarket;

import java.time.Instant;
import java.util.List;

/**
 * 工具信息类
 * 用于表示工具的基本信息
 */
public class ToolInfo {
    private String id;
    private String name;
    private String description;
    private ToolSource source;
    private String category;
    private String version;
    private String author;
    private boolean installed;
    private boolean enabled;
    private Instant installedAt;
    
    /**
     * 工具标签列表
     */
    private List<String> tags;

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public ToolSource getSource() { return source; }
    public void setSource(ToolSource source) { this.source = source; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    
    public boolean isInstalled() { return installed; }
    public void setInstalled(boolean installed) { this.installed = installed; }
    
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    
    public Instant getInstalledAt() { return installedAt; }
    public void setInstalledAt(Instant installedAt) { this.installedAt = installedAt; }
    
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}