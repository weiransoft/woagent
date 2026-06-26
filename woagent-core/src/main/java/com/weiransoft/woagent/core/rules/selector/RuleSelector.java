package com.weiransoft.woagent.core.rules.selector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.RuleEntity;
import com.weiransoft.woagent.core.repository.RuleRepository;
import com.weiransoft.woagent.core.rules.RuleEngine;
import com.weiransoft.woagent.core.rules.RuleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 规则选择器
 * 帮助智能体根据任务要求动态选择和执行规则
 */
@Component
public class RuleSelector {

    private static final Logger log = LoggerFactory.getLogger(RuleSelector.class);

    /**
     * 规则仓储
     */
    private final RuleRepository ruleRepository;

    /**
     * 规则引擎
     */
    private final RuleEngine ruleEngine;

    /**
     * 规则管理器
     */
    private final RuleManager ruleManager;

    /**
     * JSON 映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 构造函数，通过构造器注入依赖
     * @param ruleRepository 规则仓储
     * @param ruleEngine 规则引擎
     * @param ruleManager 规则管理器
     */
    public RuleSelector(RuleRepository ruleRepository, RuleEngine ruleEngine, RuleManager ruleManager) {
        this.ruleRepository = ruleRepository;
        this.ruleEngine = ruleEngine;
        this.ruleManager = ruleManager;
    }

    /**
     * 根据任务要求选择合适的规则
     * 
     * @param taskContext 任务上下文
     * @return 选择的规则列表
     */
    public Flux<RuleEntity> selectRulesForTask(Map<String, Object> taskContext) {
        return Flux.fromIterable(findCandidateRules(taskContext))
            .filter(rule -> isRuleApplicable(rule, taskContext))
            .sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()))
            .take(10) // 最多选择10个规则
            .doOnNext(rule -> log.info("选择规则: ruleId={}, ruleName={}, priority={}", 
                rule.getId(), rule.getRuleName(), rule.getPriority()));
    }

    /**
     * 执行选择的规则
     * 
     * @param rules 规则列表
     * @param context 执行上下文
     * @return 执行结果列表
     */
    public Flux<Map<String, Object>> executeSelectedRules(List<RuleEntity> rules, Map<String, Object> context) {
        return Flux.fromIterable(rules)
            .filter(RuleEntity::getEnabled)
            .flatMap(rule -> {
                try {
                    return ruleEngine.executeRule(rule.getId(), context)
                        .onErrorResume(e -> {
                            log.error("规则执行失败: ruleId={}, error={}", rule.getId(), e.getMessage(), e);
                            return Mono.just(Map.of(
                                "ruleId", rule.getId(),
                                "status", "FAILED",
                                "error", e.getMessage()
                            ));
                        });
                } catch (Exception e) {
                    log.error("规则执行异常: ruleId={}, error={}", rule.getId(), e.getMessage(), e);
                    return Mono.just(Map.of(
                        "ruleId", rule.getId(),
                        "status", "FAILED",
                        "error", e.getMessage()
                    ));
                }
            });
    }

    /**
     * 根据任务类型和上下文选择规则
     * 
     * @param taskType 任务类型
     * @param context 任务上下文
     * @return 选择的规则列表
     */
    public Flux<RuleEntity> selectRulesByTaskType(String taskType, Map<String, Object> context) {
        return Flux.fromIterable(ruleRepository.findByRuleCategory(taskType))
            .filter(RuleEntity::getEnabled)
            .filter(rule -> isRuleApplicable(rule, context))
            .sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()))
            .take(10)
            .doOnNext(rule -> log.info("根据任务类型选择规则: taskType={}, ruleId={}, ruleName={}", 
                taskType, rule.getId(), rule.getRuleName()));
    }

    /**
     * 根据智能体ID选择规则
     * 
     * @param agentId 智能体ID
     * @param context 任务上下文
     * @return 选择的规则列表
     */
    public Flux<RuleEntity> selectRulesByAgent(String agentId, Map<String, Object> context) {
        // 根据智能体ID和上下文选择规则
        return Flux.fromIterable(ruleRepository.findByEnabled(true))
            .filter(rule -> isRuleApplicableToAgent(rule, agentId))
            .filter(rule -> isRuleApplicable(rule, context))
            .sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()))
            .take(10)
            .doOnNext(rule -> log.info("根据智能体选择规则: agentId={}, ruleId={}, ruleName={}", 
                agentId, rule.getId(), rule.getRuleName()));
    }
    
    /**
     * 检查规则是否适用于指定智能体
     */
    private boolean isRuleApplicableToAgent(RuleEntity rule, String agentId) {
        // 检查规则是否适用于指定的智能体
        String applicableAgents = rule.getApplicableAgents();
        
        // 如果 applicableAgents 为空，表示规则适用于所有智能体
        if (applicableAgents == null || applicableAgents.isEmpty()) {
            return true;
        }
        
        // 检查智能体ID是否在适用列表中
        String[] agentIds = applicableAgents.split(",");
        for (String id : agentIds) {
            if (id.trim().equals(agentId)) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * 根据知识库选择规则
     * 
     * @param knowledgeBaseId 知识库ID
     * @param context 任务上下文
     * @return 选择的规则列表
     */
    public Flux<RuleEntity> selectRulesByKnowledgeBase(String knowledgeBaseId, Map<String, Object> context) {
        return Flux.fromIterable(ruleRepository.findByKnowledgeBaseIdsContaining(knowledgeBaseId))
            .filter(RuleEntity::getEnabled)
            .filter(rule -> isRuleApplicable(rule, context))
            .sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()))
            .take(10)
            .doOnNext(rule -> log.info("根据知识库选择规则: knowledgeBaseId={}, ruleId={}, ruleName={}", 
                knowledgeBaseId, rule.getId(), rule.getRuleName()));
    }

    /**
     * 根据经验类型选择规则
     * 
     * @param experienceType 经验类型
     * @param context 任务上下文
     * @return 选择的规则列表
     */
    public Flux<RuleEntity> selectRulesByExperience(String experienceType, Map<String, Object> context) {
        return Flux.fromIterable(ruleRepository.findByExperienceTypesContaining(experienceType))
            .filter(RuleEntity::getEnabled)
            .filter(rule -> isRuleApplicable(rule, context))
            .sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()))
            .take(10)
            .doOnNext(rule -> log.info("根据经验选择规则: experienceType={}, ruleId={}, ruleName={}", 
                experienceType, rule.getId(), rule.getRuleName()));
    }

    /**
     * 查找候选规则
     */
    private List<RuleEntity> findCandidateRules(Map<String, Object> taskContext) {
        // 获取所有启用的规则
        List<RuleEntity> allRules = ruleRepository.findByEnabled(true);
        
        // 根据任务类型过滤
        String taskType = (String) taskContext.get("taskType");
        if (taskType != null) {
            List<RuleEntity> typeRules = ruleRepository.findByRuleCategory(taskType);
            if (!typeRules.isEmpty()) {
                return typeRules;
            }
        }
        
        return allRules;
    }

    /**
     * 检查规则是否适用于当前任务
     */
    private boolean isRuleApplicable(RuleEntity rule, Map<String, Object> taskContext) {
        // 检查规则是否启用
        if (!rule.getEnabled()) {
            return false;
        }

        // 检查触发类型
        String triggerType = rule.getTriggerType();
        if ("MANUAL".equals(triggerType)) {
            // 手动触发的规则需要显式指定
            return taskContext.containsKey("ruleId") && 
                   rule.getId().equals(taskContext.get("ruleId"));
        }

        // 检查触发配置
        String triggerConfig = rule.getTriggerConfig();
        if (triggerConfig != null && !triggerConfig.isEmpty()) {
            try {
                Map<String, Object> config = objectMapper.readValue(triggerConfig, Map.class);
                
                // 检查任务类型匹配
                String configTaskType = (String) config.get("taskType");
                if (configTaskType != null) {
                    String contextTaskType = (String) taskContext.get("taskType");
                    if (!configTaskType.equals(contextTaskType)) {
                        return false;
                    }
                }
                
                // 检查优先级要求
                Integer minPriority = (Integer) config.get("minPriority");
                if (minPriority != null && rule.getPriority() > minPriority) {
                    return false;
                }
                
            } catch (Exception e) {
                log.error("解析触发配置失败: ruleId={}, error={}", rule.getId(), e.getMessage(), e);
                return false;
            }
        }

        return true;
    }

    /**
     * 预测规则执行结果
     * 
     * @param rule 规则
     * @param context 执行上下文
     * @return 预测结果
     */
    public Mono<Map<String, Object>> predictRuleExecution(RuleEntity rule, Map<String, Object> context) {
        return ruleManager.testRule(rule.getId(), context)
            .map(result -> {
                Map<String, Object> prediction = new HashMap<>(result);
                
                // 添加预测信息
                prediction.put("ruleId", rule.getId());
                prediction.put("ruleName", rule.getRuleName());
                prediction.put("priority", rule.getPriority());
                prediction.put("executionCount", rule.getExecutionCount());
                prediction.put("successRate", rule.getSuccessRate());
                
                // 评估执行风险
                double riskScore = calculateRiskScore(rule, context);
                prediction.put("riskScore", riskScore);
                prediction.put("riskLevel", getRiskLevel(riskScore));
                
                return prediction;
            });
    }

    /**
     * 计算风险分数
     */
    private double calculateRiskScore(RuleEntity rule, Map<String, Object> context) {
        double riskScore = 0.0;
        
        // 基于成功率计算风险
        Double successRate = rule.getSuccessRate();
        if (successRate != null) {
            riskScore += (1.0 - successRate) * 0.5;
        }
        
        // 基于执行次数计算风险
        Integer executionCount = rule.getExecutionCount();
        if (executionCount != null && executionCount < 5) {
            riskScore += 0.3;
        }
        
        // 基于规则类型计算风险
        String ruleType = rule.getRuleType();
        if ("CUSTOM".equals(ruleType)) {
            riskScore += 0.2;
        }
        
        return Math.min(riskScore, 1.0);
    }

    /**
     * 获取风险等级
     */
    private String getRiskLevel(double riskScore) {
        if (riskScore < 0.3) {
            return "LOW";
        } else if (riskScore < 0.6) {
            return "MEDIUM";
        } else if (riskScore < 0.8) {
            return "HIGH";
        } else {
            return "CRITICAL";
        }
    }

    /**
     * 获取规则推荐
     * 
     * @param taskContext 任务上下文
     * @return 推荐规则列表（带评分）
     */
    public Flux<Map<String, Object>> getRuleRecommendations(Map<String, Object> taskContext) {
        return selectRulesForTask(taskContext)
            .flatMap(rule -> predictRuleExecution(rule, taskContext)
                .map(prediction -> {
                    Map<String, Object> recommendation = new HashMap<>(prediction);
                    
                    // 计算推荐分数
                    double recommendationScore = calculateRecommendationScore(rule, prediction);
                    recommendation.put("recommendationScore", recommendationScore);
                    recommendation.put("recommendationLevel", getRecommendationLevel(recommendationScore));
                    
                    return recommendation;
                }))
            .sort((r1, r2) -> {
                double score1 = (Double) r1.get("recommendationScore");
                double score2 = (Double) r2.get("recommendationScore");
                return Double.compare(score2, score1); // 降序排序
            })
            .take(5); // 返回前5个推荐
    }

    /**
     * 计算推荐分数
     */
    private double calculateRecommendationScore(RuleEntity rule, Map<String, Object> prediction) {
        double score = 0.0;
        
        // 基于优先级
        score += (10 - rule.getPriority()) * 0.1;
        
        // 基于成功率
        Double successRate = rule.getSuccessRate();
        if (successRate != null) {
            score += successRate * 0.3;
        }
        
        // 基于条件满足度
        Boolean conditionsMet = (Boolean) prediction.get("conditionsMet");
        if (conditionsMet != null && conditionsMet) {
            score += 0.4;
        }
        
        // 基于风险分数（风险越低，分数越高）
        Double riskScore = (Double) prediction.get("riskScore");
        if (riskScore != null) {
            score += (1.0 - riskScore) * 0.2;
        }
        
        return Math.min(score, 1.0);
    }

    /**
     * 获取推荐等级
     */
    private String getRecommendationLevel(double score) {
        if (score >= 0.8) {
            return "HIGHLY_RECOMMENDED";
        } else if (score >= 0.6) {
            return "RECOMMENDED";
        } else if (score >= 0.4) {
            return "OPTIONAL";
        } else {
            return "NOT_RECOMMENDED";
        }
    }
}
