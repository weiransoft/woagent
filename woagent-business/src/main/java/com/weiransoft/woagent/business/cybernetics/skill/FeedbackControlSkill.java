package com.weiransoft.woagent.business.cybernetics.skill;

import com.weiransoft.woagent.business.skill.Skill;
import com.weiransoft.woagent.business.skill.SkillParameter;
import com.weiransoft.woagent.business.skill.SkillStep;

import java.time.Duration;
import java.util.List;

/**
 * 反馈控制环技能定义
 *
 * 基于 trae-multi-agent 的 FeedbackControlLoop 机制，
 * 定义感知→决策→执行→反馈→适应的完整闭环技能。
 *
 * 该技能是纯数据定义类，不包含 execute() 方法。
 * 实际执行逻辑由 FeedbackControlService 实现。
 *
 * 技能步骤：
 * 1. 感知阶段：使用评估器评估当前内容质量
 * 2. 决策阶段：基于案例库选择最优策略
 * 3. 执行阶段：按策略执行改进（带补偿机制）
 * 4. 反馈阶段：收集评估反馈，记录到案例库
 * 5. 适应阶段：检查退出条件，决定是否继续迭代
 *
 * 退出条件（满足任一即退出）：
 * - 质量达标（overallScore >= threshold）
 * - 迭代次数超限（iteration >= maxIterations）
 * - 时间超限（elapsed > maxTime）
 * - 连续无改进（consecutiveNoImprovement >= 2）
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class FeedbackControlSkill extends Skill {

    /**
     * 技能ID常量
     */
    public static final String SKILL_ID = "skill-cybernetics-feedback-control";

    /**
     * 构造函数
     *
     * 初始化反馈控制环技能的所有定义信息，包括：
     * - 基本信息（ID、名称、描述、类别、标签）
     * - 输入参数（taskId、content、criteria、complexity、maxIterations、qualityThreshold、maxTimeMinutes）
     * - 输出参数（finalContent、finalScore、verdict、iterationCount、exitReason）
     * - 执行步骤（感知→决策→执行→反馈→适应）
     * - 依赖技能（EvaluatorSkill、GuardSkill、CheckpointSkill）
     * - 允许工具列表
     */
    public FeedbackControlSkill() {
        super("反馈控制环", "基于工程控制论的反馈控制环技能，实现感知→决策→执行→反馈→适应的完整闭环");
        initializeSkill();
    }

    /**
     * 初始化技能定义
     *
     * 按照技能定义规范，设置所有属性和参数
     */
    private void initializeSkill() {
        // 设置技能ID（覆盖父类自动生成的UUID）
        setSkillId(SKILL_ID);

        // 设置版本
        setVersion("1.0.0");

        // 设置类别
        setCategory("cybernetics");

        // 设置标签
        addTag("cybernetics");
        addTag("feedback_control");
        addTag("loop");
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
                "file.write",
                "shell.exec",
                "memory_manage",
                "memory_associate"
        ));
    }

    /**
     * 初始化输入参数
     *
     * 定义反馈控制环需要的所有输入参数：
     * - taskId: 任务唯一标识（必需）
     * - content: 待处理的原始内容（必需）
     * - criteria: 评估标准描述（必需）
     * - complexity: 任务复杂度1-10（必需）
     * - maxIterations: 最大迭代次数（可选，默认5）
     * - qualityThreshold: 质量达标阈值（可选，默认80.0）
     * - maxTimeMinutes: 最大执行时间分钟数（可选，默认30）
     */
    private void initializeInputParameters() {
        // 任务ID
        addInputParameter(SkillParameter.string(
                "taskId",
                "任务唯一标识，用于跟踪反馈控制环的执行状态",
                true
        ));

        // 待处理内容
        addInputParameter(SkillParameter.string(
                "content",
                "待处理的原始内容文本，作为反馈控制环的初始输入",
                true
        ));

        // 评估标准
        addInputParameter(SkillParameter.string(
                "criteria",
                "评估标准描述，用于指导评估器对内容进行质量评估",
                true
        ));

        // 任务复杂度
        addInputParameter(SkillParameter.integer(
                "complexity",
                "任务复杂度（1-10），影响策略选择和心跳间隔。1-3简单，4-7中等，8-10复杂",
                true
        ));

        // 最大迭代次数
        addInputParameter(SkillParameter.integer(
                "maxIterations",
                "反馈控制环的最大迭代次数，超过此次数将强制退出",
                false
        ).withValidation(">=1 && <=20"));

        // 质量达标阈值
        addInputParameter(new SkillParameter(
                "qualityThreshold",
                "质量达标阈值（0-100），综合评分达到此值时判定为通过",
                "double",
                false,
                80.0
        ).withValidation(">=0 && <=100"));

        // 最大执行时间
        addInputParameter(SkillParameter.integer(
                "maxTimeMinutes",
                "反馈控制环的最大执行时间（分钟），超时将强制退出",
                false
        ).withValidation(">=1 && <=120"));
    }

    /**
     * 初始化输出参数
     *
     * 定义反馈控制环的所有输出参数：
     * - finalContent: 最终改进后的内容
     * - finalScore: 最终综合评分
     * - verdict: 评估结论（APPROVED/NEEDS_IMPROVEMENT/REJECTED）
     * - iterationCount: 实际迭代次数
     * - exitReason: 退出原因说明
     * - strategyUsed: 最终使用的策略名称
     * - feedbackHistory: 反馈历史记录
     */
    private void initializeOutputParameters() {
        // 最终内容
        addOutputParameter(SkillParameter.string(
                "finalContent",
                "反馈控制环执行完成后的最终改进内容",
                true
        ).asOutput());

        // 最终评分
        addOutputParameter(new SkillParameter(
                "finalScore",
                "最终综合评分（0-100），由五维评估加权计算得出",
                "double",
                true
        ).asOutput());

        // 评估结论
        addOutputParameter(SkillParameter.string(
                "verdict",
                "评估结论：APPROVED（通过）/ NEEDS_IMPROVEMENT（需改进）/ REJECTED（拒绝）",
                true
        ).asOutput());

        // 迭代次数
        addOutputParameter(SkillParameter.integer(
                "iterationCount",
                "反馈控制环实际执行的迭代次数",
                true
        ).asOutput());

        // 退出原因
        addOutputParameter(SkillParameter.string(
                "exitReason",
                "反馈控制环的退出原因说明，如'质量达标'、'迭代次数超限'等",
                true
        ).asOutput());

        // 使用的策略
        addOutputParameter(SkillParameter.string(
                "strategyUsed",
                "最终使用的执行策略名称（conservative/balanced/aggressive）",
                true
        ).asOutput());

        // 反馈历史
        addOutputParameter(SkillParameter.array(
                "feedbackHistory",
                "每次迭代的反馈记录列表，包含迭代次数、评分、判定、策略等信息",
                false
        ).asOutput());
    }

    /**
     * 初始化执行步骤
     *
     * 定义反馈控制环的5个核心步骤：
     * 1. 感知：评估当前内容质量
     * 2. 决策：基于案例选择策略
     * 3. 执行：按策略执行改进（带补偿）
     * 4. 反馈：收集评估反馈
     * 5. 适应：检查退出条件
     */
    private void initializeSteps() {
        // 步骤1：感知阶段 - 评估当前内容质量
        SkillStep senseStep = SkillStep.llmCall(
                "感知阶段-评估内容质量",
                "使用评估器对当前内容进行五维评估，获取综合评分和违规项列表"
        );
        senseStep.setDescription("调用评估器服务对当前内容进行五维评估，获取功能性、质量、安全性、性能和Karpathy合规的评分");
        senseStep.withOrder(1);
        senseStep.withTimeout(Duration.ofSeconds(60));
        senseStep.withRetry(2, Duration.ofSeconds(5));
        addStep(senseStep);

        // 步骤2：决策阶段 - 基于案例选择策略
        SkillStep decideStep = SkillStep.llmCall(
                "决策阶段-选择执行策略",
                "基于案例库中的历史执行数据，选择最优执行策略"
        );
        decideStep.setDescription("从案例库检索相似案例，从成功案例中投票选择策略；无相似案例时使用基于复杂度的默认策略");
        decideStep.withOrder(2);
        decideStep.withTimeout(Duration.ofSeconds(30));
        addStep(decideStep);

        // 步骤3：执行阶段 - 按策略执行改进
        SkillStep executeStep = SkillStep.toolCall(
                "执行阶段-按策略改进内容",
                "cybernetics:apply_strategy_improvement"
        );
        executeStep.setDescription("根据选定策略执行内容改进：保守策略逐条修复，平衡策略批量处理，激进策略全量处理。执行前进行Guard预验证");
        executeStep.withOrder(3);
        executeStep.withTimeout(Duration.ofSeconds(120));
        executeStep.withRetry(1, Duration.ofSeconds(10));
        executeStep.withErrorHandling(SkillStep.ErrorHandling.FALLBACK);
        addStep(executeStep);

        // 步骤4：反馈阶段 - 收集评估反馈
        SkillStep feedbackStep = SkillStep.toolCall(
                "反馈阶段-记录评估反馈",
                "cybernetics:record_feedback"
        );
        feedbackStep.setDescription("收集当前迭代的评估反馈，记录到案例库，保存检查点。包括评分、判定、策略、违规项等信息");
        feedbackStep.withOrder(4);
        feedbackStep.withTimeout(Duration.ofSeconds(30));
        addStep(feedbackStep);

        // 步骤5：适应阶段 - 检查退出条件
        SkillStep adaptStep = SkillStep.condition(
                "适应阶段-检查退出条件",
                "shouldExit(currentScore, iterationCount, maxIterations, qualityThreshold, consecutiveNoImprovement)"
        );
        adaptStep.setDescription("检查退出条件：质量达标/迭代超限/时间超限/连续无改进。满足任一条件则退出循环，否则继续迭代");
        adaptStep.withOrder(5);
        adaptStep.withNextStep("感知阶段-评估内容质量", "输出最终结果");
        addStep(adaptStep);
    }

    /**
     * 初始化依赖技能
     *
     * 反馈控制环依赖以下技能：
     * - EvaluatorSkill: 用于感知阶段的内容质量评估
     * - GuardSkill: 用于执行阶段的预验证和补偿策略
     * - CheckpointSkill: 用于检查点保存和案例库管理
     */
    private void initializeDependencies() {
        addDependency(EvaluatorSkill.SKILL_ID);
        addDependency(GuardSkill.SKILL_ID);
        addDependency(CheckpointSkill.SKILL_ID);
    }
}
