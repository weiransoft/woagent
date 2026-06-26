package com.weiransoft.woagent.core.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 日志观察者
 * 将事件和指标记录到日志文件
 *
 * 根据可观测性模块 PRD：
 * - 支持将事件和指标写入日志文件
 * - 支持配置日志级别和日志文件路径
 * - 支持缓冲区以提高性能
 */
public class LogObserver implements Observer {

    private static final Logger logger = LoggerFactory.getLogger(LogObserver.class);

    /**
     * 默认日志文件路径
     */
    private static final String DEFAULT_LOG_FILE = "observability.log";

    /**
     * 日期时间格式
     */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_INSTANT;

    /**
     * 日志文件路径
     */
    private String logFilePath;

    /**
     * 日志级别
     */
    private LogLevel logLevel = LogLevel.INFO;

    /**
     * 是否启用缓冲区
     */
    private boolean enableBuffer = true;

    /**
     * 缓冲区大小
     */
    private int bufferSize = 100;

    /**
     * 缓冲区
     */
    private final StringBuilder buffer;

    /**
     * 观察者名称
     */
    private final String name = "LogObserver";

    /**
     * 日志级别枚举
     */
    public enum LogLevel {
        DEBUG("debug", 0),
        INFO("info", 1),
        WARNING("warning", 2),
        ERROR("error", 3);

        private final String level;
        private final int priority;

        LogLevel(String level, int priority) {
            this.level = level;
            this.priority = priority;
        }

        public String getLevel() {
            return level;
        }

        public int getPriority() {
            return priority;
        }
    }

    /**
     * 构造方法
     */
    public LogObserver() {
        this.buffer = new StringBuilder();
    }

    /**
     * 构造方法
     *
     * @param logFilePath 日志文件路径
     */
    public LogObserver(String logFilePath) {
        this.logFilePath = logFilePath;
        this.buffer = new StringBuilder();
    }

    @Override
    public void recordEvent(ObserverEvent event) {
        if (!shouldLog(event.getEventType().name())) {
            return;
        }

        String logEntry = formatEvent(event);

        if (enableBuffer) {
            buffer.append(logEntry);
            if (buffer.length() > bufferSize * 100) {
                flush();
            }
        } else {
            writeToFile(logEntry);
            logger.info("Event recorded: {}", event.getEventType().getDisplayName());
        }
    }

    @Override
    public void recordMetric(ObserverMetric metric) {
        if (!shouldLog(metric.getMetricType().name())) {
            return;
        }

        String logEntry = formatMetric(metric);

        if (enableBuffer) {
            buffer.append(logEntry);
            if (buffer.length() > bufferSize * 100) {
                flush();
            }
        } else {
            writeToFile(logEntry);
            logger.debug("Metric recorded: {}", metric.getName());
        }
    }

    @Override
    public void flush() {
        synchronized (buffer) {
            if (buffer.length() > 0) {
                writeToFile(buffer.toString());
                buffer.setLength(0);
            }
        }
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void initialize(Map<String, Object> config) {
        if (config != null) {
            Object logFile = config.get("logFile");
            if (logFile != null) {
                this.logFilePath = logFile.toString();
            }

            Object level = config.get("logLevel");
            if (level != null) {
                try {
                    this.logLevel = LogLevel.valueOf(level.toString().toUpperCase());
                } catch (IllegalArgumentException e) {
                    logger.warn("Invalid log level: {}", level);
                }
            }

            Object bufferSize = config.get("bufferSize");
            if (bufferSize != null) {
                this.bufferSize = Integer.parseInt(bufferSize.toString());
            }

            Object enableBuffer = config.get("enableBuffer");
            if (enableBuffer != null) {
                this.enableBuffer = Boolean.parseBoolean(enableBuffer.toString());
            }
        }

        if (logFilePath == null) {
            logFilePath = DEFAULT_LOG_FILE;
        }

        logger.info("LogObserver initialized with file: {}", logFilePath);
    }

    @Override
    public void shutdown() {
        flush();
        logger.info("LogObserver shutdown");
    }

    /**
     * 格式化事件
     */
    private String formatEvent(ObserverEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        sb.append(DATE_FORMATTER.format(event.getTimestamp()));
        sb.append("] ");
        sb.append("[EVENT] ");
        sb.append(event.getEventType().name());
        sb.append(" | ");
        sb.append(event.getMessage());

        if (event.getAgentId() != null) {
            sb.append(" | agent: ").append(event.getAgentId());
        }
        if (event.getSessionId() != null) {
            sb.append(" | session: ").append(event.getSessionId());
        }
        if (event.getProvider() != null) {
            sb.append(" | provider: ").append(event.getProvider());
        }
        if (event.getDurationMs() != null) {
            sb.append(" | duration: ").append(event.getDurationMs()).append("ms");
        }
        if (event.getError() != null) {
            sb.append(" | error: ").append(event.getError());
        }

        sb.append("\n");
        return sb.toString();
    }

    /**
     * 格式化指标
     */
    private String formatMetric(ObserverMetric metric) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        sb.append(DATE_FORMATTER.format(metric.getTimestamp()));
        sb.append("] ");
        sb.append("[METRIC] ");
        sb.append(metric.getName());
        sb.append(" | ");
        sb.append(metric.getValue());
        sb.append(" ");
        sb.append(metric.getUnit().getSymbol());

        if (metric.getAgentId() != null) {
            sb.append(" | agent: ").append(metric.getAgentId());
        }
        if (metric.getSessionId() != null) {
            sb.append(" | session: ").append(metric.getSessionId());
        }
        if (metric.getProvider() != null) {
            sb.append(" | provider: ").append(metric.getProvider());
        }

        sb.append("\n");
        return sb.toString();
    }

    /**
     * 判断是否应该记录
     */
    private boolean shouldLog(String level) {
        try {
            LogLevel eventLevel = LogLevel.valueOf(level.toUpperCase());
            return eventLevel.getPriority() >= logLevel.getPriority();
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    /**
     * 写入文件
     */
    private void writeToFile(String content) {
        if (logFilePath == null) {
            return;
        }

        try (PrintWriter writer = new PrintWriter(new FileWriter(logFilePath, true))) {
            writer.print(content);
        } catch (IOException e) {
            logger.error("Failed to write to log file: {}", e.getMessage());
        }
    }

    /**
     * 设置日志文件路径
     */
    public LogObserver setLogFilePath(String logFilePath) {
        this.logFilePath = logFilePath;
        return this;
    }

    /**
     * 设置日志级别
     */
    public LogObserver setLogLevel(LogLevel logLevel) {
        this.logLevel = logLevel;
        return this;
    }

    /**
     * 设置是否启用缓冲区
     */
    public LogObserver setEnableBuffer(boolean enableBuffer) {
        this.enableBuffer = enableBuffer;
        return this;
    }

    /**
     * 设置缓冲区大小
     */
    public LogObserver setBufferSize(int bufferSize) {
        this.bufferSize = bufferSize;
        return this;
    }
}
