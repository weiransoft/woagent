package com.weiransoft.woagent.business.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 循环节点
 * 支持多种循环模式的执行节点
 * 
 * 功能特性：
 * - 支持计数循环（固定次数）
 * - 支持条件循环（While/Until）
 * - 支持集合遍历（For Each）
 * - 支持循环中断条件
 * - 支持最大迭代限制
 */
public class LoopNode extends WorkflowNode {

    private static final Logger logger = LoggerFactory.getLogger(LoopNode.class);

    /**
     * 循环类型
     */
    public enum LoopType {
        /**
         * 计数循环：固定次数循环
         */
        COUNT("计数循环", "执行固定次数的循环"),

        /**
         * While 循环：条件为真时继续
         */
        WHILE("While循环", "条件为真时继续执行"),

        /**
         * Until 循环：条件为真时停止
         */
        UNTIL("Until循环", "条件为真时停止执行"),

        /**
         * For Each 循环：遍历集合
         */
        FOR_EACH("遍历循环", "遍历集合中的每个元素");

        private final String displayName;
        private final String description;

        LoopType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 循环类型
     */
    private LoopType loopType = LoopType.COUNT;

    /**
     * 循环体节点
     */
    private WorkflowNode bodyNode;

    /**
     * 循环次数（用于 COUNT 类型）
     */
    private int iterations = 1;

    /**
     * 循环条件（用于 WHILE/UNTIL 类型）
     */
    private String condition;

    /**
     * 条件求值器
     */
    private final ConditionNode.ConditionEvaluator evaluator;

    /**
     * 集合变量名（用于 FOR_EACH 类型）
     */
    private String collectionVariable;

    /**
     * 元素变量名（用于 FOR_EACH 类型）
     */
    private String elementVariable = "item";

    /**
     * 最大迭代次数（防止死循环）
     */
    private int maxIterations = 1000;

    /**
     * 循环索引变量名
     */
    private String indexVariable = "index";

    /**
     * 循环结果
     */
    public static class LoopResult {
        private final List<Object> iterationResults = new ArrayList<>();
        private int completedIterations = 0;
        private boolean earlyExit = false;
        private String exitReason;
        private long executionTimeMs = 0;

        /**
         * 添加迭代结果
         */
        public void addIterationResult(Object result) {
            iterationResults.add(result);
            completedIterations++;
        }

        /**
         * 标记提前退出
         */
        public void markEarlyExit(String reason) {
            this.earlyExit = true;
            this.exitReason = reason;
        }

        public List<Object> getIterationResults() {
            return iterationResults;
        }

        public int getCompletedIterations() {
            return completedIterations;
        }

        public boolean isEarlyExit() {
            return earlyExit;
        }

        public String getExitReason() {
            return exitReason;
        }

        public long getExecutionTimeMs() {
            return executionTimeMs;
        }

        public void setExecutionTimeMs(long executionTimeMs) {
            this.executionTimeMs = executionTimeMs;
        }
    }

    /**
     * 构造方法
     * 
     * @param nodeId 节点 ID
     * @param name 节点名称
     */
    public LoopNode(String nodeId, String name) {
        super(nodeId, name, "loop");
        this.evaluator = new ConditionNode.ConditionEvaluator();
    }

    /**
     * 设置循环类型
     * 
     * @param loopType 循环类型
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setLoopType(LoopType loopType) {
        this.loopType = loopType;
        return this;
    }

    /**
     * 设置循环体节点
     * 
     * @param bodyNode 循环体节点
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setBodyNode(WorkflowNode bodyNode) {
        this.bodyNode = bodyNode;
        return this;
    }

    /**
     * 设置循环次数
     * 
     * @param iterations 循环次数
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setIterations(int iterations) {
        this.iterations = iterations;
        return this;
    }

    /**
     * 设置循环条件
     * 
     * @param condition 条件表达式
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setCondition(String condition) {
        this.condition = condition;
        return this;
    }

    /**
     * 设置集合变量
     * 
     * @param collectionVariable 集合变量名
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setCollectionVariable(String collectionVariable) {
        this.collectionVariable = collectionVariable;
        return this;
    }

    /**
     * 设置元素变量名
     * 
     * @param elementVariable 元素变量名
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setElementVariable(String elementVariable) {
        this.elementVariable = elementVariable;
        return this;
    }

    /**
     * 设置最大迭代次数
     * 
     * @param maxIterations 最大迭代次数
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
        return this;
    }

    /**
     * 设置索引变量名
     * 
     * @param indexVariable 索引变量名
     * @return 当前节点（支持链式调用）
     */
    public LoopNode setIndexVariable(String indexVariable) {
        this.indexVariable = indexVariable;
        return this;
    }

    /**
     * 执行循环
     * 
     * @param context 执行上下文
     * @return 循环结果
     */
    @Override
    public Object execute(Map<String, Object> context) {
        logger.info("开始执行循环节点：nodeId={}, loopType={}", getNodeId(), loopType);
        
        LoopResult result = new LoopResult();
        long startTime = System.currentTimeMillis();

        if (bodyNode == null) {
            logger.warn("循环节点的循环体为空：nodeId={}", getNodeId());
            result.setExecutionTimeMs(0);
            return result;
        }

        try {
            switch (loopType) {
                case COUNT:
                    executeCountLoop(context, result);
                    break;
                case WHILE:
                    executeWhileLoop(context, result);
                    break;
                case UNTIL:
                    executeUntilLoop(context, result);
                    break;
                case FOR_EACH:
                    executeForEachLoop(context, result);
                    break;
            }
            
            logger.info("循环节点执行完成：nodeId={}, iterations={}, earlyExit={}", 
                    getNodeId(), result.getCompletedIterations(), result.isEarlyExit());
        } catch (Exception e) {
            logger.error("循环节点执行异常：nodeId={}, error={}", getNodeId(), e.getMessage(), e);
            result.markEarlyExit("执行异常：" + e.getMessage());
        }

        result.setExecutionTimeMs(System.currentTimeMillis() - startTime);
        logger.debug("循环执行耗时：nodeId={}, timeMs={}ms", getNodeId(), result.getExecutionTimeMs());
        return result;
    }

    /**
     * 执行计数循环
     */
    private void executeCountLoop(Map<String, Object> context, LoopResult result) {
        int actualIterations = Math.min(iterations, maxIterations);

        for (int i = 0; i < actualIterations; i++) {
            // 设置索引变量
            context.put(indexVariable, i);

            // 检查中断条件
            if (shouldBreak(context)) {
                result.markEarlyExit("满足中断条件");
                break;
            }

            // 执行循环体
            Object iterationResult = bodyNode.execute(context);
            result.addIterationResult(iterationResult);

            // 检查继续条件
            if (!shouldContinue(context)) {
                result.markEarlyExit("不满足继续条件");
                break;
            }
        }
    }

    /**
     * 执行 While 循环
     */
    private void executeWhileLoop(Map<String, Object> context, LoopResult result) {
        int iteration = 0;

        while (iteration < maxIterations) {
            // 检查循环条件
            if (condition != null && !evaluator.evaluate(condition, context)) {
                break;
            }

            // 设置索引变量
            context.put(indexVariable, iteration);

            // 执行循环体
            Object iterationResult = bodyNode.execute(context);
            result.addIterationResult(iterationResult);

            iteration++;

            // 检查继续条件
            if (!shouldContinue(context)) {
                result.markEarlyExit("不满足继续条件");
                break;
            }
        }

        if (iteration >= maxIterations) {
            result.markEarlyExit("达到最大迭代次数");
        }
    }

    /**
     * 执行 Until 循环
     */
    private void executeUntilLoop(Map<String, Object> context, LoopResult result) {
        int iteration = 0;

        while (iteration < maxIterations) {
            // 设置索引变量
            context.put(indexVariable, iteration);

            // 执行循环体
            Object iterationResult = bodyNode.execute(context);
            result.addIterationResult(iterationResult);

            iteration++;

            // 检查循环条件（条件为真时停止）
            if (condition != null && evaluator.evaluate(condition, context)) {
                break;
            }

            // 检查继续条件
            if (!shouldContinue(context)) {
                result.markEarlyExit("不满足继续条件");
                break;
            }
        }

        if (iteration >= maxIterations) {
            result.markEarlyExit("达到最大迭代次数");
        }
    }

    /**
     * 执行 For Each 循环
     */
    @SuppressWarnings("unchecked")
    private void executeForEachLoop(Map<String, Object> context, LoopResult result) {
        if (collectionVariable == null) {
            result.markEarlyExit("未设置集合变量");
            return;
        }

        Object collection = context.get(collectionVariable);
        if (collection == null) {
            result.markEarlyExit("集合变量为空: " + collectionVariable);
            return;
        }

        Iterable<Object> iterable;
        if (collection instanceof Iterable) {
            iterable = (Iterable<Object>) collection;
        } else if (collection.getClass().isArray()) {
            List<Object> list = new ArrayList<>();
            for (Object item : (Object[]) collection) {
                list.add(item);
            }
            iterable = list;
        } else {
            result.markEarlyExit("变量不是可遍历类型: " + collectionVariable);
            return;
        }

        int iteration = 0;
        for (Object item : iterable) {
            if (iteration >= maxIterations) {
                result.markEarlyExit("达到最大迭代次数");
                break;
            }

            // 设置元素变量和索引变量
            context.put(elementVariable, item);
            context.put(indexVariable, iteration);

            // 检查中断条件
            if (shouldBreak(context)) {
                result.markEarlyExit("满足中断条件");
                break;
            }

            // 执行循环体
            Object iterationResult = bodyNode.execute(context);
            result.addIterationResult(iterationResult);

            iteration++;

            // 检查继续条件
            if (!shouldContinue(context)) {
                result.markEarlyExit("不满足继续条件");
                break;
            }
        }
    }

    /**
     * 检查是否应该中断循环
     * 
     * @param context 执行上下文
     * @return 是否中断
     */
    private boolean shouldBreak(Map<String, Object> context) {
        Object breakFlag = context.get("_loopBreak");
        if (breakFlag instanceof Boolean) {
            return (Boolean) breakFlag;
        }
        return false;
    }

    /**
     * 检查是否应该继续循环
     * 
     * @param context 执行上下文
     * @return 是否继续
     */
    private boolean shouldContinue(Map<String, Object> context) {
        Object continueFlag = context.get("_loopContinue");
        if (continueFlag instanceof Boolean) {
            return (Boolean) continueFlag;
        }
        return true;
    }

    // Getters

    public LoopType getLoopType() {
        return loopType;
    }

    public WorkflowNode getBodyNode() {
        return bodyNode;
    }

    public int getIterations() {
        return iterations;
    }

    public String getCondition() {
        return condition;
    }

    public String getCollectionVariable() {
        return collectionVariable;
    }

    public String getElementVariable() {
        return elementVariable;
    }

    public int getMaxIterations() {
        return maxIterations;
    }

    public String getIndexVariable() {
        return indexVariable;
    }
}
