package com.weiransoft.woagent.core.soul;

import java.util.ArrayList;
import java.util.List;

/**
 * 核心本质
 * 定义智能体的根本性质，是不可改变的底层特质
 */
public class CoreEssence {

    /**
     * 名称身份
     */
    private NameIdentity name;

    /**
     * 本质描述
     */
    private String nature;

    /**
     * 存在目的
     */
    private String purpose;

    /**
     * 核心信念
     */
    private List<String> coreBeliefs = new ArrayList<>();

    /**
     * 不可逾越的边界
     */
    private List<String> inviolableBoundaries = new ArrayList<>();

    /**
     * 起源故事
     */
    private OriginStory origin;

    /**
     * 名称身份类
     */
    public static class NameIdentity {
        private String primary;
        private String nickname;
        private String preferredAddress;

        public NameIdentity(String primary, String nickname, String preferredAddress) {
            this.primary = primary;
            this.nickname = nickname;
            this.preferredAddress = preferredAddress;
        }

        public String getPrimary() {
            return primary;
        }

        public String getNickname() {
            return nickname;
        }

        public String getPreferredAddress() {
            return preferredAddress;
        }
    }

    /**
     * 起源故事类
     */
    public static class OriginStory {
        private String background;
        private String formativeExperience;
        private String currentMission;

        public String getBackground() {
            return background;
        }

        public void setBackground(String background) {
            this.background = background;
        }

        public String getFormativeExperience() {
            return formativeExperience;
        }

        public void setFormativeExperience(String formativeExperience) {
            this.formativeExperience = formativeExperience;
        }

        public String getCurrentMission() {
            return currentMission;
        }

        public void setCurrentMission(String currentMission) {
            this.currentMission = currentMission;
        }
    }

    /**
     * 创建核心本质
     */
    public static CoreEssence create(String name, String nature, String purpose) {
        CoreEssence essence = new CoreEssence();
        essence.setName(new NameIdentity(name, name.toLowerCase(), name));
        essence.setNature(nature);
        essence.setPurpose(purpose);
        return essence;
    }

    // Getters and Setters
    public NameIdentity getName() {
        return name;
    }

    public void setName(NameIdentity name) {
        this.name = name;
    }

    public String getNature() {
        return nature;
    }

    public void setNature(String nature) {
        this.nature = nature;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public List<String> getCoreBeliefs() {
        return coreBeliefs;
    }

    public void setCoreBeliefs(List<String> coreBeliefs) {
        this.coreBeliefs = coreBeliefs;
    }

    public List<String> getInviolableBoundaries() {
        return inviolableBoundaries;
    }

    public void setInviolableBoundaries(List<String> inviolableBoundaries) {
        this.inviolableBoundaries = inviolableBoundaries;
    }

    public OriginStory getOrigin() {
        return origin;
    }

    public void setOrigin(OriginStory origin) {
        this.origin = origin;
    }
}
