package com.weiransoft.woagent.core.soul;

import java.time.Instant;
import java.util.Objects;

/**
 * 团队成员绑定
 * 定义智能体群组中各角色与 Soul 的绑定关系
 * 
 * 团队成员绑定是 Soul 模块的重要组成部分，
 * 用于支持智能体群组协作场景，确保各角色行为一致性
 * 
 * 功能特性：
 * - 角色绑定：为不同角色（Product Owner、Scrum Master 等）绑定独立 Soul
 * - 自动绑定：团队成立时自动绑定对应角色的预设人格
 * - 动态调整：支持动态调整和覆盖人格配置
 * - 状态管理：管理绑定的激活和停用状态
 */
public class TeamMemberBinding {

    /**
     * 团队角色枚举
     * 定义智能体群组中的标准角色
     */
    public enum TeamRole {

        /**
         * 产品负责人 - 负责产品规划和需求管理
         */
        PRODUCT_OWNER("Product Owner", "产品负责人", SoulPreset.PRODUCT_OWNER),

        /**
         * 敏捷教练 - 负责敏捷流程和团队协作
         */
        SCRUM_MASTER("Scrum Master", "敏捷教练", SoulPreset.SCRUM_MASTER),

        /**
         * 开发工程师 - 负责代码开发和技术实现
         */
        DEVELOPER("Developer", "开发工程师", SoulPreset.DEVELOPER),

        /**
         * 测试工程师 - 负责质量保障和缺陷发现
         */
        QA("QA", "测试工程师", SoulPreset.QA),

        /**
         * 项目管理者 - 负责项目管理和团队协调
         */
        PROJECT_MANAGER("Project Manager", "项目管理者", SoulPreset.BOSS),

        /**
         * 技术专家 - 负责技术问题和技术决策
         */
        TECHNICAL_LEAD("Technical Lead", "技术专家", SoulPreset.ZEROCLAW),

        /**
         * 自定义角色 - 用户自定义的角色
         */
        CUSTOM("Custom", "自定义角色", null);

        private final String code;
        private final String displayName;
        private final SoulPreset defaultPreset;

        TeamRole(String code, String displayName, SoulPreset defaultPreset) {
            this.code = code;
            this.displayName = displayName;
            this.defaultPreset = defaultPreset;
        }

        public String getCode() {
            return code;
        }

        public String getDisplayName() {
            return displayName;
        }

        public SoulPreset getDefaultPreset() {
            return defaultPreset;
        }

        /**
         * 根据代码获取角色
         * 
         * @param code 角色代码
         * @return 角色枚举，如果不存在返回 null
         */
        public static TeamRole fromCode(String code) {
            if (code == null || code.isEmpty()) {
                return null;
            }
            for (TeamRole role : values()) {
                if (role.code.equalsIgnoreCase(code)) {
                    return role;
                }
            }
            return null;
        }
    }

    /**
     * 绑定唯一标识
     */
    private final String bindingId;

    /**
     * 团队 ID
     */
    private String teamId;

    /**
     * 成员 ID
     */
    private String memberId;

    /**
     * 团队角色
     */
    private TeamRole role;

    /**
     * 绑定的灵魂
     */
    private Soul soul;

    /**
     * 是否使用预设人格
     */
    private boolean usePreset;

    /**
     * 绑定时间
     */
    private Instant boundAt;

    /**
     * 最后更新时间
     */
    private Instant updatedAt;

    /**
     * 是否激活
     */
    private boolean active;

    /**
     * 默认构造方法
     */
    public TeamMemberBinding() {
        this.bindingId = java.util.UUID.randomUUID().toString();
        this.boundAt = Instant.now();
        this.updatedAt = Instant.now();
        this.active = true;
    }

    /**
     * 创建团队成员绑定
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @param role 团队角色
     * @return 团队成员绑定实例
     */
    public static TeamMemberBinding create(String teamId, String memberId, TeamRole role) {
        if (teamId == null || teamId.trim().isEmpty()) {
            throw new IllegalArgumentException("团队 ID 不能为空");
        }
        if (memberId == null || memberId.trim().isEmpty()) {
            throw new IllegalArgumentException("成员 ID 不能为空");
        }
        if (role == null) {
            throw new IllegalArgumentException("团队角色不能为空");
        }
        
        TeamMemberBinding binding = new TeamMemberBinding();
        binding.setTeamId(teamId);
        binding.setMemberId(memberId);
        binding.setRole(role);
        
        // 如果角色有默认预设，自动创建 Soul
        if (role != null && role.getDefaultPreset() != null) {
            binding.setSoul(Soul.fromPreset(role.getDefaultPreset()));
            binding.setUsePreset(true);
        }
        
        return binding;
    }

    /**
     * 创建团队成员绑定（使用自定义 Soul）
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @param role 团队角色
     * @param soul 自定义灵魂
     * @return 团队成员绑定实例
     */
    public static TeamMemberBinding createWithCustomSoul(String teamId, String memberId, TeamRole role, Soul soul) {
        TeamMemberBinding binding = new TeamMemberBinding();
        binding.setTeamId(teamId);
        binding.setMemberId(memberId);
        binding.setRole(role);
        binding.setSoul(soul);
        binding.setUsePreset(false);
        return binding;
    }

    /**
     * 从预设创建团队成员绑定
     * 
     * @param teamId 团队 ID
     * @param memberId 成员 ID
     * @param role 团队角色
     * @param preset 人格预设
     * @return 团队成员绑定实例
     */
    public static TeamMemberBinding createFromPreset(String teamId, String memberId, TeamRole role, SoulPreset preset) {
        TeamMemberBinding binding = new TeamMemberBinding();
        binding.setTeamId(teamId);
        binding.setMemberId(memberId);
        binding.setRole(role);
        binding.setSoul(Soul.fromPreset(preset));
        binding.setUsePreset(true);
        return binding;
    }

    /**
     * 更新绑定时间
     */
    public void touch() {
        this.updatedAt = Instant.now();
    }

    /**
     * 激活绑定
     */
    public void activate() {
        this.active = true;
        this.updatedAt = Instant.now();
    }

    /**
     * 停用绑定
     */
    public void deactivate() {
        this.active = false;
        this.updatedAt = Instant.now();
    }

    /**
     * 生成绑定描述
     * 
     * @return 绑定描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== 团队成员绑定 ===\n");
        sb.append("绑定 ID: ").append(bindingId).append("\n");
        sb.append("团队 ID: ").append(teamId).append("\n");
        sb.append("成员 ID: ").append(memberId).append("\n");
        sb.append("角色: ").append(role != null ? role.getDisplayName() : "未设置").append("\n");
        
        if (soul != null) {
            sb.append("绑定灵魂: ").append(soul.getEssence().getName().getPrimary()).append("\n");
            sb.append("使用预设: ").append(usePreset ? "是" : "否").append("\n");
        }
        
        sb.append("绑定时间: ").append(boundAt).append("\n");
        sb.append("最后更新: ").append(updatedAt).append("\n");
        sb.append("状态: ").append(active ? "激活" : "停用");
        
        return sb.toString();
    }

    /**
     * 生成用于系统提示的绑定描述
     * 
     * @return 系统提示格式的绑定描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== 团队角色信息 ===\n");
        sb.append("角色: ").append(role != null ? role.getDisplayName() : "未设置").append("\n");
        
        if (soul != null) {
            sb.append("\n").append(soul.toSystemPrompt());
        }
        
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        TeamMemberBinding that = (TeamMemberBinding) o;
        return Objects.equals(bindingId, that.bindingId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bindingId);
    }

    @Override
    public String toString() {
        return String.format("TeamMemberBinding{bindingId='%s', teamId='%s', memberId='%s', role=%s, active=%s}",
                bindingId, teamId, memberId, role, active);
    }

    // Getter methods
    public String getBindingId() {
        return bindingId;
    }

    public String getTeamId() {
        return teamId;
    }

    public TeamRole getRole() {
        return role;
    }

    public String getMemberId() {
        return memberId;
    }

    public Soul getSoul() {
        return soul;
    }

    public boolean isUsePreset() {
        return usePreset;
    }

    public Instant getBoundAt() {
        return boundAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * 设置团队 ID
     * 
     * @param teamId 团队 ID
     */
    public void setTeamId(String teamId) {
        if (teamId != null && !teamId.trim().isEmpty()) {
            this.teamId = teamId;
        }
    }

    /**
     * 设置成员 ID
     * 
     * @param memberId 成员 ID
     */
    public void setMemberId(String memberId) {
        if (memberId != null && !memberId.trim().isEmpty()) {
            this.memberId = memberId;
        }
    }

    /**
     * 设置团队角色
     * 
     * @param role 团队角色
     */
    public void setRole(TeamRole role) {
        this.role = role;
        touch();
    }

    /**
     * 设置绑定的灵魂
     * 
     * @param soul 灵魂实例
     */
    public void setSoul(Soul soul) {
        this.soul = soul;
        touch();
    }

    /**
     * 设置是否使用预设人格
     * 
     * @param usePreset 是否使用预设人格
     */
    public void setUsePreset(boolean usePreset) {
        this.usePreset = usePreset;
        touch();
    }

    /**
     * 设置绑定时间
     * 
     * @param boundAt 绑定时间
     */
    public void setBoundAt(Instant boundAt) {
        this.boundAt = boundAt != null ? boundAt : Instant.now();
    }

    /**
     * 设置最后更新时间
     * 
     * @param updatedAt 最后更新时间
     */
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt != null ? updatedAt : Instant.now();
    }

    /**
     * 设置是否激活
     * 
     * @param active 是否激活
     */
    public void setActive(boolean active) {
        this.active = active;
        touch();
    }
}
