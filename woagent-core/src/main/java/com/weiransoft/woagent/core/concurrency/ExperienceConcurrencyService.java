package com.weiransoft.woagent.core.concurrency;

import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.repository.ExperienceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 经验并发控制服务
 * 提供经验的并发修改控制，避免并发冲突
 */
@Service
public class ExperienceConcurrencyService {

    private static final Logger log = LoggerFactory.getLogger(ExperienceConcurrencyService.class);

    /**
     * 并发控制管理器
     */
    private final ConcurrencyControlManager concurrencyControlManager;

    /**
     * 经验仓储
     */
    private final ExperienceRepository experienceRepository;

    /**
     * 经验锁前缀
     */
    private static final String EXPERIENCE_LOCK_PREFIX = "experience:";

    /**
     * 构造函数，通过构造器注入依赖
     * @param concurrencyControlManager 并发控制管理器
     * @param experienceRepository 经验仓储
     */
    public ExperienceConcurrencyService(ConcurrencyControlManager concurrencyControlManager, ExperienceRepository experienceRepository) {
        this.concurrencyControlManager = concurrencyControlManager;
        this.experienceRepository = experienceRepository;
    }

    /**
     * 生成经验锁ID
     * 
     * @param experienceId 经验ID
     * @return 锁ID
     */
    private String generateLockId(String experienceId) {
        return EXPERIENCE_LOCK_PREFIX + experienceId;
    }

    /**
     * 创建经验（带并发控制）
     * 
     * @param experience 经验
     * @return 创建的经验
     */
    public Mono<Experience> createExperience(Experience experience) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(experience.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否已存在
                if (experienceRepository.findById(experience.getId()).isPresent()) {
                    throw new RuntimeException("经验已存在: " + experience.getId());
                }

                // 设置创建时间
                if (experience.getCreatedAt() == null) {
                    experience.setCreatedAt(Instant.now());
                }
                if (experience.getUpdatedAt() == null) {
                    experience.setUpdatedAt(Instant.now());
                }

                // 保存经验
                Experience saved = experienceRepository.save(experience);
                log.info("创建经验成功: id={}, title={}", saved.getId(), saved.getTitle());
                return saved;
            });
        });
    }

    /**
     * 更新经验（带并发控制）
     * 
     * @param experience 经验
     * @return 更新的经验
     */
    public Mono<Experience> updateExperience(Experience experience) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(experience.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (experienceRepository.findById(experience.getId()).isEmpty()) {
                    throw new RuntimeException("经验不存在: " + experience.getId());
                }

                // 更新时间
                experience.setUpdatedAt(Instant.now());

                // 保存经验
                Experience saved = experienceRepository.save(experience);
                log.info("更新经验成功: id={}, title={}", saved.getId(), saved.getTitle());
                return saved;
            });
        });
    }

    /**
     * 删除经验（带并发控制）
     * 
     * @param experienceId 经验ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteExperience(String experienceId) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(experienceId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (experienceRepository.findById(experienceId).isEmpty()) {
                    throw new RuntimeException("经验不存在: " + experienceId);
                }

                // 删除经验
                experienceRepository.deleteById(experienceId);
                log.info("删除经验成功: id={}", experienceId);
                return true;
            });
        });
    }

    /**
     * 增加经验使用次数（带并发控制）
     * 
     * @param experienceId 经验ID
     * @return 更新的经验
     */
    public Mono<Experience> incrementUsageCount(String experienceId) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(experienceId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                Experience experience = experienceRepository.findById(experienceId)
                    .orElseThrow(() -> new RuntimeException("经验不存在: " + experienceId));

                // 增加使用次数
                experience.setUsageCount((experience.getUsageCount() == null ? 0 : experience.getUsageCount()) + 1);
                experience.setLastUsedAt(Instant.now());
                experience.setUpdatedAt(Instant.now());

                // 保存经验
                Experience saved = experienceRepository.save(experience);
                log.info("增加经验使用次数成功: id={}, usageCount={}", 
                    saved.getId(), saved.getUsageCount());
                return saved;
            });
        });
    }

    /**
     * 批量创建经验（带并发控制）
     * 
     * @param experiences 经验列表
     * @return 创建的经验列表
     */
    public Mono<List<Experience>> createExperiences(List<Experience> experiences) {
        return Mono.fromCallable(() -> {
            // 为每个经验生成锁ID
            List<String> lockIds = experiences.stream()
                .map(exp -> generateLockId(exp.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 创建经验
                List<Experience> savedExperiences = experiences.stream()
                    .map(exp -> {
                        if (exp.getCreatedAt() == null) {
                            exp.setCreatedAt(Instant.now());
                        }
                        if (exp.getUpdatedAt() == null) {
                            exp.setUpdatedAt(Instant.now());
                        }
                        return experienceRepository.save(exp);
                    })
                    .toList();

                log.info("批量创建经验成功: count={}", savedExperiences.size());
                return savedExperiences;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量更新经验（带并发控制）
     * 
     * @param experiences 经验列表
     * @return 更新的经验列表
     */
    public Mono<List<Experience>> updateExperiences(List<Experience> experiences) {
        return Mono.fromCallable(() -> {
            // 为每个经验生成锁ID
            List<String> lockIds = experiences.stream()
                .map(exp -> generateLockId(exp.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 更新经验
                List<Experience> savedExperiences = experiences.stream()
                    .map(exp -> {
                        // 检查是否存在
                        if (experienceRepository.findById(exp.getId()).isEmpty()) {
                            throw new RuntimeException("经验不存在: " + exp.getId());
                        }
                        exp.setUpdatedAt(Instant.now());
                        return experienceRepository.save(exp);
                    })
                    .toList();

                log.info("批量更新经验成功: count={}", savedExperiences.size());
                return savedExperiences;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量删除经验（带并发控制）
     * 
     * @param experienceIds 经验ID列表
     * @return 删除的数量
     */
    public Mono<Integer> deleteExperiences(List<String> experienceIds) {
        return Mono.fromCallable(() -> {
            // 为每个经验生成锁ID
            List<String> lockIds = experienceIds.stream()
                .map(this::generateLockId)
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 删除经验
                int count = 0;
                for (String experienceId : experienceIds) {
                    experienceRepository.deleteById(experienceId);
                    count++;
                }

                log.info("批量删除经验成功: count={}", count);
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
     * 检查经验是否被锁定
     * 
     * @param experienceId 经验ID
     * @return 是否被锁定
     */
    public boolean isExperienceLocked(String experienceId) {
        String lockId = generateLockId(experienceId);
        return concurrencyControlManager.isLocked(lockId);
    }

    /**
     * 清理经验锁
     * 
     * @param experienceId 经验ID
     */
    public void cleanupExperienceLock(String experienceId) {
        String lockId = generateLockId(experienceId);
        concurrencyControlManager.cleanupLock(lockId);
    }
}
