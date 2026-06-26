package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.soul.BossProfile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Boss 思考监控器
 * 监控 Agent 的思考过程，检测循环并主动干预
 */
@Component
public class BossThoughtMonitor {

    private static final int DEFAULT_MAX_THOUGHTS = 10;
    private static final int DEFAULT_CYCLE_DETECTION_WINDOW = 5;
    private static final double DEFAULT_CYCLE_SIMILARITY_THRESHOLD = 0.8;

    private final Map<String, ThoughtMonitoringData> monitoringData;
    private final EventBus eventBus;

    /**
     * 构造方法
     * 
     * @param eventBus 事件总线
     */
    @Autowired
    public BossThoughtMonitor(EventBus eventBus) {
        this.eventBus = eventBus;
        this.monitoringData = new ConcurrentHashMap<>();
    }

    /**
     * 开始监控
     * 
     * @param taskId 任务ID
     * @param agentId Agent ID
     * @param bossProfile Boss 配置
     */
    public void startMonitoring(String taskId, String agentId, BossProfile bossProfile) {
        ThoughtMonitoringData data = new ThoughtMonitoringData();
        data.setTaskId(taskId);
        data.setAgentId(agentId);
        data.setBossProfile(bossProfile != null ? bossProfile : new BossProfile());
        data.setThoughtCount(new AtomicInteger(0));
        data.setCycleCount(new AtomicInteger(0));
        data.setMaxThoughts(DEFAULT_MAX_THOUGHTS);
        data.setCycleDetectionWindow(DEFAULT_CYCLE_DETECTION_WINDOW);
        data.setCycleSimilarityThreshold(DEFAULT_CYCLE_SIMILARITY_THRESHOLD);
        data.setThoughtHistory(new java.util.ArrayList<>());
        data.setInterventions(new java.util.ArrayList<>());
        data.setApprovals(new java.util.ArrayList<>());
        data.setStopRecords(new java.util.ArrayList<>());
        
        monitoringData.put(taskId, data);
    }

    /**
     * 记录思考
     * 
     * @param taskId 任务ID
     * @param thoughtRecord 思考记录
     * @return 监控数据
     */
    public ThoughtMonitoringData recordThought(String taskId, ThoughtRecord thoughtRecord) {
        ThoughtMonitoringData data = monitoringData.get(taskId);
        if (data == null) {
            throw new IllegalArgumentException("任务未开始监控: " + taskId);
        }

        data.getThoughtCount().incrementAndGet();
        data.getThoughtHistory().add(thoughtRecord);
        data.setLastThoughtTime(Instant.now());

        // 检测循环
        if (detectCycle(data)) {
            data.setIsStuck(true);
            data.getCycleCount().incrementAndGet();
            publishCycleDetectedEvent(taskId, data);
            
            // 自动干预
            intervene(taskId, InterventionType.CYCLE_DETECTED, "检测到循环思考，自动干预");
        }

        // 检查是否达到最大思考次数
        if (data.getThoughtCount().get() >= data.getMaxThoughts()) {
            publishMaxThoughtsReachedEvent(taskId, data);
        }

        return data;
    }

    /**
     * 检测循环
     * 
     * @param data 监控数据
     * @return 是否检测到循环
     */
    private boolean detectCycle(ThoughtMonitoringData data) {
        if (data.getThoughtHistory().size() < data.getCycleDetectionWindow()) {
            return false;
        }

        List<ThoughtRecord> recentThoughts = data.getThoughtHistory().subList(
            Math.max(0, data.getThoughtHistory().size() - data.getCycleDetectionWindow()),
            data.getThoughtHistory().size()
        );

        String lastOutput = recentThoughts.get(recentThoughts.size() - 1).getOutput();
        
        long similarCount = recentThoughts.stream()
            .filter(record -> calculateSimilarity(record.getOutput(), lastOutput) >= data.getCycleSimilarityThreshold())
            .count();

        return similarCount >= data.getCycleDetectionWindow();
    }

    /**
     * 计算相似度
     * 
     * @param text1 文本1
     * @param text2 文本2
     * @return 相似度 (0-1)
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) {
            return 0.0;
        }
        
        if (text1.equals(text2)) {
            return 1.0;
        }
        
        int maxLength = Math.max(text1.length(), text2.length());
        if (maxLength == 0) {
            return 1.0;
        }
        
        int editDistance = computeEditDistance(text1, text2);
        return 1.0 - (double) editDistance / maxLength;
    }

    /**
     * 计算编辑距离 (Levenshtein Distance)
     * 
     * @param s1 字符串1
     * @param s2 字符串2
     * @return 编辑距离
     */
    private int computeEditDistance(String s1, String s2) {
        if (s1.isEmpty()) {
            return s2.length();
        }
        if (s2.isEmpty()) {
            return s1.length();
        }

        int[][] dp = new int[s1.length() + 1][s2.length() + 1];

        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                    Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                );
            }
        }

        return dp[s1.length()][s2.length()];
    }

    /**
     * 干预
     * 
     * @param taskId 任务ID
     * @param interventionType 干预类型
     * @param interventionContent 干预内容
     * @return 是否成功
     */
    public boolean intervene(String taskId, InterventionType interventionType, String interventionContent) {
        ThoughtMonitoringData data = monitoringData.get(taskId);
        if (data == null) {
            return false;
        }

        Intervention intervention = new Intervention();
        intervention.setType(interventionType);
        intervention.setContent(interventionContent);
        intervention.setTimestamp(Instant.now());
        intervention.setAgentId(data.getAgentId());

        data.getInterventions().add(intervention);

        publishInterventionEvent(taskId, data, intervention);

        return true;
    }

    /**
     * 批准继续
     * 
     * @param taskId 任务ID
     * @param approvedBy 批准人
     * @param reason 原因
     * @return 是否成功
     */
    public boolean approveContinue(String taskId, String approvedBy, String reason) {
        ThoughtMonitoringData data = monitoringData.get(taskId);
        if (data == null) {
            return false;
        }

        Approval approval = new Approval();
        approval.setApprovedBy(approvedBy);
        approval.setReason(reason);
        approval.setTimestamp(Instant.now());

        data.getApprovals().add(approval);

        publishApprovalEvent(taskId, data, approval);
        publishContinueEvent(taskId, data);

        return true;
    }

    /**
     * 停止任务
     * 
     * @param taskId 任务ID
     * @param stoppedBy 停止人
     * @param reason 原因
     * @return 是否成功
     */
    public boolean stopTask(String taskId, String stoppedBy, String reason) {
        ThoughtMonitoringData data = monitoringData.get(taskId);
        if (data == null) {
            return false;
        }

        StopRecord stopRecord = new StopRecord();
        stopRecord.setStoppedBy(stoppedBy);
        stopRecord.setReason(reason);
        stopRecord.setTimestamp(Instant.now());

        data.getStopRecords().add(stopRecord);
        data.setIsStuck(true);

        publishStopEvent(taskId, data, stopRecord);

        return true;
    }

    /**
     * 获取监控数据
     * 
     * @param taskId 任务ID
     * @return 监控数据
     */
    public ThoughtMonitoringData getMonitoringData(String taskId) {
        return monitoringData.get(taskId);
    }

    /**
     * 结束监控
     * 
     * @param taskId 任务ID
     */
    public void endMonitoring(String taskId) {
        monitoringData.remove(taskId);
    }

    /**
     * 发布循环检测事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     */
    private void publishCycleDetectedEvent(String taskId, ThoughtMonitoringData data) {
        CycleDetectedEvent event = new CycleDetectedEvent();
        event.setTaskId(taskId);
        event.setThoughtCount(data.getThoughtCount().get());
        event.setCycleCount(data.getCycleCount().get());
        event.setIsStuck(true);
        
        eventBus.publish(event);
    }

    /**
     * 发布达到最大思考次数事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     */
    private void publishMaxThoughtsReachedEvent(String taskId, ThoughtMonitoringData data) {
        MaxThoughtsReachedEvent event = new MaxThoughtsReachedEvent();
        event.setTaskId(taskId);
        event.setThoughtCount(data.getThoughtCount().get());
        event.setMaxThoughts(data.getMaxThoughts());
        event.setCycleCount(data.getCycleCount().get());
        
        eventBus.publish(event);
    }

    /**
     * 发布干预事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     * @param intervention 干预记录
     */
    private void publishInterventionEvent(String taskId, ThoughtMonitoringData data, Intervention intervention) {
        InterventionEvent event = new InterventionEvent();
        event.setTaskId(taskId);
        event.setInterventionType(intervention.getType());
        event.setInterventionContent(intervention.getContent());
        event.setThoughtCount(data.getThoughtCount().get());
        
        eventBus.publish(event);
    }

    /**
     * 发布批准事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     * @param approval 批准记录
     */
    private void publishApprovalEvent(String taskId, ThoughtMonitoringData data, Approval approval) {
        ApprovalEvent event = new ApprovalEvent();
        event.setTaskId(taskId);
        event.setApprovedBy(approval.getApprovedBy());
        event.setReason(approval.getReason());
        event.setThoughtCount(data.getThoughtCount().get());
        
        eventBus.publish(event);
    }

    /**
     * 发布继续执行事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     */
    private void publishContinueEvent(String taskId, ThoughtMonitoringData data) {
        ContinueEvent event = new ContinueEvent();
        event.setTaskId(taskId);
        event.setThoughtCount(data.getThoughtCount().get());
        
        eventBus.publish(event);
    }

    /**
     * 发布停止事件
     * 
     * @param taskId 任务ID
     * @param data 监控数据
     * @param stopRecord 停止记录
     */
    private void publishStopEvent(String taskId, ThoughtMonitoringData data, StopRecord stopRecord) {
        StopEvent event = new StopEvent();
        event.setTaskId(taskId);
        event.setStoppedBy(stopRecord.getStoppedBy());
        event.setReason(stopRecord.getReason());
        event.setThoughtCount(data.getThoughtCount().get());
        
        eventBus.publish(event);
    }

    /**
     * 思考监控数据
     */
    public static class ThoughtMonitoringData {
        private String taskId;
        private String agentId;
        private BossProfile bossProfile;
        private AtomicInteger thoughtCount;
        private AtomicInteger cycleCount;
        private Instant lastThoughtTime;
        private List<ThoughtRecord> thoughtHistory;
        private boolean isStuck;
        private int maxThoughts;
        private int cycleDetectionWindow;
        private double cycleSimilarityThreshold;
        private List<Intervention> interventions;
        private List<Approval> approvals;
        private List<StopRecord> stopRecords;

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public BossProfile getBossProfile() {
            return bossProfile;
        }

        public void setBossProfile(BossProfile bossProfile) {
            this.bossProfile = bossProfile;
        }

        public AtomicInteger getThoughtCount() {
            return thoughtCount;
        }

        public void setThoughtCount(AtomicInteger thoughtCount) {
            this.thoughtCount = thoughtCount;
        }

        public AtomicInteger getCycleCount() {
            return cycleCount;
        }

        public void setCycleCount(AtomicInteger cycleCount) {
            this.cycleCount = cycleCount;
        }

        public Instant getLastThoughtTime() {
            return lastThoughtTime;
        }

        public void setLastThoughtTime(Instant lastThoughtTime) {
            this.lastThoughtTime = lastThoughtTime;
        }

        public List<ThoughtRecord> getThoughtHistory() {
            return thoughtHistory;
        }

        public void setThoughtHistory(List<ThoughtRecord> thoughtHistory) {
            this.thoughtHistory = thoughtHistory;
        }

        public boolean isIsStuck() {
            return isStuck;
        }

        public void setIsStuck(boolean isStuck) {
            this.isStuck = isStuck;
        }

        public int getMaxThoughts() {
            return maxThoughts;
        }

        public void setMaxThoughts(int maxThoughts) {
            this.maxThoughts = maxThoughts;
        }

        public int getCycleDetectionWindow() {
            return cycleDetectionWindow;
        }

        public void setCycleDetectionWindow(int cycleDetectionWindow) {
            this.cycleDetectionWindow = cycleDetectionWindow;
        }

        public double getCycleSimilarityThreshold() {
            return cycleSimilarityThreshold;
        }

        public void setCycleSimilarityThreshold(double cycleSimilarityThreshold) {
            this.cycleSimilarityThreshold = cycleSimilarityThreshold;
        }

        public List<Intervention> getInterventions() {
            return interventions;
        }

        public void setInterventions(List<Intervention> interventions) {
            this.interventions = interventions;
        }

        public List<Approval> getApprovals() {
            return approvals;
        }

        public void setApprovals(List<Approval> approvals) {
            this.approvals = approvals;
        }

        public List<StopRecord> getStopRecords() {
            return stopRecords;
        }

        public void setStopRecords(List<StopRecord> stopRecords) {
            this.stopRecords = stopRecords;
        }
    }

    /**
     * 干预类型
     */
    public enum InterventionType {
        CYCLE_DETECTED,
        MAX_THOUGHTS_REACHED,
        MANUAL_INTERVENTION,
        TIMEOUT,
        ERROR_DETECTED,
        CHANGE_DIRECTION
    }

    /**
     * 干预记录
     */
    public static class Intervention {
        private InterventionType type;
        private String content;
        private Instant timestamp;
        private String agentId;

        public InterventionType getType() {
            return type;
        }

        public void setType(InterventionType type) {
            this.type = type;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }
    }

    /**
     * 批准记录
     */
    public static class Approval {
        private String approvedBy;
        private String reason;
        private Instant timestamp;

        public String getApprovedBy() {
            return approvedBy;
        }

        public void setApprovedBy(String approvedBy) {
            this.approvedBy = approvedBy;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }
    }

    /**
     * 停止记录
     */
    public static class StopRecord {
        private String stoppedBy;
        private String reason;
        private Instant timestamp;

        public String getStoppedBy() {
            return stoppedBy;
        }

        public void setStoppedBy(String stoppedBy) {
            this.stoppedBy = stoppedBy;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }
    }
}
