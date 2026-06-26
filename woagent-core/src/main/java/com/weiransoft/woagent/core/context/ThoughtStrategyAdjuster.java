package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 思考策略调整器
 * 根据思考模式调整思考策略
 * 集成 Boss 监控机制，实现循环检测和主动干预
 * 
 * 核心功能：
 * 1. 调整策略
 * 2. 判断是否需要继续思考
 * 3. 生成调整后的策略
 * 4. 评估策略效果
 * 5. 集成 Boss 循环检测和干预
 */
@Component
public class ThoughtStrategyAdjuster {

    private static final Logger log = LoggerFactory.getLogger(ThoughtStrategyAdjuster.class);

    /**
     * Boss 思考监控器
     * 用于监控 Agent 的思考过程并主动干预
     */
    private final BossThoughtMonitor bossThoughtMonitor;

    /**
     * 事件总线
     * 用于发布思考监控事件
     */
    private final EventBus eventBus;

    /**
     * 构造方法
     * 
     * @param bossThoughtMonitor Boss 思考监控器
     * @param eventBus 事件总线
     */
    public ThoughtStrategyAdjuster(BossThoughtMonitor bossThoughtMonitor, EventBus eventBus) {
        this.bossThoughtMonitor = bossThoughtMonitor;
        this.eventBus = eventBus;
    }

    /**
     * 调整策略
     * 
     * @param context 思考上下文
     * @param analysis 思考模式分析
     * @return 调整后的策略
     */
    public ThoughtStrategy adjustStrategy(ThoughtContext context, ThoughtPatternAnalysis analysis) {
        log.info("调整思考策略，上下文ID: {}, 模式: {}", 
            context.getContextId(), analysis.getPattern());
        
        ThoughtStrategy strategy = new ThoughtStrategy();
        
        if (analysis.isStuck()) {
            // 检测到循环，触发 Boss 干预
            log.warn("检测到 Agent 陷入循环思考，触发 Boss 干预，上下文ID: {}", context.getContextId());
            
            // 通知 Boss 进行干预
            bossThoughtMonitor.intervene(
                context.getTaskId(),
                BossThoughtMonitor.InterventionType.CHANGE_DIRECTION,
                "检测到循环思考，请改变思考方向"
            );
            
            strategy.setApproach("ALTERNATIVE");
            strategy.setTemperature(0.8);
            strategy.setMaxTokens(2000);
            strategy.setReason("陷入循环，尝试替代方法");
        } else if (analysis.isProgressing()) {
            strategy.setApproach("CONTINUE");
            strategy.setTemperature(0.7);
            strategy.setMaxTokens(1500);
            strategy.setReason("正在进展，继续当前方法");
        } else {
            strategy.setApproach("REFLECT");
            strategy.setTemperature(0.6);
            strategy.setMaxTokens(1000);
            strategy.setReason("需要反思当前方法");
        }
        
        log.debug("思考策略调整完成，方法: {}, 温度: {}, 最大Token数: {}", 
            strategy.getApproach(), strategy.getTemperature(), strategy.getMaxTokens());
        
        return strategy;
    }

    /**
     * 判断是否需要继续思考（集成 Boss 监控）
     * 
     * @param context 思考上下文
     * @param record 思考记录
     * @param maxThoughts 最大思考次数
     * @return 是否需要继续思考
     */
    public boolean shouldContinueThinking(ThoughtContext context, ThoughtRecord record, int maxThoughts) {
        log.debug("判断是否需要继续思考，上下文ID: {}, 当前思考次数: {}, 最大思考次数: {}", 
            context.getContextId(), context.getThoughtChain().size(), maxThoughts);
        
        int currentThoughts = context.getThoughtChain().size();
        
        if (currentThoughts >= maxThoughts) {
            // 达到最大思考次数，通知 Boss
            log.info("达到最大思考次数，通知 Boss 审批，任务ID: {}, 当前次数: {}, 最大次数: {}", 
                context.getTaskId(), currentThoughts, maxThoughts);
            
            // 记录到 Boss 监控器
            bossThoughtMonitor.recordThought(context.getTaskId(), record);
            
            // 检查任务是否完成
            if (isTaskComplete(record)) {
                log.info("任务已完成，停止思考");
                return false;
            }
            
            // 检查是否陷入循环
            ThoughtPatternAnalysis analysis = bossThoughtMonitor.getMonitoringData(context.getTaskId()) != null 
                ? bossThoughtMonitor.getMonitoringData(context.getTaskId()).getThoughtHistory() != null
                    ? new ThoughtPatternAnalysis() {{
                        setIsStuck(checkIfStuck(bossThoughtMonitor.getMonitoringData(context.getTaskId()).getThoughtHistory()));
                    }}
                    : new ThoughtPatternAnalysis()
                : new ThoughtPatternAnalysis();
            
            if (analysis.isStuck()) {
                log.warn("Agent 陷入循环思考，等待 Boss 批准继续");
                return false;
            }
            
            // 如果没有陷入循环，等待 Boss 批准继续
            log.info("达到最大思考次数，但任务未完成且未陷入循环，等待 Boss 批准继续");
            return false;
        }
        
        return true;
    }

    /**
     * 检查是否陷入循环
     * 
     * @param thoughtHistory 思考历史
     * @return 是否陷入循环
     */
    private boolean checkIfStuck(java.util.List<ThoughtRecord> thoughtHistory) {
        if (thoughtHistory == null || thoughtHistory.size() < 3) {
            return false;
        }
        
        // 获取最近的思考记录
        int recentCount = Math.min(5, thoughtHistory.size());
        java.util.List<ThoughtRecord> recentRecords = thoughtHistory.subList(
            thoughtHistory.size() - recentCount, thoughtHistory.size());
        
        String lastOutput = recentRecords.get(recentRecords.size() - 1).getOutput();
        if (lastOutput == null || lastOutput.trim().isEmpty()) {
            return false;
        }
        
        // 检查相似度
        int similarCount = 0;
        for (ThoughtRecord record : recentRecords) {
            String output = record.getOutput();
            if (output != null && !output.trim().isEmpty()) {
                double similarity = calculateSimilarity(output, lastOutput);
                if (similarity > 0.8) {
                    similarCount++;
                }
            }
        }
        
        return similarCount >= 3;
    }

    /**
     * 计算两个文本的相似度
     * 
     * @param text1 文本1
     * @param text2 文本2
     * @return 相似度
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) {
            return 0.0;
        }
        
        if (text1.equals(text2)) {
            return 1.0;
        }
        
        String[] words1 = text1.toLowerCase().split("\\s+");
        String[] words2 = text2.toLowerCase().split("\\s+");
        
        int commonWords = 0;
        for (String word1 : words1) {
            for (String word2 : words2) {
                if (word1.equals(word2)) {
                    commonWords++;
                    break;
                }
            }
        }
        
        int totalWords = Math.max(words1.length, words2.length);
        return totalWords > 0 ? (double) commonWords / totalWords : 0.0;
    }

    /**
     * 判断任务是否完成
     * 
     * @param record 思考记录
     * @return 任务是否完成
     */
    private boolean isTaskComplete(ThoughtRecord record) {
        if (record.getOutput() == null) {
            return false;
        }
        
        String output = record.getOutput().toLowerCase();
        return output.contains("完成") || 
               output.contains("完成") || 
               output.contains("finished") || 
               output.contains("done");
    }

    /**
     * 生成调整后的策略
     * 
     * @param currentStrategy 当前策略
     * @param feedback 反馈
     * @return 调整后的策略
     */
    public ThoughtStrategy generateAdjustedStrategy(ThoughtStrategy currentStrategy, String feedback) {
        log.debug("生成调整后的策略，当前方法: {}, 反馈: {}", 
            currentStrategy.getApproach(), feedback);
        
        ThoughtStrategy adjustedStrategy = new ThoughtStrategy();
        adjustedStrategy.setApproach(currentStrategy.getApproach());
        adjustedStrategy.setTemperature(currentStrategy.getTemperature());
        adjustedStrategy.setMaxTokens(currentStrategy.getMaxTokens());
        
        if (feedback != null && feedback.contains("需要更多细节")) {
            adjustedStrategy.setMaxTokens(currentStrategy.getMaxTokens() + 500);
            adjustedStrategy.setReason("需要更多细节");
        } else if (feedback != null && feedback.contains("需要更简洁")) {
            adjustedStrategy.setMaxTokens(Math.max(500, currentStrategy.getMaxTokens() - 500));
            adjustedStrategy.setReason("需要更简洁");
        } else if (feedback != null && feedback.contains("需要更创新")) {
            adjustedStrategy.setTemperature(Math.min(1.0, currentStrategy.getTemperature() + 0.1));
            adjustedStrategy.setReason("需要更创新");
        } else if (feedback != null && feedback.contains("需要更保守")) {
            adjustedStrategy.setTemperature(Math.max(0.1, currentStrategy.getTemperature() - 0.1));
            adjustedStrategy.setReason("需要更保守");
        }
        
        log.debug("调整后的策略生成完成");
        return adjustedStrategy;
    }

    /**
     * 评估策略效果
     * 
     * @param strategy 策略
     * @param record 思考记录
     * @return 策略效果评分
     */
    public double evaluateStrategyEffectiveness(ThoughtStrategy strategy, ThoughtRecord record) {
        log.debug("评估策略效果，方法: {}", strategy.getApproach());
        
        double effectiveness = 0.0;
        
        if (record.getOutput() != null) {
            int outputLength = record.getOutput().length();
            effectiveness += Math.min(1.0, outputLength / 1000.0) * 0.3;
        }
        
        if (isTaskComplete(record)) {
            effectiveness += 0.5;
        }
        
        effectiveness += 0.2;
        
        log.debug("策略效果评估完成，评分: {}", effectiveness);
        return effectiveness;
    }
}

/**
 * 思考策略
 */
class ThoughtStrategy {
    private String approach;
    private double temperature;
    private int maxTokens;
    private String reason;

    public String getApproach() {
        return approach;
    }

    public void setApproach(String approach) {
        this.approach = approach;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
