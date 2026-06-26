package com.weiransoft.woagent.business.agent.intent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.agent.IntentResult;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 意图识别服务
 * 
 * 负责使用 LLM 进行意图识别，包括超时控制和结果解析
 * 
 * 核心功能：
 * 1. 构建意图识别 Prompt
 * 2. 调用 LLM 进行意图识别（带超时）
 * 3. 解析 LLM 返回的意图结果
 * 4. 处理识别失败和超时
 */
@Service
public class IntentRecognitionService {

    private static final Logger log = LoggerFactory.getLogger(IntentRecognitionService.class);

    /**
     * 意图识别超时时间（毫秒）
     */
    private static final long INTENT_RECOGNITION_TIMEOUT_MS = 5000;

    private final LLMServiceManager llmServiceManager;
    private final ObjectMapper objectMapper;

    public IntentRecognitionService(LLMServiceManager llmServiceManager, ObjectMapper objectMapper) {
        this.llmServiceManager = llmServiceManager;
        this.objectMapper = objectMapper;
        log.info("IntentRecognitionService 初始化完成");
    }

    /**
     * 理解用户意图（带超时控制）
     * 
     * @param input 用户输入
     * @param agentId Agent ID
     * @return 意图识别结果
     */
    public IntentResult understandIntent(String input, String agentId) {
        log.debug("开始识别意图：input={}, agentId={}", input, agentId);

        try {
            // 1. 构建意图识别 Prompt
            String prompt = buildIntentRecognitionPrompt(input);

            // 2. 调用 LLM 进行意图识别（带超时）
            LLMService.LLMResponse llmResponse = callLLMWithTimeout(prompt, agentId);

            // 3. 解析 LLM 返回的意图结果
            if (llmResponse != null && llmResponse.content() != null) {
                IntentResult intentResult = parseIntentResult(llmResponse.content(), input);
                if (intentResult != null) {
                    log.info("意图识别成功：type={}", intentResult.getIntentType());
                    return intentResult;
                }
            }

            // 4. LLM 调用失败或返回空，返回 null 表示需要降级处理
            log.warn("LLM 意图识别失败，返回 null");
            return null;

        } catch (Exception e) {
            log.error("意图识别失败", e);
            return null;
        }
    }

    /**
     * 构建意图识别 Prompt
     * 
     * @param input 用户输入
     * @return 意图识别 Prompt
     */
    public String buildIntentRecognitionPrompt(String input) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("你是一个严格的意图识别系统。用户输入后，你必须且只能输出一个有效的JSON对象，不要输出任何其他内容。\n\n");
        prompt.append("## 支持的意图类型\n\n");
        prompt.append("- CREATE_TASK: 创建任务\n");
        prompt.append("- LIST_TASK: 列出任务\n");
        prompt.append("- GET_TASK: 获取任务详情\n");
        prompt.append("- UPDATE_TASK: 更新任务\n");
        prompt.append("- DELETE_TASK: 删除任务\n");
        prompt.append("- COMPLETE_TASK: 完成任务\n");
        prompt.append("- CREATE_SWARM: 创建团队\n");
        prompt.append("- LIST_SWARM: 列出团队\n");
        prompt.append("- GET_SWARM: 获取团队详情\n");
        prompt.append("- SWARM_CHAT: 团队聊天\n");
        prompt.append("- SKILL_LIST: 列出技能\n");
        prompt.append("- SKILL_SEARCH: 搜索技能\n");
        prompt.append("- EXECUTE_SKILL: 执行技能\n");
        prompt.append("- WORKFLOW_LIST: 列出工作流\n");
        prompt.append("- WORKFLOW_START: 启动工作流\n");
        prompt.append("- TOOL_LIST: 列出工具\n");
        prompt.append("- SEARCH: 搜索\n");
        prompt.append("- HELP: 获取帮助\n");
        prompt.append("- EXIT: 退出\n");
        prompt.append("- GENERAL: 通用对话\n\n");
        prompt.append("## 输出要求\n\n");
        prompt.append("你必须且只能输出一个有效的JSON对象，格式如下：\n");
        prompt.append("{\"intentType\": \"意图类型\", \"confidence\": 0.9, \"parameters\": {}}\n\n");
        prompt.append("重要：不要输出任何解释、说明或其他内容，只输出JSON。\n\n");
        prompt.append("## 用户输入\n\n");
        prompt.append(input).append("\n\n");
        prompt.append("请立即输出JSON：");

        String builtPrompt = prompt.toString();
        log.debug("构建意图识别 Prompt，长度：{} 字符", builtPrompt.length());

        return builtPrompt;
    }

    /**
     * 调用 LLM（带超时控制）
     * 
     * @param prompt Prompt
     * @param agentId Agent ID
     * @return LLM 响应
     */
    private LLMService.LLMResponse callLLMWithTimeout(String prompt, String agentId) {
        log.debug("调用 LLM 进行意图识别，超时：{}ms", INTENT_RECOGNITION_TIMEOUT_MS);

        try {
            // 获取默认 LLM 服务
            Optional<LLMService> llmServiceOpt = llmServiceManager.getDefaultService();
            if (!llmServiceOpt.isPresent()) {
                log.error("未找到可用的 LLM 服务");
                return null;
            }

            LLMService llmService = llmServiceOpt.get();

            // 使用 Reactor 的 timeout 操作符实现超时控制
            return llmService.chat(prompt)
                .timeout(Duration.ofMillis(INTENT_RECOGNITION_TIMEOUT_MS))
                .onErrorResume(e -> {
                    log.warn("LLM 调用超时或失败，降级处理", e);
                    return Mono.empty();
                })
                .block();

        } catch (Exception e) {
            log.error("LLM 调用失败", e);
            return null;
        }
    }

    /**
     * 解析 LLM 返回的意图结果
     * 
     * @param llmResponse LLM 响应内容
     * @param originalInput 原始用户输入
     * @return 意图识别结果
     */
    public IntentResult parseIntentResult(String llmResponse, String originalInput) {
        log.debug("解析 LLM 响应：{}", llmResponse);

        if (llmResponse == null || llmResponse.isEmpty()) {
            log.warn("LLM 响应为空");
            return null;
        }

        try {
            // 1. 尝试从响应中提取 JSON
            String jsonContent = extractJsonFromResponse(llmResponse);
            if (jsonContent == null || jsonContent.isEmpty()) {
                log.warn("无法从响应中提取 JSON: {}", llmResponse);
                return null;
            }

            // 2. 解析 JSON
            JsonNode rootNode = objectMapper.readTree(jsonContent);

            // 3. 提取意图类型
            String intentTypeStr = rootNode.has("intentType") 
                ? rootNode.get("intentType").asText() 
                : null;
            
            if (intentTypeStr == null || intentTypeStr.isEmpty()) {
                log.warn("意图类型为空");
                return null;
            }

            // 4. 提取置信度
            double confidence = rootNode.has("confidence") 
                ? rootNode.get("confidence").asDouble() 
                : 0.5;

            // 5. 提取参数
            Map<String, Object> parameters = new HashMap<>();
            if (rootNode.has("parameters")) {
                JsonNode paramsNode = rootNode.get("parameters");
                paramsNode.fields().forEachRemaining(entry -> {
                    parameters.put(entry.getKey(), entry.getValue().asText());
                });
            }

            // 6. 创建并返回 IntentResult
            IntentResult result = new IntentResult();
            result.setIntentType(intentTypeStr);
            result.setConfidence(confidence);
            result.setParameters(parameters);
            result.addParameter("query", originalInput);

            log.debug("意图解析成功：type={}, confidence={}", intentTypeStr, confidence);

            return result;

        } catch (Exception e) {
            log.error("解析意图结果失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 从 LLM 响应中提取 JSON 内容
     * 
     * @param response LLM 响应
     * @return JSON 内容
     */
    private String extractJsonFromResponse(String response) {
        if (response == null || response.isEmpty()) {
            return null;
        }

        // 1. 清理响应内容，去除可能的前缀/后缀
        String cleanedResponse = response.trim();

        // 2. 尝试直接解析（如果整个响应就是 JSON）
        try {
            objectMapper.readTree(cleanedResponse);
            return cleanedResponse;
        } catch (Exception e) {
            // 不是纯 JSON，继续尝试提取
        }

        // 3. 使用正则表达式提取 JSON 代码块
        // 匹配 ```json ... ``` 或 ``` ... ```
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
            "```(?:json)?\\s*([\\s\\S]*?)\\s*```"
        );
        java.util.regex.Matcher matcher = pattern.matcher(cleanedResponse);

        if (matcher.find()) {
            String jsonBlock = matcher.group(1).trim();
            log.debug("从代码块中提取 JSON：{} 字符", jsonBlock.length());
            return jsonBlock;
        }

        // 4. 尝试提取第一个 { 到最后一个 } 之间的内容
        int startIndex = cleanedResponse.indexOf('{');
        int endIndex = cleanedResponse.lastIndexOf('}');

        if (startIndex >= 0 && endIndex > startIndex) {
            String jsonContent = cleanedResponse.substring(startIndex, endIndex + 1);
            log.debug("提取 JSON 内容：{} 字符", jsonContent.length());
            return jsonContent;
        }

        // 5. 无法提取，返回 null
        log.warn("无法从响应中提取 JSON: {}", response);
        return null;
    }

    /**
     * 处理一般任务（降级处理）
     * 
     * 当意图识别失败时，调用此方法进行降级处理
     * 
     * @param query 用户查询
     * @param agentId Agent ID
     * @return 处理结果
     */
    public String handleGeneralTask(String query, String agentId) {
        log.info("处理一般任务：query={}", query);

        // 构建一般任务处理 Prompt
        StringBuilder prompt = new StringBuilder();
        prompt.append("请帮助用户完成以下任务：\n\n");
        prompt.append(query).append("\n\n");
        prompt.append("请提供详细的步骤和建议：");

        // 调用 LLM 处理一般任务
        try {
            Optional<LLMService> llmServiceOpt = llmServiceManager.getDefaultService();
            if (!llmServiceOpt.isPresent()) {
                log.error("未找到可用的 LLM 服务");
                return "抱歉，未找到可用的 LLM 服务";
            }

            LLMService llmService = llmServiceOpt.get();
            
            LLMService.LLMResponse response = llmService.chat(prompt.toString())
                .timeout(Duration.ofSeconds(30))
                .onErrorResume(e -> {
                    log.error("处理一般任务失败", e);
                    return Mono.just(LLMService.LLMResponse.success(
                        "抱歉，处理任务时遇到错误：" + e.getMessage(), 
                        "fallback", 
                        0, 0
                    ));
                })
                .block();

            return response != null ? response.content() : "抱歉，无法处理该任务";

        } catch (Exception e) {
            log.error("处理一般任务失败", e);
            return "抱歉，处理任务时遇到错误：" + e.getMessage();
        }
    }
}
