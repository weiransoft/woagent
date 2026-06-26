package com.weiransoft.woagent.cli.intent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Intent 执行流程测试（纯源码测试）
 *
 * 测试不需要 ServiceBridge 的 Intent 执行路径，
 * 以及所有 Intent 的识别和构造验证。
 */
@DisplayName("Intent 执行流程测试")
class IntentExecutionTest {

    private IntentRecognizer recognizer;

    @BeforeEach
    void setUp() {
        recognizer = new IntentRecognizer();
    }

    // ================================================================
    // HelpIntent / ExitIntent / ClearIntent（不需要 ServiceBridge）
    // ================================================================
    @Nested
    @DisplayName("无需 ServiceBridge 的 Intent 执行")
    class ServiceIndependentIntentExecution {

        @Test
        @DisplayName("HelpIntent 执行返回 'help'")
        void shouldExecuteHelpIntentWithoutBridge() {
            HelpIntent intent = new HelpIntent();
            intent.setRawInput("help");

            Object result = intent.execute(null).block();
            assertEquals("help", result);
        }

        @Test
        @DisplayName("ExitIntent 执行返回 'exit'")
        void shouldExecuteExitIntentWithoutBridge() {
            ExitIntent intent = new ExitIntent();
            intent.setRawInput("exit");

            Object result = intent.execute(null).block();
            assertEquals("exit", result);
        }

        @Test
        @DisplayName("ClearIntent 执行返回 'clear'")
        void shouldExecuteClearIntentWithoutBridge() {
            ClearIntent intent = new ClearIntent();
            intent.setRawInput("clear");

            Object result = intent.execute(null).block();
            assertEquals("clear", result);
        }

        @Test
        @DisplayName("所有独立 Intent 都有正确的 intentName")
        void shouldHaveCorrectIntentNames() {
            assertEquals("help", new HelpIntent().getIntentName());
            assertEquals("exit", new ExitIntent().getIntentName());
            assertEquals("clear", new ClearIntent().getIntentName());
        }
    }

    // ================================================================
    // 完整识别 → 构造 → 验证流程（所有 Intent 类型）
    // ================================================================
    @Nested
    @DisplayName("全部 Intent 识别和构造验证")
    class FullRecognitionFlow {

        @Test
        @DisplayName("CreateTaskIntent 识别并正确设置标题")
        void shouldRecognizeAndConstructCreateTask() {
            RecognitionResult result = recognizer.recognize("create task 紧急修复登录bug");

            assertTrue(result.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, result.getIntent());

            CreateTaskIntent intent = (CreateTaskIntent) result.getIntent();
            assertEquals("create_task", intent.getIntentName());
            assertEquals("紧急修复登录bug", intent.getTitle());
            assertEquals(1.0, intent.getConfidence());
            assertNotNull(intent.getRawInput());
        }

        @Test
        @DisplayName("CreateTaskIntent 带长标题正常处理")
        void shouldHandleCreateTaskWithLongTitle() {
            RecognitionResult result = recognizer.recognize(
                "create task 这是一条非常长的任务标题用来测试系统的正确处理能力");

            assertTrue(result.isSuccess());
            CreateTaskIntent intent = (CreateTaskIntent) result.getIntent();
            assertNotNull(intent.getTitle());
            assertFalse(intent.getTitle().isEmpty());
        }

        @Test
        @DisplayName("CreateTaskIntent 包含特殊字符的标题")
        void shouldHandleSpecialCharsInTitle() {
            RecognitionResult result = recognizer.recognize(
                "create task Bug修复: NullPointerException @ line.42");

            assertTrue(result.isSuccess());
            CreateTaskIntent intent = (CreateTaskIntent) result.getIntent();
            assertTrue(intent.getTitle().contains("NullPointerException"));
        }

        @Test
        @DisplayName("CreateTaskIntent validate 空标题抛异常")
        void shouldValidateEmptyTitle() {
            CreateTaskIntent intent = new CreateTaskIntent();
            intent.setTitle("");

            assertThrows(IllegalArgumentException.class, intent::validate);
        }

        @Test
        @DisplayName("CreateTaskIntent validate 正常标题通过")
        void shouldValidateValidTitle() {
            CreateTaskIntent intent = new CreateTaskIntent();
            intent.setTitle("测试任务");

            assertDoesNotThrow(intent::validate);
            assertEquals(intent, intent.validate());
        }

        @Test
        @DisplayName("ListTaskIntent 识别并正确解析参数")
        void shouldRecognizeListTaskWithLimitAndStatus() {
            RecognitionResult result = recognizer.recognize("list tasks -n 20");

            assertTrue(result.isSuccess());
            ListTaskIntent intent = (ListTaskIntent) result.getIntent();
            assertEquals("list_task", intent.getIntentName());
            assertEquals(20, intent.getLimit());

            // 不带 -n 参数时使用默认值 10
            RecognitionResult defaultResult = recognizer.recognize("list tasks");
            ListTaskIntent defaultIntent = (ListTaskIntent) defaultResult.getIntent();
            assertEquals(10, defaultIntent.getLimit());
        }

        @Test
        @DisplayName("SwarmChatIntent 识别并正确解析参数")
        void shouldRecognizeSwarmChat() {
            RecognitionResult result = recognizer.recognize(
                "swarm chat swarm-abc 大家好，开始今天的任务");

            assertTrue(result.isSuccess());
            SwarmChatIntent intent = (SwarmChatIntent) result.getIntent();
            assertEquals("swarm_chat", intent.getIntentName());
            assertEquals("swarm-abc", intent.getSwarmId());
            assertEquals("大家好，开始今天的任务", intent.getMessage());
        }

        @Test
        @DisplayName("SwarmChatIntent validate 空 SwarmId 抛异常")
        void shouldValidateEmptySwarmId() {
            SwarmChatIntent intent = new SwarmChatIntent();
            intent.setSwarmId(null);
            assertThrows(IllegalArgumentException.class, intent::validate);

            intent.setSwarmId("");
            assertThrows(IllegalArgumentException.class, intent::validate);

            intent.setSwarmId("   ");
            assertThrows(IllegalArgumentException.class, intent::validate);
        }

        @Test
        @DisplayName("CreateSwarmIntent 识别并正确设置名称")
        void shouldRecognizeCreateSwarm() {
            RecognitionResult result = recognizer.recognize("swarm create 数据分析团队");

            assertTrue(result.isSuccess());
            CreateSwarmIntent intent = (CreateSwarmIntent) result.getIntent();
            assertEquals("create_swarm", intent.getIntentName());
            assertEquals("数据分析团队", intent.getName());
        }

        @Test
        @DisplayName("ListSwarmIntent 识别正确")
        void shouldRecognizeListSwarm() {
            RecognitionResult result = recognizer.recognize("swarm list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListSwarmIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("SearchSkillIntent 识别并设置关键词")
        void shouldRecognizeSearchSkill() {
            RecognitionResult result = recognizer.recognize("skill search java开发");

            assertTrue(result.isSuccess());
            SearchSkillIntent intent = (SearchSkillIntent) result.getIntent();
            assertEquals("search_skill", intent.getIntentName());
            assertEquals("java开发", intent.getKeyword());
        }

        @Test
        @DisplayName("ListSkillIntent 识别正确")
        void shouldRecognizeListSkill() {
            RecognitionResult result = recognizer.recognize("skill list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListSkillIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("StartWorkflowIntent 识别并设置 workflowId")
        void shouldRecognizeStartWorkflow() {
            RecognitionResult result = recognizer.recognize("workflow start my-custom-workflow-001");

            assertTrue(result.isSuccess());
            StartWorkflowIntent intent = (StartWorkflowIntent) result.getIntent();
            assertEquals("start_workflow", intent.getIntentName());
            assertEquals("my-custom-workflow-001", intent.getWorkflowId());
        }

        @Test
        @DisplayName("ListWorkflowIntent 识别正确")
        void shouldRecognizeListWorkflow() {
            RecognitionResult result = recognizer.recognize("workflow list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListWorkflowIntent.class, result.getIntent());
        }
    }

    // ================================================================
    // 匹配模式验证
    // ================================================================
    @Nested
    @DisplayName("匹配模式（FAST/RULE/LLM）验证")
    class MatchModeVerification {

        @Test
        @DisplayName("已知命令走 FAST 路径")
        void shouldUseFastPathForKnownCommands() {
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("help").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("exit").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("clear").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("create task 测试").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("list tasks").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("swarm list").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("skill list").getMatchMode());
            assertEquals(RecognitionResult.MatchMode.FAST,
                recognizer.recognize("workflow list").getMatchMode());
        }

        @Test
        @DisplayName("中文自然语言走 RULE 路径")
        void shouldUseRulePathForChinese() {
            RecognitionResult result = recognizer.recognize("帮我创建一个任务，标题是测试");
            assertEquals(RecognitionResult.MatchMode.RULE, result.getMatchMode());
        }

        @Test
        @DisplayName("完全未知命令走 LLM 路径并返回 ClaraIntent")
        void shouldUseLLMPathForUnknownCommand() {
            RecognitionResult result = recognizer.recognize(
                "请帮我分析这份配置文件中所有的性能瓶颈");

            assertEquals(RecognitionResult.MatchMode.LLM, result.getMatchMode());
            assertInstanceOf(ClaraIntent.class, result.getIntent());

            ClaraIntent claraIntent = (ClaraIntent) result.getIntent();
            assertEquals("GENERAL", claraIntent.getIntentType());
            assertEquals(0.5, claraIntent.getConfidence());
            assertTrue(claraIntent.getParameters().containsKey("query"));
        }
    }

    // ================================================================
    // ClaraIntent 构造验证
    // ================================================================
    @Nested
    @DisplayName("ClaraIntent 构造和属性")
    class ClaraIntentConstruction {

        @Test
        @DisplayName("ClaraIntent 基本属性设置")
        void shouldSetClaraIntentProperties() {
            ClaraIntent intent = new ClaraIntent();
            intent.setRawInput("帮我处理文件");
            intent.setIntentType("CREATE_TASK");
            intent.setConfidence(0.9);
            intent.setParameters(java.util.Map.of("title", "处理文件"));

            assertEquals("Clara", intent.getIntentName());
            assertEquals("CREATE_TASK", intent.getIntentType());
            assertEquals(0.9, intent.getConfidence());
            assertEquals("帮我处理文件", intent.getRawInput());
            assertEquals("处理文件", intent.getParameters().get("title"));
        }

        @Test
        @DisplayName("ClaraIntent 默认参数为 null，可手动设置")
        void shouldHaveNullableDefaultParameters() {
            ClaraIntent intent = new ClaraIntent();
            // 默认未设置参数时返回 null
            assertNull(intent.getParameters());

            // 手动设置参数后正常返回
            intent.setParameters(java.util.Map.of("key", "value"));
            assertNotNull(intent.getParameters());
            assertEquals(1, intent.getParameters().size());
        }
    }
}
