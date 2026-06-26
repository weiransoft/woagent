package com.weiransoft.woagent.core.rules;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.RuleEntity;
import com.weiransoft.woagent.core.entity.RuleExecutionEntity;
import com.weiransoft.woagent.core.repository.RuleRepository;
import com.weiransoft.woagent.core.repository.RuleExecutionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 规则管理器
 * 管理规则的创建、更新、删除和查询
 */
@Component
public class RuleManager {

    private static final Logger log = LoggerFactory.getLogger(RuleManager.class);

    /**
     * 规则仓储
     */
    private final RuleRepository ruleRepository;

    /**
     * 规则执行仓储
     */
    private final RuleExecutionRepository ruleExecutionRepository;

    /**
     * JSON 映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 构造函数，通过构造器注入依赖
     * @param ruleRepository 规则仓储
     * @param ruleExecutionRepository 规则执行仓储
     */
    public RuleManager(RuleRepository ruleRepository, RuleExecutionRepository ruleExecutionRepository) {
        this.ruleRepository = ruleRepository;
        this.ruleExecutionRepository = ruleExecutionRepository;
    }

    /**
     * 创建规则
     * 
     * @param rule 规则实体
     * @return 创建后的规则
     */
    public Mono<RuleEntity> createRule(RuleEntity rule) {
        return Mono.fromCallable(() -> {
            RuleEntity saved = ruleRepository.save(rule);
            log.info("创建规则成功: id={}, name={}", saved.getId(), saved.getRuleName());
            return saved;
        });
    }

    /**
     * 更新规则
     * 
     * @param rule 规则实体
     * @return 更新后的规则
     */
    public Mono<RuleEntity> updateRule(RuleEntity rule) {
        return Mono.fromCallable(() -> {
            RuleEntity existing = ruleRepository.findById(rule.getId())
                .orElseThrow(() -> new RuntimeException("规则不存在: " + rule.getId()));
            
            // 更新字段
            existing.setRuleName(rule.getRuleName());
            existing.setRuleType(rule.getRuleType());
            existing.setRuleCategory(rule.getRuleCategory());
            existing.setDescription(rule.getDescription());
            existing.setConditions(rule.getConditions());
            existing.setActions(rule.getActions());
            existing.setPriority(rule.getPriority());
            existing.setEnabled(rule.getEnabled());
            existing.setTriggerType(rule.getTriggerType());
            existing.setTriggerConfig(rule.getTriggerConfig());
            existing.setKnowledgeBaseIds(rule.getKnowledgeBaseIds());
            existing.setExperienceTypes(rule.getExperienceTypes());
            
            RuleEntity updated = ruleRepository.save(existing);
            log.info("更新规则成功: id={}, name={}", updated.getId(), updated.getRuleName());
            return updated;
        });
    }

    /**
     * 删除规则
     * 
     * @param ruleId 规则ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteRule(String ruleId) {
        return Mono.fromCallable(() -> {
            ruleRepository.deleteById(ruleId);
            log.info("删除规则成功: id={}", ruleId);
            return true;
        });
    }

    /**
     * 获取规则
     * 
     * @param ruleId 规则ID
     * @return 规则实体
     */
    public Mono<RuleEntity> getRule(String ruleId) {
        return Mono.fromCallable(() -> {
            return ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));
        });
    }

    /**
     * 列出规则
     * 
     * @param filter 过滤条件
     * @return 规则列表
     */
    public Mono<List<Map<String, Object>>> listRules(Map<String, Object> filter) {
        return Mono.fromCallable(() -> {
            List<RuleEntity> rules;

            // 根据过滤条件查询
            if (filter != null && !filter.isEmpty()) {
                String category = (String) filter.get("category");
                String ruleType = (String) filter.get("ruleType");
                Boolean enabled = (Boolean) filter.get("enabled");
                Integer limit = (Integer) filter.get("limit");

                if (category != null) {
                    rules = ruleRepository.findByRuleCategory(category);
                } else if (ruleType != null) {
                    rules = ruleRepository.findByRuleType(ruleType);
                } else if (enabled != null) {
                    rules = ruleRepository.findByEnabled(enabled);
                } else {
                    rules = ruleRepository.findAll();
                }

                // 应用限制
                if (limit != null && limit > 0) {
                    rules = rules.stream()
                        .limit(limit)
                        .collect(Collectors.toList());
                }
            } else {
                rules = ruleRepository.findAll();
            }

            // 转换为 Map 列表
            return rules.stream()
                .map(this::ruleToMap)
                .collect(Collectors.toList());
        });
    }

    /**
     * 启用规则
     * 
     * @param ruleId 规则ID
     * @return 是否成功
     */
    public Mono<Boolean> enableRule(String ruleId) {
        return Mono.fromCallable(() -> {
            RuleEntity rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));
            
            rule.setEnabled(true);
            ruleRepository.save(rule);
            
            log.info("启用规则成功: id={}, name={}", ruleId, rule.getRuleName());
            return true;
        });
    }

    /**
     * 禁用规则
     * 
     * @param ruleId 规则ID
     * @return 是否成功
     */
    public Mono<Boolean> disableRule(String ruleId) {
        return Mono.fromCallable(() -> {
            RuleEntity rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));
            
            rule.setEnabled(false);
            ruleRepository.save(rule);
            
            log.info("禁用规则成功: id={}, name={}", ruleId, rule.getRuleName());
            return true;
        });
    }

    /**
     * 测试规则
     * 
     * @param ruleId 规则ID
     * @param context 测试上下文
     * @return 测试结果
     */
    public Mono<Map<String, Object>> testRule(String ruleId, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            RuleEntity rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));

            // 解析条件和动作
            List<RuleCondition> conditions = parseConditions(rule.getConditions());
            List<RuleAction> actions = parseActions(rule.getActions());

            // 评估条件
            boolean conditionsMet = evaluateConditions(conditions, context);

            Map<String, Object> result = new HashMap<>();
            result.put("ruleId", ruleId);
            result.put("ruleName", rule.getRuleName());
            result.put("conditionsMet", conditionsMet);
            result.put("conditions", conditions);
            result.put("actions", actions);

            if (conditionsMet) {
                result.put("status", "WOULD_EXECUTE");
                result.put("message", "条件满足，规则将会执行");
            } else {
                result.put("status", "WOULD_SKIP");
                result.put("message", "条件不满足，规则将会跳过");
            }

            log.info("测试规则成功: ruleId={}, conditionsMet={}", ruleId, conditionsMet);
            return result;
        });
    }

    /**
     * 获取规则统计信息
     * 
     * @param ruleId 规则ID
     * @return 统计信息
     */
    public Mono<Map<String, Object>> getRuleStatistics(String ruleId) {
        return Mono.fromCallable(() -> {
            RuleEntity rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));

            // 获取执行历史
            List<RuleExecutionEntity> executions = ruleExecutionRepository.findByRuleId(ruleId);

            Map<String, Object> stats = new HashMap<>();
            stats.put("ruleId", ruleId);
            stats.put("ruleName", rule.getRuleName());
            stats.put("executionCount", rule.getExecutionCount());
            stats.put("successRate", rule.getSuccessRate());
            stats.put("lastExecutedAt", rule.getLastExecutedAt());
            stats.put("enabled", rule.getEnabled());
            stats.put("priority", rule.getPriority());
            stats.put("executionHistoryCount", executions.size());

            // 计算最近执行统计
            if (!executions.isEmpty()) {
                long recentSuccessCount = executions.stream()
                    .filter(e -> "SUCCESS".equals(e.getExecutionStatus()))
                    .count();
                long recentFailureCount = executions.size() - recentSuccessCount;
                
                stats.put("recentSuccessCount", recentSuccessCount);
                stats.put("recentFailureCount", recentFailureCount);
                stats.put("recentSuccessRate", 
                    (double) recentSuccessCount / executions.size() * 100);
            }

            return stats;
        });
    }

    /**
     * 将规则实体转换为 Map
     */
    private Map<String, Object> ruleToMap(RuleEntity rule) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", rule.getId());
        map.put("ruleName", rule.getRuleName());
        map.put("ruleType", rule.getRuleType());
        map.put("ruleCategory", rule.getRuleCategory());
        map.put("description", rule.getDescription());
        map.put("priority", rule.getPriority());
        map.put("enabled", rule.getEnabled());
        map.put("triggerType", rule.getTriggerType());
        map.put("executionCount", rule.getExecutionCount());
        map.put("successRate", rule.getSuccessRate());
        map.put("lastExecutedAt", rule.getLastExecutedAt());
        map.put("createdAt", rule.getCreatedAt());
        map.put("updatedAt", rule.getUpdatedAt());
        return map;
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
     * 评估条件（简化版本，用于测试）
     */
    private boolean evaluateConditions(List<RuleCondition> conditions, Map<String, Object> context) {
        if (conditions == null || conditions.isEmpty()) {
            return true;
        }

        for (RuleCondition condition : conditions) {
            if (condition.getConditionType() == RuleCondition.ConditionType.DATA_COMPARISON) {
                Object fieldValue = context.get(condition.getField());
                Object compareValue = condition.getValue();

                if (fieldValue == null) {
                    return compareValue == null;
                }

                switch (condition.getOperator()) {
                    case EQUALS:
                        if (!Objects.equals(fieldValue, compareValue)) {
                            return false;
                        }
                        break;
                    case NOT_EQUALS:
                        if (Objects.equals(fieldValue, compareValue)) {
                            return false;
                        }
                        break;
                    case CONTAINS:
                        if (!fieldValue.toString().contains(compareValue.toString())) {
                            return false;
                        }
                        break;
                    case NOT_CONTAINS:
                        if (fieldValue.toString().contains(compareValue.toString())) {
                            return false;
                        }
                        break;
                    default:
                        break;
                }
            }
        }

        return true;
    }
}
