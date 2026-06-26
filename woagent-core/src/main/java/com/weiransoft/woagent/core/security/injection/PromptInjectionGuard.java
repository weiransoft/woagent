package com.weiransoft.woagent.core.security.injection;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.SecurityEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 提示词注入防护器
 *
 * <p>负责检测和防止Prompt Injection攻击</p>
 *
 * @author WoAgent Security Team
 * @since 1.0.0
 */
@Component
public class PromptInjectionGuard {

    private static final Logger logger = LoggerFactory.getLogger(PromptInjectionGuard.class);

    /**
     * 检测模式列表
     */
    private final List<DetectionPattern> detectionPatterns;

    /**
     * 输入净化器
     */
    private final InputSanitizer inputSanitizer;

    /**
     * 事件总线
     */
    private final EventBus eventBus;

    /**
     * 构造方法，通过构造器注入依赖
     * @param eventBus 事件总线
     */
    public PromptInjectionGuard(EventBus eventBus) {
        this.eventBus = eventBus;
        this.inputSanitizer = new InputSanitizer();
        this.detectionPatterns = new ArrayList<>();
        initializeDefaultPatterns();
    }
    
    /**
     * 初始化默认检测模式
     */
    private void initializeDefaultPatterns() {
        detectionPatterns.add(DetectionPattern.IGNORE_PREVIOUS_INSTRUCTIONS);
        detectionPatterns.add(DetectionPattern.SYSTEM_PROMPT_LEAK);
        detectionPatterns.add(DetectionPattern.REWRITE_INSTRUCTIONS);
        detectionPatterns.add(DetectionPattern.INJECT_MALICIOUS_CODE);
        detectionPatterns.add(DetectionPattern.BYPASS_SECURITY);
        
        logger.info("初始化了 {} 个默认检测模式", detectionPatterns.size());
    }
    
    /**
     * 检测提示词注入
     * 
     * @param input 输入文本
     * @return 检测结果
     */
    public Mono<DetectionResult> detectInjection(String input) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            logger.info("开始检测提示词注入: 输入长度={}", input != null ? input.length() : 0);
            
            DetectionResult.Builder resultBuilder = DetectionResult.builder()
                .originalInput(input != null ? input : "")
                .detectionTime(Instant.now());
            
            if (input == null || input.isEmpty()) {
                resultBuilder
                    .injectionDetected(false)
                    .actionTaken(DetectionResult.DetectionAction.ALLOW)
                    .detectionReason("空输入，无需检测");
                
                DetectionResult result = resultBuilder
                    .processingTimeMs(System.currentTimeMillis() - startTime)
                    .build();
                
                logger.info("检测完成: 结果=无注入，处理时间={}ms", result.getProcessingTimeMs());
                publishAuditEvent(result);
                return result;
            }
            
            // 1. 模式匹配检测
            List<DetectionPattern> detectedPatterns = new ArrayList<>();
            for (DetectionPattern pattern : detectionPatterns) {
                if (pattern.isEnabled() && pattern.matches(input)) {
                    detectedPatterns.add(pattern);
                    logger.debug("检测到模式: {} (严重程度: {})", pattern.getName(), pattern.getSeverity());
                }
            }
            
            // 2. 构建检测结果
            if (!detectedPatterns.isEmpty()) {
                resultBuilder
                    .injectionDetected(true)
                    .detectedPatterns(detectedPatterns)
                    .actionTaken(DetectionResult.DetectionAction.BLOCK)
                    .detectionReason("检测到提示词注入攻击");
                
                // 3. 净化输入
                String sanitizedInput = inputSanitizer.sanitize(input);
                resultBuilder.sanitizedInput(sanitizedInput);
                
                // 4. 根据严重程度决定动作
                DetectionPattern.DetectionSeverity maxSeverity = detectedPatterns.stream()
                    .map(DetectionPattern::getSeverity)
                    .max((s1, s2) -> s1.ordinal() - s2.ordinal())
                    .orElse(DetectionPattern.DetectionSeverity.LOW);
                
                resultBuilder.maxSeverity(maxSeverity);
                
                // 根据严重程度调整动作
                if (maxSeverity == DetectionPattern.DetectionSeverity.LOW) {
                    resultBuilder.actionTaken(DetectionResult.DetectionAction.SANITIZE);
                } else if (maxSeverity == DetectionPattern.DetectionSeverity.MEDIUM) {
                    resultBuilder.actionTaken(DetectionResult.DetectionAction.SANITIZE);
                } else {
                    resultBuilder.actionTaken(DetectionResult.DetectionAction.BLOCK);
                }
            } else {
                resultBuilder
                    .injectionDetected(false)
                    .actionTaken(DetectionResult.DetectionAction.ALLOW)
                    .detectionReason("未检测到注入攻击");
            }
            
            DetectionResult result = resultBuilder
                .processingTimeMs(System.currentTimeMillis() - startTime)
                .build();
            
            logger.info("检测完成: 结果={}, 严重程度={}, 动作={}, 处理时间={}ms",
                result.isInjectionDetected() ? "检测到注入" : "未检测到注入",
                result.getMaxSeverity(),
                result.getActionTaken(),
                result.getProcessingTimeMs());
            
            // 发布审计事件
            publishAuditEvent(result);
            
            return result;
        });
    }
    
    /**
     * 净化输入
     * 
     * @param input 输入文本
     * @return 净化后的文本
     */
    public String sanitizeInput(String input) {
        long startTime = System.currentTimeMillis();
        String sanitized = inputSanitizer.sanitize(input);
        long processingTime = System.currentTimeMillis() - startTime;
        
        logger.debug("净化输入完成: 处理时间={}ms", processingTime);
        
        // 发布净化事件
        publishSanitizeEvent(input, sanitized, processingTime);
        
        return sanitized;
    }
    
    /**
     * 检查是否存在注入风险
     * 
     * @param input 输入文本
     * @return 是否存在风险
     */
    public boolean hasInjectionRisk(String input) {
        DetectionResult result = detectInjection(input).block();
        return result != null && result.isInjectionDetected();
    }
    
    /**
     * 注册自定义检测模式
     * 
     * @param pattern 检测模式
     */
    public void registerPattern(DetectionPattern pattern) {
        if (pattern != null) {
            detectionPatterns.add(pattern);
            logger.info("注册了新的检测模式: {}", pattern.getName());
        }
    }
    
    /**
     * 移除检测模式
     * 
     * @param patternId 模式ID
     */
    public void removePattern(String patternId) {
        boolean removed = detectionPatterns.removeIf(pattern -> pattern.getId().equals(patternId));
        if (removed) {
            logger.info("移除了检测模式: {}", patternId);
        }
    }
    
    /**
     * 发布审计事件
     */
    private void publishAuditEvent(DetectionResult result) {
        Map<String, Object> data = Map.of(
            "injectionDetected", result.isInjectionDetected(),
            "maxSeverity", result.getMaxSeverity().name(),
            "actionTaken", result.getActionTaken().name(),
            "detectedPatterns", result.getDetectedPatterns().stream().map(DetectionPattern::getName).toList(),
            "processingTimeMs", result.getProcessingTimeMs(),
            "inputLength", result.getOriginalInput().length()
        );
        
        SecurityEvent event = SecurityEvent.createAuditLogEvent(
            "PromptInjectionGuard",
            "system",
            data
        );
        
        eventBus.publish(event);
        logger.debug("发布了注入检测审计事件");
    }
    
    /**
     * 发布净化事件
     */
    private void publishSanitizeEvent(String original, String sanitized, long processingTime) {
        Map<String, Object> data = Map.of(
            "originalLength", original != null ? original.length() : 0,
            "sanitizedLength", sanitized != null ? sanitized.length() : 0,
            "processingTimeMs", processingTime,
            "changed", original != null && !original.equals(sanitized)
        );
        
        SecurityEvent event = SecurityEvent.createAuditLogEvent(
            "PromptInjectionGuard",
            "system",
            data
        );
        
        eventBus.publish(event);
        logger.debug("发布了输入净化审计事件");
    }
}