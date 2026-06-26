package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.prompt.TokenBudgetManager;
import com.weiransoft.woagent.core.prompt.TaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 渐进式上下文加载器
 * 实现三层加载策略：Metadata（元数据层）、Instruction（指令层）、Resource（资源层）
 * 结合 TokenBudgetManager 的预算分配与 ContextFilter 的智能过滤
 *
 * 设计原则：
 * 1. 按需加载：仅在需要时加载完整内容
 * 2. Token 效率：严格遵守 Token 预算
 * 3. 对抗"中间迷失"：优先保留最近和最相关的内容
 *
 * 使用示例：
 * ```java
 * ProgressiveContextLoader loader = new ProgressiveContextLoader(contextFilter, tokenBudgetManager);
 * ContextLayers layers = loader.loadLayers(taskContext, TaskType.COMPLEX);
 * ```
 */
@Component
public class ProgressiveContextLoader {

    private static final Logger log = LoggerFactory.getLogger(ProgressiveContextLoader.class);

    /**
     * 元数据层层数限制（Token 预算的 10%）
     */
    private static final double METADATA_RATIO = 0.10;

    /**
     * 指令层层数限制（Token 预算的 40%）
     */
    private static final double INSTRUCTION_RATIO = 0.40;

    /**
     * 资源层层数限制（Token 预算的 50%）
     */
    private static final double RESOURCE_RATIO = 0.50;

    /**
     * 上下文过滤器
     */
    private final ContextFilter contextFilter;

    /**
     * Token 预算管理器
     */
    private final TokenBudgetManager tokenBudgetManager;

    /**
     * 构造方法
     */
    public ProgressiveContextLoader(ContextFilter contextFilter, TokenBudgetManager tokenBudgetManager) {
        this.contextFilter = contextFilter;
        this.tokenBudgetManager = tokenBudgetManager;
    }

    /**
     * 加载三层上下文
     *
     * @param taskContext 任务上下文
     * @param taskType 任务类型
     * @return 三层上下文
     */
    public ContextLayers loadLayers(TaskContext taskContext, com.weiransoft.woagent.core.prompt.TaskType taskType) {
        log.info("开始加载三层上下文，任务类型：{}", taskType);

        // 获取预算分配
        TokenBudgetManager.BudgetAllocation allocation = tokenBudgetManager
                .getBudgetAllocation(taskType)
                .block();

        if (allocation == null) {
            log.error("获取 Token 预算分配失败，使用默认值");
            allocation = createDefaultAllocation();
        }

        // 计算各层预算
        int maxTokens = allocation.getMaxTokens();
        int metadataBudget = calculateBudget(maxTokens, METADATA_RATIO);
        int instructionBudget = calculateBudget(maxTokens, INSTRUCTION_RATIO);
        int resourceBudget = calculateBudget(maxTokens, RESOURCE_RATIO);

        log.debug("三层预算分配 - 总计: {}, 元数据: {}, 指令: {}, 资源: {}",
                maxTokens, metadataBudget, instructionBudget, resourceBudget);

        // 加载各层
        MetadataLayer metadataLayer = loadMetadataLayer(taskContext, metadataBudget);
        InstructionLayer instructionLayer = loadInstructionLayer(taskContext, instructionBudget);
        ResourceLayer resourceLayer = loadResourceLayer(taskContext, resourceBudget);

        ContextLayers layers = new ContextLayers();
        layers.setMetadata(metadataLayer);
        layers.setInstruction(instructionLayer);
        layers.setResource(resourceLayer);
        layers.setTaskType(taskType != null ? taskType.name() : "STANDARD");
        layers.setTotalBudget(maxTokens);

        log.info("三层上下文加载完成 - 元数据: {} tokens, 指令: {} tokens, 资源: {} tokens",
                metadataLayer.getEstimatedTokens(),
                instructionLayer.getEstimatedTokens(),
                resourceLayer.getEstimatedTokens());

        return layers;
    }

    /**
     * 加载元数据层（始终加载，控制在最小预算内）
     *
     * @param taskContext 任务上下文
     * @param budget Token 预算
     * @return 元数据层
     */
    private MetadataLayer loadMetadataLayer(TaskContext taskContext, int budget) {
        MetadataLayer layer = new MetadataLayer();

        if (taskContext == null) {
            return layer;
        }

        List<MetadataEntry> entries = new ArrayList<>();

        // 加载任务定义元数据
        if (taskContext.getTaskDefinition() != null) {
            TaskDefinition def = taskContext.getTaskDefinition();
            entries.add(new MetadataEntry(
                    "task_type",
                    def.getTaskType().name(),
                    estimateTokens(def.getTaskType().name())
            ));
            entries.add(new MetadataEntry(
                    "task_goal",
                    def.getGoal(),
                    estimateTokens(def.getGoal())
            ));
        }

        // 加载工作内存摘要
        if (taskContext.getWorkingMemory() != null) {
            WorkingMemory memory = taskContext.getWorkingMemory();
            int thoughtCount = memory.getThoughtHistory() != null ? memory.getThoughtHistory().size() : 0;
            int resultCount = memory.getIntermediateResults() != null ? memory.getIntermediateResults().size() : 0;

            entries.add(new MetadataEntry(
                    "thought_count",
                    String.valueOf(thoughtCount),
                    5
            ));
            entries.add(new MetadataEntry(
                    "result_count",
                    String.valueOf(resultCount),
                    5
            ));
        }

        // 根据预算裁剪
        layer.setEntries(trimToBudget(entries, budget));
        layer.setEstimatedTokens(calculateTotalTokens(layer.getEntries()));

        log.debug("元数据层加载完成，条目数: {}, 预算: {}, 实际: {}",
                layer.getEntries().size(), budget, layer.getEstimatedTokens());

        return layer;
    }

    /**
     * 加载指令层（按需加载）
     *
     * @param taskContext 任务上下文
     * @param budget Token 预算
     * @return 指令层
     */
    private InstructionLayer loadInstructionLayer(TaskContext taskContext, int budget) {
        InstructionLayer layer = new InstructionLayer();

        if (taskContext == null) {
            return layer;
        }

        List<InstructionEntry> entries = new ArrayList<>();

        // 加载任务定义详情
        if (taskContext.getTaskDefinition() != null) {
            TaskDefinition def = taskContext.getTaskDefinition();
            if (def.getGoal() != null) {
                entries.add(new InstructionEntry(
                        "task_goal",
                        def.getGoal(),
                        estimateTokens(def.getGoal())
                ));
            }
            if (def.getRequirements() != null) {
                entries.add(new InstructionEntry(
                        "task_requirements",
                        def.getRequirements(),
                        estimateTokens(def.getRequirements())
                ));
            }
            if (def.getConstraints() != null) {
                entries.add(new InstructionEntry(
                        "task_constraints",
                        def.getConstraints(),
                        estimateTokens(def.getConstraints())
                ));
            }
        }

        // 加载思考历史摘要（最近的 3 条）
        if (taskContext.getWorkingMemory() != null &&
                taskContext.getWorkingMemory().getThoughtHistory() != null) {
            var thoughts = taskContext.getWorkingMemory().getThoughtHistory();
            int count = Math.min(3, thoughts.size());
            for (int i = thoughts.size() - count; i < thoughts.size(); i++) {
                ThoughtRecord thought = thoughts.get(i);
                String summary = String.format("[%d] %s -> %s",
                        i + 1,
                        truncate(thought.getInput(), 50),
                        truncate(thought.getOutput(), 50));
                entries.add(new InstructionEntry(
                        "thought_" + (i + 1),
                        summary,
                        estimateTokens(summary)
                ));
            }
        }

        // 根据预算裁剪
        layer.setEntries(trimInstructionsToBudget(entries, budget));
        layer.setEstimatedTokens(calculateTotalInstructionTokens(layer.getEntries()));

        log.debug("指令层加载完成，条目数: {}, 预算: {}, 实际: {}",
                layer.getEntries().size(), budget, layer.getEstimatedTokens());

        return layer;
    }

    /**
     * 加载资源层（执行时加载）
     *
     * @param taskContext 任务上下文
     * @param budget Token 预算
     * @return 资源层
     */
    private ResourceLayer loadResourceLayer(TaskContext taskContext, int budget) {
        ResourceLayer layer = new ResourceLayer();

        if (taskContext == null) {
            return layer;
        }

        List<ResourceEntry> entries = new ArrayList<>();

        // 加载中间结果（最近的 5 条）
        if (taskContext.getWorkingMemory() != null &&
                taskContext.getWorkingMemory().getIntermediateResults() != null) {
            var results = taskContext.getWorkingMemory().getIntermediateResults();
            int startIndex = Math.max(0, results.size() - 5);
            for (int i = startIndex; i < results.size(); i++) {
                IntermediateResult result = results.get(i);
                entries.add(new ResourceEntry(
                        "result_" + (i + 1),
                        result.getContent(),
                        estimateTokens(result.getContent())
                ));
            }
        }

        // 根据预算裁剪
        layer.setEntries(trimResourcesToBudget(entries, budget));
        layer.setEstimatedTokens(calculateTotalResourceTokens(layer.getEntries()));

        log.debug("资源层加载完成，条目数: {}, 预算: {}, 实际: {}",
                layer.getEntries().size(), budget, layer.getEstimatedTokens());

        return layer;
    }

    /**
     * 计算预算
     */
    private int calculateBudget(int maxTokens, double ratio) {
        return (int) (maxTokens * ratio);
    }

    /**
     * 估算 token 数
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        // 简化估算：中文约 1.5 token/字符，英文约 0.25 token/字符
        int chineseChars = (int) text.codePoints().filter(c -> c > 0x3000 && c <= 0x9FFF).count();
        int otherChars = text.length() - chineseChars;
        return (int) (chineseChars * 1.5 + otherChars * 0.25);
    }

    /**
     * 裁剪元数据条目到预算内
     */
    private List<MetadataEntry> trimToBudget(List<MetadataEntry> entries, int budget) {
        List<MetadataEntry> result = new ArrayList<>();
        int total = 0;

        for (MetadataEntry entry : entries) {
            if (total + entry.getEstimatedTokens() <= budget) {
                result.add(entry);
                total += entry.getEstimatedTokens();
            } else {
                break;
            }
        }

        return result;
    }

    /**
     * 裁剪指令条目到预算内
     */
    private List<InstructionEntry> trimInstructionsToBudget(List<InstructionEntry> entries, int budget) {
        List<InstructionEntry> result = new ArrayList<>();
        int total = 0;

        for (InstructionEntry entry : entries) {
            if (total + entry.getEstimatedTokens() <= budget) {
                result.add(entry);
                total += entry.getEstimatedTokens();
            } else {
                // 尝试添加截断后的版本
                String truncated = truncate(entry.getContent(), entry.getEstimatedTokens() / 2);
                int truncatedTokens = estimateTokens(truncated);
                if (total + truncatedTokens <= budget) {
                    result.add(new InstructionEntry(entry.getKey(), truncated, truncatedTokens));
                    total += truncatedTokens;
                }
                break;
            }
        }

        return result;
    }

    /**
     * 裁剪资源条目到预算内
     */
    private List<ResourceEntry> trimResourcesToBudget(List<ResourceEntry> entries, int budget) {
        List<ResourceEntry> result = new ArrayList<>();
        int total = 0;

        for (ResourceEntry entry : entries) {
            if (total + entry.getEstimatedTokens() <= budget) {
                result.add(entry);
                total += entry.getEstimatedTokens();
            } else {
                // 优先保留最新的资源
                continue;
            }
        }

        // 如果超出预算，从旧资源开始裁剪
        while (total > budget && result.size() > 1) {
            ResourceEntry removed = result.remove(0);
            total -= removed.getEstimatedTokens();
        }

        return result;
    }

    /**
     * 计算总 token 数
     */
    private int calculateTotalTokens(List<MetadataEntry> entries) {
        return entries.stream().mapToInt(MetadataEntry::getEstimatedTokens).sum();
    }

    /**
     * 计算指令层总 token 数
     */
    private int calculateTotalInstructionTokens(List<InstructionEntry> entries) {
        return entries.stream().mapToInt(InstructionEntry::getEstimatedTokens).sum();
    }

    /**
     * 计算资源层总 token 数
     */
    private int calculateTotalResourceTokens(List<ResourceEntry> entries) {
        return entries.stream().mapToInt(ResourceEntry::getEstimatedTokens).sum();
    }

    /**
     * 截断字符串
     */
    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }

    /**
     * 创建默认预算分配
     */
    private TokenBudgetManager.BudgetAllocation createDefaultAllocation() {
        TokenBudgetManager.BudgetAllocation allocation = new TokenBudgetManager.BudgetAllocation();
        allocation.setMaxTokens(4096);
        allocation.setTaskType(TaskType.STANDARD);
        allocation.setSystemPromptTokens(1228);
        allocation.setContextInjectionTokens(1638);
        allocation.setConversationHistoryTokens(819);
        allocation.setResponseReserveTokens(409);
        return allocation;
    }

    /**
     * 三层上下文容器
     */
    public static class ContextLayers {
        private MetadataLayer metadata;
        private InstructionLayer instruction;
        private ResourceLayer resource;
        private String taskType;
        private int totalBudget;

        public MetadataLayer getMetadata() { return metadata; }
        public void setMetadata(MetadataLayer metadata) { this.metadata = metadata; }
        public InstructionLayer getInstruction() { return instruction; }
        public void setInstruction(InstructionLayer instruction) { this.instruction = instruction; }
        public ResourceLayer getResource() { return resource; }
        public void setResource(ResourceLayer resource) { this.resource = resource; }
        public String getTaskType() { return taskType; }
        public void setTaskType(String taskType) { this.taskType = taskType; }
        public int getTotalBudget() { return totalBudget; }
        public void setTotalBudget(int totalBudget) { this.totalBudget = totalBudget; }

        public int getTotalEstimatedTokens() {
            int total = 0;
            if (metadata != null) total += metadata.getEstimatedTokens();
            if (instruction != null) total += instruction.getEstimatedTokens();
            if (resource != null) total += resource.getEstimatedTokens();
            return total;
        }
    }

    /**
     * 元数据层
     */
    public static class MetadataLayer {
        private List<MetadataEntry> entries = new ArrayList<>();
        private int estimatedTokens;

        public List<MetadataEntry> getEntries() { return entries; }
        public void setEntries(List<MetadataEntry> entries) { this.entries = entries; }
        public int getEstimatedTokens() { return estimatedTokens; }
        public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    }

    /**
     * 元数据条目
     */
    public static class MetadataEntry {
        private final String key;
        private final String value;
        private final int estimatedTokens;

        public MetadataEntry(String key, String value, int estimatedTokens) {
            this.key = key;
            this.value = value;
            this.estimatedTokens = estimatedTokens;
        }

        public String getKey() { return key; }
        public String getValue() { return value; }
        public int getEstimatedTokens() { return estimatedTokens; }
    }

    /**
     * 指令层
     */
    public static class InstructionLayer {
        private List<InstructionEntry> entries = new ArrayList<>();
        private int estimatedTokens;

        public List<InstructionEntry> getEntries() { return entries; }
        public void setEntries(List<InstructionEntry> entries) { this.entries = entries; }
        public int getEstimatedTokens() { return estimatedTokens; }
        public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    }

    /**
     * 指令条目
     */
    public static class InstructionEntry {
        private final String key;
        private final String content;
        private final int estimatedTokens;

        public InstructionEntry(String key, String content, int estimatedTokens) {
            this.key = key;
            this.content = content;
            this.estimatedTokens = estimatedTokens;
        }

        public String getKey() { return key; }
        public String getContent() { return content; }
        public int getEstimatedTokens() { return estimatedTokens; }
    }

    /**
     * 资源层
     */
    public static class ResourceLayer {
        private List<ResourceEntry> entries = new ArrayList<>();
        private int estimatedTokens;

        public List<ResourceEntry> getEntries() { return entries; }
        public void setEntries(List<ResourceEntry> entries) { this.entries = entries; }
        public int getEstimatedTokens() { return estimatedTokens; }
        public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    }

    /**
     * 资源条目
     */
    public static class ResourceEntry {
        private final String key;
        private final String content;
        private final int estimatedTokens;

        public ResourceEntry(String key, String content, int estimatedTokens) {
            this.key = key;
            this.content = content;
            this.estimatedTokens = estimatedTokens;
        }

        public String getKey() { return key; }
        public String getContent() { return content; }
        public int getEstimatedTokens() { return estimatedTokens; }
    }
}