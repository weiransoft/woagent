package com.weiransoft.woagent.core.context.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 上下文后端工厂
 * 管理和提供不同的上下文后端实现
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Component
public class ContextBackendFactory {

    private static final Logger log = LoggerFactory.getLogger(ContextBackendFactory.class);

    /**
     * 默认后端名称
     */
    private static final String DEFAULT_BACKEND = "sqlite";

    /**
     * 所有可用的后端
     */
    @Autowired(required = false)
    private List<ContextBackend> backends;

    /**
     * 默认后端
     */
    private ContextBackend defaultBackend;

    /**
     * 初始化默认后端
     */
    public void init() {
        if (backends != null && !backends.isEmpty()) {
            // 查找默认后端
            defaultBackend = backends.stream()
                    .filter(backend -> backend.getBackendName().equals(DEFAULT_BACKEND))
                    .findFirst()
                    .orElse(backends.get(0));

            log.info("上下文后端工厂初始化完成，默认后端：{}", defaultBackend.getBackendName());
        } else {
            log.warn("未找到任何上下文后端实现");
        }
    }

    /**
     * 获取默认后端
     * 
     * @return 默认后端
     */
    public ContextBackend getDefaultBackend() {
        if (defaultBackend == null) {
            init();
        }
        return defaultBackend;
    }

    /**
     * 根据名称获取后端
     * 
     * @param backendName 后端名称
     * @return 后端实例，不存在则返回 Optional.empty()
     */
    public Optional<ContextBackend> getBackend(String backendName) {
        if (backends == null) {
            return Optional.empty();
        }

        return backends.stream()
                .filter(backend -> backend.getBackendName().equals(backendName))
                .findFirst();
    }

    /**
     * 获取所有可用的后端
     * 
     * @return 后端列表
     */
    public List<ContextBackend> getAllBackends() {
        return backends != null ? backends : List.of();
    }

    /**
     * 注册后端
     * 
     * @param backend 后端实例
     */
    public void registerBackend(ContextBackend backend) {
        if (backends == null) {
            backends = List.of(backend);
        } else {
            ((java.util.ArrayList<ContextBackend>) backends).add(backend);
        }
        log.info("注册新的上下文后端：{}", backend.getBackendName());
    }

    /**
     * 获取默认后端名称
     * 
     * @return 默认后端名称
     */
    public String getDefaultBackendName() {
        return DEFAULT_BACKEND;
    }
}
