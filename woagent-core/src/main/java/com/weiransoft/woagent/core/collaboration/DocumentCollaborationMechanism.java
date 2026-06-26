package com.weiransoft.woagent.core.collaboration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;

/**
 * 文档协作机制
 * 提供文档协作的标准流程和模板，作为智能体团队协作的基础
 */
@Component
public class DocumentCollaborationMechanism {

    private static final Logger log = LoggerFactory.getLogger(DocumentCollaborationMechanism.class);

    /**
     * 协作角色
     */
    public enum CollaborationRole {
        /**
         * 资源所有者
         */
        OWNER,
        
        /**
         * 编辑者
         */
        EDITOR,
        
        /**
         * 审核者
         */
        REVIEWER,
        
        /**
         * 观察者
         */
        OBSERVER,
        
        /**
         * 协调者
         */
        COORDINATOR
    }

    /**
     * 协作阶段
     */
    public enum CollaborationPhase {
        /**
         * 初始化
         */
        INITIALIZATION,
        
        /**
         * 编辑
         */
        EDITING,
        
        /**
         * 审核
         */
        REVIEW,
        
        /**
         * 冲突解决
         */
        CONFLICT_RESOLUTION,
        
        /**
         * 共识
         */
        CONSENSUS,
        
        /**
         * 合并
         */
        MERGE,
        
        /**
         * 完成
         */
        COMPLETED
    }

    /**
     * 协作配置
     */
    public static class CollaborationConfig {
        private String collaborationId;
        private String resourceId;
        private String resourceType;
        private Map<String, CollaborationRole> participants;
        private CollaborationPhase currentPhase;
        private String consensusType;
        private String mergeStrategy;
        private boolean autoMergeEnabled;
        private boolean conflictAutoResolveEnabled;
        private int approvalThreshold;
        private Instant createdAt;
        private Instant updatedAt;

        public CollaborationConfig(String collaborationId, String resourceId, String resourceType) {
            this.collaborationId = collaborationId;
            this.resourceId = resourceId;
            this.resourceType = resourceType;
            this.participants = new LinkedHashMap<>();
            this.currentPhase = CollaborationPhase.INITIALIZATION;
            this.consensusType = "SIMPLE_MAJORITY";
            this.mergeStrategy = "SMART_MERGE";
            this.autoMergeEnabled = false;
            this.conflictAutoResolveEnabled = true;
            this.approvalThreshold = 50;
            this.createdAt = Instant.now();
            this.updatedAt = Instant.now();
        }

        public String getCollaborationId() {
            return collaborationId;
        }

        public void setCollaborationId(String collaborationId) {
            this.collaborationId = collaborationId;
        }

        public String getResourceId() {
            return resourceId;
        }

        public void setResourceId(String resourceId) {
            this.resourceId = resourceId;
        }

        public String getResourceType() {
            return resourceType;
        }

        public void setResourceType(String resourceType) {
            this.resourceType = resourceType;
        }

        public Map<String, CollaborationRole> getParticipants() {
            return participants;
        }

        public void setParticipants(Map<String, CollaborationRole> participants) {
            this.participants = participants;
        }

        public CollaborationPhase getCurrentPhase() {
            return currentPhase;
        }

        public void setCurrentPhase(CollaborationPhase currentPhase) {
            this.currentPhase = currentPhase;
            this.updatedAt = Instant.now();
        }

        public String getConsensusType() {
            return consensusType;
        }

        public void setConsensusType(String consensusType) {
            this.consensusType = consensusType;
        }

        public String getMergeStrategy() {
            return mergeStrategy;
        }

        public void setMergeStrategy(String mergeStrategy) {
            this.mergeStrategy = mergeStrategy;
        }

        public boolean isAutoMergeEnabled() {
            return autoMergeEnabled;
        }

        public void setAutoMergeEnabled(boolean autoMergeEnabled) {
            this.autoMergeEnabled = autoMergeEnabled;
        }

        public boolean isConflictAutoResolveEnabled() {
            return conflictAutoResolveEnabled;
        }

        public void setConflictAutoResolveEnabled(boolean conflictAutoResolveEnabled) {
            this.conflictAutoResolveEnabled = conflictAutoResolveEnabled;
        }

        public int getApprovalThreshold() {
            return approvalThreshold;
        }

        public void setApprovalThreshold(int approvalThreshold) {
            this.approvalThreshold = approvalThreshold;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(Instant updatedAt) {
            this.updatedAt = updatedAt;
        }

        public void addParticipant(String agentId, CollaborationRole role) {
            this.participants.put(agentId, role);
            this.updatedAt = Instant.now();
        }

        public void removeParticipant(String agentId) {
            this.participants.remove(agentId);
            this.updatedAt = Instant.now();
        }

        public CollaborationRole getParticipantRole(String agentId) {
            return this.participants.get(agentId);
        }

        public boolean hasRole(String agentId, CollaborationRole role) {
            return role.equals(this.participants.get(agentId));
        }

        public List<String> getParticipantsByRole(CollaborationRole role) {
            return this.participants.entrySet().stream()
                .filter(entry -> entry.getValue() == role)
                .map(Map.Entry::getKey)
                .toList();
        }

        @Override
        public String toString() {
            return "CollaborationConfig{" +
                    "collaborationId='" + collaborationId + '\'' +
                    ", resourceId='" + resourceId + '\'' +
                    ", resourceType='" + resourceType + '\'' +
                    ", participants=" + participants.size() +
                    ", currentPhase=" + currentPhase +
                    ", consensusType='" + consensusType + '\'' +
                    ", mergeStrategy='" + mergeStrategy + '\'' +
                    ", autoMergeEnabled=" + autoMergeEnabled +
                    ", conflictAutoResolveEnabled=" + conflictAutoResolveEnabled +
                    ", approvalThreshold=" + approvalThreshold +
                    '}';
        }
    }

    /**
     * 创建协作配置
     * 
     * @param resourceId 资源ID
     * @param resourceType 资源类型
     * @param ownerIds 所有者ID列表
     * @param editorIds 编辑者ID列表
     * @param reviewerIds 审核者ID列表
     * @return 协作配置
     */
    public Mono<CollaborationConfig> createCollaborationConfig(String resourceId, String resourceType,
                                                              List<String> ownerIds,
                                                              List<String> editorIds,
                                                              List<String> reviewerIds) {
        return Mono.fromCallable(() -> {
            String collaborationId = generateCollaborationId();
            CollaborationConfig config = new CollaborationConfig(collaborationId, resourceId, resourceType);

            // 添加参与者
            for (String ownerId : ownerIds) {
                config.addParticipant(ownerId, CollaborationRole.OWNER);
            }
            for (String editorId : editorIds) {
                config.addParticipant(editorId, CollaborationRole.EDITOR);
            }
            for (String reviewerId : reviewerIds) {
                config.addParticipant(reviewerId, CollaborationRole.REVIEWER);
            }

            log.info("创建协作配置成功: collaborationId={}, resourceId={}, participantCount={}", 
                collaborationId, resourceId, config.getParticipants().size());
            return config;
        });
    }

    /**
     * 生成工作流模板
     * 
     * @param config 协作配置
     * @return 工作流模板（JSON格式）
     */
    public Mono<String> generateWorkflowTemplate(CollaborationConfig config) {
        return Mono.fromCallable(() -> {
            StringBuilder template = new StringBuilder();
            template.append("{\n");
            template.append("  \"workflowId\": \"").append(config.getCollaborationId()).append("\",\n");
            template.append("  \"name\": \"文档协作工作流\",\n");
            template.append("  \"description\": \"基于任务协作的文档协作机制\",\n");
            template.append("  \"nodes\": [\n");
            
            // 初始化节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"init\",\n");
            template.append("      \"name\": \"初始化协作\",\n");
            template.append("      \"type\": \"INITIALIZATION\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"resourceId\": \"").append(config.getResourceId()).append("\",\n");
            template.append("        \"resourceType\": \"").append(config.getResourceType()).append("\",\n");
            template.append("        \"participants\": ").append(participantsToJson(config.getParticipants())).append("\n");
            template.append("      }\n");
            template.append("    },\n");

            // 编辑节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"edit\",\n");
            template.append("      \"name\": \"编辑阶段\",\n");
            template.append("      \"type\": \"EDITING\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"autoMergeEnabled\": ").append(config.isAutoMergeEnabled()).append(",\n");
            template.append("        \"mergeStrategy\": \"").append(config.getMergeStrategy()).append("\"\n");
            template.append("      }\n");
            template.append("    },\n");

            // 审核节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"review\",\n");
            template.append("      \"name\": \"审核阶段\",\n");
            template.append("      \"type\": \"REVIEW\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"consensusType\": \"").append(config.getConsensusType()).append("\",\n");
            template.append("        \"approvalThreshold\": ").append(config.getApprovalThreshold()).append("\n");
            template.append("      }\n");
            template.append("    },\n");

            // 冲突解决节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"conflict\",\n");
            template.append("      \"name\": \"冲突解决\",\n");
            template.append("      \"type\": \"CONFLICT_RESOLUTION\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"autoResolveEnabled\": ").append(config.isConflictAutoResolveEnabled()).append("\n");
            template.append("      }\n");
            template.append("    },\n");

            // 共识节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"consensus\",\n");
            template.append("      \"name\": \"共识达成\",\n");
            template.append("      \"type\": \"CONSENSUS\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"consensusType\": \"").append(config.getConsensusType()).append("\"\n");
            template.append("      }\n");
            template.append("    },\n");

            // 合并节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"merge\",\n");
            template.append("      \"name\": \"合并变更\",\n");
            template.append("      \"type\": \"MERGE\",\n");
            template.append("      \"config\": {\n");
            template.append("        \"mergeStrategy\": \"").append(config.getMergeStrategy()).append("\"\n");
            template.append("      }\n");
            template.append("    },\n");

            // 完成节点
            template.append("    {\n");
            template.append("      \"nodeId\": \"complete\",\n");
            template.append("      \"name\": \"协作完成\",\n");
            template.append("      \"type\": \"COMPLETED\",\n");
            template.append("      \"config\": {}\n");
            template.append("    }\n");

            template.append("  ],\n");
            template.append("  \"edges\": [\n");
            template.append("    {\"from\": \"init\", \"to\": \"edit\"},\n");
            template.append("    {\"from\": \"edit\", \"to\": \"review\"},\n");
            template.append("    {\"from\": \"review\", \"to\": \"conflict\"},\n");
            template.append("    {\"from\": \"conflict\", \"to\": \"consensus\"},\n");
            template.append("    {\"from\": \"consensus\", \"to\": \"merge\"},\n");
            template.append("    {\"from\": \"merge\", \"to\": \"complete\"}\n");
            template.append("  ]\n");
            template.append("}");

            return template.toString();
        });
    }

    /**
     * 生成智能体团队模板
     * 
     * @param config 协作配置
     * @return 智能体团队模板（JSON格式）
     */
    public Mono<String> generateAgentTeamTemplate(CollaborationConfig config) {
        return Mono.fromCallable(() -> {
            StringBuilder template = new StringBuilder();
            template.append("{\n");
            template.append("  \"teamId\": \"").append(config.getCollaborationId()).append("\",\n");
            template.append("  \"name\": \"文档协作团队\",\n");
            template.append("  \"description\": \"基于任务协作的文档协作团队\",\n");
            template.append("  \"agents\": [\n");

            // 添加所有者
            List<String> owners = config.getParticipantsByRole(CollaborationRole.OWNER);
            for (String ownerId : owners) {
                template.append("    {\n");
                template.append("      \"agentId\": \"").append(ownerId).append("\",\n");
                template.append("      \"role\": \"OWNER\",\n");
                template.append("      \"responsibilities\": [\n");
                template.append("        \"创建和提交资源更新任务\",\n");
                template.append("        \"批准或拒绝其他编辑者的任务\",\n");
                template.append("        \"解决冲突和达成共识\",\n");
                template.append("        \"合并最终变更\"\n");
                template.append("      ]\n");
                template.append("    },\n");
            }

            // 添加编辑者
            List<String> editors = config.getParticipantsByRole(CollaborationRole.EDITOR);
            for (String editorId : editors) {
                template.append("    {\n");
                template.append("      \"agentId\": \"").append(editorId).append("\",\n");
                template.append("      \"role\": \"EDITOR\",\n");
                template.append("      \"responsibilities\": [\n");
                template.append("        \"编辑和修改资源\",\n");
                template.append("        \"提交更新任务\",\n");
                template.append("        \"响应审核意见\"\n");
                template.append("      ]\n");
                template.append("    },\n");
            }

            // 添加审核者
            List<String> reviewers = config.getParticipantsByRole(CollaborationRole.REVIEWER);
            for (String reviewerId : reviewers) {
                template.append("    {\n");
                template.append("      \"agentId\": \"").append(reviewerId).append("\",\n");
                template.append("      \"role\": \"REVIEWER\",\n");
                template.append("      \"responsibilities\": [\n");
                template.append("        \"审核更新任务\",\n");
                template.append("        \"投票达成共识\",\n");
                template.append("        \"提供审核意见\"\n");
                template.append("      ]\n");
                template.append("    },\n");
            }

            template.append("  ],\n");
            template.append("  \"collaborationConfig\": {\n");
            template.append("    \"consensusType\": \"").append(config.getConsensusType()).append("\",\n");
            template.append("    \"mergeStrategy\": \"").append(config.getMergeStrategy()).append("\",\n");
            template.append("    \"autoMergeEnabled\": ").append(config.isAutoMergeEnabled()).append(",\n");
            template.append("    \"conflictAutoResolveEnabled\": ").append(config.isConflictAutoResolveEnabled()).append(",\n");
            template.append("    \"approvalThreshold\": ").append(config.getApprovalThreshold()).append("\n");
            template.append("  }\n");
            template.append("}");

            return template.toString();
        });
    }

    /**
     * 生成标准Prompt
     * 
     * @param config 协作配置
     * @return 标准Prompt
     */
    public Mono<String> generateStandardPrompt(CollaborationConfig config) {
        return Mono.fromCallable(() -> {
            StringBuilder prompt = new StringBuilder();
            prompt.append("# 文档协作标准流程\n\n");
            
            prompt.append("## 协作角色\n");
            prompt.append("- **所有者（OWNER）**：负责创建和提交资源更新任务，批准或拒绝其他编辑者的任务，解决冲突和达成共识，合并最终变更\n");
            prompt.append("- **编辑者（EDITOR）**：负责编辑和修改资源，提交更新任务，响应审核意见\n");
            prompt.append("- **审核者（REVIEWER）**：负责审核更新任务，投票达成共识，提供审核意见\n");
            prompt.append("- **观察者（OBSERVER）**：仅观察协作过程，不参与编辑和审核\n");
            prompt.append("- **协调者（COORDINATOR）**：负责协调协作流程，管理任务池，处理冲突和共识\n\n");

            prompt.append("## 协作流程\n");
            prompt.append("1. **初始化阶段**：所有者创建协作配置，设置参与者角色和协作参数\n");
            prompt.append("2. **编辑阶段**：编辑者提交资源更新任务到任务池，所有者可以批准或拒绝任务\n");
            prompt.append("3. **审核阶段**：审核者对已批准的任务进行审核，投票达成共识\n");
            prompt.append("4. **冲突解决阶段**：如果检测到冲突，使用冲突解决策略自动或手动解决\n");
            prompt.append("5. **共识阶段**：使用共识机制（").append(config.getConsensusType()).append("）达成一致意见\n");
            prompt.append("6. **合并阶段**：使用合并策略（").append(config.getMergeStrategy()).append("）合并所有已批准的任务\n");
            prompt.append("7. **完成阶段**：协作完成，资源更新成功\n\n");

            prompt.append("## 协作参数\n");
            prompt.append("- **共识类型**：").append(config.getConsensusType()).append("\n");
            prompt.append("  - SIMPLE_MAJORITY：简单多数（超过50%同意）\n");
            prompt.append("  - SUPER_MAJORITY：绝对多数（超过2/3同意）\n");
            prompt.append("  - UNANIMOUS：一致同意（100%同意）\n");
            prompt.append("- **合并策略**：").append(config.getMergeStrategy()).append("\n");
            prompt.append("  - LATEST_WINS：保留最新\n");
            prompt.append("  - HIGHEST_PRIORITY_WINS：保留最高优先级\n");
            prompt.append("  - MERGE_ALL：合并所有字段\n");
            prompt.append("  - SMART_MERGE：智能合并（基于优先级）\n");
            prompt.append("- **自动合并**：").append(config.isAutoMergeEnabled() ? "启用" : "禁用").append("\n");
            prompt.append("- **冲突自动解决**：").append(config.isConflictAutoResolveEnabled() ? "启用" : "禁用").append("\n");
            prompt.append("- **批准阈值**：").append(config.getApprovalThreshold()).append("%\n\n");

            prompt.append("## 任务协作机制\n");
            prompt.append("所有资源更新操作都通过任务池进行管理，确保并发控制和协作一致性。\n");
            prompt.append("- **任务提交**：编辑者提交更新任务到任务池\n");
            prompt.append("- **任务审批**：所有者审批任务，批准或拒绝\n");
            prompt.append("- **批量合并**：多个任务可以批量合并，减少冲突\n");
            prompt.append("- **冲突检测**：自动检测任务之间的冲突\n");
            prompt.append("- **冲突解决**：使用策略自动或手动解决冲突\n");
            prompt.append("- **共识达成**：审核者投票达成共识\n");
            prompt.append("- **任务合并**：合并所有已批准的任务到资源\n\n");

            prompt.append("## 最佳实践\n");
            prompt.append("1. **成员自己的资源自己维护**：每个智能体负责维护自己的资源，减少冲突\n");
            prompt.append("2. **批量提交**：将多个相关变更批量提交，减少任务数量\n");
            prompt.append("3. **及时审批**：所有者及时审批任务，避免任务积压\n");
            prompt.append("4. **充分沟通**：审核者提供详细的审核意见，帮助编辑者改进\n");
            prompt.append("5. **合理设置参数**：根据任务复杂度和团队规模设置合适的共识类型和合并策略\n");
            prompt.append("6. **定期清理**：定期清理已完成的任务，释放资源\n");
            prompt.append("7. **监控协作**：协调者监控协作流程，及时发现和解决问题\n\n");

            prompt.append("## 当前协作配置\n");
            prompt.append("- **协作ID**：").append(config.getCollaborationId()).append("\n");
            prompt.append("- **资源ID**：").append(config.getResourceId()).append("\n");
            prompt.append("- **资源类型**：").append(config.getResourceType()).append("\n");
            prompt.append("- **参与者数量**：").append(config.getParticipants().size()).append("\n");
            prompt.append("- **所有者数量**：").append(config.getParticipantsByRole(CollaborationRole.OWNER).size()).append("\n");
            prompt.append("- **编辑者数量**：").append(config.getParticipantsByRole(CollaborationRole.EDITOR).size()).append("\n");
            prompt.append("- **审核者数量**：").append(config.getParticipantsByRole(CollaborationRole.REVIEWER).size()).append("\n");

            return prompt.toString();
        });
    }

    /**
     * 将参与者映射转换为JSON
     * 
     * @param participants 参与者映射
     * @return JSON字符串
     */
    private String participantsToJson(Map<String, CollaborationRole> participants) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        
        int index = 0;
        for (Map.Entry<String, CollaborationRole> entry : participants.entrySet()) {
            json.append("      \"").append(entry.getKey()).append("\": \"").append(entry.getValue()).append("\"");
            if (index < participants.size() - 1) {
                json.append(",");
            }
            json.append("\n");
            index++;
        }
        
        json.append("    }");
        return json.toString();
    }

    /**
     * 生成协作ID
     * 
     * @return 协作ID
     */
    private String generateCollaborationId() {
        return "collab-" + System.currentTimeMillis() + "-" + 
               UUID.randomUUID().toString().substring(0, 8);
    }
}
