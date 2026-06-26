package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 选择器组件
 *
 * 负责在种群中选择父辈进行变异。
 * 支持多种选择策略：Top-K选择、锦标赛选择、随机选择。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class Selector {

    private static final Logger logger = LoggerFactory.getLogger(Selector.class);

    /**
     * 默认选择策略
     */
    private SelectionStrategy defaultStrategy = SelectionStrategy.TOP_K;

    /**
     * 默认Top-K数量
     */
    private int defaultTopK = 10;

    /**
     * 默认锦标赛数量
     */
    private int defaultTournamentSize = 5;

    /**
     * 随机数生成器
     */
    private final Random random;

    /**
     * 性能评分提供者接口
     */
    public interface PerformanceProvider {
        /**
         * 根据组件ID获取性能评分
         * @param componentId 组件ID
         * @return 性能评分，如果不存在返回null
         */
        Double getPerformance(String componentId);
    }

    /**
     * 性能评分提供者
     */
    private PerformanceProvider performanceProvider;

    /**
     * 选择策略枚举
     */
    public enum SelectionStrategy {
        /**
         * Top-K选择：选择性能最优的K个
         */
        TOP_K("Top-K选择", "选择性能最优的K个组件"),

        /**
         * 锦标赛选择：从随机样本中选择最优
         */
        TOURNAMENT("锦标赛选择", "从随机样本中选择最优组件"),

        /**
         * 随机选择：随机选择组件
         */
        RANDOM("随机选择", "随机选择组件"),

        /**
         * 混合选择：结合多种策略
         */
        HYBRID("混合选择", "结合Top-K和锦标赛选择");

        private final String displayName;
        private final String description;

        SelectionStrategy(String displayName, String description) {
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
     * 构造函数
     */
    public Selector() {
        this.random = new Random();
        logger.info("Selector初始化完成，默认策略: {}", defaultStrategy);
    }

    /**
     * 选择父辈组件
     *
     * @param candidates 候选组件列表
     * @param count 选择数量
     * @return 选中的组件列表
     */
    public List<AgentCodeComponent> selectParents(List<AgentCodeComponent> candidates, int count) {
        if (candidates == null || candidates.isEmpty()) {
            logger.warn("候选组件列表为空，无法选择父辈");
            return Collections.emptyList();
        }

        if (count <= 0) {
            logger.warn("选择数量无效: {}，返回空列表", count);
            return Collections.emptyList();
        }

        int actualCount = Math.min(count, candidates.size());
        List<AgentCodeComponent> selected;

        switch (defaultStrategy) {
            case TOP_K:
                selected = selectTopK(candidates, actualCount);
                break;
            case TOURNAMENT:
                selected = selectTournament(candidates, actualCount);
                break;
            case RANDOM:
                selected = selectRandom(candidates, actualCount);
                break;
            case HYBRID:
                selected = selectHybrid(candidates, actualCount);
                break;
            default:
                selected = selectTopK(candidates, actualCount);
        }

        logger.debug("父辈选择完成: 策略={}, 候选数量={}, 选择数量={}",
                defaultStrategy, candidates.size(), selected.size());

        return selected;
    }

    /**
     * 选择父辈组件（指定策略）
     *
     * @param candidates 候选组件列表
     * @param count 选择数量
     * @param strategy 选择策略
     * @return 选中的组件列表
     */
    public List<AgentCodeComponent> selectParents(List<AgentCodeComponent> candidates, int count,
                                                  SelectionStrategy strategy) {
        if (candidates == null || candidates.isEmpty() || count <= 0) {
            return Collections.emptyList();
        }

        int actualCount = Math.min(count, candidates.size());

        switch (strategy) {
            case TOP_K:
                return selectTopK(candidates, actualCount);
            case TOURNAMENT:
                return selectTournament(candidates, actualCount);
            case RANDOM:
                return selectRandom(candidates, actualCount);
            case HYBRID:
                return selectHybrid(candidates, actualCount);
            default:
                return selectTopK(candidates, actualCount);
        }
    }

    /**
     * Top-K选择
     */
    private List<AgentCodeComponent> selectTopK(List<AgentCodeComponent> candidates, int k) {
        return candidates.stream()
                .sorted((c1, c2) -> {
                    Double p1 = getComponentPerformance(c1);
                    Double p2 = getComponentPerformance(c2);
                    return p2.compareTo(p1);
                })
                .limit(k)
                .collect(Collectors.toList());
    }

    /**
     * 锦标赛选择
     */
    private List<AgentCodeComponent> selectTournament(List<AgentCodeComponent> candidates, int count) {
        List<AgentCodeComponent> selected = new ArrayList<>();
        Set<String> selectedIds = new HashSet<>();

        while (selected.size() < count) {
            List<AgentCodeComponent> tournament = new ArrayList<>();
            List<AgentCodeComponent> available = candidates.stream()
                    .filter(c -> !selectedIds.contains(c.getComponentId()))
                    .collect(Collectors.toList());

            if (available.isEmpty()) {
                break;
            }

            int tournamentSize = Math.min(defaultTournamentSize, available.size());
            for (int i = 0; i < tournamentSize; i++) {
                int idx = random.nextInt(available.size());
                tournament.add(available.remove(idx));
            }

            AgentCodeComponent winner = tournament.stream()
                    .max((c1, c2) -> {
                        Double p1 = getComponentPerformance(c1);
                        Double p2 = getComponentPerformance(c2);
                        return p1.compareTo(p2);
                    })
                    .orElse(null);

            if (winner != null) {
                selected.add(winner);
                selectedIds.add(winner.getComponentId());
            }
        }

        return selected;
    }

    /**
     * 随机选择
     */
    private List<AgentCodeComponent> selectRandom(List<AgentCodeComponent> candidates, int count) {
        List<AgentCodeComponent> shuffled = new ArrayList<>(candidates);
        Collections.shuffle(shuffled, random);
        return shuffled.stream()
                .limit(count)
                .collect(Collectors.toList());
    }

    /**
     * 混合选择
     */
    private List<AgentCodeComponent> selectHybrid(List<AgentCodeComponent> candidates, int count) {
        List<AgentCodeComponent> selected = new ArrayList<>();

        int topKCount = (int) (count * 0.6);
        int tournamentCount = count - topKCount;

        List<AgentCodeComponent> topKSelected = selectTopK(candidates, topKCount);
        selected.addAll(topKSelected);

        Set<String> selectedIds = topKSelected.stream()
                .map(AgentCodeComponent::getComponentId)
                .collect(Collectors.toSet());

        List<AgentCodeComponent> remaining = candidates.stream()
                .filter(c -> !selectedIds.contains(c.getComponentId()))
                .collect(Collectors.toList());

        if (!remaining.isEmpty()) {
            List<AgentCodeComponent> tournamentSelected = selectTournament(remaining, tournamentCount);
            selected.addAll(tournamentSelected);
        }

        return selected;
    }

    /**
     * 选择最优组件
     *
     * @param candidates 候选组件列表
     * @return 最优组件
     */
    public Optional<AgentCodeComponent> selectBest(List<AgentCodeComponent> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }

        return candidates.stream()
                .max((c1, c2) -> {
                    Double p1 = getComponentPerformance(c1);
                    Double p2 = getComponentPerformance(c2);
                    return p1.compareTo(p2);
                });
    }

    /**
     * 获取组件性能评分
     * 优先使用性能提供者获取评分，其次使用默认值
     */
    private double getComponentPerformance(AgentCodeComponent component) {
        if (component == null) {
            return 0.0;
        }

        if (performanceProvider != null) {
            Double score = performanceProvider.getPerformance(component.getComponentId());
            if (score != null) {
                return score;
            }
        }

        return 50.0;
    }

    /**
     * 设置性能评分提供者
     *
     * @param provider 性能评分提供者
     */
    public void setPerformanceProvider(PerformanceProvider provider) {
        this.performanceProvider = provider;
        logger.info("性能评分提供者已设置");
    }

    /**
     * 获取当前性能评分提供者
     */
    public PerformanceProvider getPerformanceProvider() {
        return performanceProvider;
    }

    /**
     * 设置默认选择策略
     */
    public void setDefaultStrategy(SelectionStrategy strategy) {
        this.defaultStrategy = strategy;
        logger.info("默认选择策略已更新: {}", strategy);
    }

    /**
     * 获取默认选择策略
     */
    public SelectionStrategy getDefaultStrategy() {
        return defaultStrategy;
    }

    /**
     * 设置Top-K数量
     */
    public void setDefaultTopK(int topK) {
        if (topK > 0) {
            this.defaultTopK = topK;
            logger.info("默认TopK已更新: {}", topK);
        }
    }

    /**
     * 设置锦标赛数量
     */
    public void setDefaultTournamentSize(int size) {
        if (size > 0) {
            this.defaultTournamentSize = size;
            logger.info("默认锦标赛数量已更新: {}", size);
        }
    }

    /**
     * 选择结果封装
     */
    public static class SelectionResult {
        private final List<AgentCodeComponent> selectedParents;
        private final SelectionStrategy strategy;
        private final int totalCandidates;
        private final long selectionTimeMs;

        public SelectionResult(List<AgentCodeComponent> selectedParents, SelectionStrategy strategy,
                             int totalCandidates, long selectionTimeMs) {
            this.selectedParents = selectedParents;
            this.strategy = strategy;
            this.totalCandidates = totalCandidates;
            this.selectionTimeMs = selectionTimeMs;
        }

        public List<AgentCodeComponent> getSelectedParents() {
            return selectedParents;
        }

        public SelectionStrategy getStrategy() {
            return strategy;
        }

        public int getTotalCandidates() {
            return totalCandidates;
        }

        public long getSelectionTimeMs() {
            return selectionTimeMs;
        }

        public int getSelectionCount() {
            return selectedParents.size();
        }

        public String toSummary() {
            return String.format("SelectionResult[strategy=%s, candidates=%d, selected=%d, time=%dms]",
                    strategy, totalCandidates, selectedParents.size(), selectionTimeMs);
        }
    }
}
