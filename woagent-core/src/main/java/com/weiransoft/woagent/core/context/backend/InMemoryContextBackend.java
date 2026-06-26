package com.weiransoft.woagent.core.context.backend;

import com.weiransoft.woagent.core.context.GlobalContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存上下文后端实现
 * 将上下文存储在内存中，适用于临时会话或测试环境
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Component
public class InMemoryContextBackend implements ContextBackend {

    private static final Logger log = LoggerFactory.getLogger(InMemoryContextBackend.class);

    /**
     * 内存存储
     */
    private final Map<String, GlobalContext> contexts = new ConcurrentHashMap<>();

    /**
     * 历史版本存储
     */
    private final Map<String, List<GlobalContext>> history = new ConcurrentHashMap<>();

    @Override
    public void save(String userId, GlobalContext context) {
        log.debug("保存全局上下文到内存，用户 ID: {}, 版本：{}", userId, context.getVersion());

        contexts.put(userId, context);
        log.debug("全局上下文保存到内存成功，用户 ID: {}", userId);
    }

    @Override
    public Optional<GlobalContext> load(String userId) {
        log.debug("从内存加载全局上下文，用户 ID: {}", userId);

        GlobalContext context = contexts.get(userId);
        if (context != null) {
            log.debug("全局上下文加载成功，用户 ID: {}", userId);
            return Optional.of(context);
        }

        log.debug("未找到用户 ID 的全局上下文: {}", userId);
        return Optional.empty();
    }

    @Override
    public void delete(String userId) {
        log.debug("从内存删除全局上下文，用户 ID: {}", userId);

        contexts.remove(userId);
        history.remove(userId);

        log.debug("全局上下文从内存删除成功，用户 ID: {}", userId);
    }

    @Override
    public boolean exists(String userId) {
        return contexts.containsKey(userId);
    }

    @Override
    public List<String> getAllUserIds() {
        return List.copyOf(contexts.keySet());
    }

    @Override
    public void saveHistory(String userId, GlobalContext context, String contextData) {
        log.debug("保存历史版本到内存，用户 ID: {}, 版本: {}", userId, context.getVersion());
        // 在内存后端中，我们不实际存储历史，只是记录日志
    }

    @Override
    public List<GlobalContext> getHistory(String userId, Long version) {
        log.debug("获取内存历史版本，用户 ID: {}", userId);
        // 内存后端不支持历史版本
        return List.of();
    }

    @Override
    public void cleanupHistory(String userId) {
        log.debug("清理内存历史版本，用户 ID: {}", userId);
        // 内存后端不需要清理历史
    }

    @Override
    public String getBackendName() {
        return "in-memory";
    }
}
