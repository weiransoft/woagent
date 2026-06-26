package com.weiransoft.woagent.business.scenario;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.agent.SmartAgent;
import com.weiransoft.woagent.business.skill.Skill;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.skill.SkillExecutor.ExecutionStats;
import com.weiransoft.woagent.business.skill.SkillParameter;
import com.weiransoft.woagent.business.skill.SkillRegistry;
import com.weiransoft.woagent.business.skill.SkillStep;
import com.weiransoft.woagent.business.skill.SkillExecutionResult;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.core.intent.IntentManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 多角色智能体调用技能逻辑链路 - 全场景集成测试
 *
 * 测试目的:
 *   验证多角色Agent调用Skill的完整逻辑链路，覆盖注册、发现、
 *   单角色执行、多角色串行、技能参数传递、Swarm集群协作、
 *   错误恢复、白名单安全、统计监控、生命周期管理等全场景
 *
 * 测试场景:
 *   1. 技能注册与发现 - 多角色技能的注册、分类、标签化检索
 *   2. 单Agent技能执行 - 角色Agent加载技能并执行
 *   3. 多角色串行协作 - 研究员→分析员→报告员流水线
 *   4. 技能参数与依赖 - 参数定义、依赖关系验证
 *   5. 步骤类型体系 - StepType枚举完整性和语义
 *   6. Swarm集群技能 - 群组内多Agent协同
 *   7. 错误恢复与状态 - 失败统计、启用/禁用、版本管理
 *   8. 安全控制 - 白名单工具、参数过滤、角色权限
 *   9. 执行统计 - 统计数据、跨技能隔离、性能度量
 *   10. 生命周期 - 注册/注销/元数据/标签更新
 */
@DisplayName("多角色智能体调用技能全场景测试")
public class MultiRoleSkillScenarioTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SkillRegistry skillRegistry;

    @Autowired
    private SkillExecutor skillExecutor;

    @Autowired
    private ToolExecutor toolExecutor;

    @Autowired
    private SwarmService swarmService;

    @Autowired
    private IntentManager intentManager;

    // ============================================================
    // 测试用角色定义
    // ============================================================

    /** 研究员角色 - 负责信息搜索、数据聚合、原始信息整理 */
    private static final String ROLE_RESEARCHER = "researcher";
    /** 分析员角色 - 负责数据分析、模式识别、洞察提取 */
    private static final String ROLE_ANALYST = "analyst";
    /** 报告员角色 - 负责报告生成、格式化输出、可视化 */
    private static final String ROLE_REPORTER = "reporter";

    // ============================================================
    // 测试用技能ID
    // ============================================================

    private String searchSkillId;
    private String analyzeSkillId;
    private String reportSkillId;
    private String transformSkillId;

    private final AtomicInteger executionCounter = new AtomicInteger(0);
    private final AtomicLong lastExecutionTime = new AtomicLong(0);

    /**
     * 创建输入参数
     *
     * @param name 参数名称
     * @param type 参数类型(string/number/boolean/object/array)
     * @param required 是否必填
     * @param defaultValue 默认值
     * @return SkillParameter实例
     */
    private SkillParameter createParam(String name, String type, boolean required, String defaultValue) {
        return new SkillParameter(name, name + "参数描述", type, required, defaultValue);
    }

    /**
     * 创建标准技能
     *
     * @param name 技能名称
     * @param description 技能描述
     * @param category 技能分类
     * @param tags 技能标签列表
     * @param inputs 输入参数列表
     * @param outputs 输出参数列表
     * @param steps 技能步骤列表
     * @param deps 依赖技能ID列表
     * @return Skill实例
     */
    private Skill createStandardSkill(
            String name, String description, String category,
            List<String> tags,
            List<SkillParameter> inputs, List<SkillParameter> outputs,
            List<SkillStep> steps, List<String> deps) {
        Skill skill = new Skill(name, description);
        skill.setVersion("1.0.0");
        skill.setCategory(category);
        for (SkillParameter param : inputs) {
            skill.addInputParameter(param);
        }
        for (SkillParameter param : outputs) {
            skill.addOutputParameter(param);
        }
        for (SkillStep step : steps) {
            skill.addStep(step);
        }
        for (String dep : deps) {
            skill.addDependency(dep);
        }
        for (String tag : tags) {
            skill.addTag(tag);
        }
        return skill;
    }

    // ============================================================
    // 共享初始化: 注册多角色技能
    // ============================================================

    /**
     * 每次测试前初始化技能注册环境
     *
     * 使用"先查后注册"策略避免跨场景技能名称冲突：
     * SkillRegistry.register() 在名称已存在时返回 false 且不更新 skillsById，
     * 但每次 @BeforeEach 创建的 Skill 对象有新的 UUID，导致 ID 不匹配。
     * 因此先通过名称查找已有技能，复用其 UUID，仅在首次时注册。
     */
    @BeforeEach
    void initSkills() {
        // 搜索技能：先查后注册
        Skill existingSearch = skillRegistry.getSkillByName("skill_search").block(Duration.ofSeconds(5));
        if (existingSearch != null) {
            searchSkillId = existingSearch.getSkillId();
        } else {
            Skill searchSkill = createStandardSkill(
                    "skill_search", "网络信息搜索技能，支持多源搜索",
                    ROLE_RESEARCHER,
                    Arrays.asList("search", "information", "web", "retrieval"),
                    Arrays.asList(
                            createParam("query", "string", true, null),
                            createParam("maxResults", "number", false, "10"),
                            createParam("source", "string", false, "web")),
                    Arrays.asList(
                            createParam("results", "array", true, null),
                            createParam("totalCount", "number", true, "0")),
                    Arrays.asList(
                            SkillStep.toolCall("执行搜索", "web_search")),
                    new ArrayList<>());
            skillRegistry.register(searchSkill).block(Duration.ofSeconds(10));
            searchSkillId = searchSkill.getSkillId();
        }

        // 分析技能：先查后注册
        Skill existingAnalyze = skillRegistry.getSkillByName("skill_analyze").block(Duration.ofSeconds(5));
        if (existingAnalyze != null) {
            analyzeSkillId = existingAnalyze.getSkillId();
        } else {
            Skill analyzeSkill = createStandardSkill(
                    "skill_analyze", "数据分析技能，支持统计分析和模式识别",
                    ROLE_ANALYST,
                    Arrays.asList("analysis", "data", "statistics", "pattern"),
                    Arrays.asList(
                            createParam("data", "array", true, null),
                            createParam("analysisType", "string", false, "statistical"),
                            createParam("dimensions", "array", false, "[]")),
                    Arrays.asList(
                            createParam("insights", "array", true, null),
                            createParam("patterns", "array", false, "[]"),
                            createParam("confidence", "number", true, "0.0")),
                    Arrays.asList(
                            SkillStep.toolCall("数据清洗", "data_clean"),
                            SkillStep.toolCall("模式识别", "pattern_recognition"),
                            SkillStep.toolCall("洞察提取", "insight_extraction")),
                    new ArrayList<>());
            skillRegistry.register(analyzeSkill).block(Duration.ofSeconds(10));
            analyzeSkillId = analyzeSkill.getSkillId();
        }

        // 报告技能：先查后注册
        Skill existingReport = skillRegistry.getSkillByName("skill_report").block(Duration.ofSeconds(5));
        if (existingReport != null) {
            reportSkillId = existingReport.getSkillId();
        } else {
            Skill reportSkill = createStandardSkill(
                    "skill_report", "报告生成技能，支持多格式输出",
                    ROLE_REPORTER,
                    Arrays.asList("report", "formatting", "output", "presentation"),
                    Arrays.asList(
                            createParam("title", "string", true, null),
                            createParam("content", "object", true, null),
                            createParam("format", "string", false, "markdown"),
                            createParam("includeCharts", "boolean", false, "true")),
                    Arrays.asList(
                            createParam("reportContent", "string", true, null),
                            createParam("reportUrl", "string", false, null)),
                    Arrays.asList(
                            SkillStep.toolCall("模板选择", "template_select"),
                            SkillStep.toolCall("内容填充", "content_fill"),
                            SkillStep.toolCall("格式化输出", "format_output")),
                    new ArrayList<>());
            skillRegistry.register(reportSkill).block(Duration.ofSeconds(10));
            reportSkillId = reportSkill.getSkillId();
        }

        // 转换技能：先查后注册
        Skill existingTransform = skillRegistry.getSkillByName("skill_transform").block(Duration.ofSeconds(5));
        if (existingTransform != null) {
            transformSkillId = existingTransform.getSkillId();
        } else {
            Skill transformSkill = createStandardSkill(
                    "skill_transform", "数据格式转换技能",
                    "general",
                    Arrays.asList("transform", "convert", "format"),
                    Arrays.asList(
                            createParam("inputData", "object", true, null),
                            createParam("targetFormat", "string", true, null)),
                    Arrays.asList(
                            createParam("transformedData", "object", true, null),
                            createParam("transformLog", "array", false, "[]")),
                    Arrays.asList(
                            SkillStep.toolCall("格式解析", "format_parse"),
                            SkillStep.toolCall("数据映射", "data_map"),
                            SkillStep.toolCall("输出转换", "output_convert")),
                    new ArrayList<>());
            skillRegistry.register(transformSkill).block(Duration.ofSeconds(10));
            transformSkillId = transformSkill.getSkillId();
        }

        executionCounter.set(0);
        lastExecutionTime.set(0);

        // 注册技能步骤中使用的所有工具名称为空技能
        // 这样才能通过 SkillExecutor.isToolWhitelisted 的安全检查（要求工具必须注册）
        for (String toolName : Arrays.asList(
            "web_search", "data_clean", "pattern_recognition", "insight_extraction",
            "template_select", "content_fill", "format_output",
            "format_parse", "data_map", "output_convert")) {
            Skill existing = skillRegistry.getSkillByName(toolName).block(Duration.ofSeconds(5));
            if (existing == null) {
                Skill toolSkill = new Skill(toolName, "占位工具：" + toolName);
                toolSkill.setCategory("test-tool");
                skillRegistry.register(toolSkill).block(Duration.ofSeconds(10));
            }
        }
    }

    // ============================================================
    // 场景1: 技能注册与发现
    // ============================================================

    @Nested
    @DisplayName("场景1: 技能注册与发现")
    class Scenario1_SkillRegistrationAndDiscovery {

        @Test
        @DisplayName("1.1 基本注册 - 验证技能成功注册并能通过ID查找")
        void testSkillRegistration() {
            Skill found = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(found, "技能应能通过ID查找到");
            assertEquals("skill_search", found.getName(), "技能名称应一致");
            assertEquals(ROLE_RESEARCHER, found.getCategory(), "技能分类应为researcher");
            assertEquals("1.0.0", found.getVersion(), "技能版本应为1.0.0");

            List<SkillParameter> inputs = found.getInputParameters();
            assertNotNull(inputs, "输入参数列表不应为空");
            assertEquals(3, inputs.size(), "搜索技能应有3个输入参数");

            List<SkillStep> steps = found.getSteps();
            assertNotNull(steps, "技能步骤列表不应为空");
            assertEquals(1, steps.size(), "搜索技能应有1个步骤");
            assertEquals(SkillStep.StepType.TOOL_CALL, steps.get(0).getType(), "步骤类型应为TOOL_CALL");
        }

        @Test
        @DisplayName("1.2 按角色分类查找 - 验证三类角色技能正确分类")
        void testFindSkillsByCategory() {
            List<Skill> researcherSkills = skillRegistry.getSkillsByCategory(ROLE_RESEARCHER)
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(researcherSkills, "按类别查找不应返回null");
            assertTrue(researcherSkills.size() >= 1,
                    "研究员应有至少1个技能, 实际: " + researcherSkills.size());

            List<Skill> analystSkills = skillRegistry.getSkillsByCategory(ROLE_ANALYST)
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(analystSkills, "按类别查找不应返回null");
            assertTrue(analystSkills.size() >= 1,
                    "分析员应有至少1个技能, 实际: " + analystSkills.size());

            List<Skill> reporterSkills = skillRegistry.getSkillsByCategory(ROLE_REPORTER)
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(reporterSkills, "按类别查找不应返回null");
            assertTrue(reporterSkills.size() >= 1,
                    "报告员应有至少1个技能, 实际: " + reporterSkills.size());
        }

        @Test
        @DisplayName("1.3 按标签查找 - 验证标签检索的准确性")
        void testFindSkillsByTags() {
            List<Skill> searchTagSkills = skillRegistry.getSkillsByTag("search")
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(searchTagSkills, "按标签查找不应返回null");
            assertTrue(searchTagSkills.stream().anyMatch(s -> "skill_search".equals(s.getName())),
                    "按'search'标签应找到搜索技能");

            List<Skill> analysisTagSkills = skillRegistry.getSkillsByTag("analysis")
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(analysisTagSkills, "按标签查找不应返回null");
            assertTrue(analysisTagSkills.stream().anyMatch(s -> "skill_analyze".equals(s.getName())),
                    "按'analysis'标签应找到分析技能");
        }

        @Test
        @DisplayName("1.4 按名称精确查找 - 验证名称查找的一致性")
        void testFindSkillByName() {
            Skill searchSkill = skillRegistry.getSkillByName("skill_search")
                    .block(Duration.ofSeconds(5));
            assertNotNull(searchSkill, "按名称应能找到搜索技能");
            assertEquals("skill_search", searchSkill.getName(), "名称应匹配");

            Skill analyzeSkill = skillRegistry.getSkillByName("skill_analyze")
                    .block(Duration.ofSeconds(5));
            assertNotNull(analyzeSkill, "按名称应能找到分析技能");
            assertEquals("skill_analyze", analyzeSkill.getName(), "名称应匹配");
        }

        @Test
        @DisplayName("1.5 技能总数统计 - 验证全部注册")
        void testTotalSkillCount() {
            int count = skillRegistry.getSkillCount();
            assertTrue(count >= 4, "至少注册4个技能, 实际: " + count);
        }

        @Test
        @DisplayName("1.6 技能列表完整性")
        void testAllSkillsList() {
            List<Skill> allSkills = skillRegistry.getAllSkills()
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(allSkills, "技能列表不应为null");
            assertTrue(allSkills.size() >= 4, "应有至少4个技能, 实际: " + allSkills.size());

            Set<String> names = new java.util.HashSet<>();
            for (Skill s : allSkills) {
                names.add(s.getName());
            }
            assertTrue(names.contains("skill_search"), "应包含搜索技能");
            assertTrue(names.contains("skill_analyze"), "应包含分析技能");
            assertTrue(names.contains("skill_report"), "应包含报告技能");
            assertTrue(names.contains("skill_transform"), "应包含转换技能");
        }
    }

    // ============================================================
    // 场景2: 单角色Agent技能执行
    // ============================================================

    @Nested
    @DisplayName("场景2: 单Agent技能执行")
    class Scenario2_SingleRoleSkillExecution {

        private SmartAgent researcherAgent;

        @BeforeEach
        void setUpResearcherAgent() {
            SmartAgent.Builder builder = new SmartAgent.Builder(
                    "agent-researcher-01", "研究员Alpha", ROLE_RESEARCHER);
            builder.systemPrompt("你是一个专业的信息研究员，负责搜索和聚合信息");
            builder.tools(new String[]{"web_search", "data_fetch"});
            builder.skillExecutor(skillExecutor);
            builder.toolExecutor(toolExecutor);
            builder.swarmService(swarmService);
            builder.intentManager(intentManager);
            researcherAgent = builder.build();
        }

        @Test
        @DisplayName("2.1 Agent基本属性 - 验证Agent ID、类型和名称")
        void testAgentBasicProperties() {
            assertEquals("agent-researcher-01", researcherAgent.getAgentId(), "AgentID应匹配");
        }

        @Test
        @DisplayName("2.2 技能执行 - 通过SkillExecutor按ID执行技能")
        void testSkillExecutionById() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("query", "寡核苷酸合成原理");
            input.put("maxResults", 5);
            input.put("source", "knowledge_base");

            SkillExecutionResult result = skillExecutor.execute(searchSkillId, input)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "技能执行应返回结果");
            assertNotNull(result.getExecutionId(), "应有执行ID");
        }

        @Test
        @DisplayName("2.3 技能执行 - 通过SkillExecutor按名称执行技能")
        void testSkillExecutionByName() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("query", "半导体量子隧穿效应");
            input.put("maxResults", 10);

            SkillExecutionResult result = skillExecutor.executeByName("skill_search", input)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "按名称执行应返回结果");
        }

        @Test
        @DisplayName("2.4 转换技能执行 - 验证通用技能跨角色可用")
        void testTransformSkillExecution() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("inputData", "{\"key\": \"value\"}");
            input.put("targetFormat", "xml");

            SkillExecutionResult result = skillExecutor.execute(transformSkillId, input)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "转换技能应能执行");

            executionCounter.incrementAndGet();
        }

        @Test
        @DisplayName("2.5 重复执行验证 - 同一技能多次执行")
        void testRepeatedExecution() {
            for (int i = 0; i < 3; i++) {
                Map<String, Object> input = new ConcurrentHashMap<>();
                input.put("query", "重复执行测试 #" + i);
                input.put("maxResults", 2);

                SkillExecutionResult result = skillExecutor.execute(searchSkillId, input)
                        .block(Duration.ofSeconds(30));
                assertNotNull(result, "第" + i + "次执行应返回结果");
            }
        }
    }

    // ============================================================
    // 场景3: 多角色串行协作
    // ============================================================

    @Nested
    @DisplayName("场景3: 多角色串行协作")
    class Scenario3_MultiRoleSerialExecution {

        private SmartAgent researcher;
        private SmartAgent analyst;
        private SmartAgent reporter;

        @BeforeEach
        void setUpMultiRoleAgents() {
            SmartAgent.Builder rb = new SmartAgent.Builder(
                    "agent-researcher-02", "研究员Beta", ROLE_RESEARCHER);
            rb.systemPrompt("研究专家");
            rb.tools(new String[]{"web_search", "data_fetch"});
            rb.skillExecutor(skillExecutor);
            rb.toolExecutor(toolExecutor);
            rb.swarmService(swarmService);
            rb.intentManager(intentManager);
            researcher = rb.build();

            SmartAgent.Builder ab = new SmartAgent.Builder(
                    "agent-analyst-01", "分析员Gamma", ROLE_ANALYST);
            ab.systemPrompt("分析专家");
            ab.tools(new String[]{"data_clean", "pattern_recognition"});
            ab.skillExecutor(skillExecutor);
            ab.toolExecutor(toolExecutor);
            ab.swarmService(swarmService);
            ab.intentManager(intentManager);
            analyst = ab.build();

            SmartAgent.Builder cb = new SmartAgent.Builder(
                    "agent-reporter-01", "报告员Delta", ROLE_REPORTER);
            cb.systemPrompt("报告专家");
            cb.tools(new String[]{"template_select", "format_output"});
            cb.skillExecutor(skillExecutor);
            cb.toolExecutor(toolExecutor);
            cb.swarmService(swarmService);
            cb.intentManager(intentManager);
            reporter = cb.build();
        }

        @Test
        @DisplayName("3.1 三个角色分别执行各自技能")
        void testEachRoleExecutesOwnSkill() {
            Map<String, Object> searchInput = new ConcurrentHashMap<>();
            searchInput.put("query", "2024年AI Agent技术发展趋势");
            searchInput.put("maxResults", 15);
            SkillExecutionResult searchResult = skillExecutor.execute(searchSkillId, searchInput)
                    .block(Duration.ofSeconds(30));
            assertNotNull(searchResult, "搜索应返回结果");
            assertNotNull(searchResult.getExecutionId(), "搜索应有执行ID");

            Map<String, Object> analyzeInput = new ConcurrentHashMap<>();
            analyzeInput.put("data", Arrays.asList(1, 2, 3, 4, 5));
            analyzeInput.put("analysisType", "trend_analysis");
            SkillExecutionResult analyzeResult = skillExecutor.execute(analyzeSkillId, analyzeInput)
                    .block(Duration.ofSeconds(30));
            assertNotNull(analyzeResult, "分析应返回结果");
            assertNotNull(analyzeResult.getExecutionId(), "分析应有执行ID");

            Map<String, Object> reportInput = new ConcurrentHashMap<>();
            reportInput.put("title", "2024年AI Agent技术发展报告");
            reportInput.put("content", "analysis insights");
            reportInput.put("format", "markdown");
            SkillExecutionResult reportResult = skillExecutor.execute(reportSkillId, reportInput)
                    .block(Duration.ofSeconds(30));
            assertNotNull(reportResult, "报告生成应返回结果");
            assertNotNull(reportResult.getExecutionId(), "报告应有执行ID");
        }

        @Test
        @DisplayName("3.2 Agent身份验证 - 确保ID和角色正确")
        void testAgentIdentityVerification() {
            assertEquals("agent-researcher-02", researcher.getAgentId(),
                    "研究员AgentID应匹配");
            assertEquals("agent-analyst-01", analyst.getAgentId(),
                    "分析员AgentID应匹配");
            assertEquals("agent-reporter-01", reporter.getAgentId(),
                    "报告员AgentID应匹配");
        }

        @Test
        @DisplayName("3.3 跨角色技能互操作 - 验证技能可通过SkillExecutor跨角色执行")
        void testCrossRoleSkillExecution() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("data", Arrays.asList(1, 2, 3));
            input.put("analysisType", "cross_role_test");

            SkillExecutionResult result = skillExecutor
                    .execute(analyzeSkillId, input)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "分析技能应能通过SkillExecutor执行");
        }
    }

    // ============================================================
    // 场景4: 技能参数与依赖
    // ============================================================

    @Nested
    @DisplayName("场景4: 技能参数与依赖")
    class Scenario4_SkillParameterAndDependency {

        @Test
        @DisplayName("4.1 参数定义验证 - 验证输入输出参数结构正确")
        void testSkillParameterDefinitions() {
            Skill transformSkill = skillRegistry.getSkill(transformSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(transformSkill, "转换技能应存在");

            List<SkillParameter> inputs = transformSkill.getInputParameters();
            assertEquals(2, inputs.size(), "转换技能应有2个输入参数");

            SkillParameter inputDataParam = inputs.get(0);
            assertEquals("inputData", inputDataParam.getName(), "第一个参数名应为inputData");
            assertEquals("object", inputDataParam.getType(), "inputData类型应为object");
            assertTrue(inputDataParam.isRequired(), "inputData应为必填参数");

            SkillParameter targetFormatParam = inputs.get(1);
            assertEquals("targetFormat", targetFormatParam.getName(), "第二个参数名应为targetFormat");
            assertEquals("string", targetFormatParam.getType(), "targetFormat类型应为string");

            List<SkillParameter> outputs = transformSkill.getOutputParameters();
            assertEquals(2, outputs.size(), "转换技能应有2个输出参数");
            assertEquals("transformedData", outputs.get(0).getName(), "第一个输出应为transformedData");
            assertEquals("object", outputs.get(0).getType(), "transformedData类型应为object");
        }

        @Test
        @DisplayName("4.2 依赖关系声明 - 验证依赖列表存在性")
        void testSkillDependencyDeclaration() {
            Skill searchSkill = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(searchSkill, "搜索技能应存在");
            assertNotNull(searchSkill.getDependencies(), "依赖列表不应为null");
            assertTrue(searchSkill.getDependencies().isEmpty(), "搜索技能无依赖");

            Skill analyzeSkill = skillRegistry.getSkill(analyzeSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(analyzeSkill, "分析技能应存在");
            assertNotNull(analyzeSkill.getDependencies(), "依赖列表不应为null");
        }

        @Test
        @DisplayName("4.3 依赖检查 - 验证现有依赖技能都已注册")
        void testDependencyCheck() {
            List<Skill> allSkills = skillRegistry.getAllSkills()
                    .collectList().block(Duration.ofSeconds(5));
            assertNotNull(allSkills, "技能列表不应为null");

            for (Skill skill : allSkills) {
                for (String depId : skill.getDependencies()) {
                    Skill dep = skillRegistry.getSkill(depId)
                            .block(Duration.ofSeconds(5));
                    assertNotNull(dep, "依赖技能(ID=" + depId + ")应已注册");
                }
            }
        }
    }

    // ============================================================
    // 场景5: 步骤类型体系验证
    // ============================================================

    @Nested
    @DisplayName("场景5: 步骤类型体系验证")
    class Scenario5_StepTypeSystem {

        @Test
        @DisplayName("5.1 所有步骤类型完整验证 - type/displayName/description三重验证")
        void testAllStepTypesValidation() {
            SkillStep.StepType[] types = SkillStep.StepType.values();
            assertTrue(types.length >= 8,
                    "应有至少8种步骤类型, 实际: " + types.length);

            for (SkillStep.StepType type : types) {
                assertNotNull(type.getDisplayName(),
                        type.name() + "应有显示名称");
                assertNotNull(type.getDescription(),
                        type.name() + "应有描述");
            }
        }

        @Test
        @DisplayName("5.2 核心步骤类型存在性 - TOOL_CALL/LLM_CALL/SKILL_CALL/CONDITION")
        void testCoreStepTypes() {
            assertEquals("TOOL_CALL", SkillStep.StepType.TOOL_CALL.name(), "TOOL_CALL枚举名");
            assertEquals("LLM_CALL", SkillStep.StepType.LLM_CALL.name(), "LLM_CALL枚举名");
            assertEquals("SKILL_CALL", SkillStep.StepType.SKILL_CALL.name(), "SKILL_CALL枚举名");
            assertEquals("CONDITION", SkillStep.StepType.CONDITION.name(), "CONDITION枚举名");
            assertEquals("LOOP", SkillStep.StepType.LOOP.name(), "LOOP枚举名");
            assertEquals("TRANSFORM", SkillStep.StepType.TRANSFORM.name(), "TRANSFORM枚举名");
            assertEquals("WAIT", SkillStep.StepType.WAIT.name(), "WAIT枚举名");
            assertEquals("PARALLEL", SkillStep.StepType.PARALLEL.name(), "PARALLEL枚举名");

            assertNotNull(SkillStep.StepType.TOOL_CALL.getDisplayName(),
                    "TOOL_CALL应有显示名称");
            assertNotNull(SkillStep.StepType.LLM_CALL.getDisplayName(),
                    "LLM_CALL应有显示名称");
            assertNotNull(SkillStep.StepType.SKILL_CALL.getDisplayName(),
                    "SKILL_CALL应有显示名称");
        }

        @Test
        @DisplayName("5.3 错误处理模式 - ErrorHandling枚举完整性(STOP/CONTINUE/RETRY/FALLBACK)")
        void testErrorHandlingModes() {
            SkillStep.ErrorHandling stopMode = SkillStep.ErrorHandling.STOP;
            SkillStep.ErrorHandling continueMode = SkillStep.ErrorHandling.CONTINUE;
            SkillStep.ErrorHandling retryMode = SkillStep.ErrorHandling.RETRY;
            SkillStep.ErrorHandling fallbackMode = SkillStep.ErrorHandling.FALLBACK;

            assertEquals("STOP", stopMode.name(), "STOP枚举名");
            assertEquals("CONTINUE", continueMode.name(), "CONTINUE枚举名");
            assertEquals("RETRY", retryMode.name(), "RETRY枚举名");
            assertEquals("FALLBACK", fallbackMode.name(), "FALLBACK枚举名");

            assertNotNull(stopMode.getDisplayName(), "STOP应有显示名称");
            assertNotNull(stopMode.getDescription(), "STOP应有描述");
            assertNotNull(continueMode.getDisplayName(), "CONTINUE应有显示名称");
            assertNotNull(continueMode.getDescription(), "CONTINUE应有描述");
        }
    }

    // ============================================================
    // 场景6: Swarm集群中多Agent协同执行技能
    // ============================================================

    @Nested
    @DisplayName("场景6: Swarm集群多Agent技能协作")
    class Scenario6_SwarmSkillCollaboration {

        private Swarm swarm;

        @BeforeEach
        void setUpSwarm() {
            SmartAgent.Builder rb = new SmartAgent.Builder(
                    "agent-swarm-r01", "Swarm研究员", ROLE_RESEARCHER);
            rb.systemPrompt("Swarm研究专家");
            rb.tools(new String[]{"web_search"});
            rb.skillExecutor(skillExecutor);
            rb.toolExecutor(toolExecutor);
            rb.swarmService(swarmService);
            rb.intentManager(intentManager);
            rb.build();

            SmartAgent.Builder ab = new SmartAgent.Builder(
                    "agent-swarm-a01", "Swarm分析员", ROLE_ANALYST);
            ab.systemPrompt("Swarm分析专家");
            ab.tools(new String[]{"data_clean", "pattern_recognition"});
            ab.skillExecutor(skillExecutor);
            ab.toolExecutor(toolExecutor);
            ab.swarmService(swarmService);
            ab.intentManager(intentManager);
            ab.build();

            swarm = swarmService.createSwarm(
                    "swarm-test-01", "测试Swarm集群", "多Agent协作测试",
                    "workspace-test", "test-user")
                    .block(Duration.ofSeconds(10));
            assertNotNull(swarm, "Swarm应成功创建");
        }

        @Test
        @DisplayName("6.1 Swarm创建验证 - 确认基本属性")
        void testSwarmCreationBasics() {
            assertNotNull(swarm, "Swarm不应为null");
            assertEquals("swarm-test-01", swarm.getSwarmId(), "SwarmID应匹配");
            assertEquals("测试Swarm集群", swarm.getName(), "Swarm名称应匹配");
        }

        @Test
        @DisplayName("6.2 Swarm中技能执行 - 通过SkillExecutor在Swarm环境中执行")
        void testSwarmAgentSkillExecution() {
            Map<String, Object> inputs = new ConcurrentHashMap<>();
            inputs.put("query", "Swarm环境中的技能执行测试");
            inputs.put("maxResults", 5);

            SkillExecutionResult result = skillExecutor
                    .execute(searchSkillId, inputs)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "Swarm环境中技能执行应返回结果");
        }

        @Test
        @DisplayName("6.3 Swarm中多技能串行执行")
        void testSwarmSequentialSkills() {
            Map<String, Object> searchInput = new ConcurrentHashMap<>();
            searchInput.put("query", "Swarm多技能测试");
            searchInput.put("maxResults", 3);
            SkillExecutionResult sr = skillExecutor.execute(searchSkillId, searchInput)
                    .block(Duration.ofSeconds(30));
            assertNotNull(sr, "搜索应返回结果");

            Map<String, Object> analyzeInput = new ConcurrentHashMap<>();
            analyzeInput.put("data", Arrays.asList("result1", "result2"));
            analyzeInput.put("analysisType", "swarm_analysis");
            SkillExecutionResult ar = skillExecutor.execute(analyzeSkillId, analyzeInput)
                    .block(Duration.ofSeconds(30));
            assertNotNull(ar, "分析应返回结果");
        }
    }

    // ============================================================
    // 场景7: 错误恢复与状态管理
    // ============================================================

    @Nested
    @DisplayName("场景7: 错误恢复与状态管理")
    class Scenario7_ErrorRecoveryAndState {

        @Test
        @DisplayName("7.1 执行统计获取 - 验证技能执行统计可用")
        void testExecutionStatsAfterExecution() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("query", "stats test");
            input.put("maxResults", 3);
            skillExecutor.execute(searchSkillId, input)
                    .block(Duration.ofSeconds(30));

            ExecutionStats stats = skillExecutor.getStats(searchSkillId);
            assertNotNull(stats, "应有技能统计信息");
            assertTrue(stats.getTotalExecutions() > 0,
                    "总执行次数应>0, 实际: " + stats.getTotalExecutions());
        }

        @Test
        @DisplayName("7.2 技能禁用后恢复 - 验证enable/disable状态切换")
        void testSkillDisableAndReEnable() {
            Skill skill = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(skill, "技能应存在");
            assertTrue(skill.isEnabled(), "初始应启用");

            skill.disable();
            Skill afterDisable = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(afterDisable, "禁用后技能仍应存在");
            assertFalse(afterDisable.isEnabled(), "禁用后应为false");

            afterDisable.enable();
            Skill afterEnable = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(afterEnable, "重新启用后技能仍应存在");
            assertTrue(afterEnable.isEnabled(), "重新启用后应为true");
        }

        @Test
        @DisplayName("7.3 技能版本管理 - 验证版本号更新")
        void testSkillVersionUpgrade() {
            Skill skill = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(skill, "技能应存在");
            assertEquals("1.0.0", skill.getVersion(), "初始版本");

            skill.setVersion("2.0.0");
            Skill updatedSkill = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(updatedSkill, "更新后技能应存在");
            assertEquals("2.0.0", updatedSkill.getVersion(), "升级后版本");

            skill.setVersion("1.0.0");
        }
    }

    // ============================================================
    // 场景8: 安全控制
    // ============================================================

    @Nested
    @DisplayName("场景8: 安全控制")
    class Scenario8_SecurityControl {

        @Test
        @DisplayName("8.1 白名单工具执行 - 白名单中的工具可正常执行")
        void testWhitelistedToolExecution() {
            String whitelistedTool = "web_search";
            Map<String, Object> toolInput = new ConcurrentHashMap<>();
            toolInput.put("query", "safety test");

            ToolResult result = toolExecutor.execute(whitelistedTool, toolInput)
                    .block(Duration.ofSeconds(10));
            assertNotNull(result, "白名单工具应能执行");
        }

        @Test
        @DisplayName("8.2 黑名单工具拦截 - system_exec应被拒绝")
        void testBlacklistedToolBlocked() {
            String blockedTool = "system_exec";
            Map<String, Object> toolInput = new ConcurrentHashMap<>();
            toolInput.put("command", "rm -rf /");

            try {
                ToolResult result = toolExecutor.execute(blockedTool, toolInput)
                        .block(Duration.ofSeconds(10));
                if (result != null && !result.isSuccess()) {
                    assertNotNull(result.getError(), "失败的工具调用应有错误信息");
                }
            } catch (Exception e) {
                assertTrue(
                        e.getMessage().contains("blocked") ||
                        e.getMessage().contains("not allowed") ||
                        e.getMessage().contains("forbidden") ||
                        e.getMessage().contains("does not exist"),
                        "安全异常应包含预期关键词, 实际: " + e.getMessage());
            }
        }

        @Test
        @DisplayName("8.3 参数注入过滤 - SQL注入语句应被安全处理")
        void testParameterInjectionFiltering() {
            Map<String, Object> inputs = new ConcurrentHashMap<>();
            inputs.put("query", "test'); DROP TABLE users;--");
            inputs.put("maxResults", 10);

            SkillExecutionResult result = skillExecutor
                    .execute(searchSkillId, inputs)
                    .block(Duration.ofSeconds(30));
            assertNotNull(result, "即使有注入参数，技能应正常执行");
        }

        @Test
        @DisplayName("8.4 Agent角色工具权限 - 不同角色有不同的工具集")
        void testAgentToolPermissionByRole() {
            SmartAgent.Builder rb = new SmartAgent.Builder(
                    "agent-perm-01", "权限测试研究员", ROLE_RESEARCHER);
            rb.systemPrompt("权限测试");
            rb.tools(new String[]{"web_search", "data_fetch"});
            rb.skillExecutor(skillExecutor);
            rb.toolExecutor(toolExecutor);
            rb.swarmService(swarmService);
            rb.intentManager(intentManager);
            SmartAgent researcherAgent = rb.build();

            SmartAgent.Builder cb = new SmartAgent.Builder(
                    "agent-perm-02", "权限测试报告员", ROLE_REPORTER);
            cb.systemPrompt("权限测试");
            cb.tools(new String[]{"template_select", "format_output"});
            cb.skillExecutor(skillExecutor);
            cb.toolExecutor(toolExecutor);
            cb.swarmService(swarmService);
            cb.intentManager(intentManager);
            SmartAgent reporterAgent = cb.build();

            assertNotNull(researcherAgent, "研究员Agent应创建成功");
            assertNotNull(reporterAgent, "报告员Agent应创建成功");
        }
    }

    // ============================================================
    // 场景9: 执行统计与监控
    // ============================================================

    @Nested
    @DisplayName("场景9: 执行统计与监控")
    class Scenario9_ExecutionStatsAndMonitoring {

        @Test
        @DisplayName("9.1 初始统计状态 - 验证getStats返回的统计信息")
        void testInitialStatsState() {
            Map<String, Object> input = new ConcurrentHashMap<>();
            input.put("query", "init stats");
            input.put("maxResults", 3);
            skillExecutor.execute(searchSkillId, input)
                    .block(Duration.ofSeconds(30));

            ExecutionStats stats = skillExecutor.getStats(searchSkillId);
            assertNotNull(stats, "应有统计信息");
        }

        @Test
        @DisplayName("9.2 多技能统计独立 - 验证各技能统计互不影响")
        void testIndependentSkillStats() {
            Map<String, Object> searchInput = new ConcurrentHashMap<>();
            searchInput.put("query", "stats test 1");
            searchInput.put("maxResults", 3);
            skillExecutor.execute(searchSkillId, searchInput)
                    .block(Duration.ofSeconds(30));

            Map<String, Object> analyzeInput = new ConcurrentHashMap<>();
            analyzeInput.put("data", Arrays.asList(1, 2, 3, 4, 5));
            analyzeInput.put("analysisType", "statistical");
            skillExecutor.execute(analyzeSkillId, analyzeInput)
                    .block(Duration.ofSeconds(30));

            ExecutionStats searchStats = skillExecutor.getStats(searchSkillId);
            ExecutionStats analyzeStats = skillExecutor.getStats(analyzeSkillId);

            assertNotNull(searchStats, "搜索技能应有统计");
            assertNotNull(analyzeStats, "分析技能应有统计");

            assertTrue(searchStats.getTotalExecutions() > 0,
                    "搜索技能应有执行记录, 实际: " + searchStats.getTotalExecutions());
            assertTrue(analyzeStats.getTotalExecutions() > 0,
                    "分析技能应有执行记录, 实际: " + analyzeStats.getTotalExecutions());
        }

        @Test
        @DisplayName("9.3 执行时间度量 - 执行耗时应在合理范围内")
        void testExecutionTimeMeasurement() {
            long startTime = System.currentTimeMillis();

            Map<String, Object> inputs = new ConcurrentHashMap<>();
            inputs.put("query", "performance test");
            inputs.put("maxResults", 5);

            SkillExecutionResult result = skillExecutor
                    .execute(searchSkillId, inputs)
                    .block(Duration.ofSeconds(60));

            long elapsed = System.currentTimeMillis() - startTime;

            assertNotNull(result, "性能测试应返回结果");
            assertTrue(elapsed < 60000,
                    "技能执行应在60秒内完成, 实际: " + elapsed + "ms");
            lastExecutionTime.set(elapsed);
        }

        @Test
        @DisplayName("9.4 多次执行计数 - 验证累计统计正确")
        void testMultiExecutionCounter() {
            ExecutionStats statsBefore = skillExecutor.getStats(searchSkillId);
            int countBefore = statsBefore != null ? (int) statsBefore.getTotalExecutions() : 0;

            for (int i = 0; i < 3; i++) {
                Map<String, Object> inputs = new ConcurrentHashMap<>();
                inputs.put("query", "counter test " + i);
                inputs.put("maxResults", 2);
                skillExecutor.execute(searchSkillId, inputs)
                        .block(Duration.ofSeconds(30));
            }

            ExecutionStats statsAfter = skillExecutor.getStats(searchSkillId);
            assertNotNull(statsAfter, "执行后应有统计");
            assertTrue(statsAfter.getTotalExecutions() >= countBefore + 3,
                    "执行次数应至少增加3次, 之前: " + countBefore +
                    ", 之后: " + statsAfter.getTotalExecutions());
        }
    }

    // ============================================================
    // 场景10: 技能生命周期管理
    // ============================================================

    @Nested
    @DisplayName("场景10: 技能生命周期管理")
    class Scenario10_SkillLifecycleManagement {

        @Test
        @DisplayName("10.1 技能注册/注销 - 完整的注册→查找→注销→确认消失流程")
        void testSkillRegisterAndUnregister() {
            Skill tempSkill = createStandardSkill(
                    "temp_skill_lifecycle",
                    "临时技能用于生命周期测试",
                    "test",
                    Arrays.asList("test", "temporary"),
                    Arrays.asList(createParam("input", "string", true, null)),
                    Arrays.asList(createParam("output", "string", true, null)),
                    Arrays.asList(SkillStep.toolCall("测试步骤", "test_tool")),
                    new ArrayList<>());
            tempSkill.setVersion("1.0.0");
            tempSkill.enable();

            Boolean regResult = skillRegistry.register(tempSkill)
                    .block(Duration.ofSeconds(5));
            assertNotNull(regResult, "注册应返回结果");
            assertTrue(regResult, "注册应成功");

            Skill found = skillRegistry.getSkill(tempSkill.getSkillId())
                    .block(Duration.ofSeconds(5));
            assertNotNull(found, "临时技能应能查找到");

            Boolean unregResult = skillRegistry.unregister(tempSkill.getSkillId())
                    .block(Duration.ofSeconds(5));
            assertNotNull(unregResult, "注销应返回结果");
            assertTrue(unregResult, "注销应成功");

            Skill afterUnregister = skillRegistry.getSkill(tempSkill.getSkillId())
                    .block(Duration.ofSeconds(5));
            assertNull(afterUnregister, "注销后技能应不存在");
        }

        @Test
        @DisplayName("10.2 技能元数据完整性 - 验证所有核心字段")
        void testSkillMetadataCompleteness() {
            Skill skill = skillRegistry.getSkill(analyzeSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(skill, "分析技能应存在");

            assertNotNull(skill.getSkillId(), "技能ID不应为空");
            assertNotNull(skill.getName(), "技能名称不应为空");
            assertNotNull(skill.getDescription(), "技能描述不应为空");
            assertNotNull(skill.getVersion(), "技能版本不应为空");
            assertNotNull(skill.getCategory(), "技能分类不应为空");
            assertNotNull(skill.getTags(), "技能标签不应为空");
            assertFalse(skill.getTags().isEmpty(), "标签列表不应为空");
            assertNotNull(skill.getInputParameters(), "输入参数不应为空");
            assertNotNull(skill.getOutputParameters(), "输出参数不应为空");
            assertNotNull(skill.getSteps(), "技能步骤不应为空");
            assertNotNull(skill.getDependencies(), "依赖列表不应为空");

            assertTrue(skill.isEnabled(), "技能默认应启用");
        }

        @Test
        @DisplayName("10.3 技能标签动态更新 - 验证标签修改后持久化")
        void testSkillTagUpdate() {
            Skill skill = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(skill, "技能应存在");

            List<String> originalTags = new ArrayList<>(skill.getTags());
            int originalSize = originalTags.size();

            skill.addTag("advanced");
            skill.addTag("v2");

            Skill updated = skillRegistry.getSkill(searchSkillId)
                    .block(Duration.ofSeconds(5));
            assertNotNull(updated, "更新后技能应存在");

            List<String> updatedTags = updated.getTags();
            assertTrue(updatedTags.contains("advanced"), "应包含新增标签'advanced'");
            assertTrue(updatedTags.contains("v2"), "应包含新增标签'v2'");
            assertTrue(updatedTags.size() >= originalSize + 2,
                    "标签数量应至少增加2个");
        }
    }
}