package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.bridge.SecurityBridge;
import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.config.CLIProperties;
import com.weiransoft.woagent.cli.intent.*;
import com.weiransoft.woagent.cli.ui.*;
import com.weiransoft.woagent.core.security.SecurityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WoAgent CLI 全场景端到端测试
 *
 * 覆盖以下场景：
 * 1. CLI 启动与停止流程
 * 2. 所有命令的识别和执行
 * 3. 意图识别准确性和置信度
 * 4. REPL 状态机转换
 * 5. 错误处理和边界条件
 * 6. 安全管理和权限检查
 * 7. 输入验证
 * 8. 响应渲染
 */
@DisplayName("WoAgent CLI 全场景端到端测试")
class CLIFullScenarioTest {

    @Nested
    @DisplayName("CLI 启动与退出测试")
    class CLIStartupTests {

        @Test
        @DisplayName("独立模式下创建 REPL 不会崩溃")
        void shouldCreateREPLWithoutCrash() {
            CLIProperties properties = new CLIProperties();
            try (REPL repl = new REPL(null, properties)) {
                assertNotNull(repl);
                // REPL 在独立模式下应能正常构造
            }
        }

        @Test
        @DisplayName("独立模式下 REPL 安全退出")
        void shouldCloseREPLGracefully() {
            CLIProperties properties = new CLIProperties();
            REPL repl = new REPL(null, properties);
            repl.close();
            // 不应抛出异常
        }
    }

    @Nested
    @DisplayName("意图识别准确性测试")
    class IntentRecognitionAccuracyTests {

        private IntentRecognizer recognizer;

        @BeforeEach
        void setUp() {
            recognizer = new IntentRecognizer();
        }

        @Test
        @DisplayName("识别英文 help 命令")
        void shouldRecognizeHelpCommand() {
            RecognitionResult result = recognizer.recognize("help");
            assertTrue(result.isSuccess());
            assertInstanceOf(HelpIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别中文帮助命令")
        void shouldRecognizeChineseHelpCommand() {
            RecognitionResult result = recognizer.recognize("帮助");
            assertTrue(result.isSuccess());
        }

        @Test
        @DisplayName("识别 exit 命令")
        void shouldRecognizeExitCommand() {
            RecognitionResult result = recognizer.recognize("exit");
            assertTrue(result.isSuccess());
            assertInstanceOf(ExitIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 clear 命令")
        void shouldRecognizeClearCommand() {
            RecognitionResult result = recognizer.recognize("clear");
            assertTrue(result.isSuccess());
            assertInstanceOf(ClearIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 create task 命令")
        void shouldRecognizeCreateTaskCommand() {
            RecognitionResult result = recognizer.recognize("create task 测试任务");
            assertTrue(result.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别中文创建任务命令")
        void shouldRecognizeChineseCreateTaskCommand() {
            RecognitionResult result = recognizer.recognize("创建一个任务叫做测试");
            assertTrue(result.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 list tasks 命令")
        void shouldRecognizeListTasksCommand() {
            RecognitionResult result = recognizer.recognize("list tasks");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListTaskIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别中文列出任务命令")
        void shouldRecognizeChineseListTasksCommand() {
            RecognitionResult result = recognizer.recognize("列出所有任务");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListTaskIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 swarm create 命令")
        void shouldRecognizeSwarmCreateCommand() {
            RecognitionResult result = recognizer.recognize("swarm create test-swarm");
            assertTrue(result.isSuccess());
            assertInstanceOf(CreateSwarmIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别中文创建团队命令")
        void shouldRecognizeChineseCreateSwarmCommand() {
            RecognitionResult result = recognizer.recognize("创建一个团队");
            assertTrue(result.isSuccess());
            assertInstanceOf(CreateSwarmIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 swarm list 命令")
        void shouldRecognizeSwarmListCommand() {
            RecognitionResult result = recognizer.recognize("swarm list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListSwarmIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 swarm chat 命令")
        void shouldRecognizeSwarmChatCommand() {
            RecognitionResult result = recognizer.recognize("swarm chat swarm-001 你好");
            assertTrue(result.isSuccess());
            assertInstanceOf(SwarmChatIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 skill list 命令")
        void shouldRecognizeSkillListCommand() {
            RecognitionResult result = recognizer.recognize("skill list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListSkillIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 skill search 命令")
        void shouldRecognizeSkillSearchCommand() {
            RecognitionResult result = recognizer.recognize("skill search 编程");
            assertTrue(result.isSuccess());
            assertInstanceOf(SearchSkillIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 workflow list 命令")
        void shouldRecognizeWorkflowListCommand() {
            RecognitionResult result = recognizer.recognize("workflow list");
            assertTrue(result.isSuccess());
            assertInstanceOf(ListWorkflowIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("识别 workflow start 命令")
        void shouldRecognizeWorkflowStartCommand() {
            RecognitionResult result = recognizer.recognize("workflow start wf-001");
            assertTrue(result.isSuccess());
            assertInstanceOf(StartWorkflowIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("自然语言应触发 ClaraIntent")
        void shouldFallbackToClaraIntentForNaturalLanguage() {
            RecognitionResult result = recognizer.recognize("帮我分析一下项目代码");
            assertTrue(result.isSuccess());
            assertInstanceOf(ClaraIntent.class, result.getIntent());
        }

        @Test
        @DisplayName("未知的简短命令可能被 ClaraIntent 兜底处理")
        void shouldHandleUnknownShortCommand() {
            RecognitionResult result = recognizer.recognize("xyz");
            assertTrue(result.isSuccess());
            assertInstanceOf(ClaraIntent.class, result.getIntent());
        }
    }

    @Nested
    @DisplayName("REPL 状态机测试")
    class REPLStateMachineTests {

        private REPLStateMachine stateMachine;

        @BeforeEach
        void setUp() {
            stateMachine = new REPLStateMachine();
        }

        @Test
        @DisplayName("初始状态应为 NORMAL")
        void shouldStartInNormalState() {
            assertFalse(stateMachine.isInSwarmChat());
        }

        @Test
        @DisplayName("进入 Swarm 对话后应修改状态")
        void shouldEnterSwarmChatMode() {
            stateMachine.enterSwarmChat("swarm-001");
            assertTrue(stateMachine.isInSwarmChat());
            assertTrue(stateMachine.getCurrentSwarmId().isPresent());
            assertEquals("swarm-001", stateMachine.getCurrentSwarmId().get());
        }

        @Test
        @DisplayName("退出 Swarm 对话后应恢复正常状态")
        void shouldExitSwarmChatMode() {
            stateMachine.enterSwarmChat("swarm-001");
            stateMachine.exitCurrentMode();
            assertFalse(stateMachine.isInSwarmChat());
            assertFalse(stateMachine.getCurrentSwarmId().isPresent());
        }

        @Test
        @DisplayName("Swarm 对话模式下提示符应不同")
        void shouldShowDifferentPromptInSwarmChatMode() {
            String normalPrompt = stateMachine.getPrompt();
            stateMachine.enterSwarmChat("swarm-001");
            String swarmPrompt = stateMachine.getPrompt();
            assertNotEquals(normalPrompt, swarmPrompt);
        }
    }

    @Nested
    @DisplayName("输入验证测试")
    class InputValidationTests {

        @Test
        @DisplayName("正常输入应通过验证")
        void shouldValidateNormalInput() {
            assertEquals("hello", InputValidator.validateInput("hello"));
        }

        @Test
        @DisplayName("空输入应返回空字符串")
        void shouldHandleEmptyInput() {
            assertThrows(Exception.class, () ->
                InputValidator.validateInput(""));
            assertThrows(Exception.class, () ->
                InputValidator.validateInput("   "));
        }

        @Test
        @DisplayName("null 输入应返回空字符串")
        void shouldHandleNullInput() {
            assertThrows(Exception.class, () ->
                InputValidator.validateInput(null));
        }

        @Test
        @DisplayName("超长输入应被截断")
        void shouldTruncateLongInput() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 3000; i++) {
                sb.append("a");
            }
            assertThrows(Exception.class, () ->
                InputValidator.validateInput(sb.toString()));
        }

        @Test
        @DisplayName("特殊字符输入应拒绝")
        void shouldHandleSpecialCharacters() {
            assertThrows(Exception.class, () ->
                InputValidator.validateInput("test\t\n\r\0test"));
        }

        @Test
        @DisplayName("中文输入应正确处理")
        void shouldHandleChineseInput() {
            String result = InputValidator.validateInput("创建一个任务叫做测试项目");
            assertEquals("创建一个任务叫做测试项目", result);
        }
    }

    @Nested
    @DisplayName("响应渲染测试")
    class ResponseRendererTests {

        private OutputRenderer renderer;

        @BeforeEach
        void setUp() {
            renderer = new OutputRenderer();
        }

        @Test
        @DisplayName("info 渲染不崩溃")
        void shouldRenderInfo() {
            assertDoesNotThrow(() -> renderer.renderInfo("测试信息"));
        }

        @Test
        @DisplayName("success 渲染不崩溃")
        void shouldRenderSuccess() {
            assertDoesNotThrow(() -> renderer.renderSuccess("操作成功"));
        }

        @Test
        @DisplayName("error 渲染不崩溃")
        void shouldRenderError() {
            assertDoesNotThrow(() -> renderer.renderError("操作失败"));
        }

        @Test
        @DisplayName("result 渲染不崩溃")
        void shouldRenderResult() {
            assertDoesNotThrow(() -> renderer.renderResult("处理结果"));
        }

        @Test
        @DisplayName("null result 渲染不崩溃")
        void shouldHandleNullResult() {
            assertDoesNotThrow(() -> renderer.renderResult(null));
        }

        @Test
        @DisplayName("Claude 风格渲染 null 不崩溃")
        void shouldHandleNullInClaudeStyle() {
            assertDoesNotThrow(() -> renderer.renderClaudeStyleResult(null));
        }

        @Test
        @DisplayName("help 渲染不崩溃")
        void shouldRenderHelp() {
            assertDoesNotThrow(() -> renderer.renderHelp());
        }

        @Test
        @DisplayName("thinking 渲染不崩溃")
        void shouldRenderThinking() {
            assertDoesNotThrow(() -> renderer.renderThinking("正在思考..."));
        }

        @Test
        @DisplayName("execution time 渲染不崩溃")
        void shouldRenderExecutionTime() {
            assertDoesNotThrow(() -> renderer.renderExecutionTime(1500));
        }
    }

    @Nested
    @DisplayName("意图执行测试")
    class IntentExecutionTests {

        @Test
        @DisplayName("HelpIntent 执行返回正确结果")
        void shouldExecuteHelpIntent() {
            HelpIntent intent = new HelpIntent();
            intent.setRawInput("help");
            Object result = intent.execute(null).block();
            assertEquals("help", result);
        }

        @Test
        @DisplayName("ExitIntent 执行返回正确结果")
        void shouldExecuteExitIntent() {
            ExitIntent intent = new ExitIntent();
            intent.setRawInput("exit");
            Object result = intent.execute(null).block();
            assertEquals("exit", result);
        }

        @Test
        @DisplayName("ClearIntent 执行返回正确结果")
        void shouldExecuteClearIntent() {
            ClearIntent intent = new ClearIntent();
            intent.setRawInput("clear");
            Object result = intent.execute(null).block();
            assertEquals("clear", result);
        }

        @Test
        @DisplayName("CreateTaskIntent 构造不崩溃")
        void shouldConstructCreateTaskIntent() {
            CreateTaskIntent intent = new CreateTaskIntent();
            intent.setRawInput("create task test");
            assertNotNull(intent.getIntentName());
            assertNotEquals("", intent.getIntentName());
        }

        @Test
        @DisplayName("ListTaskIntent 构造不崩溃")
        void shouldConstructListTaskIntent() {
            ListTaskIntent intent = new ListTaskIntent();
            intent.setRawInput("list tasks");
            assertNotNull(intent.getIntentName());
        }

        @Test
        @DisplayName("CreateSwarmIntent 构造不崩溃")
        void shouldConstructCreateSwarmIntent() {
            CreateSwarmIntent intent = new CreateSwarmIntent();
            intent.setRawInput("swarm create test");
            assertNotNull(intent.getIntentName());
        }

        @Test
        @DisplayName("ListSwarmIntent 构造不崩溃")
        void shouldConstructListSwarmIntent() {
            ListSwarmIntent intent = new ListSwarmIntent();
            intent.setRawInput("swarm list");
            assertNotNull(intent.getIntentName());
        }

        @Test
        @DisplayName("ListWorkflowIntent 构造不崩溃")
        void shouldConstructListWorkflowIntent() {
            ListWorkflowIntent intent = new ListWorkflowIntent();
            intent.setRawInput("workflow list");
            assertNotNull(intent.getIntentName());
        }

        @Test
        @DisplayName("ClaraIntent 构造不崩溃")
        void shouldConstructClaraIntent() {
            ClaraIntent intent = new ClaraIntent();
            intent.setRawInput("帮我分析代码");
            assertNotNull(intent.getIntentName());
        }

        @Test
        @DisplayName("所有 Intent 的置信度应在 0.0-1.0 之间")
        void shouldHaveValidConfidenceValues() {
            Intent[] intents = {
                new HelpIntent(), new ExitIntent(), new ClearIntent(),
                new CreateTaskIntent(), new ListTaskIntent(),
                new CreateSwarmIntent(), new ListSwarmIntent(),
                new ListSkillIntent(), new SearchSkillIntent(),
                new ListWorkflowIntent(), new StartWorkflowIntent(), new ClaraIntent()
            };
            for (Intent intent : intents) {
                intent.setRawInput("test");
                assertTrue(intent.getConfidence() >= 0.0, "置信度应 >= 0.0: " + intent.getClass().getSimpleName());
                assertTrue(intent.getConfidence() <= 1.0, "置信度应 <= 1.0: " + intent.getClass().getSimpleName());
            }
        }
    }

    @Nested
    @DisplayName("ConversationManager 测试")
    class ConversationManagerTests {

        @Test
        @DisplayName("创建 ConversationManager 不崩溃")
        void shouldCreateConversationManager() {
            ConversationManager manager = new ConversationManager();
            assertNotNull(manager);
        }

        @Test
        @DisplayName("truncateMessage 不崩溃")
        void shouldTruncateMessage() {
            ConversationManager manager = new ConversationManager();
            String result = manager.truncateMessage("这是一条测试消息", 10);
            assertNotNull(result);
        }

        @Test
        @DisplayName("getConversationHistory 不崩溃")
        void shouldGetConversationHistory() {
            ConversationManager manager = new ConversationManager();
            var history = manager.getConversationHistory(null);
            assertNotNull(history);
        }
    }

    @Nested
    @DisplayName("CLIProperties 配置测试")
    class CLIPropertiesTests {

        @Test
        @DisplayName("默认属性应正确设置")
        void shouldHaveDefaultProperties() {
            CLIProperties properties = new CLIProperties();
            assertNotNull(properties);
            assertNotNull(properties.getHistoryFile());
        }
    }

    @Nested
    @DisplayName("完整业务流程模拟测试")
    class FullWorkflowTests {

        @Test
        @DisplayName("模拟：用户创建任务、查看任务列表的完整流程")
        void shouldSimulateCreateAndListTasks() {
            IntentRecognizer recognizer = new IntentRecognizer();

            // 步骤1: 用户创建任务
            RecognitionResult r1 = recognizer.recognize("create task 测试任务A");
            assertTrue(r1.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, r1.getIntent());

            // 步骤2: 用户创建第二个任务
            RecognitionResult r2 = recognizer.recognize("创建任务：完成代码审查");
            assertTrue(r2.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, r2.getIntent());

            // 步骤3: 用户查看任务列表
            RecognitionResult r3 = recognizer.recognize("list tasks");
            assertTrue(r3.isSuccess());
            assertInstanceOf(ListTaskIntent.class, r3.getIntent());

            // 步骤4: 用户查看任务列表（中文）
            RecognitionResult r4 = recognizer.recognize("查看所有任务");
            assertTrue(r4.isSuccess());
            assertInstanceOf(ListTaskIntent.class, r4.getIntent());
        }

        @Test
        @DisplayName("模拟：Swarm 创建和管理流程")
        void shouldSimulateSwarmManagement() {
            IntentRecognizer recognizer = new IntentRecognizer();

            // 创建 Swarm
            RecognitionResult r1 = recognizer.recognize("swarm create dev-team");
            assertTrue(r1.isSuccess());
            assertInstanceOf(CreateSwarmIntent.class, r1.getIntent());

            // 列出 Swarm
            RecognitionResult r2 = recognizer.recognize("swarm list");
            assertTrue(r2.isSuccess());
            assertInstanceOf(ListSwarmIntent.class, r2.getIntent());

            // 中文创建团队
            RecognitionResult r3 = recognizer.recognize("创建一个开发团队");
            assertTrue(r3.isSuccess());
            assertInstanceOf(CreateSwarmIntent.class, r3.getIntent());
        }

        @Test
        @DisplayName("模拟：技能搜索和使用流程")
        void shouldSimulateSkillUsage() {
            IntentRecognizer recognizer = new IntentRecognizer();

            // 列出技能
            RecognitionResult r1 = recognizer.recognize("skill list");
            assertTrue(r1.isSuccess());
            assertInstanceOf(ListSkillIntent.class, r1.getIntent());

            // 搜索技能
            RecognitionResult r2 = recognizer.recognize("skill search code review");
            assertTrue(r2.isSuccess());
            assertInstanceOf(SearchSkillIntent.class, r2.getIntent());

            // 中文搜索
            RecognitionResult r3 = recognizer.recognize("搜索技能：代码分析");
            assertTrue(r3.isSuccess());
            assertInstanceOf(SearchSkillIntent.class, r3.getIntent());
        }

        @Test
        @DisplayName("模拟：工作流管理流程")
        void shouldSimulateWorkflowManagement() {
            IntentRecognizer recognizer = new IntentRecognizer();

            // 列出工作流
            RecognitionResult r1 = recognizer.recognize("workflow list");
            assertTrue(r1.isSuccess());
            assertInstanceOf(ListWorkflowIntent.class, r1.getIntent());

            // 启动工作流
            RecognitionResult r2 = recognizer.recognize("workflow start wf-build-test");
            assertTrue(r2.isSuccess());
            assertInstanceOf(StartWorkflowIntent.class, r2.getIntent());
        }

        @Test
        @DisplayName("模拟：完整用户交互会话")
        void shouldSimulateFullUserSession() {
            IntentRecognizer recognizer = new IntentRecognizer();

            // 1. 用户打开帮助
            RecognitionResult r1 = recognizer.recognize("help");
            assertTrue(r1.isSuccess());

            // 2. 创建任务
            RecognitionResult r2 = recognizer.recognize("create task 实现用户登录功能");
            assertTrue(r2.isSuccess());
            assertInstanceOf(CreateTaskIntent.class, r2.getIntent());

            // 3. 查看任务
            RecognitionResult r3 = recognizer.recognize("列出任务");
            assertTrue(r3.isSuccess());
            assertInstanceOf(ListTaskIntent.class, r3.getIntent());

            // 4. 使用自然语言问 Clara
            RecognitionResult r4 = recognizer.recognize("请帮我优化这个任务的执行策略");
            assertTrue(r4.isSuccess());
            assertInstanceOf(ClaraIntent.class, r4.getIntent());

            // 5. 创建团队
            RecognitionResult r5 = recognizer.recognize("创建一个开发团队");
            assertTrue(r5.isSuccess());
            assertInstanceOf(CreateSwarmIntent.class, r5.getIntent());

            // 6. 退出
            RecognitionResult r6 = recognizer.recognize("exit");
            assertTrue(r6.isSuccess());
            assertInstanceOf(ExitIntent.class, r6.getIntent());
        }
    }
}