package com.weiransoft.woagent.business.tools.rules;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.rules.RuleEngine;
import com.weiransoft.woagent.core.rules.RuleManager;
import com.weiransoft.woagent.core.entity.RuleEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;

/**
 * 规则工具
 * 提供规则管理、执行、测试等功能
 * 支持智能体动态选择和执行规则
 */
@Component
public class RuleTool implements Tool {

    /**
     * 规则引擎
     */
    private final RuleEngine ruleEngine;

    /**
     * 规则管理器
     */
    private final RuleManager ruleManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param ruleEngine 规则引擎
     * @param ruleManager 规则管理器
     */
    public RuleTool(RuleEngine ruleEngine, RuleManager ruleManager) {
        this.ruleEngine = ruleEngine;
        this.ruleManager = ruleManager;
    }

    public String getToolId() {
        return "rule_tool";
    }

    @Override
    public String getName() {
        return "rule_tool";
    }

    @Override
    public String getDescription() {
        return "规则工具：提供规则管理、执行、测试等功能，支持基于知识库和经验的智能决策";
    }

    @Override
    public String getCategory() {
        return "rules";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return Arrays.asList(
            ToolParameter.string("action", "操作类型：create, update, delete, execute, test, list, enable, disable", true),
            ToolParameter.object("ruleData", "规则数据（create/update时需要）", false),
            ToolParameter.string("ruleId", "规则ID（execute/test/delete/enable/disable时需要）", false),
            ToolParameter.object("context", "执行上下文（execute/test时需要）", false),
            ToolParameter.string("category", "规则分类（list时可选）", false),
            ToolParameter.integer("limit", "返回数量限制（list时可选）", false)
        );
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        String action = context.getStringParameter("action");
        long startTime = System.currentTimeMillis();

        switch (action) {
            case "create":
                return createRule(context, startTime);
            case "update":
                return updateRule(context, startTime);
            case "delete":
                return deleteRule(context, startTime);
            case "execute":
                return executeRule(context, startTime);
            case "test":
                return testRule(context, startTime);
            case "list":
                return listRules(context, startTime);
            case "enable":
                return enableRule(context, startTime);
            case "disable":
                return disableRule(context, startTime);
            default:
                return Mono.just(ToolResult.failure(getName(), "不支持的操作类型: " + action, 0));
        }
    }

    /**
     * 创建规则
     */
    @SuppressWarnings("unchecked")
    private Mono<ToolResult> createRule(ToolExecutionContext context, long startTime) {
        try {
            Map<String, Object> ruleData = context.getParameter("ruleData", Map.class);
            RuleEntity rule = mapToRuleEntity(ruleData);
            
            return ruleManager.createRule(rule)
                .map(createdRule -> {
                    long executionTime = System.currentTimeMillis() - startTime;
                    return ToolResult.success(getName(), Map.of(
                        "ruleId", createdRule.getId(),
                        "ruleName", createdRule.getRuleName()
                    ), executionTime);
                })
                .onErrorResume(e -> {
                    long executionTime = System.currentTimeMillis() - startTime;
                    return Mono.just(ToolResult.failure(getName(), "创建规则失败: " + e.getMessage(), executionTime));
                });
        } catch (Exception e) {
            return Mono.just(ToolResult.failure(getName(), "参数解析失败: " + e.getMessage(), 0));
        }
    }

    /**
     * 更新规则
     */
    @SuppressWarnings("unchecked")
    private Mono<ToolResult> updateRule(ToolExecutionContext context, long startTime) {
        try {
            Map<String, Object> ruleData = context.getParameter("ruleData", Map.class);
            RuleEntity rule = mapToRuleEntity(ruleData);
            
            return ruleManager.updateRule(rule)
                .map(updatedRule -> {
                    long executionTime = System.currentTimeMillis() - startTime;
                    return ToolResult.success(getName(), Map.of(
                        "ruleId", updatedRule.getId(),
                        "ruleName", updatedRule.getRuleName()
                    ), executionTime);
                })
                .onErrorResume(e -> {
                    long executionTime = System.currentTimeMillis() - startTime;
                    return Mono.just(ToolResult.failure(getName(), "更新规则失败: " + e.getMessage(), executionTime));
                });
        } catch (Exception e) {
            return Mono.just(ToolResult.failure(getName(), "参数解析失败: " + e.getMessage(), 0));
        }
    }

    /**
     * 删除规则
     */
    private Mono<ToolResult> deleteRule(ToolExecutionContext context, long startTime) {
        String ruleId = context.getStringParameter("ruleId");
        
        return ruleManager.deleteRule(ruleId)
            .then(Mono.defer(() -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.success(getName(), Map.of("ruleId", ruleId), executionTime));
            }))
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "删除规则失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 执行规则
     */
    @SuppressWarnings("unchecked")
    private Mono<ToolResult> executeRule(ToolExecutionContext context, long startTime) {
        String ruleId = context.getStringParameter("ruleId");
        Map<String, Object> execContext = context.getParameter("context", Map.class, new HashMap<>());
        
        return ruleEngine.executeRule(ruleId, execContext)
            .map(result -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return ToolResult.success(getName(), Map.of(
                    "ruleId", ruleId,
                    "result", result
                ), executionTime);
            })
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "执行规则失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 测试规则
     */
    @SuppressWarnings("unchecked")
    private Mono<ToolResult> testRule(ToolExecutionContext context, long startTime) {
        String ruleId = context.getStringParameter("ruleId");
        Map<String, Object> testContext = context.getParameter("context", Map.class, new HashMap<>());
        
        return ruleManager.testRule(ruleId, testContext)
            .map(result -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return ToolResult.success(getName(), Map.of(
                    "ruleId", ruleId,
                    "testResult", result
                ), executionTime);
            })
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "测试规则失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 列出规则
     */
    private Mono<ToolResult> listRules(ToolExecutionContext context, long startTime) {
        String category = context.getStringParameter("category", null);
        Integer limit = context.getIntegerParameter("limit");
        
        Map<String, Object> filter = new HashMap<>();
        if (category != null) {
            filter.put("category", category);
        }
        if (limit != null) {
            filter.put("limit", limit);
        }
        
        return ruleManager.listRules(filter)
            .map(rules -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return ToolResult.success(getName(), Map.of(
                    "rules", rules,
                    "count", rules.size()
                ), executionTime);
            })
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "获取规则列表失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 启用规则
     */
    private Mono<ToolResult> enableRule(ToolExecutionContext context, long startTime) {
        String ruleId = context.getStringParameter("ruleId");
        
        return ruleManager.enableRule(ruleId)
            .then(Mono.defer(() -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.success(getName(), Map.of("ruleId", ruleId), executionTime));
            }))
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "启用规则失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 禁用规则
     */
    private Mono<ToolResult> disableRule(ToolExecutionContext context, long startTime) {
        String ruleId = context.getStringParameter("ruleId");
        
        return ruleManager.disableRule(ruleId)
            .then(Mono.defer(() -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.success(getName(), Map.of("ruleId", ruleId), executionTime));
            }))
            .onErrorResume(e -> {
                long executionTime = System.currentTimeMillis() - startTime;
                return Mono.just(ToolResult.failure(getName(), "禁用规则失败: " + e.getMessage(), executionTime));
            });
    }

    /**
     * 将 Map 转换为 RuleEntity
     */
    private RuleEntity mapToRuleEntity(Map<String, Object> data) {
        RuleEntity rule = new RuleEntity();
        rule.setRuleName((String) data.get("ruleName"));
        rule.setRuleType((String) data.get("ruleType"));
        rule.setRuleCategory((String) data.get("ruleCategory"));
        rule.setDescription((String) data.get("description"));
        rule.setConditions((String) data.get("conditions"));
        rule.setActions((String) data.get("actions"));
        rule.setPriority(data.get("priority") != null ? ((Number) data.get("priority")).intValue() : 5);
        rule.setEnabled(data.get("enabled") != null ? (Boolean) data.get("enabled") : true);
        rule.setTriggerType((String) data.get("triggerType"));
        rule.setTriggerConfig((String) data.get("triggerConfig"));
        rule.setKnowledgeBaseIds((String) data.get("knowledgeBaseIds"));
        rule.setExperienceTypes((String) data.get("experienceTypes"));
        return rule;
    }

    @Override
    public String getExample() {
        return """
            // 创建规则
            {
              "action": "create",
              "ruleData": {
                "ruleName": "知识库决策规则",
                "ruleType": "KNOWLEDGE_BASED",
                "ruleCategory": "DECISION",
                "description": "基于知识库的决策规则",
                "conditions": "[{\\"conditionType\\": \\"KNOWLEDGE_QUERY\\", \\"operator\\": \\"CONTAINS\\"}]",
                "actions": "[{\\"actionType\\": \\"NOTIFY\\", \\"target\\": \\"BOSS\\"}]",
                "priority": 1,
                "triggerType": "EVENT_DRIVEN"
              }
            }
            
            // 执行规则
            {
              "action": "execute",
              "ruleId": "rule123",
              "context": {
                "taskId": "task456",
                "userId": "user789"
              }
            }
            """;
    }
}
