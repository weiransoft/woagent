package com.weiransoft.woagent.core.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.UUID;

/**
 * 日志配置类
 * 提供统一的日志格式和结构化日志功能
 */
@Configuration
public class LogConfig {

    /**
     * 记录操作日志
     * @param operation 操作名称
     * @param userId 用户ID
     * @param success 是否成功
     * @param message 消息
     * @param extra 额外信息
     */
    public static void logOperation(String operation, String userId, boolean success, String message, Map<String, String> extra) {
        Logger logger = LoggerFactory.getLogger(LogConfig.class);
        try {
            // 添加上下文信息
            MDC.put("operation", operation);
            MDC.put("userId", userId);
            MDC.put("success", String.valueOf(success));
            MDC.put("traceId", UUID.randomUUID().toString());
            
            // 添加额外信息
            if (extra != null) {
                for (Map.Entry<String, String> entry : extra.entrySet()) {
                    MDC.put(entry.getKey(), entry.getValue());
                }
            }
            
            // 记录日志
            if (success) {
                logger.info("[OPERATION] {}", message);
            } else {
                logger.error("[OPERATION] {}", message);
            }
        } finally {
            // 清理 MDC
            MDC.clear();
        }
    }

    /**
     * 记录错误日志
     * @param operation 操作名称
     * @param userId 用户ID
     * @param e 异常
     * @param extra 额外信息
     */
    public static void logError(String operation, String userId, Exception e, Map<String, String> extra) {
        Logger logger = LoggerFactory.getLogger(LogConfig.class);
        try {
            // 添加上下文信息
            MDC.put("operation", operation);
            MDC.put("userId", userId);
            MDC.put("success", "false");
            MDC.put("traceId", UUID.randomUUID().toString());
            
            // 添加额外信息
            if (extra != null) {
                for (Map.Entry<String, String> entry : extra.entrySet()) {
                    MDC.put(entry.getKey(), entry.getValue());
                }
            }
            
            // 记录日志
            logger.error("[ERROR] {}", e.getMessage(), e);
        } finally {
            // 清理 MDC
            MDC.clear();
        }
    }

    /**
     * 记录调试日志
     * @param operation 操作名称
     * @param userId 用户ID
     * @param message 消息
     * @param extra 额外信息
     */
    public static void logDebug(String operation, String userId, String message, Map<String, String> extra) {
        Logger logger = LoggerFactory.getLogger(LogConfig.class);
        try {
            // 添加上下文信息
            MDC.put("operation", operation);
            MDC.put("userId", userId);
            MDC.put("traceId", UUID.randomUUID().toString());
            
            // 添加额外信息
            if (extra != null) {
                for (Map.Entry<String, String> entry : extra.entrySet()) {
                    MDC.put(entry.getKey(), entry.getValue());
                }
            }
            
            // 记录日志
            logger.debug("[DEBUG] {}", message);
        } finally {
            // 清理 MDC
            MDC.clear();
        }
    }
}
