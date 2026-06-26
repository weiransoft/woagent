package com.weiransoft.woagent.business.workflow;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

/**
 * 工作流节点
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkflowNode {

    private String nodeId;
    private String name;
    private String type;
    private Map<String, Object> config;

    /**
     * 默认构造方法（Jackson 反序列化需要）
     */
    public WorkflowNode() {
        this.config = new java.util.concurrent.ConcurrentHashMap<>();
    }

    /**
     * 构造方法
     * @param nodeId 节点ID
     * @param name 节点名称
     * @param type 节点类型
     */
    public WorkflowNode(String nodeId, String name, String type) {
        this.nodeId = nodeId;
        this.name = name;
        this.type = type;
        this.config = new java.util.concurrent.ConcurrentHashMap<>();
    }

    /**
     * 构造方法
     * @param nodeId 节点ID
     * @param name 节点名称
     * @param type 节点类型
     * @param config 节点配置
     */
    public WorkflowNode(String nodeId, String name, String type, Map<String, Object> config) {
        this.nodeId = nodeId;
        this.name = name;
        this.type = type;
        this.config = config != null ? config : new java.util.concurrent.ConcurrentHashMap<>();
    }

    /**
     * 获取节点ID
     * @return 节点ID
     */
    public String getNodeId() {
        return nodeId;
    }

    /**
     * 获取节点名称
     * @return 节点名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取节点类型
     * @return 节点类型
     */
    public String getType() {
        return type;
    }

    /**
     * 获取节点配置
     * @return 节点配置
     */
    public Map<String, Object> getConfig() {
        return config;
    }

    /**
     * 设置节点ID（Jackson 反序列化需要）
     * @param nodeId 节点ID
     */
    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    /**
     * 设置节点名称（Jackson 反序列化需要）
     * @param name 节点名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 设置节点类型（Jackson 反序列化需要）
     * @param type 节点类型
     */
    public void setType(String type) {
        this.type = type;
    }

    /**
     * 设置配置项
     * @param key 配置键
     * @param value 配置值
     */
    public void setConfig(String key, Object value) {
        config.put(key, value);
    }

    /**
     * 获取配置项
     * @param key 配置键
     * @return 配置值
     */
    public Object getConfig(String key) {
        return config.get(key);
    }

    /**
     * 设置属性
     * @param key 属性键
     * @param value 属性值
     */
    public void setProperty(String key, Object value) {
        setConfig(key, value);
    }

    /**
     * 设置参数
     * @param key 参数键
     * @param value 参数值
     */
    public void setParameter(String key, Object value) {
        setConfig(key, value);
    }

    /**
     * 执行节点
     * @param context 执行上下文
     * @return 执行结果
     */
    public Object execute(Map<String, Object> context) {
        // 根据节点类型执行不同的逻辑
        switch (type) {
            case "agent":
                return executeAgentNode(context);
            case "tool":
                return executeToolNode(context);
            case "condition":
                return executeConditionNode(context);
            case "loop":
                return executeLoopNode(context);
            case "parallel":
                return executeParallelNode(context);
            default:
                return executeDefaultNode(context);
        }
    }

    /**
     * 执行智能体节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeAgentNode(Map<String, Object> context) {
        String agentId = (String) config.get("agentId");
        String task = (String) config.get("task");
        return "Agent " + agentId + " executed task: " + task;
    }

    /**
     * 执行工具节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeToolNode(Map<String, Object> context) {
        String toolId = (String) config.get("toolId");
        Object input = config.get("input");
        return "Tool " + toolId + " executed with input: " + input;
    }

    /**
     * 执行条件节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeConditionNode(Map<String, Object> context) {
        String condition = (String) config.get("condition");
        String trueNodeId = (String) config.get("trueNodeId");
        String falseNodeId = (String) config.get("falseNodeId");
        
        ConditionEvaluator evaluator = new ConditionEvaluator();
        boolean result = evaluator.evaluate(condition, context);
        
        // 存储条件结果到上下文
        context.put("conditionResult", result);
        
        // 返回下一个节点ID
        return result ? trueNodeId : falseNodeId;
    }

    /**
     * 执行循环节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeLoopNode(Map<String, Object> context) {
        String loopNodeId = (String) config.get("loopNodeId");
        String exitCondition = (String) config.get("exitCondition");
        int maxIterations = config.containsKey("maxIterations") ? (int) config.get("maxIterations") : 10;
        
        // 获取当前迭代次数
        int currentIteration = context.containsKey("loopIteration") ? (int) context.get("loopIteration") : 0;
        currentIteration++;
        context.put("loopIteration", currentIteration);
        
        // 检查是否达到最大迭代次数
        if (currentIteration >= maxIterations) {
            context.remove("loopIteration");
            return config.get("exitNodeId");
        }
        
        // 检查退出条件
        if (exitCondition != null) {
            ConditionEvaluator evaluator = new ConditionEvaluator();
            if (evaluator.evaluate(exitCondition, context)) {
                context.remove("loopIteration");
                return config.get("exitNodeId");
            }
        }
        
        // 继续循环
        return loopNodeId;
    }

    /**
     * 执行并行节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeParallelNode(Map<String, Object> context) {
        return "Parallel node executed";
    }

    /**
     * 执行默认节点
     * @param context 执行上下文
     * @return 执行结果
     */
    private Object executeDefaultNode(Map<String, Object> context) {
        return "Default node executed";
    }
}
