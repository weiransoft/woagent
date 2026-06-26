package com.weiransoft.woagent.core.concurrency;

import com.weiransoft.woagent.core.entity.RuleEntity;
import com.weiransoft.woagent.core.repository.RuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 规则并发控制服务
 * 提供规则的并发修改控制，避免并发冲突
 */
@Service
public class RuleConcurrencyService {

    private static final Logger log = LoggerFactory.getLogger(RuleConcurrencyService.class);

    /**
     * 并发控制管理器
     */
    private final ConcurrencyControlManager concurrencyControlManager;

    /**
     * 规则仓储
     */
    private final RuleRepository ruleRepository;

    /**
     * 规则锁前缀
     */
    private static final String RULE_LOCK_PREFIX = "rule:";

    /**
     * 构造函数，通过构造器注入依赖
     * @param concurrencyControlManager 并发控制管理器
     * @param ruleRepository 规则仓储
     */
    public RuleConcurrencyService(ConcurrencyControlManager concurrencyControlManager, RuleRepository ruleRepository) {
        this.concurrencyControlManager = concurrencyControlManager;
        this.ruleRepository = ruleRepository;
    }

    /**
     * 生成规则锁ID
     * 
     * @param ruleId 规则ID
     * @return 锁ID
     */
    private String generateLockId(String ruleId) {
        return RULE_LOCK_PREFIX + ruleId;
    }

    /**
     * 创建规则（带并发控制）
     * 
     * @param rule 规则
     * @return 创建的规则
     */
    public Mono<RuleEntity> createRule(RuleEntity rule) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(rule.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否已存在
                if (ruleRepository.findById(rule.getId()).isPresent()) {
                    throw new RuntimeException("规则已存在: " + rule.getId());
                }

                // 设置创建时间
                if (rule.getCreatedAt() == null) {
                    rule.setCreatedAt(Instant.now());
                }
                if (rule.getUpdatedAt() == null) {
                    rule.setUpdatedAt(Instant.now());
                }

                // 保存规则
                RuleEntity saved = ruleRepository.save(rule);
                log.info("创建规则成功: id={}, name={}", saved.getId(), saved.getRuleName());
                return saved;
            });
        });
    }

    /**
     * 更新规则（带并发控制）
     * 
     * @param rule 规则
     * @return 更新的规则
     */
    public Mono<RuleEntity> updateRule(RuleEntity rule) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(rule.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (ruleRepository.findById(rule.getId()).isEmpty()) {
                    throw new RuntimeException("规则不存在: " + rule.getId());
                }

                // 更新时间
                rule.setUpdatedAt(Instant.now());

                // 保存规则
                RuleEntity saved = ruleRepository.save(rule);
                log.info("更新规则成功: id={}, name={}", saved.getId(), saved.getRuleName());
                return saved;
            });
        });
    }

    /**
     * 删除规则（带并发控制）
     * 
     * @param ruleId 规则ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteRule(String ruleId) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(ruleId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (ruleRepository.findById(ruleId).isEmpty()) {
                    throw new RuntimeException("规则不存在: " + ruleId);
                }

                // 删除规则
                ruleRepository.deleteById(ruleId);
                log.info("删除规则成功: id={}", ruleId);
                return true;
            });
        });
    }

    /**
     * 增加规则执行次数（带并发控制）
     * 
     * @param ruleId 规则ID
     * @param executionResult 执行结果
     * @return 更新的规则
     */
    public Mono<RuleEntity> incrementExecutionCount(String ruleId, boolean executionResult) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(ruleId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                RuleEntity rule = ruleRepository.findById(ruleId)
                    .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));

                // 增加执行次数
                rule.setExecutionCount((rule.getExecutionCount() == null ? 0 : rule.getExecutionCount()) + 1);
                rule.setLastExecutedAt(Instant.now());
                rule.setUpdatedAt(Instant.now());

                // 更新成功率
                if (rule.getSuccessRate() == null) {
                    rule.setSuccessRate(executionResult ? 100.0 : 0.0);
                } else {
                    double currentSuccessRate = rule.getSuccessRate();
                    double newSuccessRate = (currentSuccessRate * (rule.getExecutionCount() - 1) + 
                        (executionResult ? 100.0 : 0.0)) / rule.getExecutionCount();
                    rule.setSuccessRate(newSuccessRate);
                }

                // 保存规则
                RuleEntity saved = ruleRepository.save(rule);
                log.info("增加规则执行次数成功: id={}, executionCount={}, successRate={}", 
                    saved.getId(), saved.getExecutionCount(), saved.getSuccessRate());
                return saved;
            });
        });
    }

    /**
     * 启用/禁用规则（带并发控制）
     * 
     * @param ruleId 规则ID
     * @param enabled 是否启用
     * @return 更新的规则
     */
    public Mono<RuleEntity> toggleRule(String ruleId, boolean enabled) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(ruleId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                RuleEntity rule = ruleRepository.findById(ruleId)
                    .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));

                // 更新启用状态
                rule.setEnabled(enabled);
                rule.setUpdatedAt(Instant.now());

                // 保存规则
                RuleEntity saved = ruleRepository.save(rule);
                log.info("更新规则启用状态成功: id={}, enabled={}", saved.getId(), saved.getEnabled());
                return saved;
            });
        });
    }

    /**
     * 批量创建规则（带并发控制）
     * 
     * @param rules 规则列表
     * @return 创建的规则列表
     */
    public Mono<List<RuleEntity>> createRules(List<RuleEntity> rules) {
        return Mono.fromCallable(() -> {
            // 为每个规则生成锁ID
            List<String> lockIds = rules.stream()
                .map(rule -> generateLockId(rule.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 创建规则
                List<RuleEntity> savedRules = rules.stream()
                    .map(rule -> {
                        if (rule.getCreatedAt() == null) {
                            rule.setCreatedAt(Instant.now());
                        }
                        if (rule.getUpdatedAt() == null) {
                            rule.setUpdatedAt(Instant.now());
                        }
                        return ruleRepository.save(rule);
                    })
                    .toList();

                log.info("批量创建规则成功: count={}", savedRules.size());
                return savedRules;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量更新规则（带并发控制）
     * 
     * @param rules 规则列表
     * @return 更新的规则列表
     */
    public Mono<List<RuleEntity>> updateRules(List<RuleEntity> rules) {
        return Mono.fromCallable(() -> {
            // 为每个规则生成锁ID
            List<String> lockIds = rules.stream()
                .map(rule -> generateLockId(rule.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 更新规则
                List<RuleEntity> savedRules = rules.stream()
                    .map(rule -> {
                        // 检查是否存在
                        if (ruleRepository.findById(rule.getId()).isEmpty()) {
                            throw new RuntimeException("规则不存在: " + rule.getId());
                        }
                        rule.setUpdatedAt(Instant.now());
                        return ruleRepository.save(rule);
                    })
                    .toList();

                log.info("批量更新规则成功: count={}", savedRules.size());
                return savedRules;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量删除规则（带并发控制）
     * 
     * @param ruleIds 规则ID列表
     * @return 删除的数量
     */
    public Mono<Integer> deleteRules(List<String> ruleIds) {
        return Mono.fromCallable(() -> {
            // 为每个规则生成锁ID
            List<String> lockIds = ruleIds.stream()
                .map(this::generateLockId)
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 删除规则
                int count = 0;
                for (String ruleId : ruleIds) {
                    ruleRepository.deleteById(ruleId);
                    count++;
                }

                log.info("批量删除规则成功: count={}", count);
                return count;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量启用/禁用规则（带并发控制）
     * 
     * @param ruleIds 规则ID列表
     * @param enabled 是否启用
     * @return 更新的规则列表
     */
    public Mono<List<RuleEntity>> toggleRules(List<String> ruleIds, boolean enabled) {
        return Mono.fromCallable(() -> {
            // 为每个规则生成锁ID
            List<String> lockIds = ruleIds.stream()
                .map(this::generateLockId)
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 更新规则
                List<RuleEntity> savedRules = ruleIds.stream()
                    .map(ruleId -> {
                        RuleEntity rule = ruleRepository.findById(ruleId)
                            .orElseThrow(() -> new RuntimeException("规则不存在: " + ruleId));
                        rule.setEnabled(enabled);
                        rule.setUpdatedAt(Instant.now());
                        return ruleRepository.save(rule);
                    })
                    .toList();

                log.info("批量更新规则启用状态成功: count={}, enabled={}", savedRules.size(), enabled);
                return savedRules;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 检查规则是否被锁定
     * 
     * @param ruleId 规则ID
     * @return 是否被锁定
     */
    public boolean isRuleLocked(String ruleId) {
        String lockId = generateLockId(ruleId);
        return concurrencyControlManager.isLocked(lockId);
    }

    /**
     * 清理规则锁
     * 
     * @param ruleId 规则ID
     */
    public void cleanupRuleLock(String ruleId) {
        String lockId = generateLockId(ruleId);
        concurrencyControlManager.cleanupLock(lockId);
    }
}
