package com.weiransoft.woagent.business.task;

import org.springframework.stereotype.Component;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 任务依赖图，用于管理任务之间的依赖关系
 */
@Component
public class DependencyGraph {

    private final Map<String, Set<String>> dependencies; // 任务ID -> 依赖任务ID集合
    private final Map<String, Set<String>> dependents;  // 任务ID -> 依赖于该任务的任务ID集合

    /**
     * 构造方法
     */
    public DependencyGraph() {
        this.dependencies = new ConcurrentHashMap<>();
        this.dependents = new ConcurrentHashMap<>();
    }

    /**
     * 添加任务依赖关系
     * @param taskId 任务ID
     * @param dependencyId 依赖任务ID
     */
    public void addDependency(String taskId, String dependencyId) {
        // 添加依赖关系
        dependencies.computeIfAbsent(taskId, k -> new HashSet<>()).add(dependencyId);
        // 添加依赖于关系
        dependents.computeIfAbsent(dependencyId, k -> new HashSet<>()).add(taskId);
    }

    /**
     * 移除任务依赖关系
     * @param taskId 任务ID
     * @param dependencyId 依赖任务ID
     */
    public void removeDependency(String taskId, String dependencyId) {
        // 移除依赖关系
        Set<String> deps = dependencies.get(taskId);
        if (deps != null) {
            deps.remove(dependencyId);
            if (deps.isEmpty()) {
                dependencies.remove(taskId);
            }
        }
        // 移除依赖于关系
        Set<String> depsOn = dependents.get(dependencyId);
        if (depsOn != null) {
            depsOn.remove(taskId);
            if (depsOn.isEmpty()) {
                dependents.remove(dependencyId);
            }
        }
    }

    /**
     * 获取任务的依赖任务列表
     * @param taskId 任务ID
     * @return 依赖任务ID列表
     */
    public List<String> getDependencies(String taskId) {
        Set<String> deps = dependencies.get(taskId);
        return deps != null ? new ArrayList<>(deps) : Collections.emptyList();
    }

    /**
     * 获取依赖于指定任务的任务列表
     * @param taskId 任务ID
     * @return 依赖于该任务的任务ID列表
     */
    public List<String> getDependents(String taskId) {
        Set<String> depsOn = dependents.get(taskId);
        return depsOn != null ? new ArrayList<>(depsOn) : Collections.emptyList();
    }

    /**
     * 检查任务是否有未完成的依赖
     * @param taskId 任务ID
     * @param taskManager 任务管理器
     * @return 是否有未完成的依赖
     */
    public boolean hasUnfinishedDependencies(String taskId, TaskManager taskManager) {
        List<String> deps = getDependencies(taskId);
        for (String depId : deps) {
            Task depTask = taskManager.getTask(depId).block();
            if (depTask == null || depTask.getStatus() != TaskStatus.COMPLETED) {
                return true;
            }
        }
        return false;
    }

    /**
     * 拓扑排序，获取任务执行顺序
     * @return 拓扑排序后的任务ID列表
     */
    public List<String> topologicalSort() {
        List<String> result = new ArrayList<>();
        Map<String, Integer> inDegree = new HashMap<>();
        Queue<String> queue = new LinkedList<>();

        // 计算每个任务的入度
        for (String taskId : dependencies.keySet()) {
            inDegree.putIfAbsent(taskId, 0);
            for (String depId : dependencies.get(taskId)) {
                inDegree.put(depId, inDegree.getOrDefault(depId, 0) + 1);
            }
        }

        // 将入度为0的任务加入队列
        for (String taskId : inDegree.keySet()) {
            if (inDegree.get(taskId) == 0) {
                queue.offer(taskId);
            }
        }

        // 执行拓扑排序
        while (!queue.isEmpty()) {
            String taskId = queue.poll();
            result.add(taskId);

            // 减少依赖于该任务的任务的入度
            if (dependents.containsKey(taskId)) {
                for (String dependentId : dependents.get(taskId)) {
                    int newInDegree = inDegree.get(dependentId) - 1;
                    inDegree.put(dependentId, newInDegree);
                    if (newInDegree == 0) {
                        queue.offer(dependentId);
                    }
                }
            }
        }

        return result;
    }

    /**
     * 检查是否存在循环依赖
     * @return 是否存在循环依赖
     */
    public boolean hasCycle() {
        Set<String> visited = new HashSet<>();
        Set<String> recursionStack = new HashSet<>();

        for (String taskId : dependencies.keySet()) {
            if (!visited.contains(taskId)) {
                if (hasCycleUtil(taskId, visited, recursionStack)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 检查循环依赖的辅助方法
     * @param taskId 任务ID
     * @param visited 已访问的任务集合
     * @param recursionStack 递归栈
     * @return 是否存在循环依赖
     */
    private boolean hasCycleUtil(String taskId, Set<String> visited, Set<String> recursionStack) {
        visited.add(taskId);
        recursionStack.add(taskId);

        Set<String> deps = dependencies.get(taskId);
        if (deps != null) {
            for (String depId : deps) {
                if (!visited.contains(depId)) {
                    if (hasCycleUtil(depId, visited, recursionStack)) {
                        return true;
                    }
                } else if (recursionStack.contains(depId)) {
                    return true;
                }
            }
        }

        recursionStack.remove(taskId);
        return false;
    }
}
