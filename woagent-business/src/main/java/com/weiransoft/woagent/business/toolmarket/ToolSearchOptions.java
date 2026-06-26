package com.weiransoft.woagent.business.toolmarket;

import java.util.List;

/**
 * 工具搜索选项类
 */
public class ToolSearchOptions {
    private String query;
    private String category;
    private List<String> tags;
    private ToolSource source;
    private int limit = 20;
    private int offset = 0;

    // Getters and setters
    public String getQuery() { return query; }
    public void setQuery(String query) { this.query = query; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    
    public ToolSource getSource() { return source; }
    public void setSource(ToolSource source) { this.source = source; }
    
    public int getLimit() { return limit; }
    public void setLimit(int limit) { this.limit = limit; }
    
    public int getOffset() { return offset; }
    public void setOffset(int offset) { this.offset = offset; }
}