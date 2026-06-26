package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 上下文共享管理器
 * 负责管理子任务之间的上下文共享
 * 
 * 核心功能：
 * 1. 共享上下文
 * 2. 订阅上下文变更
 * 3. 获取共享上下文
 * 4. 管理共享数据
 */
@Component
public class ContextSharingManager {

    private static final Logger log = LoggerFactory.getLogger(ContextSharingManager.class);

    /**
     * 共享上下文存储
     */
    private final Map<String, SharedContext> sharedContexts = new ConcurrentHashMap<>();

    /**
     * 上下文变更订阅者
     */
    private final Map<String, List<Consumer<SharedContext>>> subscribers = new ConcurrentHashMap<>();

    /**
     * 共享上下文
     * @param sourceContext 源上下文
     * @param targetContext 目标上下文
     * @param data 共享数据
     */
    public void shareContext(SubtaskContext sourceContext, SubtaskContext targetContext, Map<String, Object> data) {
        log.info("共享上下文，源子任务ID: {}, 目标子任务ID: {}", 
            sourceContext.getSubtaskId(), targetContext.getSubtaskId());
        
        String sharedContextId = generateSharedContextId(sourceContext, targetContext);
        
        SharedContext sharedContext = sharedContexts.computeIfAbsent(sharedContextId, k -> {
            SharedContext context = new SharedContext();
            context.setSharedContextId(sharedContextId);
            context.setSharedData(new ConcurrentHashMap<>());
            context.setParticipants(new ArrayList<>());
            context.setLastAccessTimes(new ConcurrentHashMap<>());
            return context;
        });
        
        if (sharedContext.getParticipants() == null) {
            sharedContext.setParticipants(new ArrayList<>());
        }
        
        if (!sharedContext.getParticipants().contains(sourceContext.getSubtaskId())) {
            sharedContext.getParticipants().add(sourceContext.getSubtaskId());
        }
        
        if (!sharedContext.getParticipants().contains(targetContext.getSubtaskId())) {
            sharedContext.getParticipants().add(targetContext.getSubtaskId());
        }
        
        if (sharedContext.getSharedData() == null) {
            sharedContext.setSharedData(new ConcurrentHashMap<>());
        }
        
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            sharedContext.getSharedData().put(entry.getKey(), entry.getValue());
        }
        
        if (sharedContext.getLastAccessTimes() == null) {
            sharedContext.setLastAccessTimes(new ConcurrentHashMap<>());
        }
        
        sharedContext.getLastAccessTimes().put(sourceContext.getSubtaskId(), Instant.now());
        sharedContext.getLastAccessTimes().put(targetContext.getSubtaskId(), Instant.now());
        
        targetContext.setSharedContext(sharedContext);
        targetContext.incrementVersion();
        
        notifySubscribers(sharedContextId, sharedContext);
        
        log.debug("上下文共享完成");
    }

    /**
     * 订阅上下文变更
     * @param sharedContextId 共享上下文ID
     * @param subscriber 订阅者
     */
    public void subscribeToContextChanges(String sharedContextId, Consumer<SharedContext> subscriber) {
        log.debug("订阅上下文变更，共享上下文ID: {}", sharedContextId);
        
        subscribers.computeIfAbsent(sharedContextId, k -> new ArrayList<>()).add(subscriber);
    }

    /**
     * 获取共享上下文
     * @param sharedContextId 共享上下文ID
     * @return 共享上下文
     */
    public SharedContext getSharedContext(String sharedContextId) {
        log.debug("获取共享上下文，共享上下文ID: {}", sharedContextId);
        
        SharedContext sharedContext = sharedContexts.get(sharedContextId);
        
        if (sharedContext != null) {
            if (sharedContext.getLastAccessTimes() == null) {
                sharedContext.setLastAccessTimes(new ConcurrentHashMap<>());
            }
            sharedContext.getLastAccessTimes().put("system", Instant.now());
        }
        
        return sharedContext;
    }

    /**
     * 管理共享数据
     * @param sharedContextId 共享上下文ID
     * @param data 数据
     */
    public void manageSharedData(String sharedContextId, Map<String, Object> data) {
        log.debug("管理共享数据，共享上下文ID: {}", sharedContextId);
        
        SharedContext sharedContext = sharedContexts.get(sharedContextId);
        
        if (sharedContext != null) {
            if (sharedContext.getSharedData() == null) {
                sharedContext.setSharedData(new ConcurrentHashMap<>());
            }
            
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                sharedContext.getSharedData().put(entry.getKey(), entry.getValue());
            }
            
            notifySubscribers(sharedContextId, sharedContext);
        }
    }

    /**
     * 生成共享上下文ID
     * @param context1 上下文1
     * @param context2 上下文2
     * @return 共享上下文ID
     */
    private String generateSharedContextId(SubtaskContext context1, SubtaskContext context2) {
        String id1 = context1.getSubtaskId();
        String id2 = context2.getSubtaskId();
        
        if (id1.compareTo(id2) < 0) {
            return id1 + "-" + id2;
        } else {
            return id2 + "-" + id1;
        }
    }

    /**
     * 通知订阅者
     * @param sharedContextId 共享上下文ID
     * @param sharedContext 共享上下文
     */
    private void notifySubscribers(String sharedContextId, SharedContext sharedContext) {
        List<Consumer<SharedContext>> contextSubscribers = subscribers.get(sharedContextId);
        
        if (contextSubscribers != null) {
            for (Consumer<SharedContext> subscriber : contextSubscribers) {
                try {
                    subscriber.accept(sharedContext);
                } catch (Exception e) {
                    log.error("通知订阅者失败", e);
                }
            }
        }
    }
}
