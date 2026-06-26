package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 变异器组件
 *
 * 负责生成Agent代码组件的变体。
 * 支持多种变异策略：随机变异、交叉变异、导向性变异。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class Mutator {

    private static final Logger logger = LoggerFactory.getLogger(Mutator.class);

    /**
     * 默认变异率
     */
    private static final double DEFAULT_MUTATION_RATE = 0.1;

    /**
     * 默认变异幅度
     */
    private static final double DEFAULT_MUTATION_MAGNITUDE = 0.2;

    /**
     * 变异率
     */
    private double mutationRate;

    /**
     * 变异幅度
     */
    private double mutationMagnitude;

    /**
     * 随机数生成器
     */
    private final Random random;

    /**
     * 构造函数
     */
    public Mutator() {
        this(DEFAULT_MUTATION_RATE, DEFAULT_MUTATION_MAGNITUDE);
    }

    /**
     * 构造函数
     *
     * @param mutationRate 变异率
     * @param mutationMagnitude 变异幅度
     */
    public Mutator(double mutationRate, double mutationMagnitude) {
        this.mutationRate = mutationRate;
        this.mutationMagnitude = mutationMagnitude;
        this.random = new Random();
        logger.info("Mutator初始化完成，变异率: {}, 变异幅度: {}", mutationRate, mutationMagnitude);
    }

    /**
     * 变异组件
     *
     * @param component 原始组件
     * @return 变异后的组件
     */
    public AgentCodeComponent mutate(AgentCodeComponent component) {
        if (component == null) {
            throw new IllegalArgumentException("组件不能为空");
        }

        AgentCodeComponent mutated = component.deepCopy();
        String content = mutated.getContent();

        if (content == null || content.isEmpty()) {
            logger.warn("组件内容为空，跳过变异: {}", component.getComponentId());
            return mutated;
        }

        String mutatedContent;
        switch (component.getComponentType()) {
            case PROMPT:
                mutatedContent = mutatePrompt(content);
                break;
            case TOOL:
                mutatedContent = mutateTool(content);
                break;
            case STRATEGY:
                mutatedContent = mutateStrategy(content);
                break;
            case WORKFLOW:
                mutatedContent = mutateWorkflow(content);
                break;
            default:
                mutatedContent = applyRandomMutation(content);
        }

        mutated.setContent(mutatedContent);
        logger.debug("组件变异完成: id={}, type={}", mutated.getComponentId(), mutated.getComponentType());

        return mutated;
    }

    /**
     * 交叉变异
     *
     * 将两个组件交叉组合生成新组件
     *
     * @param component1 组件1
     * @param component2 组件2
     * @return 交叉后的组件
     */
    public AgentCodeComponent crossover(AgentCodeComponent component1, AgentCodeComponent component2) {
        if (component1 == null || component2 == null) {
            throw new IllegalArgumentException("组件不能为空");
        }

        if (!component1.getComponentType().equals(component2.getComponentType())) {
            throw new IllegalArgumentException("交叉变异的组件类型必须相同");
        }

        String content1 = component1.getContent();
        String content2 = component2.getContent();

        if (content1 == null || content2 == null) {
            return component1.deepCopy();
        }

        String crossedContent = doCrossover(content1, content2);
        AgentCodeComponent crossed = component1.deepCopy();
        crossed.setContent(crossedContent);

        logger.debug("组件交叉完成: type={}", component1.getComponentType());
        return crossed;
    }

    /**
     * 批量变异
     *
     * @param components 组件列表
     * @param count 变异数量
     * @return 变异后的组件列表
     */
    public List<AgentCodeComponent> mutateBatch(List<AgentCodeComponent> components, int count) {
        if (components == null || components.isEmpty()) {
            return Collections.emptyList();
        }

        List<AgentCodeComponent> mutated = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            AgentCodeComponent original = components.get(random.nextInt(components.size()));
            mutated.add(mutate(original));
        }

        logger.debug("批量变异完成: 原始数量={}, 变异数量={}", components.size(), count);
        return mutated;
    }

    /**
     * 提示词变异
     */
    private String mutatePrompt(String content) {
        String[] lines = content.split("\n");
        if (lines.length <= 1) {
            return applyRandomMutation(content);
        }

        int mutationType = random.nextInt(4);
        switch (mutationType) {
            case 0:
                return mutateAddLine(lines);
            case 1:
                return mutateRemoveLine(lines);
            case 2:
                return mutateModifyLine(lines);
            case 3:
            default:
                return applyRandomMutation(content);
        }
    }

    /**
     * 工具变异
     */
    private String mutateTool(String content) {
        return applyRandomMutation(content);
    }

    /**
     * 策略变异
     */
    private String mutateStrategy(String content) {
        return applyRandomMutation(content);
    }

    /**
     * 工作流变异
     */
    private String mutateWorkflow(String content) {
        String[] lines = content.split("\n");
        if (lines.length <= 1) {
            return applyRandomMutation(content);
        }

        int mutationType = random.nextInt(3);
        switch (mutationType) {
            case 0:
                return mutateReorderLines(lines);
            case 1:
                return mutateAddLine(lines);
            case 2:
            default:
                return applyRandomMutation(content);
        }
    }

    /**
     * 添加行
     */
    private String mutateAddLine(String[] lines) {
        List<String> result = new ArrayList<>(Arrays.asList(lines));
        int position = random.nextInt(result.size() + 1);
        result.add(position, generateRandomLine());
        return String.join("\n", result);
    }

    /**
     * 删除行
     */
    private String mutateRemoveLine(String[] lines) {
        if (lines.length <= 2) {
            return String.join("\n", lines);
        }
        List<String> result = new ArrayList<>(Arrays.asList(lines));
        int position = random.nextInt(result.size());
        result.remove(position);
        return String.join("\n", result);
    }

    /**
     * 修改行
     */
    private String mutateModifyLine(String[] lines) {
        List<String> result = new ArrayList<>(Arrays.asList(lines));
        int position = random.nextInt(result.size());
        String original = result.get(position);
        result.set(position, modifyText(original));
        return String.join("\n", result);
    }

    /**
     * 重排行
     */
    private String mutateReorderLines(String[] lines) {
        List<String> result = new ArrayList<>(Arrays.asList(lines));
        Collections.shuffle(result, random);
        return String.join("\n", result);
    }

    /**
     * 应用随机变异
     */
    private String applyRandomMutation(String content) {
        if (content.length() <= 10) {
            return content;
        }

        StringBuilder sb = new StringBuilder(content);
        int numMutations = Math.max(1, (int) (content.length() * mutationMagnitude / 10));

        for (int i = 0; i < numMutations; i++) {
            int mutationType = random.nextInt(3);
            int position = random.nextInt(sb.length());

            switch (mutationType) {
                case 0:
                    sb.setCharAt(position, mutateChar(sb.charAt(position)));
                    break;
                case 1:
                    if (position < sb.length() - 1) {
                        char temp = sb.charAt(position);
                        sb.setCharAt(position, sb.charAt(position + 1));
                        sb.setCharAt(position + 1, temp);
                    }
                    break;
                case 2:
                    if (random.nextDouble() < 0.5 && position < sb.length()) {
                        sb.deleteCharAt(position);
                    } else {
                        sb.insert(position, generateRandomChar());
                    }
                    break;
            }
        }

        return sb.toString();
    }

    /**
     * 交叉操作
     */
    private String doCrossover(String content1, String content2) {
        String[] lines1 = content1.split("\n");
        String[] lines2 = content2.split("\n");

        int splitPoint1 = random.nextInt(lines1.length);
        int splitPoint2 = random.nextInt(lines2.length);

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < splitPoint1; i++) {
            result.append(lines1[i]).append("\n");
        }
        for (int i = splitPoint2; i < lines2.length; i++) {
            result.append(lines2[i]).append("\n");
        }

        return result.toString();
    }

    /**
     * 生成随机行
     */
    private String generateRandomLine() {
        String[] prefixes = {"#", "//", "*", "-", "Step", "Note"};
        String prefix = prefixes[random.nextInt(prefixes.length)];
        int length = 10 + random.nextInt(50);
        StringBuilder sb = new StringBuilder(prefix).append(": ");
        for (int i = 0; i < length; i++) {
            sb.append((char) ('a' + random.nextInt(26)));
        }
        return sb.toString();
    }

    /**
     * 修改文本
     */
    private String modifyText(String text) {
        if (text.length() <= 5) {
            return text;
        }
        int position = 1 + random.nextInt(text.length() - 2);
        char original = text.charAt(position);
        char mutated = mutateChar(original);
        return text.substring(0, position) + mutated + text.substring(position + 1);
    }

    /**
     * 变异字符
     */
    private char mutateChar(char c) {
        if (Character.isLetter(c)) {
            if (Character.isUpperCase(c)) {
                return Character.toLowerCase(c);
            } else {
                return Character.toUpperCase(c);
            }
        }
        return c;
    }

    /**
     * 生成随机字符
     */
    private char generateRandomChar() {
        String chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 ";
        return chars.charAt(random.nextInt(chars.length()));
    }

    /**
     * 获取变异率
     */
    public double getMutationRate() {
        return mutationRate;
    }

    /**
     * 设置变异率
     */
    public void setMutationRate(double mutationRate) {
        if (mutationRate > 0.0 && mutationRate <= 1.0) {
            this.mutationRate = mutationRate;
            logger.info("变异率已更新: {}", mutationRate);
        } else {
            logger.warn("无效的变异率: {}，必须在(0.0, 1.0]范围内", mutationRate);
        }
    }

    /**
     * 获取变异幅度
     */
    public double getMutationMagnitude() {
        return mutationMagnitude;
    }

    /**
     * 设置变异幅度
     */
    public void setMutationMagnitude(double mutationMagnitude) {
        if (mutationMagnitude > 0.0 && mutationMagnitude <= 1.0) {
            this.mutationMagnitude = mutationMagnitude;
            logger.info("变异幅度已更新: {}", mutationMagnitude);
        } else {
            logger.warn("无效的变异幅度: {}，必须在(0.0, 1.0]范围内", mutationMagnitude);
        }
    }

    /**
     * 变异结果封装
     */
    public static class MutationResult {
        private final AgentCodeComponent original;
        private final AgentCodeComponent mutated;
        private final String mutationType;
        private final long durationMs;

        public MutationResult(AgentCodeComponent original, AgentCodeComponent mutated,
                            String mutationType, long durationMs) {
            this.original = original;
            this.mutated = mutated;
            this.mutationType = mutationType;
            this.durationMs = durationMs;
        }

        public AgentCodeComponent getOriginal() {
            return original;
        }

        public AgentCodeComponent getMutated() {
            return mutated;
        }

        public String getMutationType() {
            return mutationType;
        }

        public long getDurationMs() {
            return durationMs;
        }

        public double getChangeRatio() {
            String orig = original.getContent();
            String mut = mutated.getContent();
            if (orig == null || mut == null || orig.isEmpty()) {
                return 0.0;
            }
            int diff = Math.abs(mut.length() - orig.length());
            return (double) diff / orig.length();
        }
    }
}
