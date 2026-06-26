package com.weiransoft.woagent.core.memory;

import com.weiransoft.woagent.core.entity.Memory;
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
 * 全局记忆系统
 * 负责管理跨对话的长期记忆
 */
@Component
public class MemoryMiddleware {

    private static final Logger log = LoggerFactory.getLogger(MemoryMiddleware.class);

    /**
     * 最大事实数
     */
    private static final int MAX_FACTS = 100;

    /**
     * 记忆管理器
     */
    @Resource
    private MemoryManager memoryManager;

    /**
         * 记忆结构
         */
        public static class GlobalMemory {
            /**
             * 工作上下文：当前任务的相关信息
             */
            private Map<String, Object> workContext = new ConcurrentHashMap<>();
            
            /**
             * 个人上下文：用户偏好和历史交互模式
             */
            private Map<String, Object> personalContext = new ConcurrentHashMap<>();
            
            /**
             * 当前关注点：最近的对话主题
             */
            private Map<String, Object> topOfMind = new ConcurrentHashMap<>();
            
            /**
             * 近几个月的历史
             */
            private Map<String, Object> recentMonths = new ConcurrentHashMap<>();
            
            /**
             * 早期上下文
             */
            private Map<String, Object> earlierContext = new ConcurrentHashMap<>();
            
            /**
             * 长期背景
             */
            private Map<String, Object> longTermBackground = new ConcurrentHashMap<>();
            
            /**
             * 事实库：高置信度事实
             */
            private List<Fact> facts = new ArrayList<>();

            public Map<String, Object> getWorkContext() {
                return workContext;
            }

            public void setWorkContext(Map<String, Object> workContext) {
                this.workContext = workContext;
            }

            public Map<String, Object> getPersonalContext() {
                return personalContext;
            }

            public void setPersonalContext(Map<String, Object> personalContext) {
                this.personalContext = personalContext;
            }

            public Map<String, Object> getTopOfMind() {
                return topOfMind;
            }

            public void setTopOfMind(Map<String, Object> topOfMind) {
                this.topOfMind = topOfMind;
            }

            public Map<String, Object> getRecentMonths() {
                return recentMonths;
            }

            public void setRecentMonths(Map<String, Object> recentMonths) {
                this.recentMonths = recentMonths;
            }

            public Map<String, Object> getEarlierContext() {
                return earlierContext;
            }

            public void setEarlierContext(Map<String, Object> earlierContext) {
                this.earlierContext = earlierContext;
            }

            public Map<String, Object> getLongTermBackground() {
                return longTermBackground;
            }

            public void setLongTermBackground(Map<String, Object> longTermBackground) {
                this.longTermBackground = longTermBackground;
            }

            public List<Fact> getFacts() {
                return facts;
            }

            public void setFacts(List<Fact> facts) {
                this.facts = facts;
            }
        }

    /**
     * 事实类
     */
    public static class Fact {
        /**
         * 事实 ID
         */
        private String id;
        
        /**
         * 事实内容
         */
        private String content;
        
        /**
         * 置信度
         */
        private double confidence;
        
        /**
         * 时间戳
         */
        private long timestamp;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }
        
        /**
         * 获取文本内容
         * @return 文本内容
         */
        public String getText() {
            return content;
        }
    }

    /**
     * 获取全局记忆
     * @param userId 用户 ID
     * @return 全局记忆对象
     */
    public Mono<GlobalMemory> getGlobalMemory(String userId) {
        return Mono.fromCallable(() -> {
            GlobalMemory memory = new GlobalMemory();
            
            // 从记忆系统加载各种记忆
            loadWorkContext(memory, userId);
            loadPersonalContext(memory, userId);
            loadTopOfMind(memory, userId);
            loadRecentMonths(memory, userId);
            loadEarlierContext(memory, userId);
            loadLongTermBackground(memory, userId);
            loadFacts(memory, userId);
            
            return memory;
        });
    }

    /**
     * 更新全局记忆
     * @param userId 用户 ID
     * @param memory 全局记忆对象
     * @return 完成信号
     */
    public Mono<Void> updateGlobalMemory(String userId, GlobalMemory memory) {
        return Mono.fromRunnable(() -> {
            // 更新各种记忆到记忆系统
            saveWorkContext(memory.getWorkContext(), userId);
            savePersonalContext(memory.getPersonalContext(), userId);
            saveTopOfMind(memory.getTopOfMind(), userId);
            saveRecentMonths(memory.getRecentMonths(), userId);
            saveEarlierContext(memory.getEarlierContext(), userId);
            saveLongTermBackground(memory.getLongTermBackground(), userId);
            saveFacts(memory.getFacts(), userId);
        });
    }

    /**
     * 从记忆系统加载工作上下文
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadWorkContext(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取工作相关记忆
            memoryManager.semanticSearch(userId, "工作任务", 10)
                .block()
                .forEach(mem -> {
                    memory.getWorkContext().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载工作上下文失败: {}", e.getMessage());
        }
    }

    /**
     * 保存工作上下文到记忆系统
     * @param workContext 工作上下文
     * @param userId 用户 ID
     */
    private void saveWorkContext(Map<String, Object> workContext, String userId) {
        workContext.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("EPISODIC");
            memory.setContent(value.toString());
            memory.setContext("工作上下文");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载个人上下文
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadPersonalContext(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取个人相关记忆
            memoryManager.semanticSearch(userId, "个人偏好", 10)
                .block()
                .forEach(mem -> {
                    memory.getPersonalContext().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载个人上下文失败: {}", e.getMessage());
        }
    }

    /**
     * 保存个人上下文到记忆系统
     * @param personalContext 个人上下文
     * @param userId 用户 ID
     */
    private void savePersonalContext(Map<String, Object> personalContext, String userId) {
        personalContext.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("SEMANTIC");
            memory.setContent(value.toString());
            memory.setContext("个人上下文");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载当前关注点
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadTopOfMind(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取最近的记忆
            memoryManager.semanticSearch(userId, "最近对话", 5)
                .block()
                .forEach(mem -> {
                    memory.getTopOfMind().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载当前关注点失败: {}", e.getMessage());
        }
    }

    /**
     * 保存当前关注点到记忆系统
     * @param topOfMind 当前关注点
     * @param userId 用户 ID
     */
    private void saveTopOfMind(Map<String, Object> topOfMind, String userId) {
        topOfMind.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("EPISODIC");
            memory.setContent(value.toString());
            memory.setContext("当前关注点");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载近几个月的历史
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadRecentMonths(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取近几个月的记忆
            memoryManager.semanticSearch(userId, "近几个月", 15)
                .block()
                .forEach(mem -> {
                    memory.getRecentMonths().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载近几个月历史失败: {}", e.getMessage());
        }
    }

    /**
     * 保存近几个月的历史到记忆系统
     * @param recentMonths 近几个月的历史
     * @param userId 用户 ID
     */
    private void saveRecentMonths(Map<String, Object> recentMonths, String userId) {
        recentMonths.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("EPISODIC");
            memory.setContent(value.toString());
            memory.setContext("近几个月历史");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载早期上下文
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadEarlierContext(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取早期记忆
            memoryManager.semanticSearch(userId, "早期历史", 10)
                .block()
                .forEach(mem -> {
                    memory.getEarlierContext().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载早期上下文失败: {}", e.getMessage());
        }
    }

    /**
     * 保存早期上下文到记忆系统
     * @param earlierContext 早期上下文
     * @param userId 用户 ID
     */
    private void saveEarlierContext(Map<String, Object> earlierContext, String userId) {
        earlierContext.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("EPISODIC");
            memory.setContent(value.toString());
            memory.setContext("早期上下文");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载长期背景
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadLongTermBackground(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取长期背景记忆
            memoryManager.semanticSearch(userId, "长期背景", 10)
                .block()
                .forEach(mem -> {
                    memory.getLongTermBackground().put(mem.getId(), mem.getContent());
                });
        } catch (Exception e) {
            log.error("加载长期背景失败: {}", e.getMessage());
        }
    }

    /**
     * 保存长期背景到记忆系统
     * @param longTermBackground 长期背景
     * @param userId 用户 ID
     */
    private void saveLongTermBackground(Map<String, Object> longTermBackground, String userId) {
        longTermBackground.forEach((key, value) -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("SEMANTIC");
            memory.setContent(value.toString());
            memory.setContext("长期背景");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 从记忆系统加载事实库
     * @param memory 全局记忆对象
     * @param userId 用户 ID
     */
    private void loadFacts(GlobalMemory memory, String userId) {
        try {
            // 使用 memoryManager 的语义搜索获取高置信度事实
            memoryManager.semanticSearch(userId, "事实", 100)
                .block()
                .forEach(mem -> {
                    Fact fact = new Fact();
                    fact.setId(mem.getId());
                    fact.setContent(mem.getContent());
                    fact.setConfidence(0.9); // 假设高置信度
                    fact.setTimestamp(mem.getCreatedAt().toEpochMilli());
                    memory.getFacts().add(fact);
                });
        } catch (Exception e) {
            log.error("加载事实库失败: {}", e.getMessage());
        }
    }

    /**
     * 保存事实库到记忆系统
     * @param facts 事实列表
     * @param userId 用户 ID
     */
    private void saveFacts(List<Fact> facts, String userId) {
        facts.forEach(fact -> {
            Memory memory = new Memory();
            memory.setAgentId(userId);
            memory.setMemoryType("SEMANTIC");
            memory.setContent(fact.getContent());
            memory.setContext("事实库");
            memoryManager.store(memory).block();
        });
    }

    /**
     * 注入记忆到系统消息
     * @param userId 用户 ID
     * @param originalPrompt 原始提示
     * @return 注入记忆后的提示
     */
    public Mono<String> injectMemoryIntoSystemPrompt(String userId, String originalPrompt) {
        return getGlobalMemory(userId)
            .map(memory -> {
                StringBuilder memoryPrompt = new StringBuilder();
                
                // 添加工作上下文
                if (!memory.getWorkContext().isEmpty()) {
                    memoryPrompt.append("# 工作上下文\n");
                    memory.getWorkContext().forEach((key, value) -> {
                        memoryPrompt.append(key).append(": " ).append(value).append("\n");
                    });
                }
                
                // 添加个人上下文
                if (!memory.getPersonalContext().isEmpty()) {
                    memoryPrompt.append("# 个人上下文\n");
                    memory.getPersonalContext().forEach((key, value) -> {
                        memoryPrompt.append(key).append(": " ).append(value).append("\n");
                    });
                }
                
                // 添加当前关注点
                if (!memory.getTopOfMind().isEmpty()) {
                    memoryPrompt.append("# 当前关注点\n");
                    memory.getTopOfMind().forEach((key, value) -> {
                        memoryPrompt.append(key).append(": " ).append(value).append("\n");
                    });
                }
                
                // 添加事实库
                if (!memory.getFacts().isEmpty()) {
                    memoryPrompt.append("# 事实库\n");
                    memory.getFacts().stream()
                        .sorted((f1, f2) -> Double.compare(f2.getConfidence(), f1.getConfidence()))
                        .limit(10)
                        .forEach(fact -> {
                            memoryPrompt.append(fact.getContent()).append("\n");
                        });
                }
                
                // 限制记忆提示的长度
                String memoryPromptStr = memoryPrompt.toString();
                if (memoryPromptStr.length() > 2000) {
                    memoryPromptStr = memoryPromptStr.substring(0, 2000) + "...";
                }
                
                return originalPrompt + "\n\n" + memoryPromptStr;
            });
    }
}
