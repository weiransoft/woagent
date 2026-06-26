package com.weiransoft.woagent.core.observability.progress;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进度监控系统
 * 监控系统任务的执行进度
 *
 * 根据 Observability 模块 PRD：
 * - 支持进度跟踪
 * - 支持进度估算
 * - 支持进度通知
 * - 支持进度历史记录
 */
public class ProgressMonitor {

    private static final Logger logger = LoggerFactory.getLogger(ProgressMonitor.class);

    /**
     * 进度状态
     */
    public enum ProgressStatus {
        PENDING("待开始", "等待开始"),
        IN_PROGRESS("进行中", "正在执行"),
        PAUSED("已暂停", "已暂停"),
        COMPLETED("已完成", "执行完成"),
        CANCELLED("已取消", "已取消"),
        FAILED("失败", "执行失败");

        private final String displayName;
        private final String description;

        ProgressStatus(String displayName, String description) {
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
     * 进度项
     */
    public static class ProgressItem implements Serializable {
        private final String itemId;
        private final String name;
        private final String description;
        private final int totalSteps;
        private int completedSteps;
        private ProgressStatus status;
        private final Instant startTime;
        private Instant endTime;
        private Instant lastUpdateTime;
        private double progressPercentage;
        private Duration estimatedRemaining;
        private Map<String, Object> metadata;

        public ProgressItem(String name, String description, int totalSteps) {
            this.itemId = UUID.randomUUID().toString();
            this.name = name;
            this.description = description;
            this.totalSteps = totalSteps;
            this.completedSteps = 0;
            this.status = ProgressStatus.PENDING;
            this.startTime = Instant.now();
            this.lastUpdateTime = startTime;
            this.progressPercentage = 0.0;
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getItemId() {
            return itemId;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public int getTotalSteps() {
            return totalSteps;
        }

        public int getCompletedSteps() {
            return completedSteps;
        }

        public void setCompletedSteps(int completedSteps) {
            this.completedSteps = completedSteps;
            this.lastUpdateTime = Instant.now();
            this.progressPercentage = totalSteps > 0 ? (double) completedSteps / totalSteps * 100 : 0;
        }

        public ProgressStatus getStatus() {
            return status;
        }

        public void setStatus(ProgressStatus status) {
            this.status = status;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public Instant getEndTime() {
            return endTime;
        }

        public void setEndTime(Instant endTime) {
            this.endTime = endTime;
        }

        public Instant getLastUpdateTime() {
            return lastUpdateTime;
        }

        public double getProgressPercentage() {
            return progressPercentage;
        }

        public Duration getEstimatedRemaining() {
            return estimatedRemaining;
        }

        public void setEstimatedRemaining(Duration estimatedRemaining) {
            this.estimatedRemaining = estimatedRemaining;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }

        public Duration getElapsedTime() {
            Instant end = endTime != null ? endTime : Instant.now();
            return Duration.between(startTime, end);
        }
    }

    /**
     * 进度监听器
     */
    public interface ProgressListener {
        void onProgressUpdate(ProgressItem item);
        void onProgressComplete(ProgressItem item);
        void onProgressFailed(ProgressItem item, String error);
    }

    private final Map<String, ProgressItem> progressItems;
    private final List<ProgressListener> listeners;
    private final List<ProgressItem> progressHistory;
    private int maxHistorySize = 100;
    private boolean enableHistory = true;

    public ProgressMonitor() {
        this.progressItems = new ConcurrentHashMap<>();
        this.listeners = new ArrayList<>();
        this.progressHistory = new ArrayList<>();
    }

    public ProgressItem createProgressItem(String name, String description, int totalSteps) {
        ProgressItem item = new ProgressItem(name, description, totalSteps);
        progressItems.put(item.getItemId(), item);
        logger.info("创建进度项: {} - {} ({} 步)", name, item.getItemId(), totalSteps);
        return item;
    }

    public void updateProgress(String itemId, int completedSteps) {
        ProgressItem item = progressItems.get(itemId);
        if (item == null) {
            logger.warn("进度项不存在: {}", itemId);
            return;
        }

        // 限制 completedSteps 不超过 totalSteps
        int actualCompletedSteps = Math.min(completedSteps, item.getTotalSteps());
        item.setCompletedSteps(actualCompletedSteps);

        if (actualCompletedSteps > 0 && actualCompletedSteps < item.getTotalSteps()) {
            item.setStatus(ProgressStatus.IN_PROGRESS);
            updateEstimatedRemaining(item);
        } else if (actualCompletedSteps >= item.getTotalSteps()) {
            item.setStatus(ProgressStatus.COMPLETED);
            item.setEndTime(Instant.now());
            notifyComplete(item);
        }

        notifyUpdate(item);
    }

    public void incrementProgress(String itemId, int steps) {
        ProgressItem item = progressItems.get(itemId);
        if (item == null) {
            return;
        }

        int newCompleted = Math.min(item.getCompletedSteps() + steps, item.getTotalSteps());
        updateProgress(itemId, newCompleted);
    }

    private void updateEstimatedRemaining(ProgressItem item) {
        Duration elapsed = item.getElapsedTime();
        double completedFraction = item.getProgressPercentage() / 100.0;

        if (completedFraction > 0) {
            long totalEstimatedMs = (long) (elapsed.toMillis() / completedFraction);
            long remainingMs = totalEstimatedMs - elapsed.toMillis();
            item.setEstimatedRemaining(Duration.ofMillis(Math.max(0, remainingMs)));
        }
    }

    public void complete(String itemId) {
        ProgressItem item = progressItems.get(itemId);
        if (item == null) {
            return;
        }

        item.setStatus(ProgressStatus.COMPLETED);
        item.setCompletedSteps(item.getTotalSteps());
        item.setEndTime(Instant.now());

        notifyComplete(item);
        addToHistory(item);

        logger.info("进度项完成: {} - {}", item.getName(), itemId);
    }

    public void pause(String itemId) {
        ProgressItem item = progressItems.get(itemId);
        if (item != null) {
            item.setStatus(ProgressStatus.PAUSED);
            notifyUpdate(item);
        }
    }

    public void resume(String itemId) {
        ProgressItem item = progressItems.get(itemId);
        if (item != null && item.getStatus() == ProgressStatus.PAUSED) {
            item.setStatus(ProgressStatus.IN_PROGRESS);
            notifyUpdate(item);
        }
    }

    public void cancel(String itemId) {
        ProgressItem item = progressItems.get(itemId);
        if (item != null) {
            item.setStatus(ProgressStatus.CANCELLED);
            item.setEndTime(Instant.now());
            addToHistory(item);
        }
    }

    public void fail(String itemId, String error) {
        ProgressItem item = progressItems.get(itemId);
        if (item != null) {
            item.setStatus(ProgressStatus.FAILED);
            item.setEndTime(Instant.now());
            item.addMetadata("error", error);

            notifyFailed(item, error);
            addToHistory(item);

            logger.warn("进度项失败: {} - {}", itemId, error);
        }
    }

    public ProgressItem getProgressItem(String itemId) {
        return progressItems.get(itemId);
    }

    public List<ProgressItem> getAllProgressItems() {
        return new ArrayList<>(progressItems.values());
    }

    public List<ProgressItem> getActiveProgressItems() {
        return progressItems.values().stream()
                .filter(item -> item.getStatus() == ProgressStatus.PENDING ||
                        item.getStatus() == ProgressStatus.IN_PROGRESS ||
                        item.getStatus() == ProgressStatus.PAUSED)
                .toList();
    }

    public List<ProgressItem> getHistory(int limit) {
        int size = progressHistory.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(progressHistory.subList(fromIndex, size));
    }

    public void addListener(ProgressListener listener) {
        listeners.add(listener);
    }

    public void removeListener(ProgressListener listener) {
        listeners.remove(listener);
    }

    private void notifyUpdate(ProgressItem item) {
        for (ProgressListener listener : listeners) {
            try {
                listener.onProgressUpdate(item);
            } catch (Exception e) {
                logger.error("进度监听器错误: {}", e.getMessage());
            }
        }
    }

    private void notifyComplete(ProgressItem item) {
        for (ProgressListener listener : listeners) {
            try {
                listener.onProgressComplete(item);
            } catch (Exception e) {
                logger.error("进度监听器错误: {}", e.getMessage());
            }
        }
    }

    private void notifyFailed(ProgressItem item, String error) {
        for (ProgressListener listener : listeners) {
            try {
                listener.onProgressFailed(item, error);
            } catch (Exception e) {
                logger.error("进度监听器错误: {}", e.getMessage());
            }
        }
    }

    private void addToHistory(ProgressItem item) {
        if (!enableHistory) {
            return;
        }

        progressHistory.add(item);
        if (progressHistory.size() > maxHistorySize) {
            progressHistory.remove(0);
        }
    }

    public int cleanupCompleted() {
        List<String> toRemove = progressItems.entrySet().stream()
                .filter(e -> e.getValue().getStatus() == ProgressStatus.COMPLETED ||
                        e.getValue().getStatus() == ProgressStatus.CANCELLED ||
                        e.getValue().getStatus() == ProgressStatus.FAILED)
                .map(Map.Entry::getKey)
                .toList();

        toRemove.forEach(progressItems::remove);

        logger.info("清理已完成的进度项: {}", toRemove.size());
        return toRemove.size();
    }

    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalItems", progressItems.size());

        long activeCount = progressItems.values().stream()
                .filter(i -> i.getStatus() == ProgressStatus.IN_PROGRESS ||
                        i.getStatus() == ProgressStatus.PAUSED)
                .count();
        stats.put("activeItems", activeCount);

        long completedCount = progressItems.values().stream()
                .filter(i -> i.getStatus() == ProgressStatus.COMPLETED)
                .count();
        stats.put("completedItems", completedCount);

        if (!progressItems.isEmpty()) {
            double avgProgress = progressItems.values().stream()
                    .mapToDouble(ProgressItem::getProgressPercentage)
                    .average()
                    .orElse(0.0);
            stats.put("averageProgress", avgProgress);
        }

        return stats;
    }

    public void setMaxHistorySize(int size) {
        this.maxHistorySize = size;
    }

    public void setEnableHistory(boolean enable) {
        this.enableHistory = enable;
    }

    public int getActiveItemCount() {
        return (int) progressItems.values().stream()
                .filter(i -> i.getStatus() == ProgressStatus.PENDING ||
                        i.getStatus() == ProgressStatus.IN_PROGRESS ||
                        i.getStatus() == ProgressStatus.PAUSED)
                .count();
    }
}
