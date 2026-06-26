package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 上下文继承器
 * 负责从父任务上下文继承到子任务上下文
 * 
 * 核心功能：
 * 1. 继承全局上下文
 * 2. 继承任务定义
 * 3. 过滤相关中间结果
 * 4. 继承共享数据
 */
@Component
public class ContextInheritor {

    private static final Logger log = LoggerFactory.getLogger(ContextInheritor.class);

    /**
     * 继承上下文
     * @param parentTaskContext 父任务上下文
     * @param subtaskContext 子任务上下文
     */
    public void inheritContext(TaskContext parentTaskContext, SubtaskContext subtaskContext) {
        log.info("继承上下文，父任务ID: {}, 子任务ID: {}", 
            parentTaskContext.getTaskId(), subtaskContext.getSubtaskId());
        
        InheritedContext inheritedContext = new InheritedContext();
        
        inheritGlobalContext(parentTaskContext, inheritedContext);
        inheritTaskDefinition(parentTaskContext, inheritedContext);
        filterRelevantResults(parentTaskContext, subtaskContext, inheritedContext);
        inheritSharedData(parentTaskContext, inheritedContext);
        
        subtaskContext.setInheritedContext(inheritedContext);
        subtaskContext.incrementVersion();
        
        log.debug("上下文继承完成");
    }

    /**
     * 继承全局上下文
     * @param parentTaskContext 父任务上下文
     * @param inheritedContext 继承的上下文
     */
    private void inheritGlobalContext(TaskContext parentTaskContext, InheritedContext inheritedContext) {
        log.debug("继承全局上下文");
        
        GlobalContext globalContext = new GlobalContext();
        
        if (parentTaskContext.getTaskDefinition() != null) {
            globalContext.setUserProfile(new UserProfile());
            globalContext.getUserProfile().setUserId(parentTaskContext.getTaskDefinition().getUserId());
        }
        
        inheritedContext.setGlobalContext(globalContext);
    }

    /**
     * 继承任务定义
     * @param parentTaskContext 父任务上下文
     * @param inheritedContext 继承的上下文
     */
    private void inheritTaskDefinition(TaskContext parentTaskContext, InheritedContext inheritedContext) {
        log.debug("继承任务定义");
        
        if (parentTaskContext.getTaskDefinition() != null) {
            TaskDefinition taskDefinition = parentTaskContext.getTaskDefinition();
            inheritedContext.setTaskDefinition(taskDefinition);
        }
    }

    /**
     * 过滤相关中间结果
     * @param parentTaskContext 父任务上下文
     * @param subtaskContext 子任务上下文
     * @param inheritedContext 继承的上下文
     */
    private void filterRelevantResults(TaskContext parentTaskContext, SubtaskContext subtaskContext, 
                                     InheritedContext inheritedContext) {
        log.debug("过滤相关中间结果");
        
        List<IntermediateResult> relevantResults = new ArrayList<>();
        
        if (parentTaskContext.getWorkingMemory() != null && 
            parentTaskContext.getWorkingMemory().getIntermediateResults() != null) {
            
            List<IntermediateResult> allResults = parentTaskContext.getWorkingMemory().getIntermediateResults();
            
            relevantResults = allResults.stream()
                .filter(result -> isRelevant(result, subtaskContext))
                .collect(Collectors.toList());
        }
        
        inheritedContext.setRelevantIntermediateResults(relevantResults);
    }

    /**
     * 继承共享数据
     * @param parentTaskContext 父任务上下文
     * @param inheritedContext 继承的上下文
     */
    private void inheritSharedData(TaskContext parentTaskContext, InheritedContext inheritedContext) {
        log.debug("继承共享数据");
        
        if (parentTaskContext.getWorkingMemory() != null && 
            parentTaskContext.getWorkingMemory().getTemporaryData() != null) {
            
            inheritedContext.setSharedData(parentTaskContext.getWorkingMemory().getTemporaryData());
        }
    }

    /**
     * 判断中间结果是否相关
     * @param result 中间结果
     * @param subtaskContext 子任务上下文
     * @return 是否相关
     */
    private boolean isRelevant(IntermediateResult result, SubtaskContext subtaskContext) {
        if (subtaskContext.getSubtaskDefinition() != null && 
            subtaskContext.getSubtaskDefinition().getRequirements() != null) {
            
            String content = result.getContent();
            
            for (String requirement : subtaskContext.getSubtaskDefinition().getRequirements()) {
                if (content.contains(requirement)) {
                    return true;
                }
            }
        }
        
        return false;
    }
}
