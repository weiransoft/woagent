package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ClockEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * 时钟事件数据访问接口
 */
@Repository
public interface ClockEventRepository extends JpaRepository<ClockEvent, String> {

    /**
     * 根据状态查找事件
     */
    List<ClockEvent> findByStatus(String status);

    /**
     * 根据工作空间ID查找事件
     */
    List<ClockEvent> findByWorkspaceId(String workspaceId);

    /**
     * 根据事件类型查找事件
     */
    List<ClockEvent> findByEventType(String eventType);

    /**
     * 查找需要执行的事件（状态为PENDING且下次执行时间已到）
     */
    List<ClockEvent> findByStatusAndNextRunAtBefore(String status, Instant time);

    /**
     * 根据目标类型和目标ID查找事件
     */
    List<ClockEvent> findByTargetTypeAndTargetId(String targetType, String targetId);
}
