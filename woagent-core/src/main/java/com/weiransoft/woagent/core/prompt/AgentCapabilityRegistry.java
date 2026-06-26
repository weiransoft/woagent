package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Agent 能力注册中心
 *
 * 核心职责：
 * 1. 管理所有已注册的 Agent 能力
 * 2. 提供能力查询和匹配
 * 3. 支持按任务类型查找最适合的能力
 *
 * 设计说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 支持能力动态注册和注销
 * - 提供默认能力集合
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class AgentCapabilityRegistry {

    private static final Logger log = LoggerFactory.getLogger(AgentCapabilityRegistry.class);

    /**
     * 能力注册表
     * key: capabilityId
     * value: AgentCapability
     */
    private final Map<String, AgentCapability> capabilityRegistry;

    /**
     * 能力分类索引
     * key: TaskType
     * value: List of capabilityId
     */
    private final Map<TaskType, Set<String>> taskTypeIndex;

    /**
     * 角色到能力的映射
     * key: role (如 "coder", "analyst")
     * value: capabilityId
     */
    private final Map<String, String> roleCapabilityMap;

    /**
     * 构造函数 - 初始化默认能力
     */
    public AgentCapabilityRegistry() {
        this.capabilityRegistry = new ConcurrentHashMap<>();
        this.taskTypeIndex = new ConcurrentHashMap<>();
        this.roleCapabilityMap = new ConcurrentHashMap<>();

        // 初始化默认能力
        initializeDefaultCapabilities();

        log.info("AgentCapabilityRegistry 初始化完成，共注册 {} 个能力", capabilityRegistry.size());
    }

    /**
     * 初始化默认能力
     *
     * 默认提供三种核心角色能力：
     * 1. CODER - 软件开发能力
     * 2. ANALYST - 数据分析能力
     * 3. COORDINATOR - 协调编排能力
     */
    private void initializeDefaultCapabilities() {
        // 注册默认能力
        registerCapability(new DefaultAgentCapability(
            "coder",
            "软件开发工程师",
            "专业的软件工程师，精通多种编程语言和框架",
            Set.of(TaskType.TECHNICAL, TaskType.COMPLEX),
            List.of("代码编写、重构和优化", "Bug 定位和修复",
                    "代码审查和最佳实践", "技术方案设计"),
            10
        ));

        registerCapability(new DefaultAgentCapability(
            "analyst",
            "数据分析师",
            "专业的数据分析师，擅长从数据中发现洞察",
            Set.of(TaskType.COMPLEX, TaskType.STANDARD),
            List.of("数据清洗和预处理", "统计分析和趋势解读",
                    "数据可视化和报告", "业务洞察和建议"),
            10
        ));

        registerCapability(new DefaultAgentCapability(
            "coordinator",
            "项目协调者",
            "专业的项目协调者，擅长组织和协调多方协作",
            Set.of(TaskType.ORCHESTRATOR, TaskType.COMPLEX),
            List.of("任务分解和分配", "进度跟踪和问题识别",
                    "资源协调和冲突解决", "结果汇总和汇报"),
            10
        ));

        registerCapability(new DefaultAgentCapability(
            "general",
            "通用助手",
            "通用的智能助手，能够处理各种任务",
            Set.of(TaskType.QUICK, TaskType.SIMPLE, TaskType.STANDARD,
                    TaskType.COMPLEX, TaskType.TECHNICAL, TaskType.CREATIVE,
                    TaskType.CONVERSATION, TaskType.ORCHESTRATOR),
            List.of("问题回答", "任务执行", "信息检索"),
            5
        ));
    }

    /**
     * 注册能力
     * @param capability 能力实例
     * @return 是否注册成功
     */
    public boolean registerCapability(AgentCapability capability) {
        if (capability == null || capability.getCapabilityId() == null) {
            log.warn("注册能力失败：能力或能力ID为空");
            return false;
        }

        String capabilityId = capability.getCapabilityId();

        // 注册能力
        capabilityRegistry.put(capabilityId, capability);

        // 更新任务类型索引
        for (TaskType taskType : capability.getApplicableTaskTypes()) {
            taskTypeIndex.computeIfAbsent(taskType, k -> ConcurrentHashMap.newKeySet())
                    .add(capabilityId);
        }

        log.info("能力注册成功: id={}, name={}", capabilityId, capability.getName());
        return true;
    }

    /**
     * 注销能力
     * @param capabilityId 能力ID
     * @return 是否注销成功
     */
    public boolean unregisterCapability(String capabilityId) {
        AgentCapability capability = capabilityRegistry.remove(capabilityId);
        if (capability == null) {
            return false;
        }

        // 清理任务类型索引
        for (TaskType taskType : capability.getApplicableTaskTypes()) {
            Set<String> ids = taskTypeIndex.get(taskType);
            if (ids != null) {
                ids.remove(capabilityId);
            }
        }

        // 清理角色映射
        roleCapabilityMap.entrySet().removeIf(e -> e.getValue().equals(capabilityId));

        log.info("能力注销成功: id={}", capabilityId);
        return true;
    }

    /**
     * 根据ID获取能力
     * @param capabilityId 能力ID
     * @return 能力实例，不存在返回null
     */
    public AgentCapability getCapability(String capabilityId) {
        return capabilityRegistry.get(capabilityId);
    }

    /**
     * 获取所有已注册的能力
     * @return 能力集合
     */
    public Collection<AgentCapability> getAllCapabilities() {
        return Collections.unmodifiableCollection(capabilityRegistry.values());
    }

    /**
     * 根据角色获取能力
     * @param role 角色标识
     * @return 能力实例，不存在返回null
     */
    public AgentCapability getCapabilityByRole(String role) {
        String capabilityId = roleCapabilityMap.get(role);
        return capabilityId != null ? capabilityRegistry.get(capabilityId) : null;
    }

    /**
     * 根据任务类型查找适合的能力
     * @param taskType 任务类型
     * @return 适合的能力列表，按优先级排序
     */
    public List<AgentCapability> findCapabilitiesForTaskType(TaskType taskType) {
        Set<String> capabilityIds = taskTypeIndex.get(taskType);
        if (capabilityIds == null || capabilityIds.isEmpty()) {
            return Collections.emptyList();
        }

        return capabilityIds.stream()
                .map(capabilityRegistry::get)
                .filter(Objects::nonNull)
                .sorted((c1, c2) -> Integer.compare(c2.getPriority(), c1.getPriority()))
                .collect(Collectors.toList());
    }

    /**
     * 注册角色到能力的映射
     * @param role 角色标识
     * @param capabilityId 能力ID
     */
    public void mapRoleToCapability(String role, String capabilityId) {
        if (capabilityRegistry.containsKey(capabilityId)) {
            roleCapabilityMap.put(role, capabilityId);
            log.debug("角色-能力映射: role={}, capabilityId={}", role, capabilityId);
        } else {
            log.warn("角色-能力映射失败：能力不存在: {}", capabilityId);
        }
    }

    /**
     * 检查角色是否已映射
     * @param role 角色标识
     * @return 是否已映射
     */
    public boolean isRoleMapped(String role) {
        return roleCapabilityMap.containsKey(role);
    }

    /**
     * 获取已注册能力的数量
     * @return 能力数量
     */
    public int getCapabilityCount() {
        return capabilityRegistry.size();
    }

    /**
     * 默认能力实现
     */
    private static class DefaultAgentCapability implements AgentCapability {
        private final String capabilityId;
        private final String name;
        private final String description;
        private final Set<TaskType> applicableTaskTypes;
        private final List<String> coreSkills;
        private final int priority;

        public DefaultAgentCapability(String capabilityId, String name, String description,
                                      Set<TaskType> applicableTaskTypes, List<String> coreSkills,
                                      int priority) {
            this.capabilityId = capabilityId;
            this.name = name;
            this.description = description;
            this.applicableTaskTypes = applicableTaskTypes;
            this.coreSkills = coreSkills;
            this.priority = priority;
        }

        @Override
        public String getCapabilityId() { return capabilityId; }

        @Override
        public String getName() { return name; }

        @Override
        public String getDescription() { return description; }

        @Override
        public Set<TaskType> getApplicableTaskTypes() { return applicableTaskTypes; }

        @Override
        public List<String> getCoreSkills() { return coreSkills; }

        @Override
        public int getPriority() { return priority; }
    }
}