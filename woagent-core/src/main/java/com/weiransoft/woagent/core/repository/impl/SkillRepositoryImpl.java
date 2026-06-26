package com.weiransoft.woagent.core.repository.impl;

import com.weiransoft.woagent.core.entity.SkillApprovalEntity;
import com.weiransoft.woagent.core.entity.SkillEntity;
import com.weiransoft.woagent.core.repository.SkillApprovalJpaRepository;
import com.weiransoft.woagent.core.repository.SkillJpaRepository;
import com.weiransoft.woagent.core.repository.SkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 技能仓库实现类，使用JPA Repository执行数据库操作
 * 将JPA的同步操作转换为响应式操作
 */
@Repository
public class SkillRepositoryImpl implements SkillRepository {

    private static final Logger logger = LoggerFactory.getLogger(SkillRepositoryImpl.class);

    private final SkillJpaRepository skillJpaRepository;
    private final SkillApprovalJpaRepository skillApprovalJpaRepository;

    public SkillRepositoryImpl(SkillJpaRepository skillJpaRepository, 
                               SkillApprovalJpaRepository skillApprovalJpaRepository) {
        this.skillJpaRepository = skillJpaRepository;
        this.skillApprovalJpaRepository = skillApprovalJpaRepository;
    }

    @Override
    public Mono<SkillEntity> save(SkillEntity skill) {
        return Mono.fromCallable(() -> {
            if (skill.getId() == null) {
                skill.setId(UUID.randomUUID().toString());
            }
            if (skill.getInstalledAt() == null) {
                skill.setInstalledAt(LocalDateTime.now());
            }
            skill.setUpdatedAt(LocalDateTime.now());
            return skillJpaRepository.save(skill);
        })
        .subscribeOn(Schedulers.boundedElastic())
        .doOnSuccess(e -> logger.debug("保存技能成功: skillId={}", e.getSkillId()))
        .doOnError(e -> logger.error("保存技能失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<SkillEntity> findBySkillId(String skillId) {
        return Mono.fromCallable(() -> skillJpaRepository.findBySkillId(skillId))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(optional -> optional.map(Mono::just).orElse(Mono.empty()))
                .doOnSuccess(e -> logger.debug("查询技能成功: skillId={}", skillId))
                .doOnError(e -> logger.error("查询技能失败: skillId={}, error={}", skillId, e.getMessage()));
    }

    @Override
    public Mono<SkillEntity> findById(String id) {
        return Mono.fromCallable(() -> skillJpaRepository.findById(id))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(optional -> optional.map(Mono::just).orElse(Mono.empty()))
                .doOnSuccess(e -> logger.debug("查询技能成功: id={}", id))
                .doOnError(e -> logger.error("查询技能失败: id={}, error={}", id, e.getMessage()));
    }

    @Override
    public Flux<SkillEntity> findAll() {
        return Mono.fromCallable(skillJpaRepository::findAll)
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询所有技能成功"))
                .doOnError(e -> logger.error("查询所有技能失败: error={}", e.getMessage()));
    }

    @Override
    public Flux<SkillEntity> findByStatus(String status) {
        return Mono.fromCallable(() -> skillJpaRepository.findByStatus(status))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询技能列表成功: status={}", status))
                .doOnError(e -> logger.error("查询技能列表失败: status={}, error={}", status, e.getMessage()));
    }

    @Override
    public Flux<SkillEntity> findByRiskLevel(String riskLevel) {
        return Mono.fromCallable(() -> skillJpaRepository.findByRiskLevel(riskLevel))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询技能列表成功: riskLevel={}", riskLevel))
                .doOnError(e -> logger.error("查询技能列表失败: riskLevel={}, error={}", riskLevel, e.getMessage()));
    }

    @Override
    public Mono<SkillEntity> update(SkillEntity skill) {
        return Mono.fromCallable(() -> {
            skill.setUpdatedAt(LocalDateTime.now());
            return skillJpaRepository.save(skill);
        })
        .subscribeOn(Schedulers.boundedElastic())
        .doOnSuccess(e -> logger.debug("更新技能成功: skillId={}", e.getSkillId()))
        .doOnError(e -> logger.error("更新技能失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<Boolean> deleteBySkillId(String skillId) {
        return Mono.fromCallable(() -> {
            skillJpaRepository.deleteBySkillId(skillId);
            return true;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .doOnSuccess(e -> logger.debug("删除技能成功: skillId={}", skillId))
        .doOnError(e -> logger.error("删除技能失败: skillId={}, error={}", skillId, e.getMessage()));
    }

    @Override
    public Mono<SkillApprovalEntity> saveApproval(SkillApprovalEntity approval) {
        return Mono.fromCallable(() -> {
            if (approval.getId() == null) {
                approval.setId(UUID.randomUUID().toString());
            }
            if (approval.getRequestedAt() == null) {
                approval.setRequestedAt(LocalDateTime.now());
            }
            approval.setUpdatedAt(LocalDateTime.now());
            return skillApprovalJpaRepository.save(approval);
        })
        .subscribeOn(Schedulers.boundedElastic())
        .doOnSuccess(e -> logger.debug("保存技能审批成功: skillId={}", e.getSkillId()))
        .doOnError(e -> logger.error("保存技能审批失败: error={}", e.getMessage()));
    }

    @Override
    public Mono<SkillApprovalEntity> findApprovalBySkillId(String skillId) {
        return Mono.fromCallable(() -> skillApprovalJpaRepository.findBySkillId(skillId))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(optional -> optional.map(Mono::just).orElse(Mono.empty()))
                .doOnSuccess(e -> logger.debug("查询技能审批成功: skillId={}", skillId))
                .doOnError(e -> logger.error("查询技能审批失败: skillId={}, error={}", skillId, e.getMessage()));
    }

    @Override
    public Flux<SkillApprovalEntity> findApprovalsByStatus(String status) {
        return Mono.fromCallable(() -> skillApprovalJpaRepository.findByStatus(status))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .doOnComplete(() -> logger.debug("查询技能审批列表成功: status={}", status))
                .doOnError(e -> logger.error("查询技能审批列表失败: status={}, error={}", status, e.getMessage()));
    }

    @Override
    public Mono<SkillApprovalEntity> updateApproval(SkillApprovalEntity approval) {
        return Mono.fromCallable(() -> {
            approval.setUpdatedAt(LocalDateTime.now());
            return skillApprovalJpaRepository.save(approval);
        })
        .subscribeOn(Schedulers.boundedElastic())
        .doOnSuccess(e -> logger.debug("更新技能审批成功: skillId={}", e.getSkillId()))
        .doOnError(e -> logger.error("更新技能审批失败: error={}", e.getMessage()));
    }
}
