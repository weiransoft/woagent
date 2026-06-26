package com.weiransoft.woagent.core.document;

/**
 * 文档变化事件
 * 描述文档文件的变化信息
 */
public class DocumentChangeEvent {

    /**
     * 事件类型：ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE
     */
    private String eventType;

    /**
     * 文件路径
     */
    private String filePath;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 目录路径
     */
    private String directoryPath;

    /**
     * 时间戳
     */
    private long timestamp;

    /**
     * 事件类型枚举
     */
    public enum EventType {
        /**
         * 文件创建
         */
        ENTRY_CREATE("文件创建"),

        /**
         * 文件修改
         */
        ENTRY_MODIFY("文件修改"),

        /**
         * 文件删除
         */
        ENTRY_DELETE("文件删除");

        private final String displayName;

        EventType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    // Getters and Setters
    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getDirectoryPath() {
        return directoryPath;
    }

    public void setDirectoryPath(String directoryPath) {
        this.directoryPath = directoryPath;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    @Override
    public String toString() {
        return "DocumentChangeEvent{" +
                "eventType='" + eventType + '\'' +
                ", filePath='" + filePath + '\'' +
                ", fileName='" + fileName + '\'' +
                ", directoryPath='" + directoryPath + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}
