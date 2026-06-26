package com.weiransoft.woagent.core.skill;

/**
 * 技能接口
 * 定义技能的基本方法
 */
public interface Skill {

    /**
     * 获取技能 ID
     * @return 技能 ID
     */
    String getSkillId();

    /**
     * 获取技能名称
     * @return 技能名称
     */
    String getName();

    /**
     * 获取技能描述
     * @return 技能描述
     */
    String getDescription();

    /**
     * 执行技能
     * @param context 技能执行上下文
     * @return 技能执行结果
     */
    SkillExecutionResult execute(SkillExecutionContext context);
}
