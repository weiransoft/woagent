package com.weiransoft.woagent.core.prompt;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prompt 优化器
 * 负责智能压缩和优化 Prompt，实现上下文工程
 * 
 * 核心功能：
 * 1. 任务分析 - 自动识别任务类型
 * 2. 压缩级别确定 - 根据任务类型选择压缩策略
 * 3. 组件选择 - 选择合适的 Prompt 组件
 * 4. Token 预算控制 - 精确控制各组件的 Token 分配
 */
@Component
public class PromptOptimizer {

    private static final Logger log = LoggerFactory.getLogger(PromptOptimizer.class);

    /**
     * 任务类型识别模式
     */
    private static final Pattern CODE_PATTERN = Pattern.compile("(代码|code|编程|实现|函数|class|def |public |private )", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREATIVE_PATTERN = Pattern.compile("(写|创作|生成|故事|文章|诗歌|创意)", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUICK_PATTERN = Pattern.compile("^(什么|什么是|怎么|如何|为什么|谁|哪|多少|几点|几号).{0,20}[？?]?$");
    private static final Pattern COMPLEX_PATTERN = Pattern.compile("(分析|设计|架构|重构|优化|系统|完整|详细|步骤)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ORCHESTRATOR_PATTERN = Pattern.compile("(协调|编排|多个|智能体|agent|workflow|工作流)", Pattern.CASE_INSENSITIVE);

    /**
     * Token 预算管理器
     */
    private final TokenBudgetManager budgetManager;

    /**
     * Prompt 缓存
     */
    private final PromptCache promptCache;

    /**
     * LLM 服务管理器
     */
    private final LLMServiceManager llmServiceManager;

    /**
     * 构造函数
     */
    public PromptOptimizer(TokenBudgetManager budgetManager, 
                          PromptCache promptCache,
                          LLMServiceManager llmServiceManager) {
        this.budgetManager = budgetManager;
        this.promptCache = promptCache;
        this.llmServiceManager = llmServiceManager;
        log.info("PromptOptimizer 初始化完成");
    }

    /**
     * 分析任务类型
     * @param userMessage 用户消息
     * @param context 上下文信息
     * @return 任务类型
     */
    public TaskType analyzeTaskType(String userMessage, Map<String, Object> context) {
        if (userMessage == null || userMessage.isEmpty()) {
            return TaskType.STANDARD;
        }

        // 检查是否为快速查询
        if (QUICK_PATTERN.matcher(userMessage).matches()) {
            return TaskType.QUICK;
        }

        // 检查是否为编排任务
        if (ORCHESTRATOR_PATTERN.matcher(userMessage).find()) {
            return TaskType.ORCHESTRATOR;
        }

        // 检查是否为复杂任务
        if (COMPLEX_PATTERN.matcher(userMessage).find()) {
            return TaskType.COMPLEX;
        }

        // 检查是否为技术任务
        if (CODE_PATTERN.matcher(userMessage).find()) {
            return TaskType.TECHNICAL;
        }

        // 检查是否为创意任务
        if (CREATIVE_PATTERN.matcher(userMessage).find()) {
            return TaskType.CREATIVE;
        }

        // 检查上下文中的工具调用
        if (context != null && context.containsKey("toolCount")) {
            int toolCount = (int) context.get("toolCount");
            if (toolCount == 1) {
                return TaskType.SIMPLE;
            } else if (toolCount > 1) {
                return TaskType.COMPLEX;
            }
        }

        // 检查消息长度
        int estimatedTokens = estimateTokens(userMessage);
        if (estimatedTokens < 50) {
            return TaskType.QUICK;
        } else if (estimatedTokens < 200) {
            return TaskType.SIMPLE;
        } else if (estimatedTokens > 1000) {
            return TaskType.COMPLEX;
        }

        return TaskType.STANDARD;
    }

    /**
     * 优化 Prompt
     * @param systemPrompt 系统提示词
     * @param userMessage 用户消息
     * @param context 上下文信息
     * @return 优化后的 Prompt 结果
     */
    public Mono<OptimizedPrompt> optimize(String systemPrompt, String userMessage, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            // 1. 分析任务类型
            TaskType taskType = analyzeTaskType(userMessage, context);
            log.debug("任务类型分析: {}", taskType);

            // 2. 获取预算分配
            TokenBudgetManager.BudgetAllocation budget = budgetManager.getBudgetAllocation(taskType).block();

            // 3. 确定压缩级别
            TaskType.CompressionLevel compressionLevel = determineCompressionLevel(taskType, budget);

            // 4. 构建优化后的消息列表
            List<Message> messages = new ArrayList<>();

            // 5. 优化系统提示词
            String optimizedSystemPrompt = optimizeSystemPrompt(systemPrompt, budget.getSystemPromptTokens(), compressionLevel);
            if (optimizedSystemPrompt != null && !optimizedSystemPrompt.isEmpty()) {
                messages.add(new SystemMessage(optimizedSystemPrompt));
            }

            // 6. 优化用户消息
            String optimizedUserMessage = optimizeUserMessage(userMessage, budget.getConversationHistoryTokens(), compressionLevel);
            messages.add(new UserMessage(optimizedUserMessage));

            // 7. 计算实际 Token 使用
            int actualTokens = estimateTokens(optimizedSystemPrompt) + estimateTokens(optimizedUserMessage);

            // 8. 构建结果
            OptimizedPrompt result = new OptimizedPrompt();
            result.setMessages(messages);
            result.setTaskType(taskType);
            result.setCompressionLevel(compressionLevel);
            result.setBudget(budget);
            result.setActualTokens(actualTokens);
            result.setSystemPrompt(optimizedSystemPrompt);
            result.setUserMessage(optimizedUserMessage);

            log.debug("Prompt 优化完成: taskType={}, compressionLevel={}, actualTokens={}", 
                    taskType, compressionLevel, actualTokens);

            return result;
        });
    }

    /**
     * 确定压缩级别
     */
    private TaskType.CompressionLevel determineCompressionLevel(TaskType taskType, 
                                                                 TokenBudgetManager.BudgetAllocation budget) {
        // 使用任务类型的默认压缩级别
        TaskType.CompressionLevel defaultLevel = taskType.getDefaultCompressionLevel();

        // 根据预算使用情况调整
        if (budget != null) {
            int totalBudget = budget.getMaxTokens();
            if (totalBudget < 2000) {
                // 预算紧张，使用更激进的压缩
                return TaskType.CompressionLevel.AGGRESSIVE;
            } else if (totalBudget < 4000 && defaultLevel.ordinal() < TaskType.CompressionLevel.MODERATE.ordinal()) {
                return TaskType.CompressionLevel.MODERATE;
            }
        }

        return defaultLevel;
    }

    /**
     * 优化系统提示词
     */
    private String optimizeSystemPrompt(String systemPrompt, int budget, 
                                        TaskType.CompressionLevel compressionLevel) {
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            return null;
        }

        int currentTokens = estimateTokens(systemPrompt);
        if (currentTokens <= budget) {
            return systemPrompt;
        }

        // 根据压缩级别进行压缩
        return compressText(systemPrompt, budget, compressionLevel);
    }

    /**
     * 优化用户消息
     */
    private String optimizeUserMessage(String userMessage, int budget,
                                       TaskType.CompressionLevel compressionLevel) {
        if (userMessage == null) {
            return "";
        }

        int currentTokens = estimateTokens(userMessage);
        if (currentTokens <= budget) {
            return userMessage;
        }

        // 根据压缩级别进行压缩
        return compressText(userMessage, budget, compressionLevel);
    }

    /**
     * 压缩文本
     */
    private String compressText(String text, int targetTokens, TaskType.CompressionLevel compressionLevel) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        int currentTokens = estimateTokens(text);
        if (currentTokens <= targetTokens) {
            return text;
        }

        // 计算需要保留的比例
        double keepRatio = (double) targetTokens / currentTokens;
        int targetLength = (int) (text.length() * keepRatio);

        switch (compressionLevel) {
            case MINIMAL:
                // 最小压缩：保留尽可能多的内容
                return truncatePreservingStructure(text, targetLength);
            case LIGHT:
                // 轻度压缩：移除冗余信息
                return removeRedundancy(text, targetLength);
            case MODERATE:
                // 适度压缩：提取关键信息
                return extractKeyInfo(text, targetLength);
            case AGGRESSIVE:
                // 激进压缩：仅保留核心
                return extractCore(text, targetLength);
            default:
                return truncatePreservingStructure(text, targetLength);
        }
    }

    /**
     * 截断文本但保留结构
     */
    private String truncatePreservingStructure(String text, int targetLength) {
        if (text.length() <= targetLength) {
            return text;
        }

        // 尝试在句子边界截断
        int lastPeriod = text.lastIndexOf('。', targetLength);
        int lastQuestion = text.lastIndexOf('？', targetLength);
        int lastExclaim = text.lastIndexOf('！', targetLength);
        int lastDot = text.lastIndexOf('.', targetLength);

        int cutPoint = Math.max(Math.max(lastPeriod, lastQuestion), Math.max(lastExclaim, lastDot));
        if (cutPoint > targetLength * 0.7) {
            return text.substring(0, cutPoint + 1) + "...";
        }

        return text.substring(0, targetLength) + "...";
    }

    /**
     * 移除冗余信息
     */
    private String removeRedundancy(String text, int targetLength) {
        // 移除多余的空白
        String result = text.replaceAll("\\s+", " ").trim();
        
        // 移除重复的标点
        result = result.replaceAll("([。！？，、；：])\\1+", "$1");
        
        if (result.length() <= targetLength) {
            return result;
        }
        
        return truncatePreservingStructure(result, targetLength);
    }

    /**
     * 提取关键信息
     */
    private String extractKeyInfo(String text, int targetLength) {
        // 简单的关键信息提取：保留首尾和关键句
        String[] sentences = text.split("[。！？.!?]");
        if (sentences.length <= 2) {
            return removeRedundancy(text, targetLength);
        }

        StringBuilder result = new StringBuilder();
        int halfTarget = targetLength / 2;

        // 保留开头
        String firstPart = removeRedundancy(sentences[0], halfTarget);
        result.append(firstPart).append("...");

        // 保留结尾
        String lastPart = removeRedundancy(sentences[sentences.length - 1], halfTarget);
        result.append(lastPart);

        return result.toString();
    }

    /**
     * 提取核心内容
     */
    private String extractCore(String text, int targetLength) {
        // 激进压缩：仅保留最核心的关键词
        String[] words = text.split("\\s+");
        if (words.length <= 5) {
            return text;
        }

        StringBuilder result = new StringBuilder();
        int currentLength = 0;

        for (String word : words) {
            if (currentLength + word.length() + 1 > targetLength) {
                break;
            }
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(word);
            currentLength += word.length() + 1;
        }

        return result.toString();
    }

    /**
     * 估算 Token 数量
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int charCount = text.length();
        int chineseCount = (int) text.chars()
                .filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)
                .count();
        int englishCount = charCount - chineseCount;
        return (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
    }

    /**
     * 优化后的 Prompt 结果
     */
    public static class OptimizedPrompt {
        private List<Message> messages;
        private TaskType taskType;
        private TaskType.CompressionLevel compressionLevel;
        private TokenBudgetManager.BudgetAllocation budget;
        private int actualTokens;
        private String systemPrompt;
        private String userMessage;

        public List<Message> getMessages() {
            return messages;
        }

        public void setMessages(List<Message> messages) {
            this.messages = messages;
        }

        public TaskType getTaskType() {
            return taskType;
        }

        public void setTaskType(TaskType taskType) {
            this.taskType = taskType;
        }

        public TaskType.CompressionLevel getCompressionLevel() {
            return compressionLevel;
        }

        public void setCompressionLevel(TaskType.CompressionLevel compressionLevel) {
            this.compressionLevel = compressionLevel;
        }

        public TokenBudgetManager.BudgetAllocation getBudget() {
            return budget;
        }

        public void setBudget(TokenBudgetManager.BudgetAllocation budget) {
            this.budget = budget;
        }

        public int getActualTokens() {
            return actualTokens;
        }

        public void setActualTokens(int actualTokens) {
            this.actualTokens = actualTokens;
        }

        public String getSystemPrompt() {
            return systemPrompt;
        }

        public void setSystemPrompt(String systemPrompt) {
            this.systemPrompt = systemPrompt;
        }

        public String getUserMessage() {
            return userMessage;
        }

        public void setUserMessage(String userMessage) {
            this.userMessage = userMessage;
        }
    }
}
