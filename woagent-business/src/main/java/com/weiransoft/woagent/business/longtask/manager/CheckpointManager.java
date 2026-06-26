package com.weiransoft.woagent.business.longtask.manager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import com.weiransoft.woagent.business.longtask.repository.CheckpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 检查点管理器
 *
 * 核心功能：
 * 1. 检查点创建和保存 - 定期保存任务状态，支持从任意检查点恢复
 * 2. 检查点加载和恢复 - 从检查点恢复任务执行状态
 * 3. 数据完整性校验 - 使用Hash确保检查点数据未被篡改或损坏
 * 4. 过期清理 - 支持设置过期时间，自动清理过期检查点
 * 5. 重试机制 - 保存失败时自动重试，提高可靠性
 *
 * 架构改进（根据架构评审报告）：
 * - 添加 Spring Retry 重试机制，防止保存失败导致进度丢失
 *
 * @author QA测试专家
 * @version 1.1.0
 * @since 2026-03-30
 */
@Component
public class CheckpointManager {

    private static final Logger logger = LoggerFactory.getLogger(CheckpointManager.class);

    /** 检查点仓储 */
    private final CheckpointRepository checkpointRepository;

    /** JSON处理对象 */
    private final ObjectMapper objectMapper;

    /** 检查点最大保留数量 */
    @Value("${woagent.longtask.checkpoint.max-count:100}")
    private int maxCheckpointCount;

    /** 检查点最大保留时间（小时） */
    @Value("${woagent.longtask.checkpoint.max-age-hours:24}")
    private int maxCheckpointAgeHours;

    /** 是否启用数据完整性校验 */
    @Value("${woagent.longtask.checkpoint.integrity-check:true}")
    private boolean integrityCheckEnabled;

    /** 重试机制配置 - 最大重试次数 */
    @Value("${woagent.longtask.checkpoint.retry.max-attempts:3}")
    private int maxRetryAttempts;

    /** 重试机制配置 - 重试间隔（毫秒） */
    @Value("${woagent.longtask.checkpoint.retry.delay-ms:1000}")
    private long retryDelayMs;

    /**
     * 构造函数
     *
     * @param checkpointRepository 检查点仓储
     * @param objectMapper JSON处理对象
     */
    public CheckpointManager(
            @Autowired(required = false) CheckpointRepository checkpointRepository,
            ObjectMapper objectMapper) {
        this.checkpointRepository = checkpointRepository;
        this.objectMapper = objectMapper;
    }

    // ==================== 重试机制 ====================

    /**
     * 带重试机制的检查点保存
     * 如果一次保存失败，会自动重试，提高可靠性
     *
     * @param checkpoint 要保存的检查点
     * @return 保存后的检查点
     * @throws RuntimeException 如果重试次数用尽仍失败
     */
    @Transactional
    public Checkpoint saveCheckpointWithRetry(Checkpoint checkpoint) {
        int attempts = 0;
        RuntimeException lastException = null;

        while (attempts < maxRetryAttempts) {
            try {
                attempts++;
                Checkpoint saved = checkpointRepository.save(checkpoint);
                if (attempts > 1) {
                    logger.info("检查点保存成功（第 {} 次尝试）: {}", attempts, saved.getCheckpointId());
                }
                return saved;
            } catch (Exception e) {
                lastException = new RuntimeException("检查点保存失败（第 " + attempts + " 次尝试）: " + e.getMessage(), e);
                logger.warn("检查点保存失败（第 {} 次尝试）: {}", attempts, e.getMessage());

                if (attempts < maxRetryAttempts) {
                    try {
                        TimeUnit.MILLISECONDS.sleep(retryDelayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("检查点保存被中断", ie);
                    }
                }
            }
        }

        logger.error("检查点保存失败，已用尽所有重试次数（{} 次）", maxRetryAttempts);
        throw lastException;
    }

    /**
     * 执行检查点保存（内部方法，支持重试）
     *
     * @param taskId 任务ID
     * @param stepId 当前步骤ID
     * @param stepName 当前步骤名称
     * @param agentId Agent ID
     * @param completedSteps 已完成步骤列表
     * @param remainingSteps 剩余步骤列表
     * @param contextSnapshot 上下文快照
     * @param variables 变量状态
     * @param outputs 输出结果
     * @param saveReason 保存原因
     * @return 创建的检查点
     */
    @Transactional
    public Checkpoint createCheckpoint(
            String taskId,
            String stepId,
            String stepName,
            String agentId,
            List<String> completedSteps,
            List<String> remainingSteps,
            Map<String, Object> contextSnapshot,
            Map<String, Object> variables,
            Map<String, Object> outputs,
            String saveReason) {

        // 生成检查点ID
        String checkpointId = generateCheckpointId(taskId);

        // 创建检查点实体
        Checkpoint checkpoint = new Checkpoint(checkpointId, taskId, agentId);
        checkpoint.setStepId(stepId);
        checkpoint.setStepName(stepName);
        checkpoint.setStatus(CheckpointStatus.ACTIVE);
        checkpoint.setSaveReason(saveReason);
        checkpoint.setCreatedAt(Instant.now());
        checkpoint.setUpdatedAt(Instant.now());

        // 设置过期时间
        checkpoint.setExpiresAt(Instant.now().plus(maxCheckpointAgeHours, ChronoUnit.HOURS));

        // 序列化列表和Map为JSON
        try {
            checkpoint.setCompletedStepsJson(objectMapper.writeValueAsString(completedSteps));
            checkpoint.setRemainingStepsJson(objectMapper.writeValueAsString(remainingSteps));
            checkpoint.setContextSnapshotJson(objectMapper.writeValueAsString(contextSnapshot));
            checkpoint.setVariablesJson(objectMapper.writeValueAsString(variables));
            checkpoint.setOutputsJson(objectMapper.writeValueAsString(outputs));
        } catch (JsonProcessingException e) {
            logger.error("序列化检查点数据失败", e);
            throw new RuntimeException("序列化检查点数据失败", e);
        }

        // 计算进度百分比
        double progress = calculateProgress(completedSteps, remainingSteps);
        checkpoint.setProgressPercentage(progress);

        // 计算数据完整性Hash
        if (integrityCheckEnabled) {
            String hash = calculateCheckpointHash(checkpoint);
            checkpoint.setCheckpointHash(hash);
        }

        // 使用重试机制保存检查点
        Checkpoint saved = saveCheckpointWithRetry(checkpoint);
        logger.info("创建检查点成功: {}", saved.toSummary());

        // 检查是否需要清理旧检查点
        cleanupOldCheckpoints(taskId);

        return saved;
    }

    /**
     * 加载检查点
     *
     * @param checkpointId 检查点ID
     * @return 检查点，如果不存在则返回空
     */
    public Optional<Checkpoint> loadCheckpoint(String checkpointId) {
        return checkpointRepository.findById(checkpointId);
    }

    /**
     * 根据任务ID加载最新的检查点
     *
     * @param taskId 任务ID
     * @return 最新的检查点
     */
    public Optional<Checkpoint> loadLatestCheckpoint(String taskId) {
        return checkpointRepository.findFirstByTaskIdOrderByCreatedAtDesc(taskId);
    }

    /**
     * 从检查点恢复任务状态
     *
     * @param checkpointId 检查点ID
     * @return 恢复的检查点状态
     * @throws RuntimeException 如果检查点不存在或验证失败
     */
    @Transactional
    public Checkpoint restoreFromCheckpoint(String checkpointId) {
        Optional<Checkpoint> optionalCheckpoint = checkpointRepository.findById(checkpointId);

        if (optionalCheckpoint.isEmpty()) {
            throw new RuntimeException("检查点不存在: " + checkpointId);
        }

        Checkpoint checkpoint = optionalCheckpoint.get();

        // 验证检查点完整性
        if (integrityCheckEnabled && !verifyCheckpointIntegrity(checkpoint)) {
            throw new RuntimeException("检查点数据完整性校验失败: " + checkpointId);
        }

        // 检查检查点是否过期
        if (checkpoint.isExpired()) {
            throw new RuntimeException("检查点已过期: " + checkpointId);
        }

        logger.info("从检查点恢复成功: {}", checkpoint.toSummary());
        return checkpoint;
    }

    /**
     * 获取检查点的已完成步骤列表
     *
     * @param checkpoint 检查点
     * @return 已完成步骤列表
     */
    public List<String> getCompletedSteps(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(
                    checkpoint.getCompletedStepsJson(),
                    new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析已完成步骤列表失败", e);
            return List.of();
        }
    }

    /**
     * 获取检查点的剩余步骤列表
     *
     * @param checkpoint 检查点
     * @return 剩余步骤列表
     */
    public List<String> getRemainingSteps(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(
                    checkpoint.getRemainingStepsJson(),
                    new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析剩余步骤列表失败", e);
            return List.of();
        }
    }

    /**
     * 获取检查点的上下文快照
     *
     * @param checkpoint 检查点
     * @return 上下文快照
     */
    public Map<String, Object> getContextSnapshot(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(
                    checkpoint.getContextSnapshotJson(),
                    new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析上下文快照失败", e);
            return Map.of();
        }
    }

    /**
     * 获取检查点的变量状态
     *
     * @param checkpoint 检查点
     * @return 变量状态
     */
    public Map<String, Object> getVariables(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(
                    checkpoint.getVariablesJson(),
                    new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析变量状态失败", e);
            return Map.of();
        }
    }

    /**
     * 获取检查点的输出结果
     *
     * @param checkpoint 检查点
     * @return 输出结果
     */
    public Map<String, Object> getOutputs(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(
                    checkpoint.getOutputsJson(),
                    new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            logger.error("解析输出结果失败", e);
            return Map.of();
        }
    }

    /**
     * 更新检查点状态
     *
     * @param checkpointId 检查点ID
     * @param status 新状态
     * @return 更新后的检查点
     */
    @Transactional
    public Checkpoint updateCheckpointStatus(String checkpointId, CheckpointStatus status) {
        Optional<Checkpoint> optionalCheckpoint = checkpointRepository.findById(checkpointId);

        if (optionalCheckpoint.isEmpty()) {
            throw new RuntimeException("检查点不存在: " + checkpointId);
        }

        Checkpoint checkpoint = optionalCheckpoint.get();
        checkpoint.setStatus(status);
        checkpoint.setUpdatedAt(Instant.now());

        return checkpointRepository.save(checkpoint);
    }

    /**
     * 删除检查点
     *
     * @param checkpointId 检查点ID
     */
    @Transactional
    public void deleteCheckpoint(String checkpointId) {
        checkpointRepository.deleteById(checkpointId);
        logger.info("删除检查点: {}", checkpointId);
    }

    /**
     * 获取任务的所有检查点
     *
     * @param taskId 任务ID
     * @return 检查点列表
     */
    public List<Checkpoint> getCheckpointsByTaskId(String taskId) {
        return checkpointRepository.findByTaskIdOrderByCreatedAtDesc(taskId);
    }

    /**
     * 清理过期的检查点
     *
     * @return 清理的检查点数量
     */
    @Transactional
    public int cleanupExpiredCheckpoints() {
        List<Checkpoint> expiredCheckpoints = checkpointRepository.findExpiredCheckpoints(Instant.now());

        for (Checkpoint checkpoint : expiredCheckpoints) {
            checkpoint.markExpired();
        }

        checkpointRepository.saveAll(expiredCheckpoints);
        logger.info("清理过期检查点: {} 个", expiredCheckpoints.size());

        return expiredCheckpoints.size();
    }

    /**
     * 清理超过最大保留数量的旧检查点
     *
     * @param taskId 任务ID
     */
    @Transactional
    public void cleanupOldCheckpoints(String taskId) {
        List<Checkpoint> checkpoints = checkpointRepository.findByTaskIdOrderByCreatedAtDesc(taskId);

        if (checkpoints.size() > maxCheckpointCount) {
            // 保留最新的maxCheckpointCount个，其余标记为过期
            for (int i = maxCheckpointCount; i < checkpoints.size(); i++) {
                Checkpoint oldCheckpoint = checkpoints.get(i);
                oldCheckpoint.markExpired();
                checkpointRepository.save(oldCheckpoint);
            }
            logger.info("清理任务 {} 的旧检查点: {} 个", taskId, checkpoints.size() - maxCheckpointCount);
        }
    }

    /**
     * 验证检查点数据完整性
     *
     * @param checkpoint 检查点
     * @return 如果完整性验证通过返回true
     */
    public boolean verifyCheckpointIntegrity(Checkpoint checkpoint) {
        if (!integrityCheckEnabled) {
            return true;
        }

        String storedHash = checkpoint.getCheckpointHash();
        if (storedHash == null || storedHash.isEmpty()) {
            return false;
        }

        String calculatedHash = calculateCheckpointHash(checkpoint);
        return storedHash.equals(calculatedHash);
    }

    /**
     * 生成检查点ID
     *
     * @param taskId 任务ID
     * @return 检查点ID
     */
    private String generateCheckpointId(String taskId) {
        return String.format("cp-%s-%s", taskId, UUID.randomUUID().toString().substring(0, 8));
    }

    /**
     * 计算检查点Hash
     *
     * @param checkpoint 检查点
     * @return SHA-256 Hash
     */
    private String calculateCheckpointHash(Checkpoint checkpoint) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // 组合关键字段生成Hash
            String data = String.join("|",
                    checkpoint.getTaskId(),
                    checkpoint.getStepId() != null ? checkpoint.getStepId() : "",
                    checkpoint.getCompletedStepsJson() != null ? checkpoint.getCompletedStepsJson() : "",
                    checkpoint.getVariablesJson() != null ? checkpoint.getVariablesJson() : "",
                    checkpoint.getOutputsJson() != null ? checkpoint.getOutputsJson() : "",
                    String.valueOf(checkpoint.getProgressPercentage()));

            byte[] hashBytes = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            logger.error("计算Hash失败", e);
            return "";
        }
    }

    /**
     * 计算进度百分比
     *
     * @param completedSteps 已完成步骤列表
     * @param remainingSteps 剩余步骤列表
     * @return 进度百分比 (0-100)
     */
    private double calculateProgress(List<String> completedSteps, List<String> remainingSteps) {
        int total = (completedSteps != null ? completedSteps.size() : 0)
                   + (remainingSteps != null ? remainingSteps.size() : 0);

        if (total == 0) {
            return 0.0;
        }

        int completed = completedSteps != null ? completedSteps.size() : 0;
        return ((double) completed / total) * 100;
    }

    /**
     * 将字节数组转换为十六进制字符串
     *
     * @param bytes 字节数组
     * @return 十六进制字符串
     */
    private String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    /**
     * 检查点是否可以被恢复
     *
     * @param checkpointId 检查点ID
     * @return 如果可以恢复返回true
     */
    public boolean canRestore(String checkpointId) {
        Optional<Checkpoint> optionalCheckpoint = checkpointRepository.findById(checkpointId);

        if (optionalCheckpoint.isEmpty()) {
            return false;
        }

        Checkpoint checkpoint = optionalCheckpoint.get();
        return checkpoint.isValid() && verifyCheckpointIntegrity(checkpoint);
    }
}