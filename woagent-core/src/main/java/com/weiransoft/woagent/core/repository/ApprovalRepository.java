package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ApprovalEntity;
import com.weiransoft.woagent.core.entity.ApprovalHistoryEntity;
import com.weiransoft.woagent.core.entity.ApprovalPolicyEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 审批仓库接口
 */
public interface ApprovalRepository {

    // 审批请求相关
    Mono<ApprovalEntity> save(ApprovalEntity entity);
    Mono<ApprovalEntity> findById(String id);
    Flux<ApprovalEntity> findByStatus(String status);
    Flux<ApprovalEntity> findByRequesterId(String requesterId);
    Flux<ApprovalEntity> findByCategory(String category);
    Flux<ApprovalEntity> findByTargetId(String targetId);
    Mono<Long> countByStatus(String status);
    Mono<Boolean> update(ApprovalEntity entity);
    Mono<Boolean> delete(String id);

    // 审批历史相关
    Mono<ApprovalHistoryEntity> saveHistory(ApprovalHistoryEntity entity);
    Flux<ApprovalHistoryEntity> findHistoryByApprovalId(String approvalId);

    // 审批策略相关
    Mono<ApprovalPolicyEntity> findPolicyByCategory(String category);
    Flux<ApprovalPolicyEntity> findAllPolicies();
    Mono<ApprovalPolicyEntity> savePolicy(ApprovalPolicyEntity entity);
    Mono<Boolean> updatePolicy(ApprovalPolicyEntity entity);

    // 统计相关
    Mono<Long> countTotal();
    Mono<Long> countByCategory(String category);
    Mono<Long> countByRiskLevel(String riskLevel);
}
