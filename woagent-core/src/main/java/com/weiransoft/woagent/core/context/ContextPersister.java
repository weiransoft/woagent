package com.weiransoft.woagent.core.context;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 上下文持久化器
 * 使用 SQLite 存储全局上下文，支持系统重启后恢复
 * 
 * 核心功能：
 * 1. 全局上下文持久化存储
 * 2. 上下文快照管理
 * 3. 上下文版本历史
 * 4. 自动加载和保存
 */
@Component
public class ContextPersister {

    private static final Logger log = LoggerFactory.getLogger(ContextPersister.class);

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
        log.info("初始化上下文持久化表");
        
        String createTableSQL = """
            CREATE TABLE IF NOT EXISTS global_contexts (
                user_id VARCHAR(255) PRIMARY KEY,
                context_data TEXT NOT NULL,
                version BIGINT NOT NULL,
                last_updated TIMESTAMP NOT NULL,
                created_at TIMESTAMP NOT NULL
            )
        """;
        
        String createHistoryTableSQL = """
            CREATE TABLE IF NOT EXISTS global_context_history (
                id BIGINT PRIMARY KEY AUTO_INCREMENT,
                user_id VARCHAR(255) NOT NULL,
                context_data TEXT NOT NULL,
                version BIGINT NOT NULL,
                created_at TIMESTAMP NOT NULL
            )
        """;
        
        String createIndexSQL = """
            CREATE INDEX IF NOT EXISTS idx_context_history_user 
            ON global_context_history(user_id)
        """;

        try {
            jdbcTemplate.execute(createTableSQL);
            jdbcTemplate.execute(createHistoryTableSQL);
            jdbcTemplate.execute(createIndexSQL);
        } catch (Exception e) {
            log.warn("索引创建失败（可能已存在）: {}", e.getMessage());
        }
        
        log.info("上下文持久化表初始化完成");
    }

    /**
     * 保存全局上下文
     * 
     * @param userId 用户 ID
     * @param context 全局上下文
     */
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
     * 加载全局上下文
     * 
     * @param userId 用户 ID
     * @return 全局上下文（如果不存在则返回 null）
     */
    public GlobalContext load(String userId) {
        log.debug("加载全局上下文，用户 ID: {}", userId);
        
        // 先尝试从缓存加载
        GlobalContext cached = cache.get(userId);
        if (cached != null) {
            log.debug("从缓存加载全局上下文，用户 ID: {}", userId);
            return cached;
        }
        
        // 从数据库加载
        String sql = """
            SELECT context_data, version, last_updated 
            FROM global_contexts 
            WHERE user_id = ?
        """;
        
        try {
            GlobalContext context = jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> {
                    String contextData = rs.getString("context_data");
                    try {
                        GlobalContext ctx = objectMapper.readValue(contextData, GlobalContext.class);
                        ctx.setVersion(rs.getLong("version"));
                        ctx.setLastUpdatedAt(rs.getTimestamp("last_updated").toInstant());
                        return ctx;
                    } catch (JsonProcessingException e) {
                        log.error("反序列化全局上下文失败，用户 ID: {}", userId, e);
                        throw new ContextPersisterException("反序列化全局上下文失败", e);
                    }
                },
                userId
            );
            
            if (context != null) {
                // 更新缓存
                cache.put(userId, context);
                log.debug("从数据库加载全局上下文成功，用户 ID: {}", userId);
            }
            
            return context;
            
        } catch (Exception e) {
            if (e instanceof ContextPersisterException) {
                throw (ContextPersisterException) e;
            }
            log.error("加载全局上下文失败，用户 ID: {}", userId, e);
            return null;
        }
    }

    /**
     * 删除全局上下文
     * 
     * @param userId 用户 ID
     */
    public void delete(String userId) {
        log.info("删除全局上下文，用户 ID: {}", userId);
        
        String sql = "DELETE FROM global_contexts WHERE user_id = ?";
        jdbcTemplate.update(sql, userId);
        
        // 清除缓存
        cache.remove(userId);
        
        log.debug("全局上下文删除成功，用户 ID: {}", userId);
    }

    /**
     * 检查全局上下文是否存在
     * 
     * @param userId 用户 ID
     * @return 是否存在
     */
    public boolean exists(String userId) {
        String sql = "SELECT COUNT(*) FROM global_contexts WHERE user_id = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, userId);
        return count != null && count > 0;
    }

    /**
     * 获取所有用户 ID
     * 
     * @return 用户 ID 列表
     */
    public java.util.List<String> getAllUserIds() {
        String sql = "SELECT user_id FROM global_contexts";
        return jdbcTemplate.queryForList(sql, String.class);
    }

    /**
     * 获取上下文历史版本
     * 
     * @param userId 用户 ID
     * @param version 版本号（可选，如果为 null 则返回所有版本）
     * @return 历史版本列表
     */
    public java.util.List<GlobalContext> getHistory(String userId, Long version) {
        log.debug("获取上下文历史，用户 ID: {}, 版本：{}", userId, version);
        
        String sql;
        Object[] params;
        
        if (version != null) {
            sql = """
                SELECT context_data, version, created_at 
                FROM global_context_history 
                WHERE user_id = ? AND version = ?
                ORDER BY created_at DESC
            """;
            params = new Object[]{userId, version};
        } else {
            sql = """
                SELECT context_data, version, created_at 
                FROM global_context_history 
                WHERE user_id = ?
                ORDER BY version DESC, created_at DESC
            """;
            params = new Object[]{userId};
        }
        
        try {
            return jdbcTemplate.query(sql, (rs, rowNum) -> {
                String contextData = rs.getString("context_data");
                try {
                    GlobalContext context = objectMapper.readValue(contextData, GlobalContext.class);
                    context.setVersion(rs.getLong("version"));
                    context.setLastUpdatedAt(rs.getTimestamp("created_at").toInstant());
                    return context;
                } catch (JsonProcessingException e) {
                    log.error("反序列化上下文历史失败，用户 ID: {}", userId, e);
                    throw new ContextPersisterException("反序列化上下文历史失败", e);
                }
            }, params);
            
        } catch (Exception e) {
            log.error("获取上下文历史失败，用户 ID: {}", userId, e);
            throw new ContextPersisterException("获取上下文历史失败", e);
        }
    }

    /**
     * 回滚到指定版本
     * 
     * @param userId 用户 ID
     * @param version 目标版本号
     * @return 回滚后的上下文
     */
    public GlobalContext rollbackToVersion(String userId, long version) {
        log.info("回滚全局上下文，用户 ID: {}, 目标版本：{}", userId, version);
        
        // 从历史中查找目标版本
        String sql = """
            SELECT context_data, created_at 
            FROM global_context_history 
            WHERE user_id = ? AND version = ?
            ORDER BY created_at DESC 
            LIMIT 1
        """;
        
        try {
            GlobalContext context = jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                String contextData = rs.getString("context_data");
                try {
                    GlobalContext ctx = objectMapper.readValue(contextData, GlobalContext.class);
                    ctx.setVersion(version);
                    ctx.setLastUpdatedAt(rs.getTimestamp("created_at").toInstant());
                    return ctx;
                } catch (JsonProcessingException e) {
                    log.error("反序列化历史版本失败，用户 ID: {}, 版本：{}", userId, version, e);
                    throw new ContextPersisterException("反序列化历史版本失败", e);
                }
            }, userId, version);
            
            if (context == null) {
                throw new ContextPersisterException("未找到指定的历史版本");
            }
            
            // 保存回滚后的上下文
            save(userId, context);
            
            log.info("全局上下文回滚成功，用户 ID: {}, 版本：{}", userId, version);
            return context;
            
        } catch (ContextPersisterException e) {
            throw e;
        } catch (Exception e) {
            log.error("回滚全局上下文失败，用户 ID: {}, 版本：{}", userId, version, e);
            throw new ContextPersisterException("回滚全局上下文失败", e);
        }
    }

    /**
     * 清理过期的历史版本
     * 只保留最近的 100 个版本
     * 
     * @param userId 用户 ID
     */
    public void cleanupHistory(String userId) {
        log.debug("清理过期的历史版本，用户 ID: {}", userId);
        
        String sql = """
            DELETE FROM global_context_history 
            WHERE user_id = ? AND id NOT IN (
                SELECT id FROM (
                    SELECT id FROM global_context_history 
                    WHERE user_id = ? 
                    ORDER BY version DESC, created_at DESC 
                    LIMIT 100
                ) recent
            )
        """;
        
        jdbcTemplate.update(sql, userId, userId);
        
        log.debug("历史版本清理完成，用户 ID: {}", userId);
    }

    /**
     * 清空所有缓存
     */
    public void clearCache() {
        log.info("清空上下文缓存");
        cache.clear();
    }

    /**
     * 从缓存加载（不查询数据库）
     * 
     * @param userId 用户 ID
     * @return Optional 包含缓存的上下文
     */
    public Optional<GlobalContext> loadFromCache(String userId) {
        return Optional.ofNullable(cache.get(userId));
    }

    /**
     * 插入新记录
     */
    private void insert(String userId, GlobalContext context, String contextData) {
        String sql = """
            INSERT INTO global_contexts (user_id, context_data, version, last_updated, created_at)
            VALUES (?, ?, ?, ?, ?)
        """;
        
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update(sql, userId, contextData, context.getVersion(), now, now);
    }

    /**
     * 更新现有记录
     */
    private void update(String userId, GlobalContext context, String contextData) {
        String sql = """
            UPDATE global_contexts 
            SET context_data = ?, version = ?, last_updated = ?
            WHERE user_id = ?
        """;
        
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update(sql, contextData, context.getVersion(), now, userId);
    }

    /**
     * 保存历史记录
     */
    private void saveHistory(String userId, GlobalContext context, String contextData) {
        String sql = """
            INSERT INTO global_context_history (user_id, context_data, version, created_at)
            VALUES (?, ?, ?, ?)
        """;
        
        jdbcTemplate.update(sql, userId, contextData, context.getVersion(), 
                           Timestamp.from(Instant.now()));
        
        log.debug("保存历史版本，用户 ID: {}, 版本：{}", userId, context.getVersion());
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
