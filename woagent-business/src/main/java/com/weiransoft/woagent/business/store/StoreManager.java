package com.weiransoft.woagent.business.store;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 存储管理器
 * 管理数据的存储、检索和生命周期
 * 
 * 根据存储模块 PRD，StoreManager 负责：
 * - 数据存储：存储各种类型的数据
 * - 数据检索：按键或条件检索数据
 * - 生命周期管理：管理数据的过期和清理
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证存储映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class StoreManager {

    private static final Logger logger = LoggerFactory.getLogger(StoreManager.class);

    /**
     * 默认命名空间
     */
    public static final String DEFAULT_NAMESPACE = "default";

    /**
     * 存储项映射（按命名空间分组）
     */
    private final Map<String, Map<String, StoreItem>> storage;

    /**
     * 存储统计
     */
    private final Map<String, StoreStats> namespaceStats;

    /**
     * 构造方法
     */
    public StoreManager() {
        this.storage = new ConcurrentHashMap<>();
        this.namespaceStats = new ConcurrentHashMap<>();
        
        // 初始化默认命名空间
        storage.put(DEFAULT_NAMESPACE, new ConcurrentHashMap<>());
    }

    /**
     * 存储数据
     * 
     * @param key 键
     * @param value 值
     * @return 存储项 Mono
     */
    public Mono<StoreItem> put(String key, Object value) {
        return put(key, value, DEFAULT_NAMESPACE, null);
    }

    /**
     * 存储数据（带命名空间）
     * 
     * @param key 键
     * @param value 值
     * @param namespace 命名空间
     * @return 存储项 Mono
     */
    public Mono<StoreItem> put(String key, Object value, String namespace) {
        return put(key, value, namespace, null);
    }

    /**
     * 存储数据（带过期时间）
     *
     * @param key 键
     * @param value 值
     * @param namespace 命名空间
     * @param ttl 过期时间
     * @return 存储项 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.STORE_PUT,
            message = "存储数据: key=#key, namespace=#namespace",
            recordParameters = true,
            recordDuration = true,
            source = "store-manager"
    )
    public Mono<StoreItem> put(String key, Object value, String namespace, Duration ttl) {
        return Mono.fromCallable(() -> {
            if (key == null || key.trim().isEmpty()) {
                throw new IllegalArgumentException("键不能为空");
            }

            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            
            // 获取或创建命名空间存储
            Map<String, StoreItem> namespaceStorage = storage.computeIfAbsent(ns, k -> new ConcurrentHashMap<>());

            // 检查是否已存在
            StoreItem existingItem = namespaceStorage.get(key);
            if (existingItem != null) {
                existingItem.updateValue(value);
                if (ttl != null) {
                    existingItem.setExpiresAt(Instant.now().plus(ttl));
                }
                logger.debug("更新存储项: {} (命名空间: {})", key, ns);
                updateStats(ns, false);
                return existingItem;
            }

            // 创建新项
            StoreItem item = StoreItem.create(key, value, ns);
            if (ttl != null) {
                item.setExpiresAt(Instant.now().plus(ttl));
            }

            namespaceStorage.put(key, item);
            logger.debug("存储新项: {} (命名空间: {})", key, ns);
            updateStats(ns, true);

            return item;
        });
    }

    /**
     * 获取数据
     * 
     * @param key 键
     * @return 存储项 Mono
     */
    public Mono<StoreItem> get(String key) {
        return get(key, DEFAULT_NAMESPACE);
    }

    /**
     * 获取数据（带命名空间）
     *
     * @param key 键
     * @param namespace 命名空间
     * @return 存储项 Mono，如果不存在则返回 Mono.empty()
     */
    @Observe(
            eventType = ObserverEvent.EventType.STORE_GET,
            message = "获取数据: key=#key, namespace=#namespace",
            recordParameters = true,
            recordDuration = true,
            source = "store-manager"
    )
    public Mono<StoreItem> get(String key, String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            Map<String, StoreItem> namespaceStorage = storage.get(ns);
            
            if (namespaceStorage == null) {
                logger.debug("命名空间不存在: {}", ns);
                return null;
            }

            StoreItem item = namespaceStorage.get(key);
            if (item == null) {
                logger.debug("键不存在: {} (命名空间: {})", key, ns);
                return null;
            }

            // 检查是否过期
            if (item.isExpired()) {
                namespaceStorage.remove(key);
                logger.debug("移除过期项: {} (命名空间: {})", key, ns);
                return null;
            }

            return item;
        }).flatMap(item -> {
            if (item == null) {
                return Mono.empty();
            }
            return Mono.just(item);
        });
    }

    /**
     * 获取值
     * 
     * @param key 键
     * @return 值 Mono
     */
    public Mono<Object> getValue(String key) {
        return get(key).map(StoreItem::getValue);
    }

    /**
     * 获取值（带命名空间）
     * 
     * @param key 键
     * @param namespace 命名空间
     * @return 值 Mono
     */
    public Mono<Object> getValue(String key, String namespace) {
        return get(key, namespace).map(StoreItem::getValue);
    }

    /**
     * 删除数据
     * 
     * @param key 键
     * @return 是否成功 Mono
     */
    public Mono<Boolean> delete(String key) {
        return delete(key, DEFAULT_NAMESPACE);
    }

    /**
     * 删除数据（带命名空间）
     *
     * @param key 键
     * @param namespace 命名空间
     * @return 是否成功 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.STORE_DELETE,
            message = "删除数据: key=#key, namespace=#namespace",
            recordParameters = true,
            recordDuration = true,
            source = "store-manager"
    )
    public Mono<Boolean> delete(String key, String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            Map<String, StoreItem> namespaceStorage = storage.get(ns);
            
            if (namespaceStorage == null) {
                return false;
            }

            StoreItem removed = namespaceStorage.remove(key);
            if (removed != null) {
                logger.debug("删除存储项: {} (命名空间: {})", key, ns);
                return true;
            }
            return false;
        });
    }

    /**
     * 检查键是否存在
     * 
     * @param key 键
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String key) {
        return get(key).map(Objects::nonNull).defaultIfEmpty(false);
    }

    /**
     * 检查键是否存在（带命名空间）
     * 
     * @param key 键
     * @param namespace 命名空间
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String key, String namespace) {
        return get(key, namespace).map(Objects::nonNull).defaultIfEmpty(false);
    }

    /**
     * 获取命名空间中的所有键
     * 
     * @param namespace 命名空间
     * @return 键列表 Mono
     */
    public Mono<List<String>> keys(String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            Map<String, StoreItem> namespaceStorage = storage.get(ns);
            
            if (namespaceStorage == null) {
                return Collections.emptyList();
            }

            return new ArrayList<>(namespaceStorage.keySet());
        });
    }

    /**
     * 获取命名空间中的所有项
     * 
     * @param namespace 命名空间
     * @return 项列表 Flux
     */
    public Flux<StoreItem> getAll(String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            Map<String, StoreItem> namespaceStorage = storage.get(ns);
            
            if (namespaceStorage == null) {
                return Collections.<StoreItem>emptyList();
            }

            // 过滤过期项
            return namespaceStorage.values().stream()
                    .filter(item -> !item.isExpired())
                    .collect(Collectors.toList());
        }).flatMapMany(Flux::fromIterable);
    }

    /**
     * 按标签查询
     * 
     * @param tagKey 标签键
     * @param tagValue 标签值
     * @return 项列表 Flux
     */
    public Flux<StoreItem> findByTag(String tagKey, String tagValue) {
        return findByTag(tagKey, tagValue, DEFAULT_NAMESPACE);
    }

    /**
     * 按标签查询（带命名空间）
     * 
     * @param tagKey 标签键
     * @param tagValue 标签值
     * @param namespace 命名空间
     * @return 项列表 Flux
     */
    public Flux<StoreItem> findByTag(String tagKey, String tagValue, String namespace) {
        return getAll(namespace)
                .filter(item -> tagValue.equals(item.getTag(tagKey)));
    }

    /**
     * 清空命名空间
     * 
     * @param namespace 命名空间
     * @return 清理数量 Mono
     */
    public Mono<Long> clear(String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            Map<String, StoreItem> namespaceStorage = storage.get(ns);
            
            if (namespaceStorage == null) {
                return 0L;
            }

            long count = namespaceStorage.size();
            namespaceStorage.clear();
            logger.info("清空命名空间: {} ({} 项)", ns, count);
            return count;
        });
    }

    /**
     * 清理过期数据
     * 
     * @return 清理数量 Mono
     */
    public Mono<Long> cleanupExpired() {
        return Mono.fromCallable(() -> {
            long totalRemoved = 0;

            for (Map.Entry<String, Map<String, StoreItem>> nsEntry : storage.entrySet()) {
                Map<String, StoreItem> namespaceStorage = nsEntry.getValue();
                
                List<String> expiredKeys = namespaceStorage.entrySet().stream()
                        .filter(e -> e.getValue().isExpired())
                        .map(Map.Entry::getKey)
                        .collect(Collectors.toList());

                for (String key : expiredKeys) {
                    namespaceStorage.remove(key);
                    totalRemoved++;
                }
            }

            if (totalRemoved > 0) {
                logger.info("清理过期数据: {} 项", totalRemoved);
            }
            return totalRemoved;
        });
    }

    /**
     * 获取存储统计
     * 
     * @param namespace 命名空间
     * @return 统计信息 Mono
     */
    public Mono<StoreStats> getStats(String namespace) {
        return Mono.fromCallable(() -> {
            String ns = namespace != null ? namespace : DEFAULT_NAMESPACE;
            return namespaceStats.getOrDefault(ns, new StoreStats(ns));
        });
    }

    /**
     * 获取所有命名空间
     * 
     * @return 命名空间列表 Mono
     */
    public Mono<List<String>> getNamespaces() {
        return Mono.just(new ArrayList<>(storage.keySet()));
    }

    /**
     * 获取总项数
     * 
     * @return 总项数 Mono
     */
    public Mono<Long> getTotalCount() {
        return Mono.fromCallable(() -> 
                storage.values().stream()
                        .mapToLong(Map::size)
                        .sum()
        );
    }

    /**
     * 更新统计
     */
    private void updateStats(String namespace, boolean isNew) {
        namespaceStats.compute(namespace, (k, stats) -> {
            if (stats == null) {
                stats = new StoreStats(namespace);
            }
            if (isNew) {
                stats.incrementCount();
            }
            stats.updateTimestamp();
            return stats;
        });
    }

    /**
     * 存储统计类
     */
    public static class StoreStats {
        private final String namespace;
        private long itemCount;
        private Instant lastUpdated;

        public StoreStats(String namespace) {
            this.namespace = namespace;
            this.itemCount = 0;
            this.lastUpdated = Instant.now();
        }

        public void incrementCount() {
            itemCount++;
        }

        public void decrementCount() {
            itemCount--;
        }

        public void updateTimestamp() {
            lastUpdated = Instant.now();
        }

        public String getNamespace() { return namespace; }
        public long getItemCount() { return itemCount; }
        public Instant getLastUpdated() { return lastUpdated; }
    }
}
