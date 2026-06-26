package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.soul.Soul;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Optional;

/**
 * Soul Repository 接口
 * 定义 Soul 数据持久化的核心方法
 * 
 * 功能特性：
 * - CRUD 操作：创建、读取、更新、删除
 * - 查询操作：按条件查询 Soul
 * - 响应式支持：使用 Reactor 实现异步操作
 * 
 * 使用场景：
 * - SoulManager 管理 Soul 的生命周期
 * - SoulEngine 查询和更新 Soul 配置
 * - 应用启动时加载预设 Soul
 * 
 * 示例：
 * <pre>
 * SoulRepository repository = new SoulRepositoryImpl();
 * 
 * // 创建 Soul
 * Soul soul = new Soul();
 * repository.save(soul).subscribe();
 * 
 * // 查询 Soul
 * repository.findById("soul-123").subscribe(s -> {
 *     System.out.println("Found soul: " + s.getSoulId());
 * });
 * 
 * // 更新 Soul
 * soul.setActive(false);
 * repository.save(soul).subscribe();
 * 
 * // 删除 Soul
 * repository.deleteById("soul-123").subscribe();
 * </pre>
 */
public interface SoulRepository {

    /**
     * 保存或更新 Soul
     * 
     * @param soul Soul 实例
     * @return 保存后的 Soul 实例
     */
    Mono<Soul> save(Soul soul);

    /**
     * 根据 ID 查询 Soul
     * 
     * @param soulId Soul ID
     * @return Soul 实例，如果不存在返回空 Mono
     */
    Mono<Soul> findById(String soulId);

    /**
     * 查询所有 Soul
     * 
     * @return Soul 流
     */
    Flux<Soul> findAll();

    /**
     * 根据预设类型查询 Soul
     * 
     * @param preset 预设类型
     * @return Soul 流
     */
    Flux<Soul> findByPreset(com.weiransoft.woagent.core.soul.SoulPreset preset);

    /**
     * 查询激活的 Soul
     * 
     * @return Soul 流
     */
    Flux<Soul> findActive();

    /**
     * 根据 ID 删除 Soul
     * 
     * @param soulId Soul ID
     * @return 删除结果，成功返回 true
     */
    Mono<Boolean> deleteById(String soulId);

    /**
     * 删除所有 Soul
     * 
     * @return 删除结果
     */
    Mono<Void> deleteAll();

    /**
     * 检查 Soul 是否存在
     * 
     * @param soulId Soul ID
     * @return 如果存在返回 true
     */
    Mono<Boolean> existsById(String soulId);

    /**
     * 统计 Soul 数量
     * 
     * @return Soul 数量
     */
    Mono<Long> count();
}
