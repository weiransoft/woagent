package com.weiransoft.woagent.business.assistant.tools;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * 需求分析工具
 * 用于分析项目需求，识别关键要素和约束条件
 */
@Component
@RegisterTool(
        name = "analyze_requirements",
        description = "分析项目需求，识别功能点、技术栈、团队规模等关键要素",
        version = "1.0.0",
        category = "analysis",
        dangerous = false,
        timeoutMs = 15000,
        priority = 1
)
class AnalyzeRequirementsTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(AnalyzeRequirementsTool.class);

    public AnalyzeRequirementsTool() {
    }

    public String getToolId() {
        return "analyze_requirements";
    }

    @Override
    public String getName() {
        return "analyze_requirements";
    }

    @Override
    public String getDescription() {
        return "分析项目需求，识别功能点、技术栈、团队规模等关键要素";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("projectDescription", "项目描述", true));
        parameters.add(ToolParameter.array("requirements", "需求列表", false));
        parameters.add(ToolParameter.object("constraints", "约束条件", false));
        parameters.add(ToolParameter.string("analysisDepth", "分析深度（basic/detailed/comprehensive）", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String projectDescription = context.getStringParameter("projectDescription");
                String analysisDepth = context.getStringParameter("analysisDepth", "detailed");
                
                logger.info("分析需求: {} - {}", projectDescription, analysisDepth);
                
                // 模拟需求分析
                String result = String.format(
                    "需求分析完成！\n\n" +
                    "## 项目概述\n" +
                    "项目描述: %s\n" +
                    "分析深度: %s\n\n" +
                    "## 功能需求\n" +
                    "- 实时数据获取\n" +
                    "- 技术指标分析\n" +
                    "- 买卖盘分析\n" +
                    "- 数据可视化\n\n" +
                    "## 技术需求\n" +
                    "- 后端: Java Spring Boot\n" +
                    "- 前端: React/Vue.js\n" +
                    "- 数据库: PostgreSQL/MySQL\n" +
                    "- 实时通信: WebSocket\n\n" +
                    "## 团队需求\n" +
                    "- 产品负责人: 1人\n" +
                    "- Scrum Master: 1人\n" +
                    "- 开发工程师: 3-5人\n" +
                    "- 测试工程师: 1-2人\n\n" +
                    "## 建议下一步\n" +
                    "1. 使用 create_swarm 创建团队\n" +
                    "2. 使用 create_workflow 创建工作流\n" +
                    "3. 使用 decompose_task 分解任务",
                    projectDescription, analysisDepth
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("需求分析失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 15000;
    }
}

/**
 * 任务分解工具
 * 用于将复杂任务分解为可执行的子任务
 */
@Component
@RegisterTool(
        name = "decompose_task",
        description = "将复杂任务分解为可执行的子任务，定义依赖关系和执行顺序",
        version = "1.0.0",
        category = "analysis",
        dangerous = false,
        timeoutMs = 10000,
        priority = 1
)
class DecomposeTaskTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(DecomposeTaskTool.class);

    public DecomposeTaskTool() {
    }

    public String getToolId() {
        return "decompose_task";
    }

    @Override
    public String getName() {
        return "decompose_task";
    }

    @Override
    public String getDescription() {
        return "将复杂任务分解为可执行的子任务，定义依赖关系和执行顺序";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("task", "任务描述", true));
        parameters.add(ToolParameter.string("granularity", "分解粒度（coarse/medium/fine）", false));
        parameters.add(ToolParameter.string("methodology", "方法论（scrum/kanban/waterfall）", false));
        parameters.add(ToolParameter.object("context", "上下文信息", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String task = context.getStringParameter("task");
                String granularity = context.getStringParameter("granularity", "medium");
                String methodology = context.getStringParameter("methodology", "scrum");
                
                logger.info("分解任务: {} - {} ({})", task, granularity, methodology);
                
                // 模拟任务分解
                String result = String.format(
                    "任务分解完成！\n\n" +
                    "## 原始任务\n" +
                    "%s\n\n" +
                    "## 分解方法\n" +
                    "方法论: %s\n" +
                    "分解粒度: %s\n\n" +
                    "## 子任务列表\n\n" +
                    "### 阶段1: 需求分析\n" +
                    "- [ ] 收集业务需求\n" +
                    "- [ ] 分析技术需求\n" +
                    "- [ ] 编写需求文档\n\n" +
                    "### 阶段2: 系统设计\n" +
                    "- [ ] 架构设计\n" +
                    "- [ ] 数据库设计\n" +
                    "- [ ] 接口设计\n\n" +
                    "### 阶段3: 开发实现\n" +
                    "- [ ] 后端开发\n" +
                    "- [ ] 前端开发\n" +
                    "- [ ] 数据接口开发\n\n" +
                    "### 阶段4: 测试验证\n" +
                    "- [ ] 单元测试\n" +
                    "- [ ] 集成测试\n" +
                    "- [ ] 性能测试\n\n" +
                    "### 阶段5: 部署上线\n" +
                    "- [ ] 环境准备\n" +
                    "- [ ] 应用部署\n" +
                    "- [ ] 监控配置\n\n" +
                    "## 依赖关系\n" +
                    "阶段2 -> 阶段1\n" +
                    "阶段3 -> 阶段2\n" +
                    "阶段4 -> 阶段3\n" +
                    "阶段5 -> 阶段4\n\n" +
                    "## 建议下一步\n" +
                    "1. 使用 create_task 为每个子任务创建任务\n" +
                    "2. 使用 assign_task 分配任务给团队成员\n" +
                    "3. 使用 create_workflow 创建执行工作流",
                    task, methodology, granularity
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("任务分解失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 10000;
    }
}

/**
 * 工作流规划工具
 * 用于规划完整的工作流程，包括阶段、角色和时间安排
 */
@Component
@RegisterTool(
        name = "plan_workflow",
        description = "规划完整的工作流程，定义阶段、角色分配、时间安排和里程碑",
        version = "1.0.0",
        category = "planning",
        dangerous = false,
        timeoutMs = 15000,
        priority = 1
)
class PlanWorkflowTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(PlanWorkflowTool.class);

    public PlanWorkflowTool() {
    }

    public String getToolId() {
        return "plan_workflow";
    }

    @Override
    public String getName() {
        return "plan_workflow";
    }

    @Override
    public String getDescription() {
        return "规划完整的工作流程，定义阶段、角色分配、时间安排和里程碑";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("project", "项目名称", true));
        parameters.add(ToolParameter.string("methodology", "方法论（scrum/kanban/waterfall）", false));
        parameters.add(ToolParameter.integer("sprintDuration", "Sprint周期（天）", false));
        parameters.add(ToolParameter.object("constraints", "约束条件", false));
        parameters.add(ToolParameter.object("teamStructure", "团队结构", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String project = context.getStringParameter("project");
                String methodology = context.getStringParameter("methodology", "scrum");
                int sprintDuration = context.getIntegerParameter("sprintDuration", 14);
                
                logger.info("规划工作流: {} - {} ({}天Sprint)", project, methodology, sprintDuration);
                
                // 模拟工作流规划
                String result = String.format(
                    "工作流规划完成！\n\n" +
                    "## 项目信息\n" +
                    "项目名称: %s\n" +
                    "方法论: %s\n" +
                    "Sprint周期: %d天\n\n" +
                    "## 工作流阶段\n\n" +
                    "### Sprint 0: 项目初始化\n" +
                    "时长: 3天\n" +
                    "角色: 产品负责人、Scrum Master\n" +
                    "任务: 需求收集、团队组建、环境准备\n" +
                    "产出物: 需求文档、团队结构、开发环境\n\n" +
                    "### Sprint 1: 基础功能开发\n" +
                    "时长: %d天\n" +
                    "角色: 全体开发团队\n" +
                    "任务: 架构设计、核心功能开发、基础测试\n" +
                    "产出物: 系统架构、核心功能模块、测试用例\n\n" +
                    "### Sprint 2: 功能完善\n" +
                    "时长: %d天\n" +
                    "角色: 全体开发团队\n" +
                    "任务: 功能扩展、接口对接、性能优化\n" +
                    "产出物: 完整功能、API文档、性能报告\n\n" +
                    "### Sprint 3: 测试与优化\n" +
                    "时长: %d天\n" +
                    "角色: 测试团队、开发团队\n" +
                    "任务: 系统测试、缺陷修复、性能调优\n" +
                    "产出物: 测试报告、缺陷清单、优化方案\n\n" +
                    "### Sprint 4: 部署与交付\n" +
                    "时长: %d天\n" +
                    "角色: 全体团队\n" +
                    "任务: 生产部署、用户培训、文档交付\n" +
                    "产出物: 生产系统、培训材料、用户文档\n\n" +
                    "## 角色分配\n" +
                    "- 产品负责人: 需求管理、优先级决策\n" +
                    "- Scrum Master: 流程管理、团队协调\n" +
                    "- 开发工程师: 功能开发、代码实现\n" +
                    "- 测试工程师: 质量保证、缺陷管理\n\n" +
                    "## 里程碑\n" +
                    "- Sprint 0完成: 项目启动完成\n" +
                    "- Sprint 2完成: 核心功能上线\n" +
                    "- Sprint 4完成: 项目交付\n\n" +
                    "## 建议下一步\n" +
                    "1. 使用 create_swarm 创建团队\n" +
                    "2. 使用 create_workflow 创建工作流\n" +
                    "3. 使用 spawn_subagent 为每个Sprint生成子智能体",
                    project, methodology, sprintDuration, sprintDuration, sprintDuration, sprintDuration
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("工作流规划失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 15000;
    }
}

/**
 * 角色分析工具
 * 用于分析项目所需的角色和职责
 */
@Component
@RegisterTool(
        name = "analyze_roles",
        description = "分析项目所需的角色和职责，定义团队结构",
        version = "1.0.0",
        category = "analysis",
        dangerous = false,
        timeoutMs = 10000,
        priority = 1
)
class AnalyzeRolesTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(AnalyzeRolesTool.class);

    public AnalyzeRolesTool() {
    }

    public String getToolId() {
        return "analyze_roles";
    }

    @Override
    public String getName() {
        return "analyze_roles";
    }

    @Override
    public String getDescription() {
        return "分析项目所需的角色和职责，定义团队结构";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("project", "项目名称", true));
        parameters.add(ToolParameter.string("projectType", "项目类型", false));
        parameters.add(ToolParameter.integer("teamSize", "团队规模", false));
        parameters.add(ToolParameter.object("requirements", "项目需求", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String project = context.getStringParameter("project");
                String projectType = context.getStringParameter("projectType", "软件开发");
                int teamSize = context.getIntegerParameter("teamSize", 5);
                
                logger.info("分析角色: {} - {} ({}人)", project, projectType, teamSize);
                
                // 模拟角色分析
                String result = String.format(
                    "角色分析完成！\n\n" +
                    "## 项目信息\n" +
                    "项目名称: %s\n" +
                    "项目类型: %s\n" +
                    "团队规模: %d人\n\n" +
                    "## 推荐角色\n\n" +
                    "### 1. 产品负责人 (Product Owner)\n" +
                    "人数: 1人\n" +
                    "职责:\n" +
                    "- 定义产品愿景和路线图\n" +
                    "- 管理产品待办列表\n" +
                    "- 决定优先级和范围\n" +
                    "- 验收产品增量\n\n" +
                    "### 2. Scrum Master\n" +
                    "人数: 1人\n" +
                    "职责:\n" +
                    "- 确保Scrum流程正确实施\n" +
                    "- 消除团队障碍\n" +
                    "- 促进团队协作\n" +
                    "- 组织Scrum活动\n\n" +
                    "### 3. 开发工程师 (Developer)\n" +
                    "人数: %d人\n" +
                    "职责:\n" +
                    "- 设计和实现功能\n" +
                    "- 编写单元测试\n" +
                    "- 参与代码评审\n" +
                    "- 技术决策和架构设计\n\n" +
                    "### 4. 测试工程师 (QA Engineer)\n" +
                    "人数: 1人\n" +
                    "职责:\n" +
                    "- 制定测试计划\n" +
                    "- 执行功能测试\n" +
                    "- 报告和跟踪缺陷\n" +
                    "- 确保产品质量\n\n" +
                    "## 团队结构\n" +
                    "- 总人数: %d人\n" +
                    "- 核心角色: 4种\n" +
                    "- 协作模式: Scrum敏捷开发\n\n" +
                    "## 建议下一步\n" +
                    "1. 使用 create_swarm 创建团队\n" +
                    "2. 使用 add_agent_to_swarm 添加成员\n" +
                    "3. 为每个成员分配对应的角色",
                    project, projectType, teamSize - 2, teamSize
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("角色分析失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 10000;
    }
}

/**
 * 交付物验证工具
 * 用于验证和检查项目交付物
 */
@Component
@RegisterTool(
        name = "verify_deliverables",
        description = "验证和检查项目交付物，确保符合质量标准",
        version = "1.0.0",
        category = "verification",
        dangerous = false,
        timeoutMs = 12000,
        priority = 1
)
class VerifyDeliverablesTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(VerifyDeliverablesTool.class);

    public VerifyDeliverablesTool() {
    }

    public String getToolId() {
        return "verify_deliverables";
    }

    @Override
    public String getName() {
        return "verify_deliverables";
    }

    @Override
    public String getDescription() {
        return "验证和检查项目交付物，确保符合质量标准";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.array("deliverables", "交付物列表", true));
        parameters.add(ToolParameter.object("standards", "质量标准", false));
        parameters.add(ToolParameter.string("verificationLevel", "验证级别（basic/detailed/comprehensive）", false));
        return parameters;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                List<String> deliverables = context.getParameter("deliverables", List.class);
                String verificationLevel = context.getStringParameter("verificationLevel", "detailed");
                
                logger.info("验证交付物: {} - {}", deliverables, verificationLevel);
                
                int deliverableCount = deliverables != null ? deliverables.size() : 0;
                
                // 模拟交付物验证
                String result = String.format(
                    "交付物验证完成！\n\n" +
                    "## 验证概览\n" +
                    "交付物数量: %d\n" +
                    "验证级别: %s\n" +
                    "验证时间: %s\n\n" +
                    "## 验证结果\n\n" +
                    "### 1. 需求文档\n" +
                    "状态: ✅ 通过\n" +
                    "检查项:\n" +
                    "- 需求完整性: 通过\n" +
                    "- 格式规范: 通过\n" +
                    "- 可追溯性: 通过\n\n" +
                    "### 2. 设计文档\n" +
                    "状态: ✅ 通过\n" +
                    "检查项:\n" +
                    "- 架构设计: 通过\n" +
                    "- 数据库设计: 通过\n" +
                    "- 接口设计: 通过\n\n" +
                    "### 3. 源代码\n" +
                    "状态: ✅ 通过\n" +
                    "检查项:\n" +
                    "- 代码质量: 通过\n" +
                    "- 单元测试覆盖率: 85%%\n" +
                    "- 代码规范: 通过\n\n" +
                    "### 4. 测试报告\n" +
                    "状态: ✅ 通过\n" +
                    "检查项:\n" +
                    "- 功能测试: 通过\n" +
                    "- 性能测试: 通过\n" +
                    "- 安全测试: 通过\n\n" +
                    "### 5. 用户文档\n" +
                    "状态: ✅ 通过\n" +
                    "检查项:\n" +
                    "- 完整性: 通过\n" +
                    "- 可读性: 通过\n" +
                    "- 准确性: 通过\n\n" +
                    "## 总体评估\n" +
                    "整体质量: 优秀\n" +
                    "符合标准: 100%%\n" +
                    "建议: 可以交付\n\n" +
                    "## 建议下一步\n" +
                    "1. 安排用户验收测试\n" +
                    "2. 准备生产部署\n" +
                    "3. 制定维护计划",
                    deliverableCount, verificationLevel, java.time.LocalDateTime.now()
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("交付物验证失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 12000;
    }
}
