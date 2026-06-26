package com.weiransoft.woagent.core.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.ResourceUpdateTaskEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 批量合并服务
 * 负责将多个资源更新任务合并为一个，处理冲突和优化
 * 使用数据库持久化的任务实体
 */
@Service
public class BatchMergeService {

    private static final Logger log = LoggerFactory.getLogger(BatchMergeService.class);

    private final ObjectMapper objectMapper;

    public BatchMergeService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 合并策略
     */
    public enum MergeStrategy {
        /**
         * 保留最新（按时间）
         */
        LATEST_WINS,
        
        /**
         * 保留最高优先级
         */
        HIGHEST_PRIORITY_WINS,
        
        /**
         * 合并所有字段
         */
        MERGE_ALL,
        
        /**
         * 智能合并（基于内容分析）
         */
        SMART_MERGE,
        
        /**
         * 手动合并（需要人工干预）
         */
        MANUAL_MERGE
    }

    /**
     * 合并结果
     */
    public static class MergeResult {
        private boolean success;
        private String mergedData;
        private List<String> mergedTaskIds;
        private List<String> conflictFields;
        private String mergeStrategy;
        private String message;

        public MergeResult(boolean success, String mergedData, List<String> mergedTaskIds, 
                         String mergeStrategy, String message) {
            this.success = success;
            this.mergedData = mergedData;
            this.mergedTaskIds = mergedTaskIds;
            this.mergeStrategy = mergeStrategy;
            this.message = message;
            this.conflictFields = new ArrayList<>();
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getMergedData() {
            return mergedData;
        }

        public void setMergedData(String mergedData) {
            this.mergedData = mergedData;
        }

        public List<String> getMergedTaskIds() {
            return mergedTaskIds;
        }

        public void setMergedTaskIds(List<String> mergedTaskIds) {
            this.mergedTaskIds = mergedTaskIds;
        }

        public List<String> getConflictFields() {
            return conflictFields;
        }

        public void setConflictFields(List<String> conflictFields) {
            this.conflictFields = conflictFields;
        }

        public String getMergeStrategy() {
            return mergeStrategy;
        }

        public void setMergeStrategy(String mergeStrategy) {
            this.mergeStrategy = mergeStrategy;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        @Override
        public String toString() {
            return "MergeResult{" +
                    "success=" + success +
                    ", mergedTaskIds=" + mergedTaskIds +
                    ", conflictFields=" + conflictFields +
                    ", mergeStrategy='" + mergeStrategy + '\'' +
                    ", message='" + message + '\'' +
                    '}';
        }
    }

    /**
     * 合并多个任务
     * 
     * @param tasks 任务实体列表
     * @param strategy 合并策略
     * @return 合并结果
     */
    public Mono<MergeResult> mergeTasks(List<ResourceUpdateTaskEntity> tasks, MergeStrategy strategy) {
        return Mono.fromCallable(() -> {
            if (tasks == null || tasks.isEmpty()) {
                throw new RuntimeException("任务列表不能为空");
            }

            if (tasks.size() == 1) {
                // 只有一个任务，直接返回
                ResourceUpdateTaskEntity task = tasks.get(0);
                return new MergeResult(true, task.getResourceData(), 
                    Collections.singletonList(task.getId()), 
                    strategy.name(), "只有一个任务，无需合并");
            }

            // 检查是否是同一资源
            if (!isSameResource(tasks)) {
                throw new RuntimeException("任务不是针对同一资源，无法合并");
            }

            // 检查操作类型是否兼容
            if (!areOperationsCompatible(tasks)) {
                throw new RuntimeException("任务操作类型不兼容，无法合并");
            }

            // 根据策略合并
            MergeResult result;
            switch (strategy) {
                case LATEST_WINS:
                    result = mergeLatestWins(tasks);
                    break;
                case HIGHEST_PRIORITY_WINS:
                    result = mergeHighestPriorityWins(tasks);
                    break;
                case MERGE_ALL:
                    result = mergeAll(tasks);
                    break;
                case SMART_MERGE:
                    result = smartMerge(tasks);
                    break;
                case MANUAL_MERGE:
                    result = createManualMergeRequest(tasks);
                    break;
                default:
                    throw new RuntimeException("不支持的合并策略: " + strategy);
            }

            log.info("合并任务成功: strategy={}, taskCount={}, success={}", 
                strategy, tasks.size(), result.isSuccess());
            return result;
        });
    }

    /**
     * 检查是否是同一资源
     * 
     * @param tasks 任务实体列表
     * @return 是否是同一资源
     */
    private boolean isSameResource(List<ResourceUpdateTaskEntity> tasks) {
        if (tasks.isEmpty()) {
            return true;
        }

        ResourceUpdateTaskEntity first = tasks.get(0);
        String resourceType = first.getResourceType();
        String resourceId = first.getResourceId();

        return tasks.stream()
            .allMatch(task -> 
                resourceType.equals(task.getResourceType()) && 
                resourceId.equals(task.getResourceId()));
    }

    /**
     * 检查操作类型是否兼容
     * 
     * @param tasks 任务实体列表
     * @return 是否兼容
     */
    private boolean areOperationsCompatible(List<ResourceUpdateTaskEntity> tasks) {
        if (tasks.isEmpty()) {
            return true;
        }

        // 获取所有操作类型
        Set<String> operationTypes = tasks.stream()
            .map(ResourceUpdateTaskEntity::getOperationType)
            .collect(Collectors.toSet());

        // 如果有删除操作，只能有一个任务
        if (operationTypes.contains("DELETE")) {
            return tasks.size() == 1;
        }

        // 创建和更新操作可以合并
        return !operationTypes.contains("DELETE");
    }

    /**
     * 保留最新的任务
     * 
     * @param tasks 任务实体列表
     * @return 合并结果
     */
    private MergeResult mergeLatestWins(List<ResourceUpdateTaskEntity> tasks) {
        // 按创建时间排序，取最新的
        ResourceUpdateTaskEntity latest = tasks.stream()
            .max(Comparator.comparing(ResourceUpdateTaskEntity::getCreatedAt))
            .orElseThrow();

        List<String> mergedTaskIds = tasks.stream()
            .map(ResourceUpdateTaskEntity::getId)
            .collect(Collectors.toList());

        return new MergeResult(true, latest.getResourceData(), mergedTaskIds, 
            MergeStrategy.LATEST_WINS.name(), 
            "保留最新任务: " + latest.getId());
    }

    /**
     * 保留最高优先级的任务
     * 
     * @param tasks 任务实体列表
     * @return 合并结果
     */
    private MergeResult mergeHighestPriorityWins(List<ResourceUpdateTaskEntity> tasks) {
        // 按优先级排序，取最高的
        ResourceUpdateTaskEntity highestPriority = tasks.stream()
            .max(Comparator.comparingInt(ResourceUpdateTaskEntity::getPriority))
            .orElseThrow();

        List<String> mergedTaskIds = tasks.stream()
            .map(ResourceUpdateTaskEntity::getId)
            .collect(Collectors.toList());

        return new MergeResult(true, highestPriority.getResourceData(), mergedTaskIds, 
            MergeStrategy.HIGHEST_PRIORITY_WINS.name(), 
            "保留最高优先级任务: " + highestPriority.getId());
    }

    /**
     * 合并所有任务
     * 
     * @param tasks 任务实体列表
     * @return 合并结果
     */
    private MergeResult mergeAll(List<ResourceUpdateTaskEntity> tasks) {
        try {
            // 解析所有任务的数据
            List<Map<String, Object>> dataList = new ArrayList<>();
            for (ResourceUpdateTaskEntity task : tasks) {
                if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                    Map<String, Object> data = objectMapper.readValue(task.getResourceData(), Map.class);
                    dataList.add(data);
                }
            }

            // 合并所有字段
            Map<String, Object> mergedData = new LinkedHashMap<>();
            for (Map<String, Object> data : dataList) {
                mergedData.putAll(data);
            }

            // 转换为JSON
            String mergedJson = objectMapper.writeValueAsString(mergedData);

            List<String> mergedTaskIds = tasks.stream()
                .map(ResourceUpdateTaskEntity::getId)
                .collect(Collectors.toList());

            return new MergeResult(true, mergedJson, mergedTaskIds, 
                MergeStrategy.MERGE_ALL.name(), 
                "合并所有任务字段");

        } catch (Exception e) {
            log.error("合并所有任务失败", e);
            return new MergeResult(false, null, Collections.emptyList(), 
                MergeStrategy.MERGE_ALL.name(), 
                "合并失败: " + e.getMessage());
        }
    }

    /**
     * 智能合并
     * 
     * @param tasks 任务实体列表
     * @return 合并结果
     */
    private MergeResult smartMerge(List<ResourceUpdateTaskEntity> tasks) {
        try {
            // 解析所有任务的数据
            List<Map<String, Object>> dataList = new ArrayList<>();
            for (ResourceUpdateTaskEntity task : tasks) {
                if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                    Map<String, Object> data = objectMapper.readValue(task.getResourceData(), Map.class);
                    dataList.add(data);
                }
            }

            // 智能合并：优先级高的字段覆盖优先级低的
            Map<String, Object> mergedData = new LinkedHashMap<>();
            Map<String, Integer> fieldPriority = new HashMap<>();

            for (int i = 0; i < dataList.size(); i++) {
                Map<String, Object> data = dataList.get(i);
                ResourceUpdateTaskEntity task = tasks.get(i);
                int priority = task.getPriority();

                for (Map.Entry<String, Object> entry : data.entrySet()) {
                    String field = entry.getKey();
                    // 如果字段不存在，或者当前任务优先级更高，则更新
                    if (!mergedData.containsKey(field) || 
                        fieldPriority.getOrDefault(field, 0) < priority) {
                        mergedData.put(field, entry.getValue());
                        fieldPriority.put(field, priority);
                    }
                }
            }

            // 转换为JSON
            String mergedJson = objectMapper.writeValueAsString(mergedData);

            List<String> mergedTaskIds = tasks.stream()
                .map(ResourceUpdateTaskEntity::getId)
                .collect(Collectors.toList());

            return new MergeResult(true, mergedJson, mergedTaskIds, 
                MergeStrategy.SMART_MERGE.name(), 
                "智能合并完成，基于优先级");

        } catch (Exception e) {
            log.error("智能合并失败", e);
            return new MergeResult(false, null, Collections.emptyList(), 
                MergeStrategy.SMART_MERGE.name(), 
                "合并失败: " + e.getMessage());
        }
    }

    /**
     * 创建手动合并请求
     * 
     * @param tasks 任务实体列表
     * @return 合并结果
     */
    private MergeResult createManualMergeRequest(List<ResourceUpdateTaskEntity> tasks) {
        List<String> mergedTaskIds = tasks.stream()
            .map(ResourceUpdateTaskEntity::getId)
            .collect(Collectors.toList());

        return new MergeResult(false, null, mergedTaskIds, 
            MergeStrategy.MANUAL_MERGE.name(), 
            "需要手动合并，任务数量: " + tasks.size());
    }

    /**
     * 检测冲突
     * 
     * @param tasks 任务实体列表
     * @return 冲突字段列表
     */
    public Mono<List<String>> detectConflicts(List<ResourceUpdateTaskEntity> tasks) {
        return Mono.fromCallable(() -> {
            if (tasks == null || tasks.isEmpty()) {
                return Collections.emptyList();
            }

            try {
                // 解析所有任务的数据
                List<Map<String, Object>> dataList = new ArrayList<>();
                for (ResourceUpdateTaskEntity task : tasks) {
                    if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                        Map<String, Object> data = objectMapper.readValue(task.getResourceData(), Map.class);
                        dataList.add(data);
                    }
                }

                // 检测冲突字段
                List<String> conflictFields = new ArrayList<>();
                Map<String, Object> firstData = dataList.get(0);

                for (Map.Entry<String, Object> entry : firstData.entrySet()) {
                    String field = entry.getKey();
                    Object firstValue = entry.getValue();

                    // 检查其他任务中该字段的值是否相同
                    for (int i = 1; i < dataList.size(); i++) {
                        Map<String, Object> data = dataList.get(i);
                        Object value = data.get(field);
                        
                        if (!Objects.equals(firstValue, value)) {
                            conflictFields.add(field);
                            break;
                        }
                    }
                }

                return conflictFields;

            } catch (Exception e) {
                log.error("检测冲突失败", e);
                return Collections.emptyList();
            }
        });
    }

    /**
     * 自动选择合并策略
     * 
     * @param tasks 任务实体列表
     * @return 合并策略
     */
    public Mono<MergeStrategy> selectMergeStrategy(List<ResourceUpdateTaskEntity> tasks) {
        return Mono.fromCallable(() -> {
            if (tasks == null || tasks.isEmpty()) {
                return MergeStrategy.MANUAL_MERGE;
            }

            // 检测冲突
            List<String> conflictFields = detectConflicts(tasks).block();

            // 如果没有冲突，使用合并所有策略
            if (conflictFields == null || conflictFields.isEmpty()) {
                return MergeStrategy.MERGE_ALL;
            }

            // 如果冲突字段较少，使用智能合并
            if (conflictFields.size() <= 3) {
                return MergeStrategy.SMART_MERGE;
            }

            // 如果冲突字段较多，使用保留最新策略
            if (conflictFields.size() <= 5) {
                return MergeStrategy.LATEST_WINS;
            }

            // 如果冲突字段很多，需要手动合并
            return MergeStrategy.MANUAL_MERGE;
        });
    }
}
