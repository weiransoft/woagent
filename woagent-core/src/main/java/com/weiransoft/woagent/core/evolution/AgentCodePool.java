package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Agent代码变异池
 *
 * 存储和管理Agent的各种可变异组件变体。
 * 支持变体的生成、存储、检索、淘汰。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class AgentCodePool {

    private static final Logger logger = LoggerFactory.getLogger(AgentCodePool.class);

    /**
     * 默认最大容量
     */
    private static final int DEFAULT_MAX_CAPACITY = 10000;

    /**
     * 默认淘汰阈值
     */
    private static final double DEFAULT_EVICTION_THRESHOLD = 0.8;

    private final AgentVersionRepository agentVersionRepository;

    /**
     * 变异池存储：组件类型 -> (组件ID -> 组件)
     */
    private final Map<AgentCodeComponent.ComponentType, Map<String, AgentCodeComponent>> componentPool;

    /**
     * 变体索引：父组件ID -> 子组件ID列表
     */
    private final Map<String, List<String>> variantIndex;

    /**
     * 组件性能缓存：(组件ID -> 性能评分)
     */
    private final Map<String, Double> performanceCache;

    /**
     * 最大容量
     */
    private int maxCapacity;

    /**
     * 淘汰阈值
     */
    private double evictionThreshold;

    /**
     * 默认构造函数（无数据库依赖）
     */
    public AgentCodePool() {
        this.agentVersionRepository = null;
        this.componentPool = new ConcurrentHashMap<>();
        this.variantIndex = new ConcurrentHashMap<>();
        this.performanceCache = new ConcurrentHashMap<>();
        this.maxCapacity = DEFAULT_MAX_CAPACITY;
        this.evictionThreshold = DEFAULT_EVICTION_THRESHOLD;

        for (AgentCodeComponent.ComponentType type : AgentCodeComponent.ComponentType.values()) {
            componentPool.put(type, new ConcurrentHashMap<>());
        }

        logger.info("AgentCodePool初始化完成（无数据库模式），最大容量: {}, 淘汰阈值: {}", maxCapacity, evictionThreshold);
    }

    /**
     * 构造函数
     *
     * @param agentVersionRepository Agent版本仓库
     */
    public AgentCodePool(AgentVersionRepository agentVersionRepository) {
        this.agentVersionRepository = agentVersionRepository;
        this.componentPool = new ConcurrentHashMap<>();
        this.variantIndex = new ConcurrentHashMap<>();
        this.performanceCache = new ConcurrentHashMap<>();
        this.maxCapacity = DEFAULT_MAX_CAPACITY;
        this.evictionThreshold = DEFAULT_EVICTION_THRESHOLD;

        for (AgentCodeComponent.ComponentType type : AgentCodeComponent.ComponentType.values()) {
            componentPool.put(type, new ConcurrentHashMap<>());
        }

        logger.info("AgentCodePool初始化完成，最大容量: {}, 淘汰阈值: {}", maxCapacity, evictionThreshold);
    }

    /**
     * 添加组件到变异池
     *
     * @param component 组件
     * @return 是否添加成功
     */
    public boolean addComponent(AgentCodeComponent component) {
        if (component == null || component.getComponentId() == null) {
            logger.warn("尝试添加空组件或无ID组件");
            return false;
        }

        AgentCodeComponent.ComponentType type = component.getComponentType();
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);

        if (typePool == null) {
            logger.error("未知的组件类型: {}", type);
            return false;
        }

        // 检查是否需要淘汰
        if (typePool.size() >= maxCapacity * evictionThreshold) {
            evictLowPerformanceComponents(type, typePool.size() / 10);
        }

        typePool.put(component.getComponentId(), component);
        logger.debug("组件已添加: id={}, type={}", component.getComponentId(), type);

        return true;
    }

    /**
     * 添加组件及其父组件关联
     *
     * @param component 组件
     * @param parentId 父组件ID
     * @return 是否添加成功
     */
    public boolean addComponentWithParent(AgentCodeComponent component, String parentId) {
        boolean added = addComponent(component);
        if (added && parentId != null) {
            variantIndex.computeIfAbsent(parentId, k -> new ArrayList<>())
                    .add(component.getComponentId());
        }
        return added;
    }

    /**
     * 获取组件
     *
     * @param componentId 组件ID
     * @return 组件，如果不存在返回null
     */
    public AgentCodeComponent getComponent(String componentId) {
        for (Map<String, AgentCodeComponent> typePool : componentPool.values()) {
            AgentCodeComponent component = typePool.get(componentId);
            if (component != null) {
                return component;
            }
        }
        return null;
    }

    /**
     * 获取指定类型的所有组件
     *
     * @param type 组件类型
     * @return 组件列表
     */
    public List<AgentCodeComponent> getComponentsByType(AgentCodeComponent.ComponentType type) {
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);
        if (typePool == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(typePool.values());
    }

    /**
     * 获取指定类型的组件数量
     *
     * @param type 组件类型
     * @return 组件数量
     */
    public int getComponentCount(AgentCodeComponent.ComponentType type) {
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);
        return typePool != null ? typePool.size() : 0;
    }

    /**
     * 获取总组件数量
     *
     * @return 总组件数量
     */
    public int getTotalComponentCount() {
        return componentPool.values().stream()
                .mapToInt(Map::size)
                .sum();
    }

    /**
     * 获取某组件的所有子变体
     *
     * @param parentId 父组件ID
     * @return 子组件列表
     */
    public List<AgentCodeComponent> getVariants(String parentId) {
        List<String> variantIds = variantIndex.get(parentId);
        if (variantIds == null || variantIds.isEmpty()) {
            return Collections.emptyList();
        }

        return variantIds.stream()
                .map(this::getComponent)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 获取高性能组件
     *
     * @param type 组件类型
     * @param topN 返回数量
     * @return 高性能组件列表（按性能评分降序）
     */
    public List<AgentCodeComponent> getTopComponents(AgentCodeComponent.ComponentType type, int topN) {
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);
        if (typePool == null || typePool.isEmpty()) {
            return Collections.emptyList();
        }

        return typePool.values().stream()
                .sorted((c1, c2) -> {
                    Double p1 = performanceCache.getOrDefault(c1.getComponentId(), 0.0);
                    Double p2 = performanceCache.getOrDefault(c2.getComponentId(), 0.0);
                    return p2.compareTo(p1);
                })
                .limit(topN)
                .collect(Collectors.toList());
    }

    /**
     * 更新组件性能评分
     *
     * @param componentId 组件ID
     * @param performanceScore 性能评分
     */
    public void updatePerformance(String componentId, double performanceScore) {
        performanceCache.put(componentId, performanceScore);
        logger.debug("组件性能已更新: id={}, score={}", componentId, performanceScore);
    }

    /**
     * 获取组件性能评分
     *
     * @param componentId 组件ID
     * @return 性能评分，如果不存在返回0.0
     */
    public double getPerformance(String componentId) {
        return performanceCache.getOrDefault(componentId, 0.0);
    }

    /**
     * 移除组件
     *
     * @param componentId 组件ID
     * @return 是否移除成功
     */
    public boolean removeComponent(String componentId) {
        for (Map<String, AgentCodeComponent> typePool : componentPool.values()) {
            if (typePool.remove(componentId) != null) {
                performanceCache.remove(componentId);
                variantIndex.remove(componentId);
                logger.debug("组件已移除: id={}", componentId);
                return true;
            }
        }
        return false;
    }

    /**
     * 清空指定类型的所有组件
     *
     * @param type 组件类型
     */
    public void clearByType(AgentCodeComponent.ComponentType type) {
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);
        if (typePool != null) {
            typePool.clear();
            logger.info("已清空{}类型的组件", type);
        }
    }

    /**
     * 清空所有组件
     */
    public void clearAll() {
        componentPool.values().forEach(Map::clear);
        variantIndex.clear();
        performanceCache.clear();
        logger.info("已清空所有变异池组件");
    }

    /**
     * 检查组件是否存在
     *
     * @param componentId 组件ID
     * @return 是否存在
     */
    public boolean contains(String componentId) {
        return getComponent(componentId) != null;
    }

    /**
     * 获取变异池统计信息
     *
     * @return 统计信息映射
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalComponents", getTotalComponentCount());
        stats.put("maxCapacity", maxCapacity);
        stats.put("evictionThreshold", evictionThreshold);

        Map<String, Integer> typeCounts = new HashMap<>();
        for (AgentCodeComponent.ComponentType type : AgentCodeComponent.ComponentType.values()) {
            typeCounts.put(type.name(), getComponentCount(type));
        }
        stats.put("componentsByType", typeCounts);

        double avgPerformance = performanceCache.values().stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
        stats.put("averagePerformance", avgPerformance);

        return stats;
    }

    /**
     * 设置最大容量
     *
     * @param maxCapacity 最大容量
     */
    public void setMaxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
        logger.info("变异池最大容量已更新: {}", maxCapacity);
    }

    /**
     * 设置淘汰阈值
     *
     * @param evictionThreshold 淘汰阈值 (0.0-1.0)
     */
    public void setEvictionThreshold(double evictionThreshold) {
        if (evictionThreshold > 0.0 && evictionThreshold <= 1.0) {
            this.evictionThreshold = evictionThreshold;
            logger.info("变异池淘汰阈值已更新: {}", evictionThreshold);
        } else {
            logger.warn("无效的淘汰阈值: {}，必须在(0.0, 1.0]范围内", evictionThreshold);
        }
    }

    /**
     * 淘汰低性能组件
     *
     * @param type 组件类型
     * @param count 淘汰数量
     */
    private void evictLowPerformanceComponents(AgentCodeComponent.ComponentType type, int count) {
        Map<String, AgentCodeComponent> typePool = componentPool.get(type);
        if (typePool == null || typePool.isEmpty()) {
            return;
        }

        List<String> toEvict = typePool.values().stream()
                .sorted((c1, c2) -> {
                    Double p1 = performanceCache.getOrDefault(c1.getComponentId(), 0.0);
                    Double p2 = performanceCache.getOrDefault(c2.getComponentId(), 0.0);
                    return p1.compareTo(p2);
                })
                .limit(count)
                .map(AgentCodeComponent::getComponentId)
                .collect(Collectors.toList());

        for (String id : toEvict) {
            typePool.remove(id);
            performanceCache.remove(id);
        }

        logger.info("已淘汰{}个低性能{}组件", toEvict.size(), type);
    }

    /**
     * 从数据库加载组件
     *
     * @param agentId Agent ID
     */
    public void loadFromDatabase(String agentId) {
        if (agentVersionRepository == null) {
            logger.warn("AgentVersionRepository 为空，无法从数据库加载");
            return;
        }
        List<AgentVersionEntity> versions = agentVersionRepository
                .findByAgentIdOrderByCreatedAtDesc(agentId);

        for (AgentVersionEntity version : versions) {
            AgentCodeComponent component = deserializeComponent(version);
            if (component != null) {
                addComponent(component);
                performanceCache.put(component.getComponentId(),
                        version.getPerformanceScore() != null ? version.getPerformanceScore() : 0.0);
            }
        }

        logger.info("已从数据库加载{}个组件: agentId={}", versions.size(), agentId);
    }

    /**
     * 保存组件到数据库
     *
     * @param component 组件
     * @param agentId Agent ID
     * @param generation 代数
     * @return 保存的版本实体
     */
    public AgentVersionEntity saveToDatabase(AgentCodeComponent component, String agentId, int generation) {
        if (agentVersionRepository == null) {
            logger.warn("AgentVersionRepository 为空，无法保存到数据库");
            return null;
        }
        AgentVersionEntity entity = new AgentVersionEntity();
        entity.setVersionId(component.getComponentId());
        entity.setAgentId(agentId);
        entity.setGeneration(generation);
        entity.setComponentType(component.getComponentType().name());
        entity.setComponentContent(component.getContent());
        entity.setComponentDescription(component.getDescription());
        entity.setPerformanceScore(performanceCache.get(component.getComponentId()));
        entity.setIsActive(true);

        AgentVersionEntity saved = agentVersionRepository.save(entity);
        logger.debug("组件已保存到数据库: id={}, agentId={}", component.getComponentId(), agentId);

        return saved;
    }

    /**
     * 反序列化组件
     *
     * @param entity 版本实体
     * @return 组件
     */
    private AgentCodeComponent deserializeComponent(AgentVersionEntity entity) {
        if (entity == null || entity.getComponentContent() == null) {
            return null;
        }

        AgentCodeComponent.ComponentType type;
        try {
            type = AgentCodeComponent.ComponentType.valueOf(entity.getComponentType());
        } catch (IllegalArgumentException e) {
            logger.warn("未知的组件类型: {}", entity.getComponentType());
            return null;
        }

        AgentCodeComponent component = AgentCodeComponentFactory.createComponent(type, entity.getVersionId());
        component.setContent(entity.getComponentContent());
        component.setDescription(entity.getComponentDescription());

        return component;
    }
}
