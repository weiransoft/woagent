package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.memory.ExperienceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 经验推荐器
 * 负责根据任务特征推荐相关经验
 * 
 * 核心功能：
 * 1. 推荐经验
 * 2. 提取任务特征
 * 3. 排序经验
 * 4. 评估经验相关性
 */
@Component
public class ExperienceRecommender {

    private static final Logger log = LoggerFactory.getLogger(ExperienceRecommender.class);

    /**
     * 经验管理器
     * 用于检索智能体的经验数据
     */
    private final ExperienceManager experienceManager;

    /**
     * 构造函数，注入经验管理器
     * @param experienceManager 经验管理器
     */
    @Autowired
    public ExperienceRecommender(ExperienceManager experienceManager) {
        this.experienceManager = experienceManager;
    }

    /**
     * 推荐经验
     * @param taskContext 任务上下文
     * @param limit 返回数量限制
     * @return 推荐的经验列表
     */
    public List<ExperienceRecommendation> recommendExperiences(TaskContext taskContext, int limit) {
        log.info("推荐经验，任务ID: {}, 限制数量: {}", taskContext.getTaskId(), limit);
        
        TaskFeatures features = extractTaskFeatures(taskContext);
        
        List<ExperienceRecommendation> recommendations = new ArrayList<>();
        
        if (taskContext.getTaskDefinition() != null) {
            List<SuccessExperience> successExperiences = getSuccessExperiences(taskContext);
            List<FailureExperience> failureExperiences = getFailureExperiences(taskContext);
            
            for (SuccessExperience experience : successExperiences) {
                double relevance = calculateRelevance(experience, features);
                if (relevance > 0.5) {
                    ExperienceRecommendation recommendation = new ExperienceRecommendation();
                    recommendation.setExperienceId(experience.getId());
                    recommendation.setExperienceType("SUCCESS");
                    recommendation.setDescription(experience.getDescription());
                    recommendation.setSolution(experience.getSolution());
                    recommendation.setRelevance(relevance);
                    recommendation.setImportance(0.8);
                    recommendations.add(recommendation);
                }
            }
            
            for (FailureExperience failureExperience : failureExperiences) {
                double relevance = calculateRelevance(failureExperience, features);
                if (relevance > 0.5) {
                    ExperienceRecommendation recommendation = new ExperienceRecommendation();
                    recommendation.setExperienceId(failureExperience.getId());
                    recommendation.setExperienceType("FAILURE");
                    recommendation.setDescription(failureExperience.getDescription());
                    recommendation.setLessonsLearned(failureExperience.getLessonsLearned());
                    recommendation.setRelevance(relevance);
                    recommendation.setImportance(0.9);
                    recommendations.add(recommendation);
                }
            }
        }
        
        List<ExperienceRecommendation> result = rankExperiences(recommendations, features)
            .stream()
            .limit(limit)
            .collect(Collectors.toList());
        
        log.debug("经验推荐完成，推荐数量: {}", result.size());
        return result;
    }

    /**
     * 提取任务特征
     * @param taskContext 任务上下文
     * @return 任务特征
     */
    public TaskFeatures extractTaskFeatures(TaskContext taskContext) {
        log.debug("提取任务特征，任务ID: {}", taskContext.getTaskId());
        
        TaskFeatures features = new TaskFeatures();
        
        if (taskContext.getTaskDefinition() != null) {
            TaskDefinition taskDefinition = taskContext.getTaskDefinition();
            features.setTaskType(taskDefinition.getTaskType() != null ? taskDefinition.getTaskType().name() : null);
            features.setTaskGoal(taskDefinition.getGoal());
            features.setRequirements(taskDefinition.getRequirements() != null ? 
                java.util.Arrays.asList(taskDefinition.getRequirements().split(",")) : null);
            features.setConstraints(taskDefinition.getConstraints());
        }
        
        if (taskContext.getTaskState() != null) {
            features.setCurrentPhase(taskContext.getTaskState().getCurrentPhase());
        }
        
        return features;
    }

    /**
     * 排序经验
     * @param experiences 经验列表
     * @param features 任务特征
     * @return 排序后的经验列表
     */
    public List<ExperienceRecommendation> rankExperiences(List<ExperienceRecommendation> experiences, 
                                                        TaskFeatures features) {
        log.debug("排序经验，经验数量: {}", experiences.size());
        
        for (ExperienceRecommendation recommendation : experiences) {
            double score = recommendation.getRelevance() * 0.6 + 
                          recommendation.getImportance() * 0.4;
            recommendation.setScore(score);
        }
        
        experiences.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
        
        log.debug("经验排序完成");
        return experiences;
    }

    /**
     * 计算相关性
     * @param experience 经验
     * @param features 任务特征
     * @return 相关性分数
     */
    private double calculateRelevance(Object experience, TaskFeatures features) {
        double relevance = 0.0;
        
        if (experience instanceof SuccessExperience) {
            SuccessExperience successExperience = (SuccessExperience) experience;
            
            if (successExperience.getTags() != null && features.getRequirements() != null) {
                for (String tag : successExperience.getTags()) {
                    for (String requirement : features.getRequirements()) {
                        if (tag.contains(requirement) || requirement.contains(tag)) {
                            relevance += 0.2;
                        }
                    }
                }
            }
            
            if (successExperience.getSolution() != null && features.getTaskGoal() != null) {
                if (successExperience.getSolution().contains(features.getTaskGoal()) || 
                    features.getTaskGoal().contains(successExperience.getSolution())) {
                    relevance += 0.3;
                }
            }
        } else if (experience instanceof FailureExperience) {
            FailureExperience failureExperience = (FailureExperience) experience;
            
            if (failureExperience.getTags() != null && features.getRequirements() != null) {
                for (String tag : failureExperience.getTags()) {
                    for (String requirement : features.getRequirements()) {
                        if (tag.contains(requirement) || requirement.contains(tag)) {
                            relevance += 0.2;
                        }
                    }
                }
            }
        }
        
        return Math.min(1.0, relevance);
    }

    /**
     * 获取成功经验
     * 从经验管理器中检索成功经验
     * @param taskContext 任务上下文
     * @return 成功经验列表
     */
    private List<SuccessExperience> getSuccessExperiences(TaskContext taskContext) {
        // 获取任务ID
        String taskId = taskContext.getTaskId();
        if (taskId == null || taskId.isEmpty()) {
            log.warn("任务ID为空，无法获取成功经验");
            return new ArrayList<>();
        }
        
        // 从工作记忆中获取成功经验
        if (taskContext.getWorkingMemory() != null && 
            taskContext.getWorkingMemory().getTemporaryData() != null) {
            Object successExperiencesObj = taskContext.getWorkingMemory().getTemporaryData().get("successExperiences");
            if (successExperiencesObj instanceof List) {
                List<?> experiences = (List<?>) successExperiencesObj;
                List<SuccessExperience> successExperiences = new ArrayList<>();
                for (Object obj : experiences) {
                    if (obj instanceof SuccessExperience) {
                        successExperiences.add((SuccessExperience) obj);
                    }
                }
                return successExperiences;
            }
        }
        
        // 如果工作记忆中没有，则从经验管理器中检索
        // 获取智能体ID
        String agentId = taskContext.getTaskDefinition() != null ? 
            taskContext.getTaskDefinition().getUserId() : null;
        
        if (agentId == null) {
            agentId = "default";
        }
        
        // 从经验管理器中检索成功经验
        List<Experience> experiences = experienceManager.retrieveByAgent(agentId)
            .collectList()
            .block()
            .stream()
            .filter(exp -> "SUCCESS".equals(exp.getExperienceType()))
            .collect(Collectors.toList());
        
        // 转换为 SuccessExperience 列表
        List<SuccessExperience> successExperiences = new ArrayList<>();
        for (Experience exp : experiences) {
            SuccessExperience successExp = new SuccessExperience();
            successExp.setId(exp.getId());
            successExp.setTaskId(exp.getSourceId());
            successExp.setDescription(exp.getDescription());
            successExp.setSolution(exp.getSolution());
            
            // 解析标签
            if (exp.getTags() != null) {
                try {
                    List<String> tags = Arrays.asList(exp.getTags().split(","));
                    successExp.setTags(tags);
                } catch (Exception e) {
                    log.warn("解析经验标签失败: {}", exp.getTags());
                }
            }
            
            successExp.setImportance(exp.getImportance());
            successExp.setCreatedAt(exp.getCreatedAt());
            successExperiences.add(successExp);
        }
        
        log.debug("获取成功经验，任务ID: {}, 数量: {}", taskId, successExperiences.size());
        return successExperiences;
    }

    /**
     * 获取失败经验
     * 从经验管理器中检索失败经验
     * @param taskContext 任务上下文
     * @return 失败经验列表
     */
    private List<FailureExperience> getFailureExperiences(TaskContext taskContext) {
        // 获取任务ID
        String taskId = taskContext.getTaskId();
        if (taskId == null || taskId.isEmpty()) {
            log.warn("任务ID为空，无法获取失败经验");
            return new ArrayList<>();
        }
        
        // 从工作记忆中获取失败经验
        if (taskContext.getWorkingMemory() != null && 
            taskContext.getWorkingMemory().getTemporaryData() != null) {
            Object failureExperiencesObj = taskContext.getWorkingMemory().getTemporaryData().get("failureExperiences");
            if (failureExperiencesObj instanceof List) {
                List<?> experiences = (List<?>) failureExperiencesObj;
                List<FailureExperience> failureExperiences = new ArrayList<>();
                for (Object obj : experiences) {
                    if (obj instanceof FailureExperience) {
                        failureExperiences.add((FailureExperience) obj);
                    }
                }
                return failureExperiences;
            }
        }
        
        // 如果工作记忆中没有，则从经验管理器中检索
        // 获取智能体ID
        String agentId = taskContext.getTaskDefinition() != null ? 
            taskContext.getTaskDefinition().getUserId() : null;
        
        if (agentId == null) {
            agentId = "default";
        }
        
        // 从经验管理器中检索失败经验
        List<Experience> experiences = experienceManager.retrieveByAgent(agentId)
            .collectList()
            .block()
            .stream()
            .filter(exp -> "FAILURE".equals(exp.getExperienceType()))
            .collect(Collectors.toList());
        
        // 转换为 FailureExperience 列表
        List<FailureExperience> failureExperiences = new ArrayList<>();
        for (Experience exp : experiences) {
            FailureExperience failureExp = new FailureExperience();
            failureExp.setId(exp.getId());
            failureExp.setTaskId(exp.getSourceId());
            failureExp.setDescription(exp.getDescription());
            failureExp.setLessonsLearned(exp.getContext());
            
            // 解析标签
            if (exp.getTags() != null) {
                try {
                    List<String> tags = Arrays.asList(exp.getTags().split(","));
                    failureExp.setTags(tags);
                } catch (Exception e) {
                    log.warn("解析经验标签失败: {}", exp.getTags());
                }
            }
            
            failureExp.setImportance(exp.getImportance());
            failureExp.setCreatedAt(exp.getCreatedAt());
            failureExperiences.add(failureExp);
        }
        
        log.debug("获取失败经验，任务ID: {}, 数量: {}", taskId, failureExperiences.size());
        return failureExperiences;
    }
}
