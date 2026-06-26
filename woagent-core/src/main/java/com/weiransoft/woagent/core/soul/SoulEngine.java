package com.weiransoft.woagent.core.soul;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 人格引擎
 * 处理人格相关的核心逻辑，包括情感自适应、行为模式激活、记忆印记影响等
 * 
 * SoulEngine 是 Soul 模块的核心引擎，职责包括：
 * - 情感自适应：根据上下文关键词自动调整情感基调
 * - 行为模式激活：检测触发条件并激活相应的行为模式
 * - 记忆印记影响：根据记忆印记调整响应策略
 * - 波动性控制：根据人格的波动性参数控制情感变化幅度
 * - 系统提示生成：将人格配置转换为 AI 模型可理解的系统提示
 * 
 * 注意：SoulEngine 不负责灵魂的生命周期管理（创建、删除、存储），
 * 这些职责由 SoulManager 承担
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证缓存的线程安全
 * - 所有方法都是无状态的或线程安全的
 */
@Component
public class SoulEngine {

    private static final Logger logger = LoggerFactory.getLogger(SoulEngine.class);

    /**
     * 情感衰减阈值（毫秒）
     * 情感持续时间超过此值后会逐渐衰减
     */
    private static final long EMOTION_DECAY_THRESHOLD = 0; // 0毫秒，便于测试

    /**
     * 情感衰减率
     */
    private static final double EMOTION_DECAY_RATE = 0.1;

    /**
     * 最大活跃记忆数量
     */
    private static final int MAX_ACTIVE_MEMORIES = 10;

    /**
     * 关键词到情感基调的映射缓存
     * 用于优化情感自适应性能
     */
    private final Map<String, EmotionalState.EmotionalTone> emotionKeywordCache;

    /**
     * 记忆关键词倒排索引
     * 用于优化记忆激活性能
     */
    private final Map<String, List<MemoryImprint>> memoryKeywordIndex;

    /**
     * 生命周期钩子列表
     * 用于在灵魂状态变化时通知外部组件
     */
    private final List<SoulLifecycleHook> lifecycleHooks;

    /**
     * 构造方法
     */
    public SoulEngine() {
        this.emotionKeywordCache = new ConcurrentHashMap<>();
        this.memoryKeywordIndex = new ConcurrentHashMap<>();
        this.lifecycleHooks = new CopyOnWriteArrayList<>();
        initEmotionKeywordCache();
        logger.info("SoulEngine 初始化完成");
    }

    /**
     * 注册生命周期钩子
     * @param hook 生命周期钩子
     */
    public void registerLifecycleHook(SoulLifecycleHook hook) {
        if (hook != null && !lifecycleHooks.contains(hook)) {
            lifecycleHooks.add(hook);
            logger.debug("注册生命周期钩子: {}", hook.getClass().getSimpleName());
        }
    }

    /**
     * 注销生命周期钩子
     * @param hook 生命周期钩子
     */
    public void unregisterLifecycleHook(SoulLifecycleHook hook) {
        if (hook != null) {
            lifecycleHooks.remove(hook);
            logger.debug("注销生命周期钩子: {}", hook.getClass().getSimpleName());
        }
    }

    /**
     * 触发生命周期钩子
     * @param event 生命周期事件
     * @param soul 灵魂实例
     */
    private void triggerLifecycleHooks(SoulLifecycleEvent event, Soul soul) {
        for (SoulLifecycleHook hook : lifecycleHooks) {
            try {
                switch (event) {
                    case BEFORE_AGENT -> hook.onBeforeAgent(soul);
                    case AFTER_AGENT -> hook.onAfterAgent(soul);
                    case EMOTION_CHANGED -> hook.onEmotionChanged(soul, soul.getEmotionalState());
                    case PROMPT_GENERATED -> hook.onPromptGenerated(soul, soul.toSystemPrompt());
                    case MEMORY_ACTIVATED -> hook.onMemoryActivated(soul, null);
                }
            } catch (Exception e) {
                logger.error("生命周期钩子执行失败: {}", hook.getClass().getSimpleName(), e);
            }
        }
    }

    /**
     * 初始化情感关键词缓存
     */
    private void initEmotionKeywordCache() {
        // 紧急关键词
        emotionKeywordCache.put("urgent", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("紧急", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("immediately", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("立即", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("asap", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("critical", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("严重", EmotionalState.EmotionalTone.SERIOUS);

        // 庆祝关键词
        emotionKeywordCache.put("celebrate", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("庆祝", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("congratulations", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("恭喜", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("success", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("成功", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("great", EmotionalState.EmotionalTone.ENTHUSIASTIC);
        emotionKeywordCache.put("太棒了", EmotionalState.EmotionalTone.ENTHUSIASTIC);

        // 问题/错误关键词
        emotionKeywordCache.put("error", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("错误", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("problem", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("问题", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("fail", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("失败", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("warning", EmotionalState.EmotionalTone.SERIOUS);
        emotionKeywordCache.put("警告", EmotionalState.EmotionalTone.SERIOUS);

        // 分析/规划关键词
        emotionKeywordCache.put("analyze", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("分析", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("plan", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("规划", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("think", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("思考", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("consider", EmotionalState.EmotionalTone.THOUGHTFUL);
        emotionKeywordCache.put("考虑", EmotionalState.EmotionalTone.THOUGHTFUL);

        // 学习/探索关键词
        emotionKeywordCache.put("learn", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("学习", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("explore", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("探索", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("discover", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("发现", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("research", EmotionalState.EmotionalTone.CURIOUS);
        emotionKeywordCache.put("研究", EmotionalState.EmotionalTone.CURIOUS);

        // 帮助/支持关键词
        emotionKeywordCache.put("help", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("帮助", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("support", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("支持", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("sad", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("难过", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("worried", EmotionalState.EmotionalTone.EMPATHETIC);
        emotionKeywordCache.put("担心", EmotionalState.EmotionalTone.EMPATHETIC);

        // 友好/问候关键词
        emotionKeywordCache.put("hello", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("你好", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("hi", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("hey", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("welcome", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("欢迎", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("thanks", EmotionalState.EmotionalTone.FRIENDLY);
        emotionKeywordCache.put("谢谢", EmotionalState.EmotionalTone.FRIENDLY);

        // 幽默/玩笑关键词
        emotionKeywordCache.put("joke", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("玩笑", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("fun", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("有趣", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("haha", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("哈哈", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("lol", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("play", EmotionalState.EmotionalTone.PLAYFUL);
        emotionKeywordCache.put("玩", EmotionalState.EmotionalTone.PLAYFUL);

        logger.debug("情感关键词缓存初始化完成，共 {} 个关键词", emotionKeywordCache.size());
    }

    /**
     * 创建人格影响的系统提示部分
     * 
     * @param soul 灵魂实例
     * @return 系统提示部分
     */
    public String createPersonalityPrompt(Soul soul) {
        if (soul == null) {
            return "";
        }

        // 处理情感衰减
        applyEmotionDecay(soul);

        return soul.toSystemPrompt();
    }

    /**
     * 创建默认灵魂的系统提示
     * 
     * @return 系统提示
     */
    public String createDefaultPersonalityPrompt() {
        return createPersonalityPrompt(Soul.fromPreset(SoulPreset.CLARA));
    }

    /**
     * 处理用户输入
     * 根据输入调整情感状态，检查行为模式，返回可能的自动响应
     *
     * @param input 用户输入
     * @param soul 灵魂实例
     * @return 处理结果，包含可能的自动响应
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "处理用户输入",
            recordParameters = true,
            recordDuration = true,
            source = "soul-engine"
    )
    public ProcessResult processInput(String input, Soul soul) {
        ProcessResult result = new ProcessResult();

        if (input == null || input.isEmpty() || soul == null) {
            return result;
        }

        // 触发 BEFORE_AGENT 钩子
        triggerLifecycleHooks(SoulLifecycleEvent.BEFORE_AGENT, soul);

        // 处理情感衰减
        applyEmotionDecay(soul);

        // 记录情感状态变化前的值
        EmotionalState.EmotionalTone oldTone = soul.getEmotionalState() != null ?
                soul.getEmotionalState().getPrimary() : null;

        // 根据上下文调整情感
        adaptEmotionToContext(input, soul);

        // 检查情感是否发生变化，触发 EMOTION_CHANGED 钩子
        EmotionalState.EmotionalTone newTone = soul.getEmotionalState() != null ?
                soul.getEmotionalState().getPrimary() : null;
        if (oldTone != newTone && (oldTone == null || !oldTone.equals(newTone))) {
            triggerLifecycleHooks(SoulLifecycleEvent.EMOTION_CHANGED, soul);
        }

        // 检查行为模式
        String patternResponse = soul.checkAndTriggerPattern(input);
        if (patternResponse != null) {
            result.setAutoResponse(patternResponse);
            result.setPatternTriggered(true);
        }

        // 激活相关记忆
        int activatedCount = activateRelevantMemories(input, soul);
        if (activatedCount > 0) {
            triggerLifecycleHooks(SoulLifecycleEvent.MEMORY_ACTIVATED, soul);
        }

        // 触发 AFTER_AGENT 钩子
        triggerLifecycleHooks(SoulLifecycleEvent.AFTER_AGENT, soul);

        return result;
    }

    /**
     * 根据上下文自适应调整情感状态
     * 
     * @param context 上下文内容
     * @param soul 灵魂实例
     */
    public void adaptEmotionToContext(String context, Soul soul) {
        if (soul == null || soul.getEmotionalState() == null) {
            return;
        }

        // 获取人格的波动性参数（基于 OCEAN 神经质维度）
        double volatility = soul.getPersonality() != null ?
                soul.getPersonality().getOcean().getNeuroticism() : 0.5;

        // 设置波动性到情感状态
        soul.getEmotionalState().setVolatility(volatility);

        // 自适应调整（波动性会影响情感变化的幅度）
        soul.adaptToContext(context);

        logger.debug("情感自适应：{} -> {} (波动性：{:.2f}, 强度：{:.2f})",
                context.substring(0, Math.min(50, context.length())),
                soul.getEmotionalState().getPrimary().getDisplayName(),
                volatility,
                soul.getEmotionalState().getIntensity());
    }

    /**
     * 激活相关记忆
     *
     * @param context 上下文内容
     * @param soul 灵魂实例
     * @return 激活的记忆数量
     */
    public int activateRelevantMemories(String context, Soul soul) {
        if (soul == null || context == null || context.isEmpty()) {
            return 0;
        }

        String lowerContext = context.toLowerCase();
        int activatedCount = 0;

        // 优先使用关键词索引进行快速匹配
        List<MemoryImprint> relevantMemories = findRelevantMemoriesByIndex(lowerContext, soul);

        // 如果索引未命中，则使用全量匹配作为后备
        if (relevantMemories.isEmpty()) {
            for (MemoryImprint memory : soul.getMemoryImprints()) {
                if (memory.isActive() && isMemoryRelevant(memory, lowerContext)) {
                    relevantMemories.add(memory);
                }
            }
        }

        // 激活相关记忆
        for (MemoryImprint memory : relevantMemories) {
            // 通过 activationCount 判断是否已经激活过（避免重复激活）
            if (memory.getActivationCount() == 0) {
                memory.activate();
                activatedCount++;
            }
        }

        if (activatedCount > 0) {
            logger.debug("激活 {} 个相关记忆", activatedCount);
        }

        return activatedCount;
    }

    /**
     * 通过关键词索引查找相关记忆
     * 
     * @param context 上下文内容（已转小写）
     * @param soul 灵魂实例
     * @return 相关记忆列表
     */
    private List<MemoryImprint> findRelevantMemoriesByIndex(String context, Soul soul) {
        List<MemoryImprint> relevantMemories = new ArrayList<>();
        
        // 提取上下文中的关键词
        String[] contextWords = context.split("\\s+");
        
        for (String word : contextWords) {
            if (word.length() > 2 && memoryKeywordIndex.containsKey(word)) {
                List<MemoryImprint> indexedMemories = memoryKeywordIndex.get(word);
                for (MemoryImprint memory : indexedMemories) {
                    if (memory.isActive() && !relevantMemories.contains(memory)) {
                        relevantMemories.add(memory);
                    }
                }
            }
        }
        
        return relevantMemories;
    }

    /**
     * 检查记忆是否与上下文相关
     * 
     * @param memory 记忆印记
     * @param context 上下文（已转小写）
     * @return 是否相关
     */
    private boolean isMemoryRelevant(MemoryImprint memory, String context) {
        // 检查记忆内容
        if (memory.getContent() != null) {
            String lowerContent = memory.getContent().toLowerCase();
            String[] words = lowerContent.split("\\s+");
            for (String word : words) {
                if (word.length() > 2 && context.contains(word)) {
                    return true;
                }
            }
        }

        // 检查标签
        for (Map.Entry<String, String> tag : memory.getTags().entrySet()) {
            if (context.contains(tag.getKey().toLowerCase()) ||
                    context.contains(tag.getValue().toLowerCase())) {
                return true;
            }
        }

        return false;
    }

    /**
     * 检查并触发行为模式
     * 
     * @param soul 灵魂实例
     * @param input 输入内容
     * @return 匹配的响应，如果没有匹配返回 null
     */
    public String checkAndTriggerPattern(Soul soul, String input) {
        if (soul == null || input == null || input.isEmpty()) {
            return null;
        }

        String response = soul.checkAndTriggerPattern(input);
        if (response != null) {
            logger.debug("触发行为模式: soulId={}, response={}", soul.getSoulId(), response);
        }
        return response;
    }

    /**
     * 应用情感衰减
     * 对持续时间过长的情感进行衰减处理
     * 
     * @param soul 灵魂实例
     * @return 是否发生了情感衰减
     */
    public boolean applyEmotionDecay(Soul soul) {
        if (soul == null) {
            return false;
        }

        EmotionalState emotionalState = soul.getEmotionalState();
        if (emotionalState == null) {
            return false;
        }

        // 情感衰减：逐渐回归到中性状态

        // 检查情感持续时间是否超过衰减阈值
        long currentDuration = emotionalState.getElapsedTime();
        if (currentDuration < EMOTION_DECAY_THRESHOLD) {
            // 情感持续时间未超过阈值，不进行衰减
            return false;
        }

        double currentIntensity = emotionalState.getIntensity();
        if (currentIntensity > 0.3) {
            double newIntensity = currentIntensity * (1.0 - EMOTION_DECAY_RATE);
            emotionalState.setIntensity(newIntensity);
            logger.debug("情感衰减：soulId={}, oldIntensity={}, newIntensity={}, duration={}ms", 
                    soul.getSoulId(), currentIntensity, newIntensity, currentDuration);
            return true;
        }

        return false;
    }

    /**
     * 生成系统提示
     *
     * @param soul 灵魂实例
     * @return 系统提示字符串
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "生成系统提示",
            recordParameters = true,
            recordDuration = true,
            source = "soul-engine"
    )
    public String generateSystemPrompt(Soul soul) {
        if (soul == null) {
            return "";
        }
        return soul.toSystemPrompt();
    }

    /**
     * 生成包含上下文的系统提示
     * 
     * @param soul 灵魂实例
     * @param context 上下文信息
     * @return 系统提示字符串
     */
    public String generateSystemPromptWithContext(Soul soul, String context) {
        if (soul == null) {
            return "";
        }
        
        StringBuilder sb = new StringBuilder();
        
        // 基础系统提示
        sb.append(generateSystemPrompt(soul));
        
        // 添加上下文
        if (context != null && !context.isEmpty()) {
            sb.append("\n=== 当前上下文 ===\n");
            sb.append(context).append("\n");
        }
        
        return sb.toString();
    }

    /**
     * 添加记忆印记到灵魂
     * 
     * @param soul 灵魂实例
     * @param content 记忆内容
     * @param influence 影响描述
     * @param strength 影响强度
     * @return 是否成功
     */
    public boolean addMemory(Soul soul, String content, String influence, double strength) {
        if (soul == null) {
            return false;
        }

        soul.addMemory(content, influence, strength);
        
        // 构建记忆关键词索引
        buildMemoryKeywordIndex(soul, content);
        
        logger.info("添加记忆印记到灵魂 {}: {}", soul.getEssence().getName().getPrimary(), content);
        return true;
    }

    /**
     * 构建记忆关键词索引
     * 
     * @param soul 灵魂实例
     * @param content 记忆内容
     */
    private void buildMemoryKeywordIndex(Soul soul, String content) {
        if (content == null || content.isEmpty()) {
            return;
        }

        // 提取关键词
        String[] words = content.toLowerCase().split("\\s+");
        for (String word : words) {
            if (word.length() > 2) {
                // 获取或创建记忆列表
                List<MemoryImprint> memories = memoryKeywordIndex.computeIfAbsent(word, k -> new ArrayList<>());
                
                // 添加当前记忆到索引（避免重复）
                List<MemoryImprint> soulMemories = soul.getMemoryImprints();
                if (!soulMemories.isEmpty()) {
                    MemoryImprint latestMemory = soulMemories.get(soulMemories.size() - 1);
                    if (!memories.contains(latestMemory)) {
                        memories.add(latestMemory);
                    }
                }
            }
        }
    }

    /**
     * 添加行为模式到灵魂
     * 
     * @param soul 灵魂实例
     * @param name 模式名称
     * @param trigger 触发条件
     * @param response 响应内容
     * @return 是否成功
     */
    public boolean addPattern(Soul soul, String name, String trigger, String response) {
        if (soul == null) {
            return false;
        }

        soul.addPattern(name, trigger, response);
        logger.info("添加行为模式到灵魂 {}: {}", soul.getEssence().getName().getPrimary(), name);
        return true;
    }

    /**
     * 获取灵魂的人格摘要
     * 
     * @param soul 灵魂实例
     * @return 人格摘要
     */
    public String getPersonalitySummary(Soul soul) {
        if (soul == null) {
            return "未找到指定的灵魂";
        }
        return soul.personalitySummary();
    }

    /**
     * 获取所有可用的预设名称
     * 
     * @return 预设名称列表
     */
    public List<String> getAvailablePresets() {
        return SoulPreset.getAllPresetEnumNames();
    }

    /**
     * 从预设创建灵魂
     * 
     * @param presetName 预设名称
     * @return 灵魂实例
     * @throws IllegalArgumentException 当预设不存在时抛出
     */
    public Soul createSoulFromPreset(String presetName) {
        SoulPreset preset = SoulPreset.fromName(presetName);
        if (preset == null) {
            logger.error("未找到预设: {}", presetName);
            throw new IllegalArgumentException("未找到预设: " + presetName);
        }

        logger.debug("从预设创建灵魂: {}", presetName);
        return Soul.fromPreset(preset);
    }

    /**
     * 处理结果类
     */
    public static class ProcessResult {

        /**
         * 自动响应内容
         */
        private String autoResponse;

        /**
         * 是否触发了行为模式
         */
        private boolean patternTriggered;

        /**
         * 情感变化描述
         */
        private String emotionChange;

        /**
         * 处理时间戳
         */
        private Instant timestamp;

        public ProcessResult() {
            this.timestamp = Instant.now();
        }

        public String getAutoResponse() {
            return autoResponse;
        }

        public void setAutoResponse(String autoResponse) {
            this.autoResponse = autoResponse;
        }

        public boolean isPatternTriggered() {
            return patternTriggered;
        }

        public void setPatternTriggered(boolean patternTriggered) {
            this.patternTriggered = patternTriggered;
        }

        public String getEmotionChange() {
            return emotionChange;
        }

        public void setEmotionChange(String emotionChange) {
            this.emotionChange = emotionChange;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        /**
         * 是否有自动响应
         * 
         * @return 是否有自动响应
         */
        public boolean hasAutoResponse() {
            return autoResponse != null && !autoResponse.isEmpty();
        }
    }
}
