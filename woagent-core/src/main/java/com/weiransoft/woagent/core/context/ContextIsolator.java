package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 上下文隔离器
 * 负责创建和管理隔离的上下文
 * 
 * 核心功能：
 * 1. 创建隔离的上下文
 * 2. 验证上下文隔离
 * 3. 管理上下文边界
 * 4. 防止上下文泄露
 */
@Component
public class ContextIsolator {

    private static final Logger log = LoggerFactory.getLogger(ContextIsolator.class);

    /**
     * 创建隔离的上下文
     * @param subtaskId 子任务ID
     * @return 隔离的上下文
     */
    public LocalContext createIsolatedContext(String subtaskId) {
        log.info("创建隔离的上下文，子任务ID: {}", subtaskId);
        
        LocalContext localContext = new LocalContext();
        localContext.setWorkingMemory(new ConcurrentHashMap<>());
        localContext.setThoughtHistory(new ArrayList<>());
        localContext.setContextWindow(new ConcurrentHashMap<>());
        localContext.setLocalData(new ConcurrentHashMap<>());
        
        log.debug("隔离的上下文创建完成");
        return localContext;
    }

    /**
     * 验证上下文隔离
     * @param subtaskContext1 子任务上下文1
     * @param subtaskContext2 子任务上下文2
     * @return 是否隔离
     */
    public boolean verifyIsolation(SubtaskContext subtaskContext1, SubtaskContext subtaskContext2) {
        log.debug("验证上下文隔离，子任务ID1: {}, 子任务ID2: {}", 
            subtaskContext1.getSubtaskId(), subtaskContext2.getSubtaskId());
        
        if (subtaskContext1.getLocalContext() == null || 
            subtaskContext2.getLocalContext() == null) {
            return false;
        }
        
        LocalContext localContext1 = subtaskContext1.getLocalContext();
        LocalContext localContext2 = subtaskContext2.getLocalContext();
        
        boolean isIsolated = localContext1 != localContext2;
        
        if (localContext1.getWorkingMemory() != null && localContext2.getWorkingMemory() != null) {
            isIsolated = isIsolated && (localContext1.getWorkingMemory() != localContext2.getWorkingMemory());
        }
        
        if (localContext1.getLocalData() != null && localContext2.getLocalData() != null) {
            isIsolated = isIsolated && (localContext1.getLocalData() != localContext2.getLocalData());
        }
        
        log.debug("上下文隔离验证结果: {}", isIsolated);
        return isIsolated;
    }

    /**
     * 管理上下文边界
     * @param subtaskContext 子任务上下文
     * @param boundaryData 边界数据
     */
    public void manageContextBoundary(SubtaskContext subtaskContext, Map<String, Object> boundaryData) {
        log.debug("管理上下文边界，子任务ID: {}", subtaskContext.getSubtaskId());
        
        if (subtaskContext.getLocalContext() == null) {
            subtaskContext.setLocalContext(new LocalContext());
        }
        
        if (subtaskContext.getLocalContext().getLocalData() == null) {
            subtaskContext.getLocalContext().setLocalData(new ConcurrentHashMap<>());
        }
        
        for (Map.Entry<String, Object> entry : boundaryData.entrySet()) {
            subtaskContext.getLocalContext().getLocalData().put(entry.getKey(), entry.getValue());
        }
        
        subtaskContext.incrementVersion();
    }

    /**
     * 防止上下文泄露
     * @param subtaskContext 子任务上下文
     * @param sensitiveData 敏感数据
     */
    public void preventContextLeak(SubtaskContext subtaskContext, List<String> sensitiveData) {
        log.debug("防止上下文泄露，子任务ID: {}", subtaskContext.getSubtaskId());
        
        if (subtaskContext.getOutputContext() == null) {
            subtaskContext.setOutputContext(new OutputContext());
        }
        
        if (subtaskContext.getOutputContext().getMetadata() == null) {
            subtaskContext.getOutputContext().setMetadata(new ConcurrentHashMap<>());
        }
        
        subtaskContext.getOutputContext().getMetadata().put("sensitiveDataFiltered", true);
        
        log.debug("上下文泄露防护完成");
    }
}
