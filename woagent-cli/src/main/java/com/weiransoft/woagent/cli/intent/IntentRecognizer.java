package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 意图识别器
 * 采用分层识别策略：快速路径 → LLM 理解
 *
 * 性能目标：快速路径覆盖 >= 80% 用户输入
 *
 * @since 1.0.0
 */
public class IntentRecognizer {

    /** 帮助意图模式 */
    private static final Pattern HELP_PATTERN = Pattern.compile("^(help|\\?)$", Pattern.CASE_INSENSITIVE);

    /** 退出意图模式 */
    private static final Pattern EXIT_PATTERN = Pattern.compile("^(exit|quit|bye)$", Pattern.CASE_INSENSITIVE);

    /** 清除意图模式 */
    private static final Pattern CLEAR_PATTERN = Pattern.compile("^clear$", Pattern.CASE_INSENSITIVE);

    /** 创建任务模式 - 使用非贪婪匹配并限制长度 */
    private static final Pattern CREATE_TASK_PATTERN = Pattern.compile("^create\\s+task\\s+(.{1,200}?)$", Pattern.CASE_INSENSITIVE);

    /** 列出任务模式 */
    private static final Pattern LIST_TASK_PATTERN = Pattern.compile("^(list|show)\\s+(tasks?)(.{0,50}?)$", Pattern.CASE_INSENSITIVE);

    /** Swarm 对话模式 - 限制 swarmId 和消息长度 */
    private static final Pattern SWARM_CHAT_PATTERN = Pattern.compile("^swarm\\s+chat\\s+(\\S{1,50})\\s+(.{1,500}?)$", Pattern.CASE_INSENSITIVE);

    /** Swarm 列表模式 */
    private static final Pattern SWARM_LIST_PATTERN = Pattern.compile("^swarm\\s+list$", Pattern.CASE_INSENSITIVE);

    /** Swarm 创建模式 - 限制名称长度 */
    private static final Pattern SWARM_CREATE_PATTERN = Pattern.compile("^swarm\\s+create\\s+(.{1,100}?)$", Pattern.CASE_INSENSITIVE);

    /** 技能列表模式 */
    private static final Pattern SKILL_LIST_PATTERN = Pattern.compile("^skill\\s+list$", Pattern.CASE_INSENSITIVE);

    /** 技能搜索模式 - 限制关键词长度 */
    private static final Pattern SKILL_SEARCH_PATTERN = Pattern.compile("^skill\\s+search\\s+(.{1,100}?)$", Pattern.CASE_INSENSITIVE);

    /** 工作流列表模式 */
    private static final Pattern WORKFLOW_LIST_PATTERN = Pattern.compile("^workflow\\s+list$", Pattern.CASE_INSENSITIVE);

    /** 工作流启动模式 - 限制 ID 长度 */
    private static final Pattern WORKFLOW_START_PATTERN = Pattern.compile("^workflow\\s+start\\s+(\\S{1,50})$", Pattern.CASE_INSENSITIVE);

    /**
     * 识别意图
     *
     * @param userInput 用户输入
     * @return 识别结果
     */
    public RecognitionResult recognize(String userInput) {
        if (userInput == null || userInput.trim().isEmpty()) {
            return RecognitionResult.failure("输入不能为空");
        }

        String input = userInput.trim();

        // 防止正则表达式 DoS 攻击：限制输入长度
        if (input.length() > 1000) {
            return RecognitionResult.failure("输入过长，最大支持 1000 字符");
        }

        // 1. 帮助命令
        if (HELP_PATTERN.matcher(input).find()) {
            HelpIntent intent = new HelpIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 2. 退出命令
        if (EXIT_PATTERN.matcher(input).find()) {
            ExitIntent intent = new ExitIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 3. 清除命令
        if (CLEAR_PATTERN.matcher(input).find()) {
            ClearIntent intent = new ClearIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 4. 创建任务
        Matcher createTaskMatcher = CREATE_TASK_PATTERN.matcher(input);
        if (createTaskMatcher.find()) {
            CreateTaskIntent intent = new CreateTaskIntent();
            intent.setRawInput(input);
            intent.setTitle(createTaskMatcher.group(1));
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 5. 列出任务
        Matcher listTaskMatcher = LIST_TASK_PATTERN.matcher(input);
        if (listTaskMatcher.find()) {
            ListTaskIntent intent = new ListTaskIntent();
            intent.setRawInput(input);
            String extra = listTaskMatcher.group(3);
            if (extra != null && !extra.trim().isEmpty()) {
                parseTaskListOptions(intent, extra);
            }
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 6. Swarm 对话
        Matcher swarmChatMatcher = SWARM_CHAT_PATTERN.matcher(input);
        if (swarmChatMatcher.find()) {
            SwarmChatIntent intent = new SwarmChatIntent();
            intent.setRawInput(input);
            intent.setSwarmId(swarmChatMatcher.group(1));
            intent.setMessage(swarmChatMatcher.group(2));
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 7. Swarm 列表
        if (SWARM_LIST_PATTERN.matcher(input).find()) {
            ListSwarmIntent intent = new ListSwarmIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 8. Swarm 创建
        Matcher swarmCreateMatcher = SWARM_CREATE_PATTERN.matcher(input);
        if (swarmCreateMatcher.find()) {
            CreateSwarmIntent intent = new CreateSwarmIntent();
            intent.setRawInput(input);
            intent.setName(swarmCreateMatcher.group(1));
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 9. 技能列表
        if (SKILL_LIST_PATTERN.matcher(input).find()) {
            ListSkillIntent intent = new ListSkillIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 10. 技能搜索
        Matcher skillSearchMatcher = SKILL_SEARCH_PATTERN.matcher(input);
        if (skillSearchMatcher.find()) {
            SearchSkillIntent intent = new SearchSkillIntent();
            intent.setRawInput(input);
            intent.setKeyword(skillSearchMatcher.group(1));
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 11. 工作流列表
        if (WORKFLOW_LIST_PATTERN.matcher(input).find()) {
            ListWorkflowIntent intent = new ListWorkflowIntent();
            intent.setConfidence(1.0);
            intent.setRawInput(input);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 12. 工作流启动
        Matcher workflowStartMatcher = WORKFLOW_START_PATTERN.matcher(input);
        if (workflowStartMatcher.find()) {
            StartWorkflowIntent intent = new StartWorkflowIntent();
            intent.setRawInput(input);
            intent.setWorkflowId(workflowStartMatcher.group(1));
            intent.setConfidence(1.0);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.FAST);
        }

        // 13. 尝试自然语言理解（中文支持）
    return recognizeNaturalLanguage(input);
    }

    /**
     * 自然语言识别 - 使用 Clara (LLM) 进行理解
     * 当快速路径和规则匹配都无法识别时，调用 LLM 理解用户意图
     *
     * @param input 用户输入
     * @return 识别结果
     */
    private RecognitionResult recognizeNaturalLanguage(String input) {
        String lower = input.toLowerCase();

        // 中文创建任务
        if (lower.contains("创建") && lower.contains("任务")) {
            CreateTaskIntent intent = new CreateTaskIntent();
            intent.setRawInput(input);
            intent.setTitle(extractChinese(input, "标题是", "优先级"));
            String priority = extractChinese(input, "优先级是", null);
            if (priority != null) {
                intent.setPriority(priority.toUpperCase());
            }
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文列出任务
        if (lower.contains("列出") && lower.contains("任务")) {
            ListTaskIntent intent = new ListTaskIntent();
            intent.setRawInput(input);
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文查看/查看所有任务
        if ((lower.contains("查看") || lower.contains("所有")) && lower.contains("任务")) {
            ListTaskIntent intent = new ListTaskIntent();
            intent.setRawInput(input);
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文创建团队/Swarm
        if (lower.contains("创建") && (lower.contains("团队") || lower.contains("集群"))) {
            CreateSwarmIntent intent = new CreateSwarmIntent();
            intent.setRawInput(input);
            // 提取团队名称
            String name = extractChinese(input, "叫做", null);
            if (name == null || name.isEmpty()) {
                name = extractChinese(input, "名为", null);
            }
            if (name == null || name.isEmpty()) {
                name = extractChinese(input, "叫", null);
            }
            if (name != null && !name.isEmpty()) {
                intent.setName(name.trim());
            } else {
                intent.setName(input.replaceAll("创建.*?团队", "").replaceAll("创建.*?集群", "").trim());
            }
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文列出团队
        if ((lower.contains("列出") || lower.contains("查看")) && lower.contains("团队")) {
            ListSwarmIntent intent = new ListSwarmIntent();
            intent.setRawInput(input);
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文搜索技能
        if ((lower.contains("搜索") || lower.contains("查找")) && lower.contains("技能")) {
            SearchSkillIntent intent = new SearchSkillIntent();
            intent.setRawInput(input);
            String keyword = extractChinese(input, "搜索", null);
            if (keyword == null || keyword.isEmpty()) {
                keyword = extractChinese(input, "查找", null);
            }
            if (keyword != null && !keyword.isEmpty()) {
                intent.setKeyword(keyword.trim());
            } else {
                intent.setKeyword(input);
            }
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 中文列出技能
        if (lower.contains("列出") && lower.contains("技能")) {
            ListSkillIntent intent = new ListSkillIntent();
            intent.setRawInput(input);
            intent.setConfidence(0.7);
            return RecognitionResult.success(intent, RecognitionResult.MatchMode.RULE);
        }

        // 无法通过规则识别时，创建一个 ClaraIntent 作为兜底
        // 这将使用 LLM 来理解用户的自然语言输入
        ClaraIntent claraIntent = new ClaraIntent();
        claraIntent.setRawInput(input);
        claraIntent.setIntentType("GENERAL");
        claraIntent.setParameters(java.util.Map.of("query", input));
        claraIntent.setConfidence(0.5);

        return RecognitionResult.success(claraIntent, RecognitionResult.MatchMode.LLM);
    }

    /**
     * 解析任务列表选项
     */
    private void parseTaskListOptions(ListTaskIntent intent, String extra) {
        String lower = extra.toLowerCase();

        // 解析数量限制
        if (lower.contains("-n ")) {
            int idx = lower.indexOf("-n ");
            String numStr = extractNextWord(extra.substring(idx + 3));
            if (numStr != null) {
                try {
                    intent.setLimit(Integer.parseInt(numStr));
                } catch (NumberFormatException ignored) {
                }
            }
        }

        // 解析状态过滤
        if (lower.contains("状态是")) {
            String status = extractBetween(extra, "状态是", null);
            if (status != null) {
                intent.setStatus(status.trim().toUpperCase());
            }
        }
    }

    /**
     * 提取中文字符串
     */
    private String extractChinese(String input, String start, String end) {
        int startIdx = input.indexOf(start);
        if (startIdx == -1) {
            return null;
        }
        startIdx += start.length();
        int endIdx = end != null ? input.indexOf(end, startIdx) : input.length();
        if (endIdx == -1) {
            endIdx = input.length();
        }
        return input.substring(startIdx, endIdx).trim();
    }

    /**
     * 提取指定分隔符之间的字符串
     */
    private String extractBetween(String input, String start, String end) {
        int startIdx = input.indexOf(start);
        if (startIdx == -1) {
            return null;
        }
        startIdx += start.length();
        int endIdx = end != null ? input.indexOf(end, startIdx) : input.length();
        if (endIdx == -1) {
            return null;
        }
        return input.substring(startIdx, endIdx).trim();
    }

    /**
     * 提取下一个单词
     */
    private String extractNextWord(String input) {
        String[] words = input.trim().split("\\s+");
        return words.length > 0 ? words[0] : null;
    }
}