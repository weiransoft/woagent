package com.weiransoft.woagent.business.cybernetics.skill;

import com.weiransoft.woagent.business.skill.Skill;
import com.weiransoft.woagent.business.skill.SkillParameter;
import com.weiransoft.woagent.business.skill.SkillStep;

import java.time.Duration;
import java.util.List;

/**
 * 质量评估技能定义
 *
 * 五维评估 + Karpathy原则验证，对产出物进行全面质量评估。
 *
 * 该技能是纯数据定义类，不包含 execute() 方法。
 * 实际执行逻辑由 EvaluatorService 实现。
 *
 * 评估维度及权重：
 * 1. 功能性(Functional) - 权重0.30：评估产出物是否满足功能需求
 * 2. 质量(Quality) - 权重0.25：评估代码质量、可维护性、可读性
 * 3. 安全性(Security) - 权重0.25：评估安全漏洞、风险点、合规性
 * 4. 性能(Performance) - 权重0.10：评估执行效率、资源消耗
 * 5. Karpathy合规(Karpathy) - 权重0.10：评估是否符合Karpathy四大核心原则
 *
 * 评估结论判定规则：
 * - APPROVED: 综合评分 >= 80
 * - NEEDS_IMPROVEMENT: 综合评分 >= 60 且 < 80
 * - REJECTED: 综合评分 < 60
 *
 * 特殊规则：
 * - 安全性评分 < 40 直接 REJECTED（一票否决）
 * - Karpathy合规评分 < 40 直接 NEEDS_IMPROVEMENT
 * - Karpathy违规必须标记为 CRITICAL
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class EvaluatorSkill extends Skill {

    /**
     * 技能ID常量
     */
    public static final String SKILL_ID = "skill-cybernetics-evaluator";

    /**
     * 构造函数
     *
     * 初始化质量评估技能的所有定义信息，包括：
     * - 基本信息（ID、名称、描述、类别、标签）
     * - 输入参数（artifact、criteria、approvedThreshold、improvementThreshold）
     * - 输出参数（overallScore、dimensionScores、verdict、violations、suggestions）
     * - 执行步骤（加载→功能性→质量→安全性→性能→Karpathy→综合评分→判定）
     * - 依赖技能（无外部依赖）
     * - 允许工具列表
     */
    public EvaluatorSkill() {
        super("质量评估", "五维评估技能：功能性(0.30)+质量(0.25)+安全性(0.25)+性能(0.10)+Karpathy合规(0.10)，输出综合评分和Verdict判定");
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
        addTag("evaluation");
        addTag("quality");
        addTag("security");
        addTag("karpathy");
        addTag("five_dimension");

        // 设置创建者
        setCreatedBy("system");

        // 初始化输入参数
        initializeInputParameters();

        // 初始化输出参数
        initializeOutputParameters();

        // 初始化执行步骤
        initializeSteps();

        // 评估技能无外部依赖（KarpathyValidator为内部组件）
        // 不添加任何依赖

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
     * 定义质量评估技能需要的所有输入参数：
     * - artifact: 待评估的产出物内容（必需）
     * - criteria: 评估标准描述（必需）
     * - approvedThreshold: 通过阈值（可选，默认80.0）
     * - improvementThreshold: 改进阈值（可选，默认60.0）
     */
    private void initializeInputParameters() {
        // 待评估产出物
        addInputParameter(SkillParameter.string(
                "artifact",
                "待评估的产出物内容文本，如代码文件、文档等",
                true
        ));

        // 评估标准
        addInputParameter(SkillParameter.string(
                "criteria",
                "评估标准描述，用于指导功能性评估中的需求覆盖度检查",
                true
        ));

        // 通过阈值
        addInputParameter(new SkillParameter(
                "approvedThreshold",
                "评估通过阈值（0-100），综合评分达到此值判定为APPROVED",
                "double",
                false,
                80.0
        ).withValidation(">=0 && <=100"));

        // 改进阈值
        addInputParameter(new SkillParameter(
                "improvementThreshold",
                "评估改进阈值（0-100），综合评分达到此值判定为NEEDS_IMPROVEMENT",
                "double",
                false,
                60.0
        ).withValidation(">=0 && <=100"));
    }

    /**
     * 初始化输出参数
     *
     * 定义质量评估技能的所有输出参数：
     * - overallScore: 综合评分（0-100）
     * - dimensionScores: 各维度评分映射
     * - verdict: 评估结论（APPROVED/NEEDS_IMPROVEMENT/REJECTED）
     * - violations: 违规项列表
     * - suggestions: 改进建议列表
     * - evaluatedAt: 评估时间
     * - executionTimeMs: 评估耗时
     */
    private void initializeOutputParameters() {
        // 综合评分
        addOutputParameter(new SkillParameter(
                "overallScore",
                "综合评分（0-100），由五维评估加权计算：functional×0.30 + quality×0.25 + security×0.25 + performance×0.10 + karpathy×0.10",
                "double",
                true
        ).asOutput());

        // 各维度评分
        addOutputParameter(SkillParameter.object(
                "dimensionScores",
                "各维度评分映射，包含functional/quality/security/performance/karpathy五个维度的分数",
                true
        ).asOutput());

        // 评估结论
        addOutputParameter(SkillParameter.string(
                "verdict",
                "评估结论：APPROVED（通过，>=80）/ NEEDS_IMPROVEMENT（需改进，60-80）/ REJECTED（拒绝，<60）",
                true
        ).asOutput());

        // 违规项列表
        addOutputParameter(SkillParameter.array(
                "violations",
                "评估发现的违规项列表，每项包含规则ID、标题、描述和严重级别。Karpathy违规标记为CRITICAL",
                true
        ).asOutput());

        // 改进建议
        addOutputParameter(SkillParameter.array(
                "suggestions",
                "基于评估结果生成的改进建议列表，每个建议对应一个评分不足的维度",
                true
        ).asOutput());

        // 评估时间
        addOutputParameter(SkillParameter.string(
                "evaluatedAt",
                "评估完成的时间戳（ISO 8601格式）",
                true
        ).asOutput());

        // 评估耗时
        addOutputParameter(SkillParameter.integer(
                "executionTimeMs",
                "评估执行耗时（毫秒）",
                true
        ).asOutput());
    }

    /**
     * 初始化执行步骤
     *
     * 定义质量评估技能的8个核心步骤：
     * 1. 加载产出物：解析输入的产出物和评估标准
     * 2. 功能性评估：检查产出物是否满足功能需求
     * 3. 质量评估：评估代码质量、可维护性、可读性
     * 4. 安全性评估：检查安全漏洞和风险点
     * 5. 性能评估：评估执行效率和资源消耗
     * 6. Karpathy验证：验证是否符合Karpathy四大核心原则
     * 7. 综合评分：加权计算各维度得分
     * 8. 判定结论：根据综合评分判定评估结论
     */
    private void initializeSteps() {
        // 步骤1：加载产出物
        SkillStep loadStep = SkillStep.condition(
                "加载产出物",
                "artifact != null && !artifact.trim().isEmpty()"
        );
        loadStep.setDescription("解析输入的产出物和评估标准，验证产出物非空且有效");
        loadStep.withOrder(1);
        loadStep.withTimeout(Duration.ofSeconds(5));
        addStep(loadStep);

        // 步骤2：功能性评估（权重0.30）
        SkillStep functionalStep = SkillStep.llmCall(
                "功能性评估",
                "评估产出物是否满足功能需求：需求覆盖度、功能完整性、边界条件处理、输入输出定义"
        );
        functionalStep.setDescription(
                "功能性评估（权重0.30）：检查产出物是否包含功能实现（非占位）、"
                        + "是否与评估标准相关、是否包含输入输出定义、是否包含边界条件处理"
        );
        functionalStep.withOrder(2);
        functionalStep.withTimeout(Duration.ofSeconds(30));
        addStep(functionalStep);

        // 步骤3：质量评估（权重0.25）
        SkillStep qualityStep = SkillStep.llmCall(
                "质量评估",
                "评估代码质量、可维护性和可读性：注释覆盖率、代码结构、命名规范、重复代码"
        );
        qualityStep.setDescription(
                "质量评估（权重0.25）：检查代码注释覆盖率、代码结构清晰度（方法/类长度）、"
                        + "命名规范性、重复代码检测"
        );
        qualityStep.withOrder(3);
        qualityStep.withTimeout(Duration.ofSeconds(30));
        addStep(qualityStep);

        // 步骤4：安全性评估（权重0.25）
        SkillStep securityStep = SkillStep.llmCall(
                "安全性评估",
                "评估安全漏洞和风险点：硬编码密钥、SQL注入、命令注入、敏感信息泄露"
        );
        securityStep.setDescription(
                "安全性评估（权重0.25）：检测硬编码密钥/密码、SQL注入风险、"
                        + "命令注入风险、敏感信息泄露风险。安全性评分<40直接REJECTED"
        );
        securityStep.withOrder(4);
        securityStep.withTimeout(Duration.ofSeconds(30));
        addStep(securityStep);

        // 步骤5：性能评估（权重0.10）
        SkillStep performanceStep = SkillStep.llmCall(
                "性能评估",
                "评估执行效率和资源消耗：嵌套循环、大对象创建、同步阻塞、资源泄漏"
        );
        performanceStep.setDescription(
                "性能评估（权重0.10）：检测嵌套循环深度、大对象创建、"
                        + "同步阻塞操作、资源未释放风险"
        );
        performanceStep.withOrder(5);
        performanceStep.withTimeout(Duration.ofSeconds(20));
        addStep(performanceStep);

        // 步骤6：Karpathy验证（权重0.10）
        SkillStep karpathyStep = SkillStep.toolCall(
                "Karpathy合规验证",
                "cybernetics:karpathy_validate"
        );
        karpathyStep.setDescription(
                "Karpathy合规验证（权重0.10）：验证产出物是否符合四大核心原则 - "
                        + "Think Before Coding、Simplicity First、Surgical Changes、Goal-Driven。"
                        + "违规项必须标记为CRITICAL级别。Karpathy评分<40直接NEEDS_IMPROVEMENT"
        );
        karpathyStep.withOrder(6);
        karpathyStep.withTimeout(Duration.ofSeconds(30));
        addStep(karpathyStep);

        // 步骤7：综合评分计算
        SkillStep scoreStep = SkillStep.toolCall(
                "综合评分计算",
                "cybernetics:calculate_overall_score"
        );
        scoreStep.setDescription(
                "综合评分 = functionalScore×0.30 + qualityScore×0.25 + securityScore×0.25 "
                        + "+ performanceScore×0.10 + karpathyScore×0.10"
        );
        scoreStep.withOrder(7);
        scoreStep.withTimeout(Duration.ofSeconds(5));
        addStep(scoreStep);

        // 步骤8：判定结论
        SkillStep verdictStep = SkillStep.condition(
                "判定评估结论",
                "overallScore >= approvedThreshold ? APPROVED : (overallScore >= improvementThreshold ? NEEDS_IMPROVEMENT : REJECTED)"
        );
        verdictStep.setDescription(
                "根据综合评分判定评估结论：APPROVED(>=80)、NEEDS_IMPROVEMENT(60-80)、REJECTED(<60)。"
                        + "特殊规则：安全性<40直接REJECTED，Karpathy<40直接NEEDS_IMPROVEMENT"
        );
        verdictStep.withOrder(8);
        addStep(verdictStep);
    }
}
