package com.weiransoft.woagent.core.context.backend;

import com.weiransoft.woagent.core.context.GlobalContext;

import java.util.List;
import java.util.Optional;

/**
 * 上下文后端接口
 * 定义上下文持久化的基本操作
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
public interface ContextBackend {
    
    /**
     * 保存全局上下文
     * 
     * @param userId 用户 ID
     * @param context 全局上下文
     */
    void save(String userId, GlobalContext context);
    
    /**
     * 加载全局上下文
     * 
     * @param userId 用户 ID
     * @return 全局上下文，不存在则返回 Optional.empty()
     */
    Optional<GlobalContext> load(String userId);
    
    /**
     * 删除全局上下文
     * 
     * @param userId 用户 ID
     */
    void delete(String userId);
    
    /**
     * 检查上下文是否存在
     * 
     * @param userId 用户 ID
     * @return true 如果存在，否则 false
     */
    boolean exists(String userId);
    
    /**
     * 获取所有用户 ID
     * 
     * @return 所有用户 ID 列表
     */
    List<String> getAllUserIds();
    
    /**
     * 保存上下文历史版本
     * 
     * @param userId 用户 ID
     * @param context 全局上下文
     * @param contextData 序列化后的上下文数据
     */
    void saveHistory(String userId, GlobalContext context, String contextData);
    
    /**
     * 获取历史版本
     * 
     * @param userId 用户 ID
     * @param version 版本号
     * @return 历史版本列表
     */
    List<GlobalContext> getHistory(String userId, Long version);
    
    /**
     * 清理历史版本
     * 
     * @param userId 用户 ID
     */
    void cleanupHistory(String userId);
    
    /**
     * 获取后端名称
     * 
     * @return 后端名称
     */
    String getBackendName();
}
