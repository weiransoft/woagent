package com.weiransoft.woagent.core.security.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 审批请求仓储
 * 负责审批请求的存储和查询
 */
@Repository
public class ApprovalRepository {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalRepository.class);

    /**
     * 审批请求存储（内存存储，实际应该使用数据库）
     */
    private final Map<String, ApprovalRequest> requests;

    /**
     * 用户的审批请求索引
     */
    private final Map<String, List<String>> userRequestIndex;

    /**
     * 构造方法
     */
    public ApprovalRepository() {
        this.requests = new ConcurrentHashMap<>();
        this.userRequestIndex = new ConcurrentHashMap<>();
    }

    /**
     * 保存审批请求
     * 
     * @param request 审批请求
     * @return 保存后的请求
     */
    public Mono<ApprovalRequest> save(ApprovalRequest request) {
        return Mono.fromCallable(() -> {
            logger.debug("保存审批请求：{}", request.getId());
            
            requests.put(request.getId(), request);
            
            // 更新用户索引
            userRequestIndex.computeIfAbsent(request.getUserId(), k -> new ArrayList<>())
                           .add(request.getId());
            
            return request;
        });
    }

    /**
     * 根据 ID 查找审批请求
     * 
     * @param id 审批请求 ID
     * @return 审批请求（如果存在）
     */
    public Mono<ApprovalRequest> findById(String id) {
        return Mono.justOrEmpty(requests.get(id));
    }

    /**
     * 根据用户 ID 查找审批请求
     * 
     * @param userId 用户 ID
     * @return 审批请求列表
     */
    public Mono<List<ApprovalRequest>> findByUserId(String userId) {
        return Mono.fromCallable(() -> {
            List<String> requestIds = userRequestIndex.get(userId);
            if (requestIds == null || requestIds.isEmpty()) {
                return new ArrayList<>();
            }
            
            List<ApprovalRequest> result = new ArrayList<>();
            for (String requestId : requestIds) {
                ApprovalRequest request = requests.get(requestId);
                if (request != null) {
                    result.add(request);
                }
            }
            return result;
        });
    }

    /**
     * 查找待审批的请求
     * 
     * @param userId 用户 ID
     * @return 待审批请求列表
     */
    public Mono<List<ApprovalRequest>> findPendingByUserId(String userId) {
        return findByUserId(userId)
                .map(requests -> {
                    List<ApprovalRequest> pending = new ArrayList<>();
                    for (ApprovalRequest request : requests) {
                        if (request.isPending()) {
                            pending.add(request);
                        }
                    }
                    return pending;
                });
    }

    /**
     * 更新审批请求
     * 
     * @param request 审批请求
     * @return 更新后的请求
     */
    public Mono<ApprovalRequest> update(ApprovalRequest request) {
        return save(request);
    }

    /**
     * 删除审批请求
     * 
     * @param id 审批请求 ID
     * @return 是否删除成功
     */
    public Mono<Boolean> delete(String id) {
        return Mono.fromCallable(() -> {
            ApprovalRequest request = requests.remove(id);
            if (request != null) {
                List<String> userRequests = userRequestIndex.get(request.getUserId());
                if (userRequests != null) {
                    userRequests.remove(id);
                }
                logger.debug("删除审批请求：{}", id);
                return true;
            }
            return false;
        });
    }

    /**
     * 检查用户是否有待审批的请求
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @return 是否有待审批的请求
     */
    public Mono<Boolean> hasPendingRequest(String userId, String toolName) {
        return findPendingByUserId(userId)
                .map(requests -> {
                    for (ApprovalRequest request : requests) {
                        if (request.getToolName().equals(toolName)) {
                            return true;
                        }
                    }
                    return false;
                });
    }

    /**
     * 获取所有待审批的请求
     * 
     * @return 待审批请求列表
     */
    public Mono<List<ApprovalRequest>> findAllPending() {
        return Mono.fromCallable(() -> {
            List<ApprovalRequest> pending = new ArrayList<>();
            for (ApprovalRequest request : requests.values()) {
                if (request.isPending()) {
                    pending.add(request);
                }
            }
            return pending;
        });
    }

    /**
     * 清空所有数据（仅用于测试）
     */
    public void clear() {
        requests.clear();
        userRequestIndex.clear();
        logger.warn("清空所有审批请求数据");
    }
}
