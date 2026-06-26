package com.weiransoft.woagent.business.cybernetics.skill;

import com.weiransoft.woagent.business.skill.Skill;
import com.weiransoft.woagent.business.skill.SkillParameter;
import com.weiransoft.woagent.business.skill.SkillStep;

import java.time.Duration;
import java.util.List;

/**
 * 检查点管理技能定义
 *
 * 基于 trae-multi-agent 的 CheckpointService 机制，
 * 定义检查点保存、恢复、交接文档创建和性能画像案例记录技能。
 *
 * 该技能是纯数据定义类，不包含 execute() 方法。
 * 实际执行逻辑由 CheckpointService 实现。
 *
 * 核心功能：
 * 1. 检查点保存（saveCheckpoint）：保存任务执行状态的快照
 * 2. 检查点恢复（restoreCheckpoint）：从检查点恢复执行状态
 * 3. 交接文档创建（createHandoffDocument）：创建Agent间交接文档
 * 4. 步骤级心跳上报（reportStepHeartbeat）：自适应间隔的心跳监控
 * 5. 执行案例记录（recordExecutionCase）：记录到性能画像案例库
 * 6. 相似案例检索（retrieveSimilarCases）：从案例库检索历史案例
 *
 * 设计原则：
 * - 委托模式：核心操作委托给 CheckpointManager/HandoffManager
 * - 扩展不修改：在委托基础上增加 cybernetics 特有逻辑
 * - 自适应心跳：根据任务复杂度动态调整心跳间隔
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class CheckpointSkill extends Skill {

    /**
     * 技能ID常量
     */
    public static final String SKILL_ID = "skill-cybernetics-checkpoint";

    /**
     * 构造函数
     *
     * 初始化检查点管理技能的所有定义信息，包括：
     * - 基本信息（ID、名称、描述、类别、标签）
     * - 输入参数（taskId、stepId、contextSnapshot、variables、complexity等）
     * - 输出参数（checkpointId、handoffDocument、heartbeatReported、similarCases等）
     * - 执行步骤（保存检查点→心跳上报→案例记录→交接文档→案例检索）
     * - 依赖技能（无外部依赖）
     * - 允许工具列表
     */
    public CheckpointSkill() {
        super("检查点管理", "检查点保存/恢复、交接文档创建、步骤级心跳上报、性能画像案例记录与检索");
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
        addTag("checkpoint");
        addTag("handoff");
        addTag("heartbeat");
        addTag("case_library");

        // 设置创建者
        setCreatedBy("system");

        // 初始化输入参数
        initializeInputParameters();

        // 初始化输出参数
        initializeOutputParameters();

        // 初始化执行步骤
        initializeSteps();

        // 检查点管理技能无外部依赖
        // CheckpointManager和HandoffManager为内部组件

        // 设置允许的工具
        setAllowedTools(List.of(
                "file.read",
                "file.write",
                "memory_manage",
                "memory_associate"
        ));
    }

    /**
     * 初始化输入参数
     *
     * 定义检查点管理技能需要的所有输入参数：
     * - taskId: 任务唯一标识（必需）
     * - stepId: 当前步骤标识（必需）
     * - contextSnapshot: 上下文快照（可选）
     * - variables: 变量状态（可选）
     * - complexity: 任务复杂度1-10（可选，用于心跳间隔计算）
     * - fromAgent: 交出Agent标识（可选，用于交接文档）
     * - toAgent: 接收Agent标识（可选，用于交接文档）
     * - completedWork: 已完成工作列表（可选，用于交接文档）
     * - nextSteps: 下一步操作列表（可选，用于交接文档）
     * - pendingIssues: 待处理问题列表（可选，用于交接文档）
     * - executionCase: 执行案例数据（可选，用于案例记录）
     * - taskType: 任务类型（可选，用于案例检索）
     * - caseLimit: 案例检索数量限制（可选）
     */
    private void initializeInputParameters() {
        // 任务ID
        addInputParameter(SkillParameter.string(
                "taskId",
                "任务唯一标识，用于关联检查点和交接文档",
                true
        ));

        // 步骤ID
        addInputParameter(SkillParameter.string(
                "stepId",
                "当前步骤标识，用于步骤级心跳上报和检查点定位",
                true
        ));

        // 上下文快照
        addInputParameter(SkillParameter.object(
                "contextSnapshot",
                "上下文快照，包含当前执行状态的关键信息（如迭代次数、评分、判定结果等）",
                false
        ));

        // 变量状态
        addInputParameter(SkillParameter.object(
                "variables",
                "变量状态映射，包含需要持久化的执行变量（如consecutiveNoImprovement、previousScore等）",
                false
        ));

        // 任务复杂度
        addInputParameter(SkillParameter.integer(
                "complexity",
                "任务复杂度（1-10），用于自适应心跳间隔计算。≤3:60s, 4-7:120s, >7:300s",
                false
        ));

        // 交出Agent
        addInputParameter(SkillParameter.string(
                "fromAgent",
                "交出任务的Agent标识，用于创建交接文档",
                false
        ));

        // 接收Agent
        addInputParameter(SkillParameter.string(
                "toAgent",
                "接收任务的Agent标识，用于创建交接文档",
                false
        ));

        // 已完成工作
        addInputParameter(SkillParameter.array(
                "completedWork",
                "已完成工作列表，用于交接文档中描述当前进度",
                false
        ));

        // 下一步操作
        addInputParameter(SkillParameter.array(
                "nextSteps",
                "下一步操作列表，用于交接文档中指导后续执行",
                false
        ));

        // 待处理问题
        addInputParameter(SkillParameter.array(
                "pendingIssues",
                "待处理问题列表，用于交接文档中传递未解决的问题",
                false
        ));

        // 任务类型（用于案例检索）
        addInputParameter(SkillParameter.string(
                "taskType",
                "任务类型标识（如code_generation、code_review、refactoring、testing），用于案例检索",
                false
        ));

        // 案例检索数量限制
        addInputParameter(SkillParameter.integer(
                "caseLimit",
                "案例检索返回数量限制，默认10",
                false
        ).withValidation(">=1 && <=50"));
    }

    /**
     * 初始化输出参数
     *
     * 定义检查点管理技能的所有输出参数：
     * - checkpointId: 创建的检查点ID
     * - handoffDocument: 创建的交接文档
     * - heartbeatReported: 心跳是否成功上报
     * - heartbeatIntervalSeconds: 当前心跳间隔秒数
     * - caseRecorded: 案例是否成功记录
     * - similarCases: 检索到的相似案例列表
     * - caseLibraryStatistics: 案例库统计信息
     */
    private void initializeOutputParameters() {
        // 检查点ID
        addOutputParameter(SkillParameter.string(
                "checkpointId",
                "创建的检查点唯一标识，可用于后续恢复",
                true
        ).asOutput());

        // 交接文档
        addOutputParameter(SkillParameter.object(
                "handoffDocument",
                "创建的交接文档，包含已完成工作、当前状态、下一步操作、待处理问题和cybernetics元数据",
                false
        ).asOutput());

        // 心跳上报结果
        addOutputParameter(SkillParameter.bool(
                "heartbeatReported",
                "心跳是否成功上报，间隔未到时返回false",
                true
        ).asOutput());

        // 心跳间隔
        addOutputParameter(SkillParameter.integer(
                "heartbeatIntervalSeconds",
                "当前自适应心跳间隔秒数，根据任务复杂度动态调整",
                true
        ).asOutput());

        // 案例记录结果
        addOutputParameter(SkillParameter.bool(
                "caseRecorded",
                "执行案例是否成功记录到性能画像案例库",
                false
        ).asOutput());

        // 相似案例
        addOutputParameter(SkillParameter.array(
                "similarCases",
                "从案例库检索到的相似案例列表，每项包含案例ID、任务类型、复杂度、策略、成功标志等",
                false
        ).asOutput());

        // 案例库统计
        addOutputParameter(SkillParameter.object(
                "caseLibraryStatistics",
                "案例库统计信息，包含总案例数、索引类型、成功率等",
                false
        ).asOutput());
    }

    /**
     * 初始化执行步骤
     *
     * 定义检查点管理技能的5个核心步骤：
     * 1. 保存检查点：保存当前执行状态的快照
     * 2. 心跳上报：根据复杂度自适应上报步骤心跳
     * 3. 案例记录：将执行案例记录到性能画像案例库
     * 4. 交接文档创建：创建Agent间交接文档（条件执行）
     * 5. 案例检索：从案例库检索相似历史案例（条件执行）
     */
    private void initializeSteps() {
        // 步骤1：保存检查点
        SkillStep saveCheckpointStep = SkillStep.toolCall(
                "保存检查点",
                "cybernetics:checkpoint_save"
        );
        saveCheckpointStep.setDescription(
                "保存当前执行状态的检查点，委托CheckpointManager创建检查点实体，"
                        + "包含上下文快照和变量状态。检查点可用于故障恢复"
        );
        saveCheckpointStep.withOrder(1);
        saveCheckpointStep.withTimeout(Duration.ofSeconds(15));
        saveCheckpointStep.withRetry(2, Duration.ofSeconds(3));
        saveCheckpointStep.withErrorHandling(SkillStep.ErrorHandling.CONTINUE);
        addStep(saveCheckpointStep);

        // 步骤2：心跳上报
        SkillStep heartbeatStep = SkillStep.toolCall(
                "步骤级心跳上报",
                "cybernetics:checkpoint_heartbeat"
        );
        heartbeatStep.setDescription(
                "根据任务复杂度自适应上报步骤心跳：复杂度≤3间隔60秒，4-7间隔120秒，>7间隔300秒。"
                        + "心跳用于监控步骤执行状态，检测超时或卡死"
        );
        heartbeatStep.withOrder(2);
        heartbeatStep.withTimeout(Duration.ofSeconds(5));
        heartbeatStep.withErrorHandling(SkillStep.ErrorHandling.CONTINUE);
        addStep(heartbeatStep);

        // 步骤3：案例记录
        SkillStep recordCaseStep = SkillStep.toolCall(
                "记录执行案例",
                "cybernetics:checkpoint_record_case"
        );
        recordCaseStep.setDescription(
                "将执行案例记录到性能画像案例库，用于后续的策略学习和案例检索。"
                        + "案例包含任务类型、复杂度、使用策略、是否成功、执行时长等信息。"
                        + "案例库大小受配置限制，超出时移除最旧案例"
        );
        recordCaseStep.withOrder(3);
        recordCaseStep.withTimeout(Duration.ofSeconds(10));
        addStep(recordCaseStep);

        // 步骤4：交接文档创建（条件执行）
        SkillStep handoffStep = SkillStep.toolCall(
                "创建交接文档",
                "cybernetics:checkpoint_create_handoff"
        );
        handoffStep.setDescription(
                "创建Agent间交接文档，委托HandoffManager创建。"
                        + "扩展字段：添加cybernetics上下文信息（策略名称、评估结果等）。"
                        + "仅在需要Agent切换时执行"
        );
        handoffStep.withOrder(4);
        handoffStep.withCondition("fromAgent != null && toAgent != null");
        handoffStep.withTimeout(Duration.ofSeconds(15));
        handoffStep.withErrorHandling(SkillStep.ErrorHandling.CONTINUE);
        addStep(handoffStep);

        // 步骤5：案例检索（条件执行）
        SkillStep retrieveCaseStep = SkillStep.toolCall(
                "检索相似案例",
                "cybernetics:checkpoint_retrieve_cases"
        );
        retrieveCaseStep.setDescription(
                "从案例库检索相似历史案例，相似条件：任务类型相同且复杂度差异不超过2。"
                        + "结果按时间倒序排列。冷启动时返回空列表，由上层使用种子数据或默认策略"
        );
        retrieveCaseStep.withOrder(5);
        retrieveCaseStep.withCondition("taskType != null");
        retrieveCaseStep.withTimeout(Duration.ofSeconds(10));
        addStep(retrieveCaseStep);
    }
}
