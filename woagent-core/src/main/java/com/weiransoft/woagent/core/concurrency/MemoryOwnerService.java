package com.weiransoft.woagent.core.concurrency;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 记忆Owner维护服务
 * 提供基于owner的记忆维护机制，确保只有owner能修改自己的记忆
 */
@Service
public class MemoryOwnerService {

    private static final Logger log = LoggerFactory.getLogger(MemoryOwnerService.class);

    /**
     * 记忆仓储
     */
    private final MemoryRepository memoryRepository;

    /**
     * 并发控制管理器
     */
    private final ConcurrencyControlManager concurrencyControlManager;

    /**
     * 记忆锁前缀
     */
    private static final String MEMORY_LOCK_PREFIX = "memory:";

    /**
     * 构造函数，通过构造器注入依赖
     * @param memoryRepository 记忆仓储
     * @param concurrencyControlManager 并发控制管理器
     */
    public MemoryOwnerService(MemoryRepository memoryRepository, ConcurrencyControlManager concurrencyControlManager) {
        this.memoryRepository = memoryRepository;
        this.concurrencyControlManager = concurrencyControlManager;
    }

    /**
     * 生成记忆锁ID
     * 
     * @param memoryId 记忆ID
     * @return 锁ID
     */
    private String generateLockId(String memoryId) {
        return MEMORY_LOCK_PREFIX + memoryId;
    }

    /**
     * 验证owner权限
     * 
     * @param memoryId 记忆ID
     * @param ownerId owner ID
     * @return 是否有权限
     */
    private boolean validateOwner(String memoryId, String ownerId) {
        Memory memory = memoryRepository.findById(memoryId).orElse(null);
        if (memory == null) {
            return false;
        }
        return ownerId.equals(memory.getAgentId());
    }

    /**
     * 创建记忆（带owner验证）
     * 
     * @param memory 记忆
     * @param ownerId owner ID
     * @return 创建的记忆
     */
    public Mono<Memory> createMemory(Memory memory, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证owner ID匹配
            if (!ownerId.equals(memory.getAgentId())) {
                throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + memory.getAgentId());
            }

            String lockId = generateLockId(memory.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否已存在
                if (memoryRepository.findById(memory.getId()).isPresent()) {
                    throw new RuntimeException("记忆已存在: " + memory.getId());
                }

                // 设置创建时间
                if (memory.getCreatedAt() == null) {
                    memory.setCreatedAt(Instant.now());
                }
                if (memory.getUpdatedAt() == null) {
                    memory.setUpdatedAt(Instant.now());
                }

                // 保存记忆
                Memory saved = memoryRepository.save(memory);
                log.info("创建记忆成功: id={}, agentId={}", saved.getId(), saved.getAgentId());
                return saved;
            });
        });
    }

    /**
     * 更新记忆（带owner验证）
     * 
     * @param memory 记忆
     * @param ownerId owner ID
     * @return 更新的记忆
     */
    public Mono<Memory> updateMemory(Memory memory, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证owner权限
            if (!validateOwner(memory.getId(), ownerId)) {
                throw new RuntimeException("无权限修改记忆: memoryId=" + memory.getId() + ", ownerId=" + ownerId);
            }

            String lockId = generateLockId(memory.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                Memory existing = memoryRepository.findById(memory.getId())
                    .orElseThrow(() -> new RuntimeException("记忆不存在: " + memory.getId()));

                // 确保owner ID一致
                if (!ownerId.equals(existing.getAgentId())) {
                    throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + existing.getAgentId());
                }

                // 更新时间
                memory.setUpdatedAt(Instant.now());

                // 保存记忆
                Memory saved = memoryRepository.save(memory);
                log.info("更新记忆成功: id={}, agentId={}", saved.getId(), saved.getAgentId());
                return saved;
            });
        });
    }

    /**
     * 删除记忆（带owner验证）
     * 
     * @param memoryId 记忆ID
     * @param ownerId owner ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteMemory(String memoryId, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证owner权限
            if (!validateOwner(memoryId, ownerId)) {
                throw new RuntimeException("无权限删除记忆: memoryId=" + memoryId + ", ownerId=" + ownerId);
            }

            String lockId = generateLockId(memoryId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                Memory existing = memoryRepository.findById(memoryId)
                    .orElseThrow(() -> new RuntimeException("记忆不存在: " + memoryId));

                // 确保owner ID一致
                if (!ownerId.equals(existing.getAgentId())) {
                    throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + existing.getAgentId());
                }

                // 删除记忆
                memoryRepository.deleteById(memoryId);
                log.info("删除记忆成功: id={}, agentId={}", memoryId, ownerId);
                return true;
            });
        });
    }

    /**
     * 增加记忆访问次数（带owner验证）
     * 
     * @param memoryId 记忆ID
     * @param ownerId owner ID
     * @return 更新的记忆
     */
    public Mono<Memory> incrementAccessCount(String memoryId, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证owner权限
            if (!validateOwner(memoryId, ownerId)) {
                throw new RuntimeException("无权限访问记忆: memoryId=" + memoryId + ", ownerId=" + ownerId);
            }

            String lockId = generateLockId(memoryId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                Memory memory = memoryRepository.findById(memoryId)
                    .orElseThrow(() -> new RuntimeException("记忆不存在: " + memoryId));

                // 确保owner ID一致
                if (!ownerId.equals(memory.getAgentId())) {
                    throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + memory.getAgentId());
                }

                // 增加访问次数
                memory.setAccessCount((memory.getAccessCount() == null ? 0 : memory.getAccessCount()) + 1);
                memory.setLastAccessedAt(Instant.now());
                memory.setUpdatedAt(Instant.now());

                // 保存记忆
                Memory saved = memoryRepository.save(memory);
                log.info("增加记忆访问次数成功: id={}, accessCount={}", 
                    saved.getId(), saved.getAccessCount());
                return saved;
            });
        });
    }

    /**
     * 批量创建记忆（带owner验证）
     * 
     * @param memories 记忆列表
     * @param ownerId owner ID
     * @return 创建的记忆列表
     */
    public Mono<List<Memory>> createMemories(List<Memory> memories, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证所有记忆的owner ID
            for (Memory memory : memories) {
                if (!ownerId.equals(memory.getAgentId())) {
                    throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + memory.getAgentId());
                }
            }

            // 为每个记忆生成锁ID
            List<String> lockIds = memories.stream()
                .map(mem -> generateLockId(mem.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 创建记忆
                List<Memory> savedMemories = memories.stream()
                    .map(memory -> {
                        if (memory.getCreatedAt() == null) {
                            memory.setCreatedAt(Instant.now());
                        }
                        if (memory.getUpdatedAt() == null) {
                            memory.setUpdatedAt(Instant.now());
                        }
                        return memoryRepository.save(memory);
                    })
                    .toList();

                log.info("批量创建记忆成功: count={}, agentId={}", savedMemories.size(), ownerId);
                return savedMemories;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量更新记忆（带owner验证）
     * 
     * @param memories 记忆列表
     * @param ownerId owner ID
     * @return 更新的记忆列表
     */
    public Mono<List<Memory>> updateMemories(List<Memory> memories, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证所有记忆的owner权限
            for (Memory memory : memories) {
                if (!validateOwner(memory.getId(), ownerId)) {
                    throw new RuntimeException("无权限修改记忆: memoryId=" + memory.getId() + ", ownerId=" + ownerId);
                }
            }

            // 为每个记忆生成锁ID
            List<String> lockIds = memories.stream()
                .map(mem -> generateLockId(mem.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 更新记忆
                List<Memory> savedMemories = memories.stream()
                    .map(memory -> {
                        // 检查是否存在
                        Memory existing = memoryRepository.findById(memory.getId())
                            .orElseThrow(() -> new RuntimeException("记忆不存在: " + memory.getId()));

                        // 确保owner ID一致
                        if (!ownerId.equals(existing.getAgentId())) {
                            throw new RuntimeException("owner ID不匹配: " + ownerId + " != " + existing.getAgentId());
                        }

                        memory.setUpdatedAt(Instant.now());
                        return memoryRepository.save(memory);
                    })
                    .toList();

                log.info("批量更新记忆成功: count={}, agentId={}", savedMemories.size(), ownerId);
                return savedMemories;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量删除记忆（带owner验证）
     * 
     * @param memoryIds 记忆ID列表
     * @param ownerId owner ID
     * @return 删除的数量
     */
    public Mono<Integer> deleteMemories(List<String> memoryIds, String ownerId) {
        return Mono.fromCallable(() -> {
            // 验证所有记忆的owner权限
            for (String memoryId : memoryIds) {
                if (!validateOwner(memoryId, ownerId)) {
                    throw new RuntimeException("无权限删除记忆: memoryId=" + memoryId + ", ownerId=" + ownerId);
                }
            }

            // 为每个记忆生成锁ID
            List<String> lockIds = memoryIds.stream()
                .map(this::generateLockId)
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 删除记忆
                int count = 0;
                for (String memoryId : memoryIds) {
                    memoryRepository.deleteById(memoryId);
                    count++;
                }

                log.info("批量删除记忆成功: count={}, agentId={}", count, ownerId);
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
     * 获取owner的所有记忆
     * 
     * @param ownerId owner ID
     * @return 记忆列表
     */
    public Mono<List<Memory>> getMemoriesByOwner(String ownerId) {
        return Mono.fromCallable(() -> {
            List<Memory> memories = memoryRepository.findByAgentId(ownerId);
            log.info("获取owner记忆成功: agentId={}, count={}", ownerId, memories.size());
            return memories;
        });
    }

    /**
     * 检查记忆是否被锁定
     * 
     * @param memoryId 记忆ID
     * @return 是否被锁定
     */
    public boolean isMemoryLocked(String memoryId) {
        String lockId = generateLockId(memoryId);
        return concurrencyControlManager.isLocked(lockId);
    }

    /**
     * 清理记忆锁
     * 
     * @param memoryId 记忆ID
     */
    public void cleanupMemoryLock(String memoryId) {
        String lockId = generateLockId(memoryId);
        concurrencyControlManager.cleanupLock(lockId);
    }

    /**
     * 检查owner是否有权限访问记忆
     * 
     * @param memoryId 记忆ID
     * @param ownerId owner ID
     * @return 是否有权限
     */
    public boolean hasAccessPermission(String memoryId, String ownerId) {
        return validateOwner(memoryId, ownerId);
    }
}
