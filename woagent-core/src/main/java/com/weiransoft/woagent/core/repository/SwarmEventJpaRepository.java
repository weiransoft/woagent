package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SwarmEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * Swarm 事件数据访问接口
 */
@Repository
public interface SwarmEventJpaRepository extends JpaRepository<SwarmEventEntity, String> {

    /**
     * 根据运行 ID 查询事件
     */
    List<SwarmEventEntity> findByRunId(String runId);

    /**
     * 根据运行 ID 按时间排序查询事件
     */
    @Query("SELECT e FROM SwarmEventEntity e WHERE e.runId = :runId ORDER BY e.timestamp ASC")
    List<SwarmEventEntity> findByRunIdOrderByTimestamp(@Param("runId") String runId);

    /**
     * 根据运行 ID 和事件类型查询事件
     */
    List<SwarmEventEntity> findByRunIdAndKind(String runId, String kind);

    /**
     * 根据事件类型查询事件
     */
    List<SwarmEventEntity> findByKind(String kind);

    /**
     * 根据时间范围查询事件
     */
    List<SwarmEventEntity> findByTimestampBetween(Instant start, Instant end);

    /**
     * 查询最近的事件
     */
    @Query(value = "SELECT e FROM SwarmEventEntity e ORDER BY e.timestamp DESC LIMIT :limit")
    List<SwarmEventEntity> findRecentEvents(@Param("limit") int limit);

    /**
     * 根据运行 ID 删除所有事件
     */
    void deleteByRunId(String runId);

    /**
     * 统计运行的事件数量
     */
    long countByRunId(String runId);
}
