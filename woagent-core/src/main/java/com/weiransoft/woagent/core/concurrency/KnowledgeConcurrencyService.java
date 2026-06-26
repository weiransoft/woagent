package com.weiransoft.woagent.core.concurrency;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.repository.KnowledgeItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 知识库并发控制服务
 * 提供知识库的并发修改控制，避免并发冲突
 */
@Service
public class KnowledgeConcurrencyService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeConcurrencyService.class);

    /**
     * 并发控制管理器
     */
    private final ConcurrencyControlManager concurrencyControlManager;

    /**
     * 知识项仓储
     */
    private final KnowledgeItemRepository knowledgeItemRepository;

    /**
     * 知识库锁前缀
     */
    private static final String KNOWLEDGE_LOCK_PREFIX = "knowledge:";

    /**
     * 构造函数，通过构造器注入依赖
     * @param concurrencyControlManager 并发控制管理器
     * @param knowledgeItemRepository 知识项仓储
     */
    public KnowledgeConcurrencyService(ConcurrencyControlManager concurrencyControlManager, KnowledgeItemRepository knowledgeItemRepository) {
        this.concurrencyControlManager = concurrencyControlManager;
        this.knowledgeItemRepository = knowledgeItemRepository;
    }

    /**
     * 生成知识项锁ID
     * 
     * @param knowledgeId 知识项ID
     * @return 锁ID
     */
    private String generateLockId(String knowledgeId) {
        return KNOWLEDGE_LOCK_PREFIX + knowledgeId;
    }

    /**
     * 创建知识项（带并发控制）
     * 
     * @param item 知识项
     * @return 创建的知识项
     */
    public Mono<KnowledgeItem> createKnowledgeItem(KnowledgeItem item) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(item.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否已存在
                if (knowledgeItemRepository.findById(item.getId()).isPresent()) {
                    throw new RuntimeException("知识项已存在: " + item.getId());
                }

                // 设置创建时间
                if (item.getCreatedAt() == null) {
                    item.setCreatedAt(Instant.now());
                }
                if (item.getUpdatedAt() == null) {
                    item.setUpdatedAt(Instant.now());
                }

                // 保存知识项
                KnowledgeItem saved = knowledgeItemRepository.save(item);
                log.info("创建知识项成功: id={}, title={}", saved.getId(), saved.getTitle());
                return saved;
            });
        });
    }

    /**
     * 更新知识项（带并发控制）
     * 
     * @param item 知识项
     * @return 更新的知识项
     */
    public Mono<KnowledgeItem> updateKnowledgeItem(KnowledgeItem item) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(item.getId());
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (knowledgeItemRepository.findById(item.getId()).isEmpty()) {
                    throw new RuntimeException("知识项不存在: " + item.getId());
                }

                // 更新时间
                item.setUpdatedAt(Instant.now());

                // 保存知识项
                KnowledgeItem saved = knowledgeItemRepository.save(item);
                log.info("更新知识项成功: id={}, title={}", saved.getId(), saved.getTitle());
                return saved;
            });
        });
    }

    /**
     * 删除知识项（带并发控制）
     * 
     * @param knowledgeId 知识项ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteKnowledgeItem(String knowledgeId) {
        return Mono.fromCallable(() -> {
            String lockId = generateLockId(knowledgeId);
            return concurrencyControlManager.executeWithLock(lockId, () -> {
                // 检查是否存在
                if (knowledgeItemRepository.findById(knowledgeId).isEmpty()) {
                    throw new RuntimeException("知识项不存在: " + knowledgeId);
                }

                // 删除知识项
                knowledgeItemRepository.deleteById(knowledgeId);
                log.info("删除知识项成功: id={}", knowledgeId);
                return true;
            });
        });
    }

    /**
     * 批量创建知识项（带并发控制）
     * 
     * @param items 知识项列表
     * @return 创建的知识项列表
     */
    public Mono<List<KnowledgeItem>> createKnowledgeItems(List<KnowledgeItem> items) {
        return Mono.fromCallable(() -> {
            // 为每个知识项生成锁ID
            List<String> lockIds = items.stream()
                .map(item -> generateLockId(item.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 创建知识项
                List<KnowledgeItem> savedItems = items.stream()
                    .map(item -> {
                        if (item.getCreatedAt() == null) {
                            item.setCreatedAt(Instant.now());
                        }
                        if (item.getUpdatedAt() == null) {
                            item.setUpdatedAt(Instant.now());
                        }
                        return knowledgeItemRepository.save(item);
                    })
                    .toList();

                log.info("批量创建知识项成功: count={}", savedItems.size());
                return savedItems;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量更新知识项（带并发控制）
     * 
     * @param items 知识项列表
     * @return 更新的知识项列表
     */
    public Mono<List<KnowledgeItem>> updateKnowledgeItems(List<KnowledgeItem> items) {
        return Mono.fromCallable(() -> {
            // 为每个知识项生成锁ID
            List<String> lockIds = items.stream()
                .map(item -> generateLockId(item.getId()))
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 更新知识项
                List<KnowledgeItem> savedItems = items.stream()
                    .map(item -> {
                        // 检查是否存在
                        if (knowledgeItemRepository.findById(item.getId()).isEmpty()) {
                            throw new RuntimeException("知识项不存在: " + item.getId());
                        }
                        item.setUpdatedAt(Instant.now());
                        return knowledgeItemRepository.save(item);
                    })
                    .toList();

                log.info("批量更新知识项成功: count={}", savedItems.size());
                return savedItems;

            } finally {
                // 释放所有锁（反向释放）
                for (int i = lockIds.size() - 1; i >= 0; i--) {
                    concurrencyControlManager.unlock(lockIds.get(i));
                }
            }
        });
    }

    /**
     * 批量删除知识项（带并发控制）
     * 
     * @param knowledgeIds 知识项ID列表
     * @return 删除的数量
     */
    public Mono<Integer> deleteKnowledgeItems(List<String> knowledgeIds) {
        return Mono.fromCallable(() -> {
            // 为每个知识项生成锁ID
            List<String> lockIds = knowledgeIds.stream()
                .map(this::generateLockId)
                .toList();

            // 按锁ID排序，避免死锁
            lockIds.sort(String::compareTo);

            // 获取所有锁
            for (String lockId : lockIds) {
                concurrencyControlManager.lock(lockId);
            }

            try {
                // 删除知识项
                int count = 0;
                for (String knowledgeId : knowledgeIds) {
                    knowledgeItemRepository.deleteById(knowledgeId);
                    count++;
                }

                log.info("批量删除知识项成功: count={}", count);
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
     * 检查知识项是否被锁定
     * 
     * @param knowledgeId 知识项ID
     * @return 是否被锁定
     */
    public boolean isKnowledgeLocked(String knowledgeId) {
        String lockId = generateLockId(knowledgeId);
        return concurrencyControlManager.isLocked(lockId);
    }

    /**
     * 清理知识项锁
     * 
     * @param knowledgeId 知识项ID
     */
    public void cleanupKnowledgeLock(String knowledgeId) {
        String lockId = generateLockId(knowledgeId);
        concurrencyControlManager.cleanupLock(lockId);
    }
}
