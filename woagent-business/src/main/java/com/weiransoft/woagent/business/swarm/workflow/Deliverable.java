package com.weiransoft.woagent.business.swarm.workflow;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 交付物
 * 表示阶段产出的交付物
 * 
 * 根据智能代理集群模块 PRD，Deliverable 用于：
 * - 定义阶段产出
 * - 追踪交付物状态
 * - 支持交付物验证
 */
public class Deliverable {

    /**
     * 交付物 ID
     */
    private final String deliverableId;

    /**
     * 所属阶段 ID
     */
    private final String phaseId;

    /**
     * 交付物名称
     */
    private final String name;

    /**
     * 交付物描述
     */
    private final String description;

    /**
     * 交付物类型
     */
    private final DeliverableType type;

    /**
     * 交付物状态
     */
    private DeliverableStatus status;

    /**
     * 内容路径或引用
     */
    private String contentPath;

    /**
     * 内容数据
     */
    private Object content;

    /**
     * 验证状态
     */
    private ValidationStatus validationStatus;

    /**
     * 验证消息
     */
    private String validationMessage;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 完成时间
     */
    private Instant completedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 交付物类型枚举
     */
    public enum DeliverableType {
        DOCUMENT("文档", "文本文档"),
        CODE("代码", "源代码"),
        DATA("数据", "数据文件"),
        MODEL("模型", "机器学习模型"),
        ARTIFACT("制品", "构建制品"),
        REPORT("报告", "分析报告"),
        OTHER("其他", "其他类型");

        private final String displayName;
        private final String description;

        DeliverableType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 交付物状态枚举
     */
    public enum DeliverableStatus {
        PENDING("待完成", "交付物待完成"),
        IN_PROGRESS("进行中", "交付物正在创建"),
        COMPLETED("已完成", "交付物已完成"),
        VALIDATED("已验证", "交付物已验证通过"),
        REJECTED("已拒绝", "交付物被拒绝");

        private final String displayName;
        private final String description;

        DeliverableStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 验证状态枚举
     */
    public enum ValidationStatus {
        NOT_VALIDATED("未验证", "尚未进行验证"),
        VALIDATING("验证中", "正在验证"),
        PASSED("通过", "验证通过"),
        FAILED("失败", "验证失败");

        private final String displayName;
        private final String description;

        ValidationStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造方法
     * 
     * @param phaseId 所属阶段 ID
     * @param name 交付物名称
     * @param description 交付物描述
     * @param type 交付物类型
     */
    public Deliverable(String phaseId, String name, String description, DeliverableType type) {
        this.deliverableId = UUID.randomUUID().toString();
        this.phaseId = phaseId;
        this.name = name;
        this.description = description;
        this.type = type;
        this.status = DeliverableStatus.PENDING;
        this.validationStatus = ValidationStatus.NOT_VALIDATED;
        this.createdAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建交付物（静态工厂方法）
     * 
     * @param phaseId 所属阶段 ID
     * @param name 交付物名称
     * @param type 交付物类型
     * @return 交付物实例
     */
    public static Deliverable create(String phaseId, String name, DeliverableType type) {
        return new Deliverable(phaseId, name, "", type);
    }

    /**
     * 设置内容路径
     * 
     * @param path 内容路径
     */
    public void setContentPath(String path) {
        this.contentPath = path;
    }

    /**
     * 设置内容
     * 
     * @param content 内容数据
     */
    public void setContent(Object content) {
        this.content = content;
    }

    /**
     * 标记为进行中
     */
    public void startProgress() {
        this.status = DeliverableStatus.IN_PROGRESS;
    }

    /**
     * 完成交付物
     */
    public void complete() {
        this.status = DeliverableStatus.COMPLETED;
        this.completedAt = Instant.now();
    }

    /**
     * 验证通过
     */
    public void validatePass() {
        this.validationStatus = ValidationStatus.PASSED;
        this.status = DeliverableStatus.VALIDATED;
    }

    /**
     * 验证失败
     * 
     * @param message 失败消息
     */
    public void validateFail(String message) {
        this.validationStatus = ValidationStatus.FAILED;
        this.validationMessage = message;
    }

    /**
     * 拒绝交付物
     * 
     * @param reason 拒绝原因
     */
    public void reject(String reason) {
        this.status = DeliverableStatus.REJECTED;
        this.validationMessage = reason;
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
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

    // Getters

    public String getDeliverableId() {
        return deliverableId;
    }

    public String getPhaseId() {
        return phaseId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public DeliverableType getType() {
        return type;
    }

    public DeliverableStatus getStatus() {
        return status;
    }

    public String getContentPath() {
        return contentPath;
    }

    public Object getContent() {
        return content;
    }

    public ValidationStatus getValidationStatus() {
        return validationStatus;
    }

    public String getValidationMessage() {
        return validationMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
