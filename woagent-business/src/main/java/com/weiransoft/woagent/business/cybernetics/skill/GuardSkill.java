package com.weiransoft.woagent.business.cybernetics.skill;

import com.weiransoft.woagent.business.skill.Skill;
import com.weiransoft.woagent.business.skill.SkillParameter;
import com.weiransoft.woagent.business.skill.SkillStep;

import java.time.Duration;
import java.util.List;

/**
 * 守护协调技能定义
 *
 * 基于 trae-multi-agent 的 GuardCoordinator 机制，
 * 定义三阶段守护技能：执行前预验证 → 实时监控 → 执行后审查。
 *
 * 该技能是纯数据定义类，不包含 execute() 方法。
 * 实际执行逻辑由 GuardService 实现。
 *
 * 三阶段守护：
 * 1. 执行前预验证（preValidate）：Karpathy原则验证 + 业务规则检查 + 补偿策略推荐
 * 2. 实时监控（detectAnomalies）：异常模式检测（重复超时/错误集中/内存泄漏）
 * 3. 执行后审查（postReview）：结果分析 + 经验教训提取
 *
 * 内置补偿策略库：
 * - timeout → 前馈策略（增加超时时间、简化任务、启用缓存）
 * - memory_error → 反馈策略（减少并发、清理内存、优化数据结构）
 * - syntax_error → 前馈策略（语法检查、格式化代码、使用lint工具）
 * - network_error → 混合策略（重试连接、使用备用节点、降级服务）
 * - unknown → 反馈策略（记录详细日志、切换保守策略、通知监控系统）
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class GuardSkill extends Skill {

    /**
     * 技能ID常量
     */
    public static final String SKILL_ID = "skill-cybernetics-guard";

    /**
     * 构造函数
     *
     * 初始化守护协调技能的所有定义信息，包括：
     * - 基本信息（ID、名称、描述、类别、标签）
     * - 输入参数（content、criteria、complexity、context）
     * - 输出参数（passed、riskLevel、violations、compensations、anomalyAlerts、lessonsLearned）
     * - 执行步骤（预验证→实时监控→执行后审查）
     * - 依赖技能（EvaluatorSkill）
     * - 允许工具列表
     */
    public GuardSkill() {
        super("守护协调", "三阶段守护技能：执行前预验证→实时监控→执行后审查，确保执行过程安全可控");
        initializeSkill();
    }

    /**
     * 初始化技能定义
     *
     * 按照技能定义规范，设置所有属性和参数
     */
    private void initializeSkill() {
        // 设置技能ID
        setSkillId(SKILL_ID);

        // 设置版本
        setVersion("1.0.0");

        // 设置类别
        setCategory("cybernetics");

        // 设置标签
        addTag("cybernetics");
        addTag("guard");
        addTag("validation");
        addTag("anomaly_detection");
        addTag("karpathy");

        // 设置创建者
        setCreatedBy("system");

        // 初始化输入参数
        initializeInputParameters();

        // 初始化输出参数
        initializeOutputParameters();

        // 初始化执行步骤
        initializeSteps();

        // 初始化依赖
        initializeDependencies();

        // 设置允许的工具
        setAllowedTools(List.of(
                "file.read",
                "shell.exec",
                "memory_manage"
        ));
    }

    /**
     * 初始化输入参数
     *
     * 定义守护协调技能需要的所有输入参数：
     * - content: 待验证的内容文本（必需）
     * - criteria: 评估标准/内容描述（可选）
     * - complexity: 任务复杂度1-10（可选）
     * - context: 额外上下文信息（可选）
     */
    private void initializeInputParameters() {
        // 待验证内容
        addInputParameter(SkillParameter.string(
                "content",
                "待验证的内容文本，将进行Karpathy原则验证和业务规则检查",
                true
        ));

        // 评估标准
        addInputParameter(SkillParameter.string(
                "criteria",
                "评估标准或内容描述，用于辅助判断内容是否合规",
                false
        ));

        // 任务复杂度
        addInputParameter(SkillParameter.integer(
                "complexity",
                "任务复杂度（1-10），影响补偿策略的选择和风险等级判定",
                false
        ));

        // 额外上下文
        addInputParameter(SkillParameter.object(
                "context",
                "额外上下文信息，如 hasDependencies、isCritical、timeoutCount、errorRate、memoryTrend 等",
                false
        ));
    }

    /**
     * 初始化输出参数
     *
     * 定义守护协调技能的所有输出参数：
     * - passed: 验证是否通过
     * - riskLevel: 风险等级（LOW/MEDIUM/HIGH/CRITICAL）
     * - violations: 违规项列表
     * - compensations: 推荐的补偿策略列表
     * - anomalyAlerts: 异常告警列表
     * - lessonsLearned: 经验教训列表
     * - improvementSuggestions: 改进建议列表
     */
    private void initializeOutputParameters() {
        // 验证是否通过
        addOutputParameter(SkillParameter.bool(
                "passed",
                "验证是否通过，无违规项或仅存在LOW级别违规时为true",
                true
        ).asOutput());

        // 风险等级
        addOutputParameter(SkillParameter.string(
                "riskLevel",
                "综合风险等级：LOW/MEDIUM/HIGH/CRITICAL，由违规项的最高严重级别决定",
                true
        ).asOutput());

        // 违规项列表
        addOutputParameter(SkillParameter.array(
                "violations",
                "验证发现的违规项列表，每项包含规则ID、标题、描述和严重级别",
                true
        ).asOutput());

        // 补偿策略
        addOutputParameter(SkillParameter.array(
                "compensations",
                "根据违规项推荐的补偿策略列表，包含策略ID、类型和具体操作",
                false
        ).asOutput());

        // 异常告警
        addOutputParameter(SkillParameter.array(
                "anomalyAlerts",
                "实时监控检测到的异常告警列表，包含告警ID、模式类型、描述和严重程度",
                false
        ).asOutput());

        // 经验教训
        addOutputParameter(SkillParameter.array(
                "lessonsLearned",
                "执行后审查提取的经验教训列表",
                false
        ).asOutput());

        // 改进建议
        addOutputParameter(SkillParameter.array(
                "improvementSuggestions",
                "执行后审查生成的改进建议列表",
                false
        ).asOutput());
    }

    /**
     * 初始化执行步骤
     *
     * 定义守护协调技能的3个核心步骤：
     * 1. 执行前预验证：Karpathy原则验证 + 业务规则检查 + 补偿策略推荐
     * 2. 实时监控：异常模式检测（重复超时/错误集中/内存泄漏）
     * 3. 执行后审查：结果分析 + 经验教训提取 + 改进建议生成
     */
    private void initializeSteps() {
        // 步骤1：执行前预验证
        SkillStep preValidateStep = SkillStep.toolCall(
                "执行前预验证",
                "cybernetics:guard_pre_validate"
        );
        preValidateStep.setDescription(
                "三步验证流程：(1) Karpathy原则验证 - 检查内容是否符合四大核心原则；"
                        + "(2) 业务规则检查 - 检查内容的基本合法性（非空、长度限制、占位符检测）；"
                        + "(3) 补偿策略推荐 - 根据验证结果推荐对应的补偿策略"
        );
        preValidateStep.withOrder(1);
        preValidateStep.withTimeout(Duration.ofSeconds(30));
        preValidateStep.withRetry(1, Duration.ofSeconds(5));
        addStep(preValidateStep);

        // 步骤2：实时监控 - 异常模式检测
        SkillStep detectAnomaliesStep = SkillStep.toolCall(
                "实时监控-异常模式检测",
                "cybernetics:guard_detect_anomalies"
        );
        detectAnomaliesStep.setDescription(
                "根据异常检测上下文中的指标数据，匹配内置异常模式库："
                        + "repeated_timeout(超时次数>=3)、error_concentration(错误率>30%)、memory_leak(内存趋势>10%)"
        );
        detectAnomaliesStep.withOrder(2);
        detectAnomaliesStep.withTimeout(Duration.ofSeconds(15));
        detectAnomaliesStep.withErrorHandling(SkillStep.ErrorHandling.CONTINUE);
        addStep(detectAnomaliesStep);

        // 步骤3：执行后审查
        SkillStep postReviewStep = SkillStep.toolCall(
                "执行后审查",
                "cybernetics:guard_post_review"
        );
        postReviewStep.setDescription(
                "分析执行结果，提取经验教训：(1) 结果分析 - 判定成功/部分成功/失败；"
                        + "(2) 错误分析 - 识别错误类型和根因；"
                        + "(3) 经验教训提取 - 总结执行中的经验；"
                        + "(4) 改进建议生成 - 基于分析结果生成改进建议"
        );
        postReviewStep.withOrder(3);
        postReviewStep.withTimeout(Duration.ofSeconds(30));
        addStep(postReviewStep);
    }

    /**
     * 初始化依赖技能
     *
     * 守护协调技能依赖以下技能：
     * - EvaluatorSkill: 用于Karpathy原则验证中的评估逻辑
     */
    private void initializeDependencies() {
        addDependency(EvaluatorSkill.SKILL_ID);
    }
}
