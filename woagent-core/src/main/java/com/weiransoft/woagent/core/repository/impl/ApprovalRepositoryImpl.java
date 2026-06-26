package com.weiransoft.woagent.core.repository.impl;

import com.weiransoft.woagent.core.entity.ApprovalEntity;
import com.weiransoft.woagent.core.entity.ApprovalHistoryEntity;
import com.weiransoft.woagent.core.entity.ApprovalPolicyEntity;
import com.weiransoft.woagent.core.repository.ApprovalHistoryJpaRepository;
import com.weiransoft.woagent.core.repository.ApprovalJpaRepository;
import com.weiransoft.woagent.core.repository.ApprovalPolicyJpaRepository;
import com.weiransoft.woagent.core.repository.ApprovalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * 审批仓库实现类，使用JPA Repository执行数据库操作
 * 将JPA的同步操作转换为响应式操作
 */
@Repository
@ReactiveJpaOperation
public class ApprovalRepositoryImpl implements ApprovalRepository {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalRepositoryImpl.class);

    private final ApprovalJpaRepository approvalJpaRepository;
    private final ApprovalHistoryJpaRepository approvalHistoryJpaRepository;
    private final ApprovalPolicyJpaRepository approvalPolicyJpaRepository;

    public ApprovalRepositoryImpl(ApprovalJpaRepository approvalJpaRepository,
                                  ApprovalHistoryJpaRepository approvalHistoryJpaRepository,
                                  ApprovalPolicyJpaRepository approvalPolicyJpaRepository) {
        this.approvalJpaRepository = approvalJpaRepository;
        this.approvalHistoryJpaRepository = approvalHistoryJpaRepository;
        this.approvalPolicyJpaRepository = approvalPolicyJpaRepository;
    }

    @Override
    public Mono<ApprovalEntity> save(ApprovalEntity entity) {
        return Mono.fromCallable(() -> {
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            entity.setUpdatedAt(LocalDateTime.now());
            return approvalJpaRepository.save(entity);
        })
        .doOnSuccess(e -> logger.debug("保存审批请求成功: id={}", entity.getId()))
        .doOnError(e -> logger.error("保存审批请求失败: id={}, error={}", entity.getId(), e.getMessage()));
    }

    @Override
    public Mono<ApprovalEntity> findById(String id) {
        return Mono.fromCallable(() -> approvalJpaRepository.findById(id))
                .flatMap(optional -> optional.map(Mono::just).orElse(Mono.empty()))
                .doOnSuccess(e -> logger.debug("查询审批请求成功: id={}", id))
                .doOnError(e -> logger.error("查询审批请求失败: id={}, error={}", id, e.getMessage()));
    }

    @Override
    public Flux<ApprovalEntity> findByStatus(String status) {
        return Mono.fromCallable(() -> approvalJpaRepository.findByStatus(status))
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询审批请求列表成功: status={}", status))
                .doOnError(e -> logger.error("查询审批请求列表失败: status={}, error={}", status, e.getMessage()));
    }

    @Override
    public Flux<ApprovalEntity> findByRequesterId(String requesterId) {
        return Mono.fromCallable(() -> approvalJpaRepository.findByRequesterId(requesterId))
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询审批请求列表成功: requesterId={}", requesterId))
                .doOnError(e -> logger.error("查询审批请求列表失败: requesterId={}, error={}", requesterId, e.getMessage()));
    }

    @Override
    public Flux<ApprovalEntity> findByCategory(String category) {
        return Mono.fromCallable(() -> approvalJpaRepository.findByCategory(category))
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询审批请求列表成功: category={}", category))
                .doOnError(e -> logger.error("查询审批请求列表失败: category={}, error={}", category, e.getMessage()));
    }

    @Override
    public Flux<ApprovalEntity> findByTargetId(String targetId) {
        return Mono.fromCallable(() -> approvalJpaRepository.findByTargetId(targetId))
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询审批请求列表成功: targetId={}", targetId))
                .doOnError(e -> logger.error("查询审批请求列表失败: targetId={}, error={}", targetId, e.getMessage()));
    }

    @Override
    public Mono<Long> countByStatus(String status) {
        return Mono.fromCallable(() -> approvalJpaRepository.countByStatus(status))
                .doOnSuccess(count -> logger.debug("统计审批请求数量成功: status={}, count={}", status, count))
                .doOnError(e -> logger.error("统计审批请求数量失败: status={}, error={}", status, e.getMessage()));
    }

    @Override
    public Mono<Boolean> update(ApprovalEntity entity) {
        return Mono.fromCallable(() -> {
            entity.setUpdatedAt(LocalDateTime.now());
            approvalJpaRepository.save(entity);
            return true;
        })
        .doOnSuccess(updated -> logger.debug("更新审批请求成功: id={}", entity.getId()))
        .doOnError(e -> logger.error("更新审批请求失败: id={}, error={}", entity.getId(), e.getMessage()));
    }

    @Override
    public Mono<Boolean> delete(String id) {
        return Mono.fromCallable(() -> {
            approvalJpaRepository.deleteById(id);
            return true;
        })
        .doOnSuccess(deleted -> logger.debug("删除审批请求成功: id={}", id))
        .doOnError(e -> logger.error("删除审批请求失败: id={}, error={}", id, e.getMessage()));
    }

    @Override
    public Mono<ApprovalHistoryEntity> saveHistory(ApprovalHistoryEntity entity) {
        return Mono.fromCallable(() -> {
            if (entity.getTimestamp() == null) {
                entity.setTimestamp(LocalDateTime.now());
            }
            return approvalHistoryJpaRepository.save(entity);
        })
        .doOnSuccess(e -> logger.debug("保存审批历史成功: id={}", e.getId()))
        .doOnError(e -> logger.error("保存审批历史失败: error={}", e.getMessage()));
    }

    @Override
    public Flux<ApprovalHistoryEntity> findHistoryByApprovalId(String approvalId) {
        return Mono.fromCallable(() -> approvalHistoryJpaRepository.findByApprovalIdOrderByTimestampDesc(approvalId))
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询审批历史列表成功: approvalId={}", approvalId))
                .doOnError(e -> logger.error("查询审批历史列表失败: approvalId={}, error={}", approvalId, e.getMessage()));
    }

    @Override
    public Mono<ApprovalPolicyEntity> findPolicyByCategory(String category) {
        return Mono.fromCallable(() -> approvalPolicyJpaRepository.findByCategory(category))
                .flatMap(optional -> optional.map(Mono::just).orElse(Mono.empty()))
                .doOnSuccess(e -> logger.debug("查询审批策略成功: category={}", category))
                .doOnError(e -> logger.error("查询审批策略失败: category={}, error={}", category, e.getMessage()));
    }

    @Override
    public Flux<ApprovalPolicyEntity> findAllPolicies() {
        return Mono.fromCallable(approvalPolicyJpaRepository::findAll)
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询所有审批策略成功"))
                .doOnError(e -> logger.error("查询所有审批策略失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<ApprovalPolicyEntity> savePolicy(ApprovalPolicyEntity entity) {
        return Mono.fromCallable(() -> {
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            entity.setUpdatedAt(LocalDateTime.now());
            return approvalPolicyJpaRepository.save(entity);
        })
        .doOnSuccess(e -> logger.debug("保存审批策略成功: category={}", entity.getCategory()))
        .doOnError(e -> logger.error("保存审批策略失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<Boolean> updatePolicy(ApprovalPolicyEntity entity) {
        return Mono.fromCallable(() -> {
            entity.setUpdatedAt(LocalDateTime.now());
            approvalPolicyJpaRepository.save(entity);
            return true;
        })
        .doOnSuccess(updated -> logger.debug("更新审批策略成功: category={}", entity.getCategory()))
        .doOnError(e -> logger.error("更新审批策略失败: category={}, error={}", entity.getCategory(), e.getMessage()));
    }

    @Override
    public Mono<Long> countTotal() {
        return Mono.fromCallable(approvalJpaRepository::count)
                .doOnSuccess(count -> logger.debug("统计所有审批请求数量成功: count={}", count))
                .doOnError(e -> logger.error("统计所有审批请求数量失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<Long> countByCategory(String category) {
        return Mono.fromCallable(() -> approvalJpaRepository.countByCategory(category))
                .doOnSuccess(count -> logger.debug("按类别统计审批请求数量成功: category={}, count={}", category, count))
                .doOnError(e -> logger.error("按类别统计审批请求数量失败: category={}, error={}", category, e.getMessage()));
    }

    @Override
    public Mono<Long> countByRiskLevel(String riskLevel) {
        return Mono.fromCallable(() -> approvalJpaRepository.countByRiskLevel(riskLevel))
                .doOnSuccess(count -> logger.debug("按风险等级统计审批请求数量成功: riskLevel={}, count={}", riskLevel, count))
                .doOnError(e -> logger.error("按风险等级统计审批请求数量失败: riskLevel={}, error={}", riskLevel, e.getMessage()));
    }
}
