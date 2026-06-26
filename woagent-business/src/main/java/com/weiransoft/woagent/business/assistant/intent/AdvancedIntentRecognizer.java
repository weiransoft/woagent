package com.weiransoft.woagent.business.assistant.intent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 高级意图识别器
 * 能够更准确地识别用户意图和提取关键信息
 */
public class AdvancedIntentRecognizer {

    /**
     * 意图模式库
     */
    private final Map<IntentType, List<Pattern>> intentPatterns;

    /**
     * 意图参数提取器
     */
    private final Map<IntentType, List<ParameterExtractor>> parameterExtractors;

    /**
     * 构造方法
     */
    public AdvancedIntentRecognizer() {
        this.intentPatterns = new HashMap<>();
        this.parameterExtractors = new HashMap<>();
        initializePatterns();
    }

    /**
     * 初始化意图模式
     */
    private void initializePatterns() {
        // 初始化创建团队意图模式
        List<Pattern> createTeamPatterns = new ArrayList<>();
        createTeamPatterns.add(Pattern.compile("创建.*团队", Pattern.CASE_INSENSITIVE));
        createTeamPatterns.add(Pattern.compile("搭建.*团队", Pattern.CASE_INSENSITIVE));
        createTeamPatterns.add(Pattern.compile("组建.*团队", Pattern.CASE_INSENSITIVE));
        createTeamPatterns.add(Pattern.compile("建立.*团队", Pattern.CASE_INSENSITIVE));
        createTeamPatterns.add(Pattern.compile("设置.*团队", Pattern.CASE_INSENSITIVE));
        intentPatterns.put(IntentType.CREATE_TEAM, createTeamPatterns);

        // 初始化创建工作流意图模式
        List<Pattern> createWorkflowPatterns = new ArrayList<>();
        createWorkflowPatterns.add(Pattern.compile("创建.*工作流", Pattern.CASE_INSENSITIVE));
        createWorkflowPatterns.add(Pattern.compile("设置.*工作流", Pattern.CASE_INSENSITIVE));
        createWorkflowPatterns.add(Pattern.compile("配置.*工作流", Pattern.CASE_INSENSITIVE));
        createWorkflowPatterns.add(Pattern.compile("建立.*工作流", Pattern.CASE_INSENSITIVE));
        createWorkflowPatterns.add(Pattern.compile("创建.*流程", Pattern.CASE_INSENSITIVE));
        intentPatterns.put(IntentType.CREATE_WORKFLOW, createWorkflowPatterns);

        // 初始化执行任务意图模式
        List<Pattern> executeTaskPatterns = new ArrayList<>();
        executeTaskPatterns.add(Pattern.compile("执行.*任务", Pattern.CASE_INSENSITIVE));
        executeTaskPatterns.add(Pattern.compile("完成.*任务", Pattern.CASE_INSENSITIVE));
        executeTaskPatterns.add(Pattern.compile("处理.*任务", Pattern.CASE_INSENSITIVE));
        executeTaskPatterns.add(Pattern.compile("执行.*工作", Pattern.CASE_INSENSITIVE));
        executeTaskPatterns.add(Pattern.compile("完成.*工作", Pattern.CASE_INSENSITIVE));
        intentPatterns.put(IntentType.EXECUTE_TASK, executeTaskPatterns);

        // 初始化分析评估意图模式
        List<Pattern> analyzePatterns = new ArrayList<>();
        analyzePatterns.add(Pattern.compile("分析.*数据", Pattern.CASE_INSENSITIVE));
        analyzePatterns.add(Pattern.compile("评估.*结果", Pattern.CASE_INSENSITIVE));
        analyzePatterns.add(Pattern.compile("分析.*需求", Pattern.CASE_INSENSITIVE));
        analyzePatterns.add(Pattern.compile("评估.*项目", Pattern.CASE_INSENSITIVE));
        analyzePatterns.add(Pattern.compile("分析.*情况", Pattern.CASE_INSENSITIVE));
        intentPatterns.put(IntentType.ANALYZE, analyzePatterns);

        // 初始化参数提取器
        initializeParameterExtractors();
    }

    /**
     * 初始化参数提取器
     */
    private void initializeParameterExtractors() {
        // 创建团队参数提取器
        List<ParameterExtractor> createTeamExtractors = new ArrayList<>();
        createTeamExtractors.add(new ParameterExtractor("teamName", Pattern.compile("团队名称.*为(.*?)(?=，|。|$)")));
        createTeamExtractors.add(new ParameterExtractor("teamSize", Pattern.compile("团队人数.*?(\\d+)", Pattern.CASE_INSENSITIVE)));
        createTeamExtractors.add(new ParameterExtractor("teamDescription", Pattern.compile("团队描述.*为(.*?)(?=，|。|$)")));
        parameterExtractors.put(IntentType.CREATE_TEAM, createTeamExtractors);

        // 创建工作流参数提取器
        List<ParameterExtractor> createWorkflowExtractors = new ArrayList<>();
        createWorkflowExtractors.add(new ParameterExtractor("workflowName", Pattern.compile("工作流名称.*为(.*?)(?=，|。|$)")));
        createWorkflowExtractors.add(new ParameterExtractor("workflowDescription", Pattern.compile("工作流描述.*为(.*?)(?=，|。|$)")));
        createWorkflowExtractors.add(new ParameterExtractor("phases", Pattern.compile("包含.*?(\\d+).*?阶段", Pattern.CASE_INSENSITIVE)));
        parameterExtractors.put(IntentType.CREATE_WORKFLOW, createWorkflowExtractors);

        // 执行任务参数提取器
        List<ParameterExtractor> executeTaskExtractors = new ArrayList<>();
        executeTaskExtractors.add(new ParameterExtractor("taskName", Pattern.compile("任务名称.*为(.*?)(?=，|。|$)")));
        executeTaskExtractors.add(new ParameterExtractor("taskDescription", Pattern.compile("任务描述.*为(.*?)(?=，|。|$)")));
        executeTaskExtractors.add(new ParameterExtractor("taskPriority", Pattern.compile("优先级.*为(.*?)(?=，|。|$)")));
        parameterExtractors.put(IntentType.EXECUTE_TASK, executeTaskExtractors);

        // 分析评估参数提取器
        List<ParameterExtractor> analyzeExtractors = new ArrayList<>();
        analyzeExtractors.add(new ParameterExtractor("analysisType", Pattern.compile("分析类型.*为(.*?)(?=，|。|$)")));
        analyzeExtractors.add(new ParameterExtractor("analysisDepth", Pattern.compile("分析深度.*为(.*?)(?=，|。|$)")));
        analyzeExtractors.add(new ParameterExtractor("analysisTarget", Pattern.compile("分析.*?(.*?)(?=的数据|的结果|的需求|$)")));
        parameterExtractors.put(IntentType.ANALYZE, analyzeExtractors);
    }

    /**
     * 识别用户意图
     * 
     * @param userRequest 用户请求
     * @return 用户意图
     */
    public UserIntent recognize(String userRequest) {
        if (userRequest == null || userRequest.trim().isEmpty()) {
            return new UserIntent(IntentType.GENERAL, "通用请求");
        }

        // 遍历所有意图类型，寻找匹配的意图
        for (Map.Entry<IntentType, List<Pattern>> entry : intentPatterns.entrySet()) {
            IntentType intentType = entry.getKey();
            List<Pattern> patterns = entry.getValue();

            for (Pattern pattern : patterns) {
                Matcher matcher = pattern.matcher(userRequest);
                if (matcher.find()) {
                    // 创建意图对象
                    UserIntent intent = new UserIntent(intentType, intentType.getDescription());
                    
                    // 提取参数
                    extractParameters(userRequest, intentType, intent);
                    
                    return intent;
                }
            }
        }

        // 默认返回通用请求意图
        return new UserIntent(IntentType.GENERAL, "通用请求");
    }

    /**
     * 提取参数
     * 
     * @param userRequest 用户请求
     * @param intentType 意图类型
     * @param intent 用户意图
     */
    private void extractParameters(String userRequest, IntentType intentType, UserIntent intent) {
        List<ParameterExtractor> extractors = parameterExtractors.get(intentType);
        if (extractors != null) {
            for (ParameterExtractor extractor : extractors) {
                Matcher matcher = extractor.getPattern().matcher(userRequest);
                if (matcher.find()) {
                    String value = matcher.group(1).trim();
                    intent.addParameter(extractor.getParameterName(), value);
                }
            }
        }
    }

    /**
     * 参数提取器
     */
    private static class ParameterExtractor {
        private final String parameterName;
        private final Pattern pattern;

        public ParameterExtractor(String parameterName, Pattern pattern) {
            this.parameterName = parameterName;
            this.pattern = pattern;
        }

        public String getParameterName() {
            return parameterName;
        }

        public Pattern getPattern() {
            return pattern;
        }
    }

    /**
     * 意图类型
     */
    public enum IntentType {
        CREATE_TEAM("创建团队"),
        CREATE_WORKFLOW("创建工作流"),
        EXECUTE_TASK("执行任务"),
        ANALYZE("分析评估"),
        GENERAL("通用请求");

        private final String description;

        IntentType(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 用户意图
     */
    public static class UserIntent {
        private final IntentType type;
        private final String description;
        private final Map<String, Object> parameters;

        public UserIntent(IntentType type, String description) {
            this.type = type;
            this.description = description;
            this.parameters = new HashMap<>();
        }

        public IntentType getType() {
            return type;
        }

        public String getDescription() {
            return description;
        }

        public Map<String, Object> getParameters() {
            return parameters;
        }

        public void addParameter(String key, Object value) {
            parameters.put(key, value);
        }

        public Object getParameter(String key) {
            return parameters.get(key);
        }

        public boolean hasParameter(String key) {
            return parameters.containsKey(key);
        }

        @Override
        public String toString() {
            return "UserIntent{" +
                    "type=" + type +
                    ", description='" + description + '\'' +
                    ", parameters=" + parameters +
                    '}';
        }
    }
}
