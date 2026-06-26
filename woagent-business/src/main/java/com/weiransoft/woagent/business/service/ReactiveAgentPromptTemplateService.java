package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import com.weiransoft.woagent.core.entity.r2dbc.AgentPromptTemplateEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveAgentPromptTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * Agent Prompt 模板响应式服务
 * 在高频写路径上提供非阻塞访问能力
 *
 * 关键场景：
 * - findActiveByRoleType：高频读路径，每次 Agent 创建时调用
 * - activateNewVersion：事务性版本切换，先停用全部旧版本，再激活新版本
 */
@Service
@ConditionalOnBean(ReactiveAgentPromptTemplateRepository.class)
public class ReactiveAgentPromptTemplateService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveAgentPromptTemplateService.class);

    private final ReactiveAgentPromptTemplateRepository reactiveRepository;

    /**
     * 构造函数
     *
     * @param reactiveRepository R2DBC 仓库
     */
    public ReactiveAgentPromptTemplateService(ReactiveAgentPromptTemplateRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 保存模板
     *
     * @param template 模板实体
     * @return 保存后的实体
     */
    public Mono<AgentPromptTemplateEntity> save(AgentPromptTemplateEntity template) {
        if (template == null) {
            return Mono.error(new IllegalArgumentException("template must not be null"));
        }
        return Mono.fromCallable(() -> prepareForPersist(template))
                .map(AgentPromptTemplateEntityR2dbc::fromJpa)
                .doOnNext(AgentPromptTemplateEntityR2dbc::applyAuditTimestamps)
                .flatMap(reactiveRepository::save)
                .map(AgentPromptTemplateEntityR2dbc::toJpa)
                .doOnSuccess(saved -> {
                    if (saved != null) {
                        logger.debug("保存模板: id={}, roleType={}, version={}",
                                saved.getId(), saved.getRoleType(), saved.getVersion());
                    }
                })
                .doOnError(error -> logger.error("保存模板失败: {}", error.getMessage(), error));
    }

    /**
     * 准备持久化实体（防御性克隆 + ID 注入）
     *
     * @param source 原始模板实体
     * @return 准备写入数据库的实体副本
     */
    private AgentPromptTemplateEntity prepareForPersist(AgentPromptTemplateEntity source) {
        AgentPromptTemplateEntity copy = cloneTemplate(source);
        if (copy.getId() == null || copy.getId().isEmpty()) {
            copy.setId(UUID.randomUUID().toString());
        }
        return copy;
    }

    /**
     * 深拷贝 AgentPromptTemplateEntity 实体
     *
     * @param source 原始实体
     * @return 实体副本
     */
    private AgentPromptTemplateEntity cloneTemplate(AgentPromptTemplateEntity source) {
        AgentPromptTemplateEntity copy = new AgentPromptTemplateEntity();
        copy.setId(source.getId());
        copy.setRoleType(source.getRoleType());
        copy.setRoleGoal(source.getRoleGoal());
        copy.setTemplateContent(source.getTemplateContent());
        copy.setVersion(source.getVersion());
        copy.setActive(source.isActive());
        copy.setTemplateType(source.getTemplateType());
        copy.setTaskRequirement(source.getTaskRequirement());
        copy.setCapabilities(source.getCapabilities());
        copy.setExamples(source.getExamples());
        copy.setConstraints(source.getConstraints());
        copy.setOutputFormat(source.getOutputFormat());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        copy.setRemark(source.getRemark());
        return copy;
    }

    /**
     * 根据 ID 查询模板
     *
     * @param id 模板 ID
     * @return 模板实体
     */
    public Mono<AgentPromptTemplateEntity> findById(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.findById(id)
                .map(AgentPromptTemplateEntityR2dbc::toJpa)
                .doOnNext(t -> logger.debug("查询模板: id={}", id))
                .doOnError(error -> logger.error("查询模板失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 查询指定角色类型当前激活的最新版本模板
     * 高频读路径
     *
     * @param roleType 角色类型
     * @return 激活的模板（可能为空）
     */
    public Mono<AgentPromptTemplateEntity> findActiveByRoleType(String roleType) {
        if (roleType == null || roleType.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType must not be null or empty"));
        }
        return reactiveRepository.findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc(roleType)
                .map(AgentPromptTemplateEntityR2dbc::toJpa)
                .doOnNext(t -> logger.debug("查询激活模板: roleType={}, version={}", roleType,
                        t != null ? t.getVersion() : "null"));
    }

    /**
     * 根据角色类型按版本倒序查询历史版本
     *
     * @param roleType 角色类型
     * @return 模板列表
     */
    public Flux<AgentPromptTemplateEntity> findByRoleTypeOrderByVersionDesc(String roleType) {
        if (roleType == null || roleType.isEmpty()) {
            return Flux.error(new IllegalArgumentException("roleType must not be null or empty"));
        }
        return reactiveRepository.findByRoleTypeOrderByVersionDesc(roleType)
                .map(AgentPromptTemplateEntityR2dbc::toJpa);
    }

    /**
     * 根据角色类型与版本号查询指定版本
     *
     * @param roleType 角色类型
     * @param version  版本号
     * @return 模板（可能为空）
     */
    public Mono<AgentPromptTemplateEntity> findByRoleTypeAndVersion(String roleType, String version) {
        if (roleType == null || roleType.isEmpty() || version == null || version.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType and version must not be null or empty"));
        }
        return reactiveRepository.findByRoleTypeAndVersion(roleType, version)
                .map(AgentPromptTemplateEntityR2dbc::toJpa);
    }

    /**
     * 多条件搜索模板
     *
     * @param roleType     角色类型（可空）
     * @param templateType 模板类型（可空）
     * @param isActive     是否激活（可空）
     * @param page         页码（0-based）
     * @param size         每页条数
     * @return 模板列表
     */
    public Flux<AgentPromptTemplateEntity> searchTemplates(String roleType, String templateType,
                                                           Boolean isActive, int page, int size) {
        if (page < 0) {
            return Flux.error(new IllegalArgumentException("page must be >= 0"));
        }
        if (size <= 0) {
            return Flux.error(new IllegalArgumentException("size must be > 0"));
        }
        long offset = (long) page * size;
        return reactiveRepository.searchTemplates(roleType, templateType, isActive, size, offset)
                .map(AgentPromptTemplateEntityR2dbc::toJpa);
    }

    /**
     * 停用指定角色类型下的所有激活模板
     *
     * @param roleType 角色类型
     * @return 受影响行数
     */
    public Mono<Long> deactivateAllByRoleType(String roleType) {
        if (roleType == null || roleType.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType must not be null or empty"));
        }
        return reactiveRepository.deactivateAllByRoleType(roleType, Instant.now())
                .doOnSuccess(count -> logger.info("停用角色所有模板: roleType={}, count={}", roleType, count));
    }

    /**
     * 激活指定版本
     *
     * @param newId 新版本模板 ID
     * @return true 表示激活成功
     */
    public Mono<Boolean> activateById(String newId) {
        if (newId == null || newId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("newId must not be null or empty"));
        }
        return reactiveRepository.activateById(newId, Instant.now())
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.info("激活模板: id={}, success={}", newId, success));
    }

    /**
     * 版本切换：停用指定角色的全部激活模板，再激活指定 ID 的模板
     * 在事务内保证版本切换的原子性
     *
     * @param roleType 角色类型
     * @param newId    新版本 ID
     * @return true 表示两步均成功
     */
    @Transactional
    public Mono<Boolean> activateNewVersion(String roleType, String newId) {
        if (roleType == null || roleType.isEmpty() || newId == null || newId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType and newId must not be null or empty"));
        }
        return reactiveRepository.deactivateAllByRoleType(roleType, Instant.now())
                .then(reactiveRepository.activateById(newId, Instant.now()))
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.info("版本切换: roleType={}, newId={}, success={}",
                        roleType, newId, success));
    }

    /**
     * 统计指定角色类型下的模板数量
     *
     * @param roleType 角色类型
     * @return 数量
     */
    public Mono<Long> countByRoleType(String roleType) {
        if (roleType == null || roleType.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType must not be null or empty"));
        }
        return reactiveRepository.countByRoleType(roleType);
    }

    /**
     * 判断指定角色类型下是否存在某种激活状态的模板
     *
     * @param roleType 角色类型
     * @param isActive 是否激活
     * @return 是否存在
     */
    public Mono<Boolean> existsByRoleTypeAndActive(String roleType, boolean isActive) {
        if (roleType == null || roleType.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType must not be null or empty"));
        }
        return Mono.fromSupplier(() -> reactiveRepository.existsByRoleTypeAndIsActive(roleType, isActive));
    }

    /**
     * 创建模板
     *
     * @param roleType     角色类型
     * @param roleGoal     角色目标
     * @param content      模板内容
     * @param version      版本号
     * @param templateType 模板类型
     * @return 保存的模板
     */
    public Mono<AgentPromptTemplateEntity> create(String roleType, String roleGoal, String content,
                                                  String version,
                                                  AgentPromptTemplateEntity.TemplateType templateType) {
        if (roleType == null || roleType.isEmpty() || version == null || version.isEmpty()) {
            return Mono.error(new IllegalArgumentException("roleType and version must not be null or empty"));
        }
        if (templateType == null) {
            return Mono.error(new IllegalArgumentException("templateType must not be null"));
        }
        AgentPromptTemplateEntity tpl = new AgentPromptTemplateEntity();
        tpl.setRoleType(roleType);
        tpl.setRoleGoal(roleGoal);
        tpl.setTemplateContent(content);
        tpl.setVersion(version);
        tpl.setTemplateType(templateType);
        tpl.setActive(true);
        return save(tpl);
    }
}
