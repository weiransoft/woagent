package com.weiransoft.woagent.core.database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.MonoSink;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * 数据库管理器
 */
@Component
public class DatabaseManager {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseManager.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    /**
     * 构造方法
     * @param dataSource 数据源
     */
    public DatabaseManager(DataSource dataSource) {
        this.dataSource = dataSource;
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * 获取数据库连接
     * @return 数据库连接
     */
    public Mono<Connection> getConnection() {
        return Mono.create((MonoSink<Connection> sink) -> {
            try {
                Connection connection = dataSource.getConnection();
                sink.success(connection);
            } catch (SQLException e) {
                sink.error(e);
            }
        });
    }

    /**
     * 执行 SQL 语句
     * @param sql SQL 语句
     * @param args 参数
     * @return 影响行数
     */
    public Mono<Integer> executeUpdate(String sql, Object... args) {
        return Mono.fromCallable(() -> jdbcTemplate.update(sql, args))
                .doOnSuccess(count -> logger.debug("执行更新SQL成功: sql={}, affectedRows={}", sql, count))
                .doOnError(e -> logger.error("执行更新SQL失败: sql={}, error={}", sql, e.getMessage()));
    }

    /**
     * 执行查询
     * @param sql SQL 语句
     * @param args 参数
     * @param rowMapper 行映射器
     * @param <T> 结果类型
     * @return 查询结果，如果没有结果返回 null
     */
    public <T> Mono<T> executeQuery(String sql, DatabaseRowMapper<T> rowMapper, Object... args) {
        return Mono.fromCallable(() -> {
            List<T> results = jdbcTemplate.query(sql, args, (rs, rowNum) -> rowMapper.mapRow(rs));
            return results.isEmpty() ? null : results.get(0);
        })
                .doOnSuccess(result -> logger.debug("执行查询SQL成功: sql={}, result={}", sql, result))
                .doOnError(e -> logger.error("执行查询SQL失败: sql={}, error={}", sql, e.getMessage()));
    }

    /**
     * 执行 Flux 查询
     * @param sql SQL 语句
     * @param rowMapper 行映射器
     * @param args 参数
     * @param <T> 结果类型
     * @return 查询结果
     */
    public <T> Flux<T> executeFluxQuery(String sql, DatabaseRowMapper<T> rowMapper, Object... args) {
        return Flux.create(sink -> {
            try {
                List<T> results = jdbcTemplate.query(sql, args, (rs, rowNum) -> rowMapper.mapRow(rs));
                results.forEach(sink::next);
                sink.complete();
                logger.debug("执行Flux查询SQL成功: sql={}, resultCount={}", sql, results.size());
            } catch (Exception e) {
                logger.error("执行Flux查询SQL失败: sql={}, error={}", sql, e.getMessage());
                sink.error(e);
            }
        });
    }

    /**
     * 执行批量更新
     * @param sql SQL 语句
     * @param batchArgs 批量参数
     * @return 影响行数数组
     */
    public Mono<int[]> executeBatchUpdate(String sql, List<Object[]> batchArgs) {
        return Mono.fromCallable(() -> jdbcTemplate.batchUpdate(sql, batchArgs))
                .doOnSuccess(results -> logger.debug("执行批量更新SQL成功: sql={}, batchCount={}", sql, results.length))
                .doOnError(e -> logger.error("执行批量更新SQL失败: sql={}, error={}", sql, e.getMessage()));
    }

    /**
     * 检查数据库连接
     * @return 是否连接正常
     */
    public Mono<Boolean> checkConnection() {
        return getConnection()
                .flatMap(connection -> {
                    try {
                        connection.close();
                        return Mono.just(true);
                    } catch (SQLException e) {
                        return Mono.just(false);
                    }
                })
                .onErrorReturn(false);
    }

    /**
     * 行映射器接口
     * @param <T> 结果类型
     */
    public interface DatabaseRowMapper<T> {
        T mapRow(java.sql.ResultSet rs) throws SQLException;
    }
}