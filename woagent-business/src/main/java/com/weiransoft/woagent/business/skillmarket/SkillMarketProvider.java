package com.weiransoft.woagent.business.skillmarket;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 技能市场提供者接口
 * 定义技能市场的基本操作
 */
public interface SkillMarketProvider {
    
    /**
     * 获取提供者名称
     * 
     * @return 提供者名称
     */
    String getProviderName();
    
    /**
     * 搜索技能
     * 
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 技能列表
     */
    Mono<List<SkillInfo>> searchSkills(String query, SkillSearchOptions options);
    
    /**
     * 获取技能详情
     * 
     * @param skillId 技能 ID
     * @return 技能信息
     */
    Mono<SkillInfo> getSkill(String skillId);
    
    /**
     * 下载技能
     * 
     * @param skillId 技能 ID
     * @param version 版本号
     * @return 下载信息
     */
    Mono<SkillDownloadInfo> downloadSkill(String skillId, String version);
    
    /**
     * 获取技能分类列表
     * 
     * @return 分类列表
     */
    Mono<List<String>> getCategories();
    
    /**
     * 获取技能标签列表
     * 
     * @return 标签列表
     */
    Mono<List<String>> getTags();
    
    /**
     * 技能搜索选项
     */
    class SkillSearchOptions {
        private String category;
        private List<String> tags;
        private Integer limit;
        private Integer offset;
        private Map<String, Object> extraParams;
        
        public String getCategory() {
            return category;
        }
        
        public void setCategory(String category) {
            this.category = category;
        }
        
        public List<String> getTags() {
            return tags;
        }
        
        public void setTags(List<String> tags) {
            this.tags = tags;
        }
        
        public Integer getLimit() {
            return limit;
        }
        
        public void setLimit(Integer limit) {
            this.limit = limit;
        }
        
        public Integer getOffset() {
            return offset;
        }
        
        public void setOffset(Integer offset) {
            this.offset = offset;
        }
        
        public Map<String, Object> getExtraParams() {
            return extraParams;
        }
        
        public void setExtraParams(Map<String, Object> extraParams) {
            this.extraParams = extraParams;
        }
    }
    
    /**
     * 技能信息
     */
    class SkillInfo {
        private String id;
        private String name;
        private String description;
        private String version;
        private String author;
        private String category;
        private List<String> tags;
        private String downloadUrl;
        private String documentationUrl;
        private Map<String, Object> metadata;
        
        public String getId() {
            return id;
        }
        
        public void setId(String id) {
            this.id = id;
        }
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public String getDescription() {
            return description;
        }
        
        public void setDescription(String description) {
            this.description = description;
        }
        
        public String getVersion() {
            return version;
        }
        
        public void setVersion(String version) {
            this.version = version;
        }
        
        public String getAuthor() {
            return author;
        }
        
        public void setAuthor(String author) {
            this.author = author;
        }
        
        public String getCategory() {
            return category;
        }
        
        public void setCategory(String category) {
            this.category = category;
        }
        
        public List<String> getTags() {
            return tags;
        }
        
        public void setTags(List<String> tags) {
            this.tags = tags;
        }
        
        public String getDownloadUrl() {
            return downloadUrl;
        }
        
        public void setDownloadUrl(String downloadUrl) {
            this.downloadUrl = downloadUrl;
        }
        
        public String getDocumentationUrl() {
            return documentationUrl;
        }
        
        public void setDocumentationUrl(String documentationUrl) {
            this.documentationUrl = documentationUrl;
        }
        
        public Map<String, Object> getMetadata() {
            return metadata;
        }
        
        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }
    }
    
    /**
     * 技能下载信息
     */
    class SkillDownloadInfo {
        private String downloadUrl;
        private String filePath;
        private long fileSize;
        private String checksum;
        private String checksumAlgorithm;
        
        public String getDownloadUrl() {
            return downloadUrl;
        }
        
        public void setDownloadUrl(String downloadUrl) {
            this.downloadUrl = downloadUrl;
        }
        
        public String getFilePath() {
            return filePath;
        }
        
        public void setFilePath(String filePath) {
            this.filePath = filePath;
        }
        
        public long getFileSize() {
            return fileSize;
        }
        
        public void setFileSize(long fileSize) {
            this.fileSize = fileSize;
        }
        
        public String getChecksum() {
            return checksum;
        }
        
        public void setChecksum(String checksum) {
            this.checksum = checksum;
        }
        
        public String getChecksumAlgorithm() {
            return checksumAlgorithm;
        }
        
        public void setChecksumAlgorithm(String checksumAlgorithm) {
            this.checksumAlgorithm = checksumAlgorithm;
        }
    }
}
