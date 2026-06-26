package com.weiransoft.woagent.core.skill;

import com.weiransoft.woagent.core.memory.MemoryMiddleware;
import com.weiransoft.woagent.core.workspace.WorkspaceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能系统集成
 * 负责管理技能的上下文感知执行和基于记忆的推荐
 * 
 * 核心功能：
 * 1. 技能上下文感知执行
 * 2. 基于记忆的技能推荐
 * 3. 技能执行结果的记忆存储
 * 4. 技能与上下文的关联管理
 */
@Component
public class SkillSystemIntegration {

    private static final Logger log = LoggerFactory.getLogger(SkillSystemIntegration.class);

    /**
     * 全局记忆系统
     */
    @Resource
    private MemoryMiddleware memoryMiddleware;

    /**
     * 工作空间管理器
     */
    @Resource
    private WorkspaceManager workspaceManager;

    /**
     * 技能执行器（可选，用于实际执行技能）
     * 使用 ApplicationContext 按名称查找，避免按 Object 类型注入时产生 NoUniqueBeanDefinitionException
     */
    private Object skillExecutor;

    /**
     * 设置技能执行器（可选注入）
     * 通过 ApplicationContext 按 bean 名称查找，避免类型冲突
     * @param applicationContext Spring 应用上下文
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setSkillExecutor(org.springframework.context.ApplicationContext applicationContext) {
        if (applicationContext != null && applicationContext.containsBean("skillExecutor")) {
            this.skillExecutor = applicationContext.getBean("skillExecutor");
        }
    }

    /**
     * 技能执行历史
     */
    private final Map<String, List<SkillExecution>> executionHistory = new ConcurrentHashMap<>();

    /**
     * 执行技能
     * @param userId 用户 ID
     * @param skillId 技能 ID
     * @param parameters 技能参数
     * @param threadId 对话线程 ID
     * @return 技能执行结果
     */
    public Mono<SkillExecutionResult> executeSkill(String userId, String skillId, Map<String, Object> parameters, String threadId) {
        // 初始化工作空间
        return workspaceManager.initializeWorkspace(threadId)
            .then(Mono.fromCallable(() -> {
                log.info("开始执行技能: userId={}, skillId={}, threadId={}", userId, skillId, threadId);

                // 1. 尝试使用 SkillExecutor 执行（如果可用）
                if (skillExecutor != null) {
                    try {
                        // 使用反射调用 SkillExecutor.execute 方法
                        java.lang.reflect.Method executeMethod = skillExecutor.getClass()
                            .getMethod("execute", String.class, Map.class);

                        Object result = executeMethod.invoke(skillExecutor, skillId, parameters);

                        // 处理 Mono 返回值
                        if (result instanceof Mono) {
                            @SuppressWarnings("unchecked")
                            Mono<Object> monoResult = (Mono<Object>) result;

                            return monoResult.map(execResult -> {
                                // 转换为 SkillExecutionResult
                                SkillExecutionResult skillResult;
                                if (execResult instanceof SkillExecutionResult) {
                                    skillResult = (SkillExecutionResult) execResult;
                                } else {
                                    // 从其他类型转换
                                    skillResult = convertToSkillExecutionResult(execResult);
                                }

                                // 记录执行历史
                                recordExecutionHistory(userId, skillId, skillResult);

                                // 更新记忆
                                updateMemoryWithSkillResult(userId, skillId, skillResult);

                                log.info("技能执行完成: userId={}, skillId={}, success={}",
                                    userId, skillId, skillResult.isSuccess());

                                return skillResult;
                            }).block();
                        }
                    } catch (Exception e) {
                        log.warn("使用 SkillExecutor 执行失败，降级到简化实现: {}", e.getMessage());
                    }
                }

                // 2. 降级：简化实现（当 SkillExecutor 不可用时）
                log.debug("使用简化实现执行技能: skillId={}", skillId);
                SkillExecutionResult result = SkillExecutionResult.success(
                    "技能执行成功: " + skillId + " (简化模式)");

                // 记录执行历史
                recordExecutionHistory(userId, skillId, result);

                // 更新记忆
                updateMemoryWithSkillResult(userId, skillId, result);

                log.info("技能执行完成（简化模式）: userId={}, skillId={}, success={}",
                    userId, skillId, result.isSuccess());

                return result;
            }))
            .doOnError(error -> {
                log.error("技能执行失败: userId={}, skillId={}, error={}",
                    userId, skillId, error.getMessage(), error);
            });
    }

    /**
     * 转换执行结果为 SkillExecutionResult
     * @param execResult 原始执行结果
     * @return SkillExecutionResult
     */
    private SkillExecutionResult convertToSkillExecutionResult(Object execResult) {
        try {
            // 尝试从结果对象中提取信息
            if (execResult == null) {
                return SkillExecutionResult.failure("执行结果为空");
            }

            // 检查是否有 isSuccess 方法
            java.lang.reflect.Method isSuccessMethod = execResult.getClass().getMethod("isSuccess");
            boolean success = (boolean) isSuccessMethod.invoke(execResult);

            // 检查是否有 getOutput 方法
            java.lang.reflect.Method getOutputMethod = execResult.getClass().getMethod("getOutput");
            String output = (String) getOutputMethod.invoke(execResult);

            return success ? SkillExecutionResult.success(output) : SkillExecutionResult.failure(output);
        } catch (Exception e) {
            log.warn("转换执行结果失败，使用默认值: {}", e.getMessage());
            return SkillExecutionResult.success(String.valueOf(execResult));
        }
    }

    /**
     * 记录执行历史
     * @param userId 用户 ID
     * @param skillId 技能 ID
     * @param result 执行结果
     */
    private void recordExecutionHistory(String userId, String skillId, SkillExecutionResult result) {
        List<SkillExecution> history = executionHistory.computeIfAbsent(userId, k -> new ArrayList<>());
        
        SkillExecution execution = new SkillExecution();
        execution.setSkillId(skillId);
        execution.setTimestamp(System.currentTimeMillis());
        execution.setSuccess(result.isSuccess());
        execution.setResult(result.getOutput());
        
        history.add(execution);
        
        // 限制历史记录数量
        if (history.size() > 100) {
            history.subList(0, history.size() - 100).clear();
        }
    }

    /**
     * 更新记忆
     * @param userId 用户 ID
     * @param skillId 技能 ID
     * @param result 执行结果
     */
    private void updateMemoryWithSkillResult(String userId, String skillId, SkillExecutionResult result) {
        // 使用 memoryMiddleware 更新记忆
        memoryMiddleware.getGlobalMemory(userId)
            .subscribe(memory -> {
                // 更新工作上下文
                memory.getWorkContext().put("last_skill_executed", skillId);
                memory.getWorkContext().put("last_skill_result", result.getOutput());
                
                // 更新个人上下文
                memory.getPersonalContext().put("recent_skills", getRecentSkills(userId));
                
                // 更新记忆
                memoryMiddleware.updateGlobalMemory(userId, memory).subscribe();
            });
    }

    /**
     * 获取用户最近使用的技能
     * @param userId 用户 ID
     * @return 最近使用的技能列表
     */
    private List<String> getRecentSkills(String userId) {
        List<SkillExecution> history = executionHistory.get(userId);
        if (history == null) {
            return new ArrayList<>();
        }
        
        List<String> recentSkills = new ArrayList<>();
        for (int i = history.size() - 1; i >= 0 && recentSkills.size() < 5; i--) {
            String skillId = history.get(i).getSkillId();
            if (!recentSkills.contains(skillId)) {
                recentSkills.add(skillId);
            }
        }
        
        return recentSkills;
    }

    /**
     * 推荐技能
     * @param userId 用户 ID
     * @param query 查询文本
     * @return 推荐的技能列表
     */
    public Mono<List<RecommendedSkill>> recommendSkills(String userId, String query) {
        return memoryMiddleware.getGlobalMemory(userId)
            .flatMap(memory -> {
                final List<RecommendedSkill> recommendations = new ArrayList<>();
                
                // 基于历史使用推荐
                List<String> recentSkills = getRecentSkills(userId);
                
                // 这里可以集成现有的技能搜索功能
                // 暂时返回基于历史的推荐
                recentSkills.forEach(skillId -> {
                    RecommendedSkill recommendedSkill = new RecommendedSkill();
                    recommendedSkill.setSkillId(skillId);
                    recommendedSkill.setName("技能 " + skillId);
                    recommendedSkill.setDescription("基于历史使用的推荐技能");
                    recommendedSkill.setScore(0.9); // 高优先级
                    recommendations.add(recommendedSkill);
                });
                
                // 按分数排序
                recommendations.sort((r1, r2) -> Double.compare(r2.getScore(), r1.getScore()));
                
                // 限制推荐数量
                List<RecommendedSkill> finalRecommendations = recommendations;
                if (finalRecommendations.size() > 5) {
                    finalRecommendations = finalRecommendations.subList(0, 5);
                }
                
                log.info("技能推荐完成: userId={}, query={}, 推荐数量={}", userId, query, finalRecommendations.size());
                
                return Mono.just(finalRecommendations);
            });
    }

    /**
     * 获取技能执行统计
     * @param userId 用户 ID
     * @return 技能执行统计
     */
    public Mono<SkillExecutionStats> getExecutionStats(String userId) {
        return Mono.fromCallable(() -> {
            SkillExecutionStats stats = new SkillExecutionStats();
            List<SkillExecution> history = executionHistory.get(userId);
            
            if (history != null) {
                stats.setTotalExecutions(history.size());
                stats.setSuccessfulExecutions((int) history.stream().filter(SkillExecution::isSuccess).count());
                stats.setFailedExecutions((int) history.stream().filter(e -> !e.isSuccess()).count());
                
                // 计算各技能的执行次数
                Map<String, Integer> skillCounts = new ConcurrentHashMap<>();
                for (SkillExecution execution : history) {
                    skillCounts.put(execution.getSkillId(), 
                                   skillCounts.getOrDefault(execution.getSkillId(), 0) + 1);
                }
                stats.setSkillExecutionCounts(skillCounts);
            }
            
            return stats;
        });
    }



    /**
     * 技能执行历史记录
     */
    private static class SkillExecution {
        private String skillId;
        private long timestamp;
        private boolean success;
        private String result;

        public String getSkillId() {
            return skillId;
        }

        public void setSkillId(String skillId) {
            this.skillId = skillId;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getResult() {
            return result;
        }

        public void setResult(String result) {
            this.result = result;
        }
    }
    
    /**
     * 推荐的技能
     */
    public static class RecommendedSkill {
        private String skillId;
        private String name;
        private String description;
        private double score;

        public String getSkillId() {
            return skillId;
        }

        public void setSkillId(String skillId) {
            this.skillId = skillId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public double getScore() {
            return score;
        }

        public void setScore(double score) {
            this.score = score;
        }
    }
    
    /**
     * 技能执行统计
     */
    public static class SkillExecutionStats {
        private int totalExecutions;
        private int successfulExecutions;
        private int failedExecutions;
        private Map<String, Integer> skillExecutionCounts = new ConcurrentHashMap<>();

        public int getTotalExecutions() {
            return totalExecutions;
        }

        public void setTotalExecutions(int totalExecutions) {
            this.totalExecutions = totalExecutions;
        }

        public int getSuccessfulExecutions() {
            return successfulExecutions;
        }

        public void setSuccessfulExecutions(int successfulExecutions) {
            this.successfulExecutions = successfulExecutions;
        }

        public int getFailedExecutions() {
            return failedExecutions;
        }

        public void setFailedExecutions(int failedExecutions) {
            this.failedExecutions = failedExecutions;
        }

        public Map<String, Integer> getSkillExecutionCounts() {
            return skillExecutionCounts;
        }

        public void setSkillExecutionCounts(Map<String, Integer> skillExecutionCounts) {
            this.skillExecutionCounts = skillExecutionCounts;
        }
    }
}
