package com.weiransoft.woagent.core.concurrency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 并发控制管理器
 * 提供基于资源的并发修改控制，避免并发冲突
 */
@Component
public class ConcurrencyControlManager {

    private static final Logger log = LoggerFactory.getLogger(ConcurrencyControlManager.class);

    /**
     * 资源锁映射
     */
    private final Map<String, Lock> resourceLocks = new ConcurrentHashMap<>();

    /**
     * 锁等待超时时间（毫秒）
     */
    private long lockTimeout = 30000;

    /**
     * 设置锁等待超时时间
     * 
     * @param timeout 超时时间（毫秒）
     */
    public void setLockTimeout(long timeout) {
        this.lockTimeout = Math.max(1000, timeout);
        log.info("设置锁等待超时时间: {}ms", timeout);
    }

    /**
     * 获取资源锁
     * 
     * @param resourceId 资源ID
     * @return 锁对象
     */
    private Lock getLock(String resourceId) {
        return resourceLocks.computeIfAbsent(resourceId, id -> new ReentrantLock(true));
    }

    /**
     * 尝试获取资源锁
     * 
     * @param resourceId 资源ID
     * @return 是否成功获取锁
     */
    public boolean tryLock(String resourceId) {
        Lock lock = getLock(resourceId);
        try {
            return lock.tryLock(lockTimeout, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            log.error("获取锁被中断: resourceId={}", resourceId, e);
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * 获取资源锁（阻塞）
     * 
     * @param resourceId 资源ID
     */
    public void lock(String resourceId) {
        Lock lock = getLock(resourceId);
        try {
            lock.lock();
            log.debug("获取锁成功: resourceId={}", resourceId);
        } catch (Exception e) {
            log.error("获取锁失败: resourceId={}", resourceId, e);
            throw new RuntimeException("获取锁失败: " + resourceId, e);
        }
    }

    /**
     * 释放资源锁
     * 
     * @param resourceId 资源ID
     */
    public void unlock(String resourceId) {
        Lock lock = resourceLocks.get(resourceId);
        if (lock != null) {
            try {
                lock.unlock();
                log.debug("释放锁成功: resourceId={}", resourceId);
            } catch (IllegalMonitorStateException e) {
                log.warn("释放锁失败，锁未持有: resourceId={}", resourceId);
            }
        }
    }

    /**
     * 执行带锁的操作
     * 
     * @param resourceId 资源ID
     * @param operation 操作
     * @return 操作结果
     */
    public <T> T executeWithLock(String resourceId, LockOperation<T> operation) {
        lock(resourceId);
        try {
            return operation.execute();
        } finally {
            unlock(resourceId);
        }
    }

    /**
     * 尝试执行带锁的操作
     * 
     * @param resourceId 资源ID
     * @param operation 操作
     * @return 操作结果
     */
    public <T> T tryExecuteWithLock(String resourceId, LockOperation<T> operation) {
        if (tryLock(resourceId)) {
            try {
                return operation.execute();
            } finally {
                unlock(resourceId);
            }
        } else {
            throw new RuntimeException("获取锁超时: " + resourceId);
        }
    }

    /**
     * 清理未使用的锁
     * 
     * @param resourceId 资源ID
     */
    public void cleanupLock(String resourceId) {
        Lock lock = resourceLocks.get(resourceId);
        if (lock instanceof ReentrantLock) {
            ReentrantLock reentrantLock = (ReentrantLock) lock;
            if (!reentrantLock.isLocked()) {
                resourceLocks.remove(resourceId);
                log.debug("清理未使用的锁: resourceId={}", resourceId);
            }
        }
    }

    /**
     * 清理所有未使用的锁
     */
    public void cleanupAllLocks() {
        resourceLocks.entrySet().removeIf(entry -> {
            Lock lock = entry.getValue();
            if (lock instanceof ReentrantLock) {
                ReentrantLock reentrantLock = (ReentrantLock) lock;
                return !reentrantLock.isLocked();
            }
            return false;
        });
        log.info("清理所有未使用的锁完成");
    }

    /**
     * 获取锁状态
     * 
     * @param resourceId 资源ID
     * @return 是否锁定
     */
    public boolean isLocked(String resourceId) {
        Lock lock = resourceLocks.get(resourceId);
        if (lock instanceof ReentrantLock) {
            return ((ReentrantLock) lock).isLocked();
        }
        return false;
    }

    /**
     * 获取锁持有者数量
     * 
     * @param resourceId 资源ID
     * @return 持有者数量
     */
    public int getLockHoldCount(String resourceId) {
        Lock lock = resourceLocks.get(resourceId);
        if (lock instanceof ReentrantLock) {
            return ((ReentrantLock) lock).getHoldCount();
        }
        return 0;
    }

    /**
     * 锁操作接口
     */
    @FunctionalInterface
    public interface LockOperation<T> {
        T execute();
    }
}
