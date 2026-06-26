package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.skill.SkillManager;
import com.weiransoft.woagent.business.skill.SkillManager.InstalledSkill;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 技能服务桥接
 * 精确映射到 SkillManager 公开方法
 *
 * 审计验证: SkillManager.java (woagent-business)
 * @since 1.0.0
 */
public class SkillBridge {

    private final SkillManager skillManager;

    public SkillBridge(SkillManager skillManager) {
        this.skillManager = skillManager;
    }

    /**
     * 默认构造函数（用于非 Spring 环境）
     */
    public SkillBridge() {
        this.skillManager = null;
    }

    /**
     * CLI: 获取技能内容
     * 映射: SkillManager.getSkillContent(String skillName)
     *
     * @param skillName 技能名称
     * @return 技能内容 Mono
     */
    public Mono<String> getSkillContent(String skillName) {
        if (skillManager == null) {
            return Mono.just("技能功能暂时不可用：SkillManager 未配置");
        }
        return skillManager.getSkillContent(skillName);
    }

    /**
     * CLI: 列出已安装技能
     * 映射: SkillManager.getInstalledSkills()
     *
     * @return 已安装技能列表 Mono
     */
    public Mono<List<InstalledSkill>> listInstalledSkills() {
        if (skillManager == null) {
            return Mono.just(List.of());
        }
        return skillManager.getInstalledSkills();
    }

    /**
     * CLI: 搜索技能
     * 通过关键词过滤已安装技能
     *
     * @param keyword 搜索关键词
     * @return 匹配的技能列表 Mono
     */
    public Mono<List<InstalledSkill>> searchSkills(String keyword) {
        if (skillManager == null) {
            return Mono.just(List.of());
        }
        return skillManager.getInstalledSkills()
            .map(skills -> skills.stream()
                .filter(s -> s.getName() != null && s.getName().contains(keyword))
                .toList());
    }

    /**
     * CLI: 获取技能详情
     *
     * @param skillName 技能名称
     * @return 技能 Mono
     */
    public Mono<InstalledSkill> getSkill(String skillName) {
        if (skillManager == null) {
            return Mono.empty();
        }
        return skillManager.getInstalledSkills()
            .map(skills -> skills.stream()
                .filter(s -> s.getName() != null && s.getName().equals(skillName))
                .findFirst()
                .orElse(null));
    }

    /**
     * 获取 SkillManager 实例
     *
     * @return SkillManager 实例
     */
    public SkillManager getSkillManager() {
        return skillManager;
    }
}