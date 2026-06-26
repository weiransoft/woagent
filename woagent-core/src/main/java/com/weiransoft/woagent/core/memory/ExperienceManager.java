package com.weiransoft.woagent.core.memory;

import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.RerankerService;
import com.weiransoft.woagent.core.repository.ExperienceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 经验管理器
 * 管理智能体的经验存储、检索和学习
 */
@Component
public class ExperienceManager {

    private static final Logger log = LoggerFactory.getLogger(ExperienceManager.class);

    /**
     * 经验存储
     */
    private final ExperienceRepository experienceRepository;

    /**
     * 重排序服务管理器
     */
    private final RerankerManager rerankerManager;

    /**
     * 是否启用重排序
     */
    private boolean rerankingEnabled = true;

    /**
     * 重排序返回top结果数量
     */
    private int defaultTopN = 10;

    /**
     * 构造函数，通过构造器注入依赖
     * @param experienceRepository 经验仓储
     * @param rerankerManager 重排序服务管理器
     */
    public ExperienceManager(ExperienceRepository experienceRepository, RerankerManager rerankerManager) {
        this.experienceRepository = experienceRepository;
        this.rerankerManager = rerankerManager;
    }

    /**
     * 存储经验
     * @param experience 经验对象
     * @return 存储后的经验
     */
    public Mono<Experience> store(Experience experience) {
        return Mono.fromCallable(() -> {
            Experience saved = experienceRepository.save(experience);
            log.debug("存储经验: id={}, type={}, agentId={}", 
                    saved.getId(), saved.getExperienceType(), saved.getAgentId());
            return saved;
        });
    }

    /**
     * 检索经验
     * @param experienceId 经验ID
     * @return 经验对象
     */
    public Mono<Experience> retrieve(String experienceId) {
        return Mono.fromCallable(() -> {
            Optional<Experience> experience = experienceRepository.findById(experienceId);
            experience.ifPresent(exp -> {
                exp.incrementUsage();
                experienceRepository.save(exp);
            });
            return experience.orElse(null);
        });
    }

    /**
     * 按智能体检索经验
     * @param agentId 智能体ID
     * @return 经验列表
     */
    public Flux<Experience> retrieveByAgent(String agentId) {
        return Flux.fromIterable(experienceRepository.findByAgentId(agentId));
    }

    /**
     * 按类型检索经验
     * @param agentId 智能体ID
     * @param experienceType 经验类型
     * @return 经验列表
     */
    public Flux<Experience> retrieveByType(String agentId, String experienceType) {
        return Flux.fromIterable(experienceRepository.findByAgentIdAndExperienceType(agentId, experienceType));
    }

    /**
     * 按分类检索经验
     * @param agentId 智能体ID
     * @param category 分类
     * @return 经验列表
     */
    public Flux<Experience> retrieveByCategory(String agentId, String category) {
        return Flux.fromIterable(experienceRepository.findByAgentIdAndCategory(agentId, category));
    }

    /**
     * 搜索经验（支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param limit 返回数量限制
     * @return 相关经验列表
     */
    public Mono<List<Experience>> searchExperiences(String agentId, String query, int limit) {
        return Mono.fromCallable(() -> {
            // 获取智能体的所有经验
            List<Experience> experiences = experienceRepository.findByAgentId(agentId);
            
            // 初步筛选：基于标题和描述的关键词匹配
            List<Experience> initialResults = experiences.stream()
                    .filter(exp -> matchesQuery(exp, query))
                    .limit(limit * 3) // 多召回一些结果用于重排序
                    .collect(Collectors.toList());
            
            // 如果启用了重排序，对结果进行精排
            if (rerankingEnabled && rerankerManager != null && !initialResults.isEmpty()) {
                return rerankExperiences(query, initialResults, limit);
            }
            
            // 不启用重排序时，按重要性和使用次数排序
            return initialResults.stream()
                    .sorted((a, b) -> {
                        // 优先按重要性排序，然后按使用次数排序
                        int importanceCompare = Integer.compare(
                                b.getImportance() != null ? b.getImportance() : 0,
                                a.getImportance() != null ? a.getImportance() : 0
                        );
                        if (importanceCompare != 0) return importanceCompare;
                        
                        return Integer.compare(
                                b.getUsageCount() != null ? b.getUsageCount() : 0,
                                a.getUsageCount() != null ? a.getUsageCount() : 0
                        );
                    })
                    .limit(limit)
                    .collect(Collectors.toList());
        });
    }

    /**
     * 检查经验是否匹配查询
     * @param experience 经验
     * @param query 查询文本
     * @return 是否匹配
     */
    private boolean matchesQuery(Experience experience, String query) {
        if (query == null || query.isEmpty()) {
            return true;
        }
        
        String lowerQuery = query.toLowerCase();
        return (experience.getTitle() != null && experience.getTitle().toLowerCase().contains(lowerQuery)) ||
               (experience.getDescription() != null && experience.getDescription().toLowerCase().contains(lowerQuery)) ||
               (experience.getSolution() != null && experience.getSolution().toLowerCase().contains(lowerQuery)) ||
               (experience.getCategory() != null && experience.getCategory().toLowerCase().contains(lowerQuery));
    }

    /**
     * 对经验进行重排序
     * @param query 查询文本
     * @param experiences 待排序的经验列表
     * @param limit 返回数量限制
     * @return 重排序后的经验列表
     */
    private List<Experience> rerankExperiences(String query, List<Experience> experiences, int limit) {
        try {
            // 提取经验内容用于重排序
            List<String> documents = experiences.stream()
                    .map(exp -> {
                        // 组合标题、描述和解决方案作为排序依据
                        StringBuilder content = new StringBuilder();
                        if (exp.getTitle() != null) content.append(exp.getTitle()).append(" ");
                        if (exp.getDescription() != null) content.append(exp.getDescription()).append(" ");
                        if (exp.getSolution() != null) content.append(exp.getSolution());
                        return content.toString().trim();
                    })
                    .filter(content -> !content.isEmpty())
                    .collect(Collectors.toList());
            
            if (documents.isEmpty()) {
                log.warn("没有可用于重排序的经验内容");
                return experiences.stream().limit(limit).collect(Collectors.toList());
            }
            
            // 执行重排序
            List<RerankerService.RerankResult> rerankResults = rerankerManager.rerank(query, documents);
            
            // 构建重排序后的经验列表
            Map<String, Experience> experienceMap = new HashMap<>();
            for (Experience exp : experiences) {
                StringBuilder content = new StringBuilder();
                if (exp.getTitle() != null) content.append(exp.getTitle()).append(" ");
                if (exp.getDescription() != null) content.append(exp.getDescription()).append(" ");
                if (exp.getSolution() != null) content.append(exp.getSolution());
                String key = content.toString().trim();
                if (!key.isEmpty()) {
                    experienceMap.put(key, exp);
                }
            }
            
            List<Experience> rerankedExperiences = new ArrayList<>();
            for (RerankerService.RerankResult result : rerankResults) {
                Experience experience = experienceMap.get(result.getDocument());
                if (experience != null) {
                    rerankedExperiences.add(experience);
                    if (rerankedExperiences.size() >= limit) {
                        break;
                    }
                }
            }
            
            // 如果重排序结果不足，补充原始经验
            if (rerankedExperiences.size() < limit) {
                for (Experience experience : experiences) {
                    if (!rerankedExperiences.contains(experience)) {
                        rerankedExperiences.add(experience);
                        if (rerankedExperiences.size() >= limit) {
                            break;
                        }
                    }
                }
            }
            
            log.debug("经验重排序完成，原始结果数: {}, 重排序结果数: {}", 
                    experiences.size(), rerankedExperiences.size());
            return rerankedExperiences;
            
        } catch (Exception e) {
            log.error("经验重排序失败: {}", e.getMessage(), e);
            // 重排序失败时按重要性和使用次数排序
            return experiences.stream()
                    .sorted((a, b) -> {
                        int importanceCompare = Integer.compare(
                                b.getImportance() != null ? b.getImportance() : 0,
                                a.getImportance() != null ? a.getImportance() : 0
                        );
                        if (importanceCompare != 0) return importanceCompare;
                        
                        return Integer.compare(
                                b.getUsageCount() != null ? b.getUsageCount() : 0,
                                a.getUsageCount() != null ? a.getUsageCount() : 0
                        );
                    })
                    .limit(limit)
                    .collect(Collectors.toList());
        }
    }

    /**
     * 获取智能体的经验统计
     * @param agentId 智能体ID
     * @return 经验统计信息
     */
    public Mono<ExperienceStats> getExperienceStats(String agentId) {
        return Mono.fromCallable(() -> {
            List<Experience> experiences = experienceRepository.findByAgentId(agentId);
            
            long total = experiences.size();
            long successCount = experiences.stream()
                    .filter(exp -> "SUCCESS".equals(exp.getExperienceType()))
                    .count();
            long failureCount = experiences.stream()
                    .filter(exp -> "FAILURE".equals(exp.getExperienceType()))
                    .count();
            long lessonCount = experiences.stream()
                    .filter(exp -> "LESSON".equals(exp.getExperienceType()))
                    .count();
            
            // 计算平均重要性
            double avgImportance = experiences.stream()
                    .filter(exp -> exp.getImportance() != null)
                    .mapToInt(Experience::getImportance)
                    .average()
                    .orElse(0);
            
            // 计算总使用次数
            int totalUsage = experiences.stream()
                    .filter(exp -> exp.getUsageCount() != null)
                    .mapToInt(Experience::getUsageCount)
                    .sum();
            
            return new ExperienceStats(
                    agentId, total, successCount, failureCount, lessonCount,
                    avgImportance, totalUsage
            );
        });
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        this.rerankingEnabled = enabled;
        log.info("经验重排序功能: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        this.defaultTopN = Math.max(1, topN);
    }

    /**
     * 经验统计类
     */
    public static class ExperienceStats {
        private final String agentId;
        private final long totalExperiences;
        private final long successCount;
        private final long failureCount;
        private final long lessonCount;
        private final double avgImportance;
        private final int totalUsage;

        public ExperienceStats(String agentId, long totalExperiences, long successCount, 
                             long failureCount, long lessonCount, double avgImportance, 
                             int totalUsage) {
            this.agentId = agentId;
            this.totalExperiences = totalExperiences;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.lessonCount = lessonCount;
            this.avgImportance = avgImportance;
            this.totalUsage = totalUsage;
        }

        // Getters
        public String getAgentId() {
            return agentId;
        }

        public long getTotalExperiences() {
            return totalExperiences;
        }

        public long getSuccessCount() {
            return successCount;
        }

        public long getFailureCount() {
            return failureCount;
        }

        public long getLessonCount() {
            return lessonCount;
        }

        public double getAvgImportance() {
            return avgImportance;
        }

        public int getTotalUsage() {
            return totalUsage;
        }
    }
}