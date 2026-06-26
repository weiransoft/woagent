package com.weiransoft.woagent.core.prompt;

import java.util.List;
import java.util.Set;

/**
 * Agent 能力定义接口
 *
 * 定义智能体的核心能力，用于：
 * 1. 角色能力注册和查询
 * 2. 任务分配时的能力匹配
 * 3. 分层 Prompt 模板的动态选择
 *
 * @author Architect
 * @since 2026-03-29
 */
public interface AgentCapability {

    /**
     * 获取能力标识符
     * @return 能力唯一标识
     */
    String getCapabilityId();

    /**
     * 获取能力名称
     * @return 能力显示名称
     */
    String getName();

    /**
     * 获取能力描述
     * @return 能力详细描述
     */
    String getDescription();

    /**
     * 获取关联的任务类型列表
     * 此能力适合执行的任务类型
     * @return 任务类型集合
     */
    Set<TaskType> getApplicableTaskTypes();

    /**
     * 获取核心技能列表
     * @return 技能描述列表
     */
    List<String> getCoreSkills();

    /**
     * 获取能力优先级
     * 用于多能力时的选择
     * @return 优先级（数值越大优先级越高）
     */
    default int getPriority() {
        return 0;
    }

    /**
     * 检查是否适合指定任务
     * @param taskType 任务类型
     * @return 是否适合
     */
    default boolean isApplicableTo(TaskType taskType) {
        return getApplicableTaskTypes().contains(taskType);
    }
}