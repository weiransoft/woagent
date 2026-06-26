package com.weiransoft.woagent.business.toolmarket;

import java.time.Instant;
import java.util.Map;

/**
 * 工具统计信息类
 */
public class ToolStats {
    private int totalTools;
    private int installedTools;
    private Map<ToolSource, Integer> bySource;
    private Map<String, Integer> byCategory;
    private Instant lastSync;

    // Getters and setters
    public int getTotalTools() { return totalTools; }
    public void setTotalTools(int totalTools) { this.totalTools = totalTools; }
    
    public int getInstalledTools() { return installedTools; }
    public void setInstalledTools(int installedTools) { this.installedTools = installedTools; }
    
    public Map<ToolSource, Integer> getBySource() { return bySource; }
    public void setBySource(Map<ToolSource, Integer> bySource) { this.bySource = bySource; }
    
    public Map<String, Integer> getByCategory() { return byCategory; }
    public void setByCategory(Map<String, Integer> byCategory) { this.byCategory = byCategory; }
    
    public Instant getLastSync() { return lastSync; }
    public void setLastSync(Instant lastSync) { this.lastSync = lastSync; }
}