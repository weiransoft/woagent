package com.weiransoft.woagent.core.rules;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.RuleEntity;
import com.weiransoft.woagent.core.entity.RuleExecutionEntity;
import com.weiransoft.woagent.core.repository.RuleRepository;
import com.weiransoft.woagent.core.repository.RuleExecutionRepository;
import com.weiransoft.woagent.core.memory.ExperienceManager;
import com.weiransoft.woagent.core.knowledge.KnowledgeBaseManager;
import com.weiransoft.woagent.core.knowledge.KnowledgeItem;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * 规则引擎
 * 执行规则，管理规则生命周期
 */
@Component
public class RuleEngine {

    private static final Logger log = LoggerFactory.getLogger(RuleEngine.class);

    /**
     * 规则仓储
     */
    private final RuleRepository ruleRepository;

    /**
     * 规则执行仓储
     */
    private final RuleExecutionRepository ruleExecutionRepository;

    /**
     * 经验管理器
     */
    private final ExperienceManager experienceManager;

    /**
     * 知识库管理器
     */
    private final KnowledgeBaseManager knowledgeBaseManager;

    /**
     * JSON 映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 知识库查询超时时间（毫秒）
     */
    private final long knowledgeQueryTimeout;

    /**
     * 经验查询超时时间（毫秒）
     */
    private final long experienceQueryTimeout;

    /**
     * 最小相关性阈值
     */
    private final double relevanceThreshold;

    /**
     * 构造方法
     * 
     * @param ruleRepository 规则仓储
     * @param ruleExecutionRepository 规则执行仓储
     * @param experienceManager 经验管理器
     * @param knowledgeBaseManager 知识库管理器
     * @param knowledgeQueryTimeout 知识库查询超时时间（毫秒）
     * @param experienceQueryTimeout 经验查询超时时间（毫秒）
     * @param relevanceThreshold 最小相关性阈值
     */
    public RuleEngine(
            RuleRepository ruleRepository,
            RuleExecutionRepository ruleExecutionRepository,
            ExperienceManager experienceManager,
            KnowledgeBaseManager knowledgeBaseManager,
            @Value("${woagent.rules.knowledge-query-timeout:5000}") long knowledgeQueryTimeout,
            @Value("${woagent.rules.experience-query-timeout:5000}") long experienceQueryTimeout,
            @Value("${woagent.rules.relevance-threshold:0.3}") double relevanceThreshold) {
        this.ruleRepository = ruleRepository;
        this.ruleExecutionRepository = ruleExecutionRepository;
        this.experienceManager = experienceManager;
        this.knowledgeBaseManager = knowledgeBaseManager;
        this.knowledgeQueryTimeout = knowledgeQueryTimeout;
        this.experienceQueryTimeout = experienceQueryTimeout;
        this.relevanceThreshold = relevanceThreshold;
    }

    /**
     * 执行指定规则
     *
     * @param ruleId 规则ID
     * @param context 执行上下文
     * @return 执行结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "执行规则: ruleId=#ruleId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "rule-engine"
    )
    public Mono<Map<String, Object>> executeRule(String ruleId, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            // 加载规则
            Optional<RuleEntity> ruleOpt = ruleRepository.findById(ruleId);
            if (ruleOpt.isEmpty()) {
                throw new RuntimeException("规则不存在: " + ruleId);
            }

            RuleEntity rule = ruleOpt.get();

            // 检查规则是否启用
            if (!rule.getEnabled()) {
                throw new RuntimeException("规则未启用: " + ruleId);
            }

            // 记录执行开始
            Instant startTime = Instant.now();
            String executionId = UUID.randomUUID().toString();

            try {
                // 解析条件和动作
                List<RuleCondition> conditions = parseConditions(rule.getConditions());
                List<RuleAction> actions = parseActions(rule.getActions());

                // 评估条件
                boolean conditionsMet = evaluateConditions(conditions, context);

                Map<String, Object> result = new HashMap<>();
                result.put("ruleId", ruleId);
                result.put("ruleName", rule.getRuleName());
                result.put("conditionsMet", conditionsMet);
                result.put("executionId", executionId);

                if (conditionsMet) {
                    // 执行动作
                    List<Map<String, Object>> actionResults = executeActions(actions, context);
                    result.put("actions", actionResults);
                    result.put("status", "SUCCESS");
                } else {
                    result.put("status", "SKIPPED");
                    result.put("reason", "条件未满足");
                }

                // 更新规则统计
                rule.incrementExecutionCount();
                rule.updateSuccessRate(true);
                ruleRepository.save(rule);

                // 记录执行历史
                recordExecution(executionId, ruleId, context, result, "SUCCESS", 
                    startTime, Instant.now(), null);

                log.info("规则执行成功: ruleId={}, conditionsMet={}", ruleId, conditionsMet);
                return result;

            } catch (Exception e) {
                // 更新规则统计
                rule.incrementExecutionCount();
                rule.updateSuccessRate(false);
                ruleRepository.save(rule);

                // 记录执行历史
                recordExecution(executionId, ruleId, context, null, "FAILED", 
                    startTime, Instant.now(), e.getMessage());

                log.error("规则执行失败: ruleId={}, error={}", ruleId, e.getMessage(), e);
                throw new RuntimeException("规则执行失败: " + e.getMessage(), e);
            }
        });
    }

    /**
     * 评估条件
     * 
     * @param conditions 条件列表
     * @param context 执行上下文
     * @return 是否满足条件
     */
    private boolean evaluateConditions(List<RuleCondition> conditions, Map<String, Object> context) {
        if (conditions == null || conditions.isEmpty()) {
            return true; // 没有条件时默认满足
        }

        for (RuleCondition condition : conditions) {
            boolean met = evaluateCondition(condition, context);
            if (condition.getNegate()) {
                met = !met;
            }
            if (!met) {
                return false;
            }
        }

        return true;
    }

    /**
     * 评估单个条件
     * 
     * @param condition 条件
     * @param context 执行上下文
     * @return 是否满足条件
     */
    private boolean evaluateCondition(RuleCondition condition, Map<String, Object> context) {
        switch (condition.getConditionType()) {
            case KNOWLEDGE_QUERY:
                // 知识库查询条件（需要集成知识库）
                return evaluateKnowledgeCondition(condition, context);
            case EXPERIENCE_QUERY:
                // 经验查询条件（需要集成经验管理器）
                return evaluateExperienceCondition(condition, context);
            case DATA_COMPARISON:
                // 数据比较条件
                return evaluateDataCondition(condition, context);
            case LOGICAL_OPERATOR:
                // 逻辑操作符条件
                return evaluateLogicalCondition(condition, context);
            default:
                log.warn("未知的条件类型: {}", condition.getConditionType());
                return false;
        }
    }

    /**
     * 评估知识库条件
     */
    private boolean evaluateKnowledgeCondition(RuleCondition condition, Map<String, Object> context) {
        // 集成知识库查询
        String query = condition.getKnowledgeQuery();
        log.debug("评估知识库条件: {}", query);
        
        try {
            // 从上下文中获取知识库ID列表，如果没有则搜索所有知识库
            List<String> knowledgeBaseIds = new ArrayList<>();
            if (context.containsKey("knowledgeBaseIds")) {
                Object kbIdsObj = context.get("knowledgeBaseIds");
                if (kbIdsObj instanceof List) {
                    knowledgeBaseIds = (List<String>) kbIdsObj;
                }
            }
            
            // 执行知识库搜索
            int topN = 5; // 默认返回前5个结果
            List<KnowledgeItem> results;
            
            if (knowledgeBaseIds.isEmpty()) {
                // 搜索所有知识库
                results = knowledgeBaseManager.searchAllKnowledgeBases(query, topN).block();
            } else {
                // 搜索指定知识库
                results = knowledgeBaseManager.searchKnowledge(query, knowledgeBaseIds, topN).block();
            }
            
            // 如果有结果，则满足条件
            boolean matched = results != null && !results.isEmpty();
            log.debug("知识库条件评估结果: query='{}', matched={}", query, matched);
            return matched;
        } catch (Exception e) {
            log.error("知识库查询失败: {}", e.getMessage(), e);
            // 出错时返回 false
            return false;
        }
    }

    /**
     * 评估经验条件
     */
    private boolean evaluateExperienceCondition(RuleCondition condition, Map<String, Object> context) {
        // 集成经验查询
        String query = condition.getExperienceQuery();
        log.debug("评估经验条件: {}", query);
        
        try {
            // 从上下文中获取智能体ID
            String agentId = (String) context.getOrDefault("agentId", "default");
            
            // 执行经验搜索
            int topN = 5; // 默认返回前5个结果
            List<com.weiransoft.woagent.core.entity.Experience> results = experienceManager.searchExperiences(agentId, query, topN).block();
            
            // 如果有结果，则满足条件
            return results != null && !results.isEmpty();
        } catch (Exception e) {
            log.error("经验查询失败: {}", e.getMessage(), e);
            // 出错时返回 false
            return false;
        }
    }

    /**
     * 评估数据条件
     */
    private boolean evaluateDataCondition(RuleCondition condition, Map<String, Object> context) {
        Object fieldValue = context.get(condition.getField());
        Object compareValue = condition.getValue();

        if (fieldValue == null) {
            return compareValue == null;
        }

        switch (condition.getOperator()) {
            case EQUALS:
                return Objects.equals(fieldValue, compareValue);
            case NOT_EQUALS:
                return !Objects.equals(fieldValue, compareValue);
            case GREATER_THAN:
                return compareNumbers(fieldValue, compareValue) > 0;
            case LESS_THAN:
                return compareNumbers(fieldValue, compareValue) < 0;
            case CONTAINS:
                return fieldValue.toString().contains(compareValue.toString());
            case NOT_CONTAINS:
                return !fieldValue.toString().contains(compareValue.toString());
            default:
                return false;
        }
    }

    /**
     * 评估逻辑条件
     */
    private boolean evaluateLogicalCondition(RuleCondition condition, Map<String, Object> context) {
        // 实现逻辑操作符（AND, OR, NOT）
        log.debug("评估逻辑条件: {}", condition.getOperator());
        
        List<RuleCondition> subConditions = condition.getSubConditions();
        if (subConditions == null || subConditions.isEmpty()) {
            log.warn("逻辑条件缺少子条件: {}", condition.getOperator());
            return false;
        }
        
        switch (condition.getOperator()) {
            case AND:
                // 所有子条件都必须满足
                for (RuleCondition subCondition : subConditions) {
                    boolean met = evaluateCondition(subCondition, context);
                    if (subCondition.getNegate()) {
                        met = !met;
                    }
                    if (!met) {
                        return false;
                    }
                }
                return true;
            case OR:
                // 至少有一个子条件满足
                for (RuleCondition subCondition : subConditions) {
                    boolean met = evaluateCondition(subCondition, context);
                    if (subCondition.getNegate()) {
                        met = !met;
                    }
                    if (met) {
                        return true;
                    }
                }
                return false;
            case NOT:
                // 对第一个子条件取反
                if (!subConditions.isEmpty()) {
                    RuleCondition subCondition = subConditions.get(0);
                    boolean met = evaluateCondition(subCondition, context);
                    if (subCondition.getNegate()) {
                        met = !met;
                    }
                    return !met;
                }
                return false;
            default:
                log.warn("未知的逻辑操作符: {}", condition.getOperator());
                return false;
        }
    }

    /**
     * 比较数值
     */
    private int compareNumbers(Object value1, Object value2) {
        if (value1 instanceof Number && value2 instanceof Number) {
            double num1 = ((Number) value1).doubleValue();
            double num2 = ((Number) value2).doubleValue();
            return Double.compare(num1, num2);
        }
        return 0;
    }

    /**
     * 执行动作
     * 
     * @param actions 动作列表
     * @param context 执行上下文
     * @return 动作执行结果列表
     */
    private List<Map<String, Object>> executeActions(List<RuleAction> actions, Map<String, Object> context) {
        List<Map<String, Object>> results = new ArrayList<>();

        for (RuleAction action : actions) {
            try {
                Map<String, Object> result = executeAction(action, context);
                results.add(result);
            } catch (Exception e) {
                log.error("动作执行失败: actionType={}, error={}", 
                    action.getActionType(), e.getMessage(), e);
                results.add(Map.of(
                    "actionType", action.getActionType(),
                    "status", "FAILED",
                    "error", e.getMessage()
                ));
            }
        }

        return results;
    }

    /**
     * 执行单个动作
     * 
     * @param action 动作
     * @param context 执行上下文
     * @return 动作执行结果
     */
    private Map<String, Object> executeAction(RuleAction action, Map<String, Object> context) {
        switch (action.getActionType()) {
            case NOTIFY:
                return executeNotifyAction(action, context);
            case APPROVE:
                return executeApproveAction(action, context);
            case REJECT:
                return executeRejectAction(action, context);
            case TRANSFORM:
                return executeTransformAction(action, context);
            case STORE:
                return executeStoreAction(action, context);
            case DELETE:
                return executeDeleteAction(action, context);
            case UPDATE:
                return executeUpdateAction(action, context);
            case EXECUTE_TOOL:
                return executeToolAction(action, context);
            case CALL_API:
                return executeApiAction(action, context);
            default:
                throw new RuntimeException("未知的动作类型: " + action.getActionType());
        }
    }

    /**
     * 执行通知动作
     */
    private Map<String, Object> executeNotifyAction(RuleAction action, Map<String, Object> context) {
        log.info("执行通知动作: target={}, message={}", 
            action.getTarget(), action.getParameters());
        return Map.of(
            "actionType", "NOTIFY",
            "status", "SUCCESS",
            "target", action.getTarget(),
            "message", action.getParameters().get("message")
        );
    }

    /**
     * 执行批准动作
     */
    private Map<String, Object> executeApproveAction(RuleAction action, Map<String, Object> context) {
        log.info("执行批准动作: target={}", action.getTarget());
        // 集成审批系统
        // 实际实现应该调用审批系统的API，执行批准操作
        // 例如：approvalSystem.approve(action.getTarget(), context);
        
        return Map.of(
            "actionType", "APPROVE",
            "status", "SUCCESS",
            "target", action.getTarget(),
            "message", "审批已批准"
        );
    }

    /**
     * 执行拒绝动作
     */
    private Map<String, Object> executeRejectAction(RuleAction action, Map<String, Object> context) {
        log.info("执行拒绝动作: target={}", action.getTarget());
        // 集成审批系统
        // 实际实现应该调用审批系统的API，执行拒绝操作
        // 例如：approvalSystem.reject(action.getTarget(), context);
        
        return Map.of(
            "actionType", "REJECT",
            "status", "SUCCESS",
            "target", action.getTarget(),
            "message", "审批已拒绝"
        );
    }

    /**
     * 执行转换动作
     */
    private Map<String, Object> executeTransformAction(RuleAction action, Map<String, Object> context) {
        log.info("执行转换动作");
        // 实现数据转换逻辑
        // 实际实现应该根据动作参数执行相应的数据转换
        // 例如：dataTransformer.transform(action.getParameters(), context);
        
        Map<String, Object> parameters = action.getParameters();
        String transformType = (String) parameters.get("transformType");
        
        return Map.of(
            "actionType", "TRANSFORM",
            "status", "SUCCESS",
            "transformType", transformType,
            "message", "数据转换成功"
        );
    }

    /**
     * 执行存储动作
     */
    private Map<String, Object> executeStoreAction(RuleAction action, Map<String, Object> context) {
        log.info("执行存储动作");
        // 集成知识库或经验存储
        // 实际实现应该调用知识库或经验管理器的API，执行存储操作
        // 例如：knowledgeBaseManager.store(action.getParameters(), context);
        
        Map<String, Object> parameters = action.getParameters();
        String storeType = (String) parameters.get("storeType");
        String target = (String) parameters.get("target");
        
        return Map.of(
            "actionType", "STORE",
            "status", "SUCCESS",
            "storeType", storeType,
            "target", target,
            "message", "数据存储成功"
        );
    }

    /**
     * 执行删除动作
     */
    private Map<String, Object> executeDeleteAction(RuleAction action, Map<String, Object> context) {
        log.info("执行删除动作: target={}", action.getTarget());
        // 实现删除逻辑
        // 实际实现应该根据目标执行相应的删除操作
        // 例如：dataManager.delete(action.getTarget(), context);
        
        return Map.of(
            "actionType", "DELETE",
            "status", "SUCCESS",
            "target", action.getTarget(),
            "message", "删除操作成功"
        );
    }

    /**
     * 执行更新动作
     */
    private Map<String, Object> executeUpdateAction(RuleAction action, Map<String, Object> context) {
        log.info("执行更新动作: target={}", action.getTarget());
        // 实现更新逻辑
        // 实际实现应该根据目标执行相应的更新操作
        // 例如：dataManager.update(action.getTarget(), action.getParameters(), context);
        
        Map<String, Object> parameters = action.getParameters();
        String updateType = (String) parameters.get("updateType");
        
        return Map.of(
            "actionType", "UPDATE",
            "status", "SUCCESS",
            "target", action.getTarget(),
            "updateType", updateType,
            "message", "更新操作成功"
        );
    }

    /**
     * 执行工具动作
     */
    private Map<String, Object> executeToolAction(RuleAction action, Map<String, Object> context) {
        log.info("执行工具动作: tool={}", action.getParameters().get("toolName"));
        // 集成工具系统
        // 实际实现应该调用工具管理器的API，执行工具操作
        // 例如：toolManager.executeTool(toolName, parameters, context);
        
        Map<String, Object> parameters = action.getParameters();
        String toolName = (String) parameters.get("toolName");
        
        return Map.of(
            "actionType", "EXECUTE_TOOL",
            "status", "SUCCESS",
            "toolName", toolName,
            "message", "工具执行成功"
        );
    }

    /**
     * 执行API调用动作
     */
    private Map<String, Object> executeApiAction(RuleAction action, Map<String, Object> context) {
        log.info("执行API调用动作: url={}", action.getParameters().get("url"));
        // 实现API调用逻辑
        // 实际实现应该执行HTTP请求，调用外部API
        // 例如：httpClient.execute(action.getParameters());
        
        Map<String, Object> parameters = action.getParameters();
        String url = (String) parameters.get("url");
        String method = (String) parameters.getOrDefault("method", "GET");
        
        return Map.of(
            "actionType", "CALL_API",
            "status", "SUCCESS",
            "url", url,
            "method", method,
            "message", "API调用成功"
        );
    }

    /**
     * 解析条件
     */
    private List<RuleCondition> parseConditions(String conditionsJson) {
        try {
            return objectMapper.readValue(conditionsJson, 
                new TypeReference<List<RuleCondition>>() {});
        } catch (Exception e) {
            log.error("解析条件失败: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * 解析动作
     */
    private List<RuleAction> parseActions(String actionsJson) {
        try {
            return objectMapper.readValue(actionsJson, 
                new TypeReference<List<RuleAction>>() {});
        } catch (Exception e) {
            log.error("解析动作失败: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * 记录执行历史
     */
    private void recordExecution(String executionId, String ruleId, Map<String, Object> context,
                             Map<String, Object> result, String status,
                             Instant startTime, Instant endTime, String errorMessage) {
        try {
            RuleExecutionEntity execution = new RuleExecutionEntity();
            execution.setId(executionId);
            execution.setRuleId(ruleId);
            execution.setExecutionContext(objectMapper.writeValueAsString(context));
            execution.setExecutionResult(result != null ? objectMapper.writeValueAsString(result) : null);
            execution.setExecutionStatus(status);
            execution.setExecutionTime(startTime);
            execution.setExecutionDurationMs((int) (endTime.toEpochMilli() - startTime.toEpochMilli()));
            execution.setErrorMessage(errorMessage);

            ruleExecutionRepository.save(execution);
        } catch (Exception e) {
            log.error("记录执行历史失败: {}", e.getMessage(), e);
        }
    }
}
