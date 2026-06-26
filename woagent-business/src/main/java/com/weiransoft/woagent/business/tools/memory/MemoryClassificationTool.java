package com.weiransoft.woagent.business.tools.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import com.weiransoft.woagent.core.memory.classification.KnowledgeClassifier;
import com.weiransoft.woagent.core.provider.ModelCaller;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.connector.ModelConnector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 记忆分类工具
 * 集成 LLM 分析，提高记忆分类的准确性
 * 
 * 根据工具系统模块 PRD，MemoryClassificationTool 提供：
 * - 基于规则的快速分类
 * - 基于 LLM 的深度分类
 * - 记忆标签管理
 * - 分类结果验证
 */
@RegisterTool(
        name = "memory_classify",
        description = "对记忆内容进行分类和标签管理，集成 LLM 分析提高准确性",
        version = "1.0.0",
        category = "memory",
        dangerous = false,
        timeoutMs = 60000,
        priority = 1
)
@Component
public class MemoryClassificationTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(MemoryClassificationTool.class);

    private final KnowledgeClassifier knowledgeClassifier;
    private final ModelCaller modelCaller;
    private final ModelProviderManager modelProviderManager;
    private final ObjectMapper objectMapper;

    public MemoryClassificationTool(KnowledgeClassifier knowledgeClassifier, ModelCaller modelCaller, ModelProviderManager modelProviderManager) {
        this.knowledgeClassifier = knowledgeClassifier;
        this.modelCaller = modelCaller;
        this.modelProviderManager = modelProviderManager;
        this.objectMapper = new ObjectMapper();
    }

    public String getToolId() {
        return "memory_classify";
    }

    @Override
    public String getName() {
        return "memory_classify";
    }

    @Override
    public String getDescription() {
        return "对记忆内容进行分类和标签管理，集成 LLM 分析提高准确性";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "memory";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> params = new ArrayList<>();
        params.add(ToolParameter.string("action", "操作类型: classify, classify_with_llm, generate_tags, validate_classification", true));
        params.add(ToolParameter.string("content", "记忆内容", true));
        params.add(ToolParameter.string("provider", "LLM 供应商名称 (用于 classify_with_llm 操作)", false));
        params.add(ToolParameter.string("model", "LLM 模型名称 (用于 classify_with_llm 操作)", false));
        params.add(ToolParameter.string("classification_result", "分类结果 JSON (用于 validate_classification 操作)", false));
        return params;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            try {
                // 从上下文获取参数
                String action = context.getStringParameter("action");
                String content = context.getStringParameter("content");

                switch (action) {
                    case "classify":
                        return handleClassify(content, startTime);
                    case "classify_with_llm":
                        String provider = context.getStringParameter("provider", "OpenAI");
                        String model = context.getStringParameter("model", "gpt-4o-mini");
                        return handleClassifyWithLLM(content, provider, model, startTime);
                    case "generate_tags":
                        return handleGenerateTags(content, startTime);
                    case "validate_classification":
                        String classificationResultStr = context.getStringParameter("classification_result");
                        return handleValidateClassification(content, classificationResultStr, startTime);
                    default:
                        return ToolResult.failure(getName(), "不支持的操作类型: " + action, 
                                System.currentTimeMillis() - startTime);
                }

            } catch (Exception e) {
                logger.error("执行分类操作失败: {}", e.getMessage());
                return ToolResult.failure(getName(), "执行失败: " + e.getMessage(), 
                        System.currentTimeMillis() - startTime);
            }
        });
    }

    /**
     * 处理基于规则的分类操作
     */
    private ToolResult handleClassify(String content, long startTime) {
        var classificationResult = knowledgeClassifier.classify(content).block();
        if (classificationResult != null) {
            return ToolResult.success(getName(), 
                    String.format("{\"level\": \"%s\", \"category\": \"%s\", \"confidence\": %.2f, \"keywords\": %s}",
                            classificationResult.getLevel(),
                            classificationResult.getCategory(),
                            classificationResult.getConfidence(),
                            classificationResult.getKeywords()),
                    System.currentTimeMillis() - startTime);
        } else {
            return ToolResult.failure(getName(), "分类失败", 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理基于 LLM 的分类操作
     */
    private ToolResult handleClassifyWithLLM(String content, String provider, String model, long startTime) {
        try {
            // 获取模型供应商和连接器
            ModelProvider modelProvider = modelProviderManager.getProvider(provider).block();
            if (modelProvider == null) {
                return ToolResult.failure(getName(), "模型供应商不存在: " + provider, 
                        System.currentTimeMillis() - startTime);
            }

            ModelConnector connector = modelProvider.getConnector();
            if (connector == null) {
                return ToolResult.failure(getName(), "模型连接器不存在", 
                        System.currentTimeMillis() - startTime);
            }

            // 构建分类提示词
            String prompt = buildClassificationPrompt(content);

            // 构建模型请求
            ModelCaller.ModelRequest request = new ModelCaller.ModelRequest.Builder()
                    .providerName(provider)
                    .modelName(model)
                    .prompt(prompt)
                    .timeout(Duration.ofSeconds(30))
                    .build();

            // 执行模型调用
            var response = modelCaller.call(modelProvider, connector, request).block();

            if (response != null && response.isSuccess() && response.getOutput() != null) {
                String llmOutput = response.getOutput();
                var classificationResult = parseLLMClassificationResult(llmOutput);
                return ToolResult.success(getName(), classificationResult, 
                        System.currentTimeMillis() - startTime);
            } else {
                return ToolResult.failure(getName(), "LLM 分类失败", 
                        System.currentTimeMillis() - startTime);
            }

        } catch (Exception e) {
            logger.error("LLM 分类异常: {}", e.getMessage());
            return ToolResult.failure(getName(), "LLM 分类异常: " + e.getMessage(), 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理标签生成操作
     */
    private ToolResult handleGenerateTags(String content, long startTime) {
        try {
            // 使用默认模型生成标签
            ModelProvider defaultProvider = modelProviderManager.getProvider("OpenAI").block();
            if (defaultProvider == null) {
                defaultProvider = modelProviderManager.getProvider("Kimi").block();
            }
            if (defaultProvider == null) {
                return ToolResult.failure(getName(), "无可用的模型供应商", 
                        System.currentTimeMillis() - startTime);
            }

            ModelConnector connector = defaultProvider.getConnector();
            if (connector == null) {
                return ToolResult.failure(getName(), "模型连接器不存在", 
                        System.currentTimeMillis() - startTime);
            }

            // 构建标签生成提示词
            String prompt = buildTagsGenerationPrompt(content);

            // 构建模型请求
            ModelCaller.ModelRequest request = new ModelCaller.ModelRequest.Builder()
                    .providerName(defaultProvider.getProviderName())
                    .modelName("gpt-4o-mini")
                    .prompt(prompt)
                    .timeout(Duration.ofSeconds(20))
                    .build();

            // 执行模型调用
            var response = modelCaller.call(defaultProvider, connector, request).block();

            if (response != null && response.isSuccess() && response.getOutput() != null) {
                return ToolResult.success(getName(), 
                        String.format("{\"tags\": %s}", response.getOutput()),
                        System.currentTimeMillis() - startTime);
            } else {
                return ToolResult.failure(getName(), "标签生成失败", 
                        System.currentTimeMillis() - startTime);
            }

        } catch (Exception e) {
            logger.error("标签生成异常: {}", e.getMessage());
            return ToolResult.failure(getName(), "标签生成异常: " + e.getMessage(), 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 处理分类结果验证操作
     */
    @SuppressWarnings("unchecked")
    private ToolResult handleValidateClassification(String content, String classificationResultStr, long startTime) {
        try {
            // 使用 ObjectMapper 解析分类结果
            Map<String, Object> classificationResultMap = objectMapper.readValue(classificationResultStr, Map.class);
            
            // 提取分类结果信息
            String level = classificationResultMap.getOrDefault("level", "").toString();
            String category = classificationResultMap.getOrDefault("category", "").toString();
            double confidence = classificationResultMap.containsKey("confidence") ? 
                    Double.parseDouble(classificationResultMap.get("confidence").toString()) : 0.0;
            
            // 调用知识分类器验证分类结果
            var actualClassificationResult = knowledgeClassifier.classify(content).block();
            var validationResult = knowledgeClassifier.validateClassification(actualClassificationResult, content).block();

            // 构建详细的验证结果
            Map<String, Object> resultMap = new java.util.HashMap<>();
            resultMap.put("valid", validationResult);
            resultMap.put("actual_level", actualClassificationResult.getLevel());
            resultMap.put("actual_category", actualClassificationResult.getCategory());
            resultMap.put("actual_confidence", actualClassificationResult.getConfidence());
            resultMap.put("provided_level", level);
            resultMap.put("provided_category", category);
            resultMap.put("provided_confidence", confidence);
            
            // 转换为 JSON 字符串
            String resultJson = objectMapper.writeValueAsString(resultMap);

            return ToolResult.success(getName(), resultJson,
                    System.currentTimeMillis() - startTime);

        } catch (Exception e) {
            logger.error("验证分类结果异常: {}", e.getMessage());
            return ToolResult.failure(getName(), "验证分类结果异常: " + e.getMessage(), 
                    System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 构建分类提示词
     */
    private String buildClassificationPrompt(String content) {
        return "# 记忆分类任务\n" +
                "\n" +
                "请对以下记忆内容进行分类，分类体系如下：\n" +
                "1. 通用知识 (General Knowledge)\n" +
                "2. 行业知识 (Industry Knowledge)\n" +
                "3. 企业知识 (Enterprise Knowledge)\n" +
                "4. 智能体群组知识 (Agent Group Knowledge)\n" +
                "5. 项目/任务知识 (Project/Task Knowledge)\n" +
                "\n" +
                "## 记忆内容\n" +
                content + "\n" +
                "\n" +
                "## 输出格式\n" +
                "请以 JSON 格式输出分类结果：\n" +
                "{\n" +
                "  \"level\": \"分类级别\",\n" +
                "  \"category\": \"具体类别\",\n" +
                "  \"confidence\": 置信度 (0-1),\n" +
                "  \"reasoning\": \"分类理由\",\n" +
                "  \"suggested_tags\": [\"标签1\", \"标签2\"]\n" +
                "}\n" +
                "\n" +
                "请确保输出是有效的 JSON 格式，只包含上述字段。";
    }

    /**
     * 构建标签生成提示词
     */
    private String buildTagsGenerationPrompt(String content) {
        return "# 标签生成任务\n" +
                "\n" +
                "请为以下记忆内容生成 5-8 个相关标签：\n" +
                "\n" +
                "## 记忆内容\n" +
                content + "\n" +
                "\n" +
                "## 输出格式\n" +
                "请以 JSON 数组格式输出标签：\n" +
                "[\"标签1\", \"标签2\", \"标签3\", \"标签4\", \"标签5\"]\n" +
                "\n" +
                "请确保标签相关性高，覆盖内容的主要主题和关键词。";
    }

    /**
     * 解析 LLM 分类结果
     */
    private String parseLLMClassificationResult(String llmOutput) {
        try {
            // 尝试提取 JSON 部分
            Pattern jsonPattern = Pattern.compile("\\{[\\s\\S]*?\\}");
            Matcher matcher = jsonPattern.matcher(llmOutput);
            if (matcher.find()) {
                String jsonStr = matcher.group();
                // 验证 JSON 格式是否有效
                objectMapper.readTree(jsonStr);
                return jsonStr;
            }
            // 如果没有找到 JSON，返回原始输出
            Map<String, String> rawOutputMap = new java.util.HashMap<>();
            rawOutputMap.put("raw_output", llmOutput);
            return objectMapper.writeValueAsString(rawOutputMap);
        } catch (Exception e) {
            logger.error("解析 LLM 分类结果失败: {}", e.getMessage());
            // 出错时返回原始输出
            Map<String, String> errorMap = new java.util.HashMap<>();
            errorMap.put("raw_output", llmOutput);
            errorMap.put("error", "解析失败: " + e.getMessage());
            try {
                return objectMapper.writeValueAsString(errorMap);
            } catch (Exception ex) {
                return String.format("{\"raw_output\": \"%s\", \"error\": \"解析失败\"}", llmOutput.replace("\"", "\\\""));
            }
        }
    }

    @Override
    public String getExample() {
        return "{\n  \"action\": \"classify_with_llm\",\n  \"content\": \"公司新的项目管理流程需要所有团队成员在每周五提交进度报告\",\n  \"provider\": \"OpenAI\",\n  \"model\": \"gpt-4o-mini\"\n}";
    }
}
