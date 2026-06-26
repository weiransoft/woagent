package com.weiransoft.woagent.core.context.backend;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.core.context.GlobalContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SQLite 上下文后端实现
 * 使用 SQLite 存储全局上下文，支持系统重启后恢复
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Component
public class SqliteContextBackend implements ContextBackend {

    private static final Logger log = LoggerFactory.getLogger(SqliteContextBackend.class);

    /**
     * JSON 序列化器
     * 注册 JavaTimeModule 以支持 JDK 8 日期/时间类型的序列化
     */
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * 数据库模板
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 内存缓存
     */
    private final Map<String, GlobalContext> cache = new ConcurrentHashMap<>();

    /**
     * 初始化数据库表
     */
    @PostConstruct
    public void init() {
        createTables();
        log.info("SQLite 上下文后端初始化完成");
    }

    /**
     * 创建数据库表
     */
    private void createTables() {
        // 创建全局上下文表
        String createGlobalContextTable = """
            CREATE TABLE IF NOT EXISTS global_contexts (
                user_id VARCHAR(255) PRIMARY KEY,
                context_data TEXT NOT NULL,
                version BIGINT NOT NULL,
                last_updated TIMESTAMP NOT NULL,
                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """;

        // 创建上下文历史表
        // SQLite 使用 INTEGER PRIMARY KEY AUTOINCREMENT，不支持 BIGINT AUTO_INCREMENT
        String createContextHistoryTable = """
            CREATE TABLE IF NOT EXISTS global_context_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id VARCHAR(255) NOT NULL,
                context_data TEXT NOT NULL,
                version BIGINT NOT NULL,
                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """;

        jdbcTemplate.execute(createGlobalContextTable);
        jdbcTemplate.execute(createContextHistoryTable);

        log.debug("创建上下文数据库表");
    }

    @Override
    public void save(String userId, GlobalContext context) {
        log.debug("保存全局上下文，用户 ID: {}, 版本：{}", userId, context.getVersion());

        try {
            // 序列化上下文
            String contextData = objectMapper.writeValueAsString(context);

            // 检查是否存在
            boolean exists = exists(userId);

            if (exists) {
                // 更新现有记录
                update(userId, context, contextData);
            } else {
                // 插入新记录
                insert(userId, context, contextData);
            }

            // 更新缓存
            cache.put(userId, context);

            // 保存历史记录（每 10 个版本保存一次）
            if (context.getVersion() % 10 == 0) {
                saveHistory(userId, context, contextData);
            }

            log.debug("全局上下文保存成功，用户 ID: {}", userId);

        } catch (JsonProcessingException e) {
            log.error("序列化全局上下文失败，用户 ID: {}", userId, e);
            throw new ContextPersisterException("序列化全局上下文失败", e);
        }
    }

    /**
     * 插入新上下文
     */
    private void insert(String userId, GlobalContext context, String contextData) {
        String sql = """
            INSERT INTO global_contexts (user_id, context_data, version, last_updated, created_at)
            VALUES (?, ?, ?, ?, ?)
            """;

        jdbcTemplate.update(sql,
                userId,
                contextData,
                context.getVersion(),
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now()));
    }

    /**
     * 更新现有上下文
     */
    private void update(String userId, GlobalContext context, String contextData) {
        String sql = """
            UPDATE global_contexts
            SET context_data = ?, version = ?, last_updated = ?
            WHERE user_id = ?
            """;

        jdbcTemplate.update(sql,
                contextData,
                context.getVersion(),
                Timestamp.from(Instant.now()),
                userId);
    }

    @Override
    public Optional<GlobalContext> load(String userId) {
        log.debug("加载全局上下文，用户 ID: {}", userId);

        // 首先检查缓存
        GlobalContext cached = cache.get(userId);
        if (cached != null) {
            log.debug("从缓存加载全局上下文，用户 ID: {}", userId);
            return Optional.of(cached);
        }

        String sql = "SELECT context_data FROM global_contexts WHERE user_id = ?";
        try {
            List<String> results = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("context_data"), userId);

            if (results.isEmpty()) {
                log.debug("未找到用户 ID 的全局上下文: {}", userId);
                return Optional.empty();
            }

            String contextData = results.get(0);
            GlobalContext context = objectMapper.readValue(contextData, GlobalContext.class);

            // 加载到缓存
            cache.put(userId, context);

            log.debug("全局上下文加载成功，用户 ID: {}", userId);
            return Optional.of(context);

        } catch (Exception e) {
            log.error("加载全局上下文失败，用户 ID: {}", userId, e);
            return Optional.empty();
        }
    }

    @Override
    public void delete(String userId) {
        log.debug("删除全局上下文，用户 ID: {}", userId);

        String sql = "DELETE FROM global_contexts WHERE user_id = ?";
        jdbcTemplate.update(sql, userId);

        // 从缓存中移除
        cache.remove(userId);

        log.debug("全局上下文删除成功，用户 ID: {}", userId);
    }

    @Override
    public boolean exists(String userId) {
        String sql = "SELECT COUNT(*) FROM global_contexts WHERE user_id = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null && count > 0;
    }

    @Override
    public List<String> getAllUserIds() {
        String sql = "SELECT user_id FROM global_contexts";
        return jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("user_id"));
    }

    @Override
    public void saveHistory(String userId, GlobalContext context, String contextData) {
        String sql = """
            INSERT INTO global_context_history (user_id, context_data, version)
            VALUES (?, ?, ?)
            """;

        jdbcTemplate.update(sql, userId, contextData, context.getVersion());

        log.debug("历史版本保存成功，用户 ID: {}, 版本: {}", userId, context.getVersion());
    }

    @Override
    public List<GlobalContext> getHistory(String userId, Long version) {
        String sql = """
            SELECT context_data FROM global_context_history
            WHERE user_id = ? AND version <= ?
            ORDER BY version DESC
            LIMIT 10
            """;

        try {
            return jdbcTemplate.query(sql, (rs, rowNum) -> {
                try {
                    String contextData = rs.getString("context_data");
                    return objectMapper.readValue(contextData, GlobalContext.class);
                } catch (Exception e) {
                    log.error("反序列化历史上下文失败", e);
                    return null;
                }
            }, userId, version);
        } catch (Exception e) {
            log.error("获取历史版本失败，用户 ID: {}", userId, e);
            return List.of();
        }
    }

    @Override
    public void cleanupHistory(String userId) {
        String sql = "DELETE FROM global_context_history WHERE user_id = ?";
        jdbcTemplate.update(sql, userId);

        log.debug("历史版本清理完成，用户 ID: {}", userId);
    }

    @Override
    public String getBackendName() {
        return "sqlite";
    }

    /**
     * 上下文持久化异常
     */
    public static class ContextPersisterException extends RuntimeException {
        public ContextPersisterException(String message) {
            super(message);
        }

        public ContextPersisterException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
