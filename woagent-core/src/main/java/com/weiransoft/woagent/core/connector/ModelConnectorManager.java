package com.weiransoft.woagent.core.connector;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型对接方式管理器
 * 负责管理模型对接方式的注册、获取和生命周期
 */
@Component
public class ModelConnectorManager {

    private final Map<String, ModelConnector> connectors = new ConcurrentHashMap<>();

    /**
     * 注册模型对接方式
     * @param connector 模型对接方式
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Registering model connector",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Boolean> registerConnector(ModelConnector connector) {
        connectors.put(connector.getConnectorName(), connector);
        return Mono.just(true);
    }

    /**
     * 注销模型对接方式
     * @param connectorName 对接方式名称
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Unregistering model connector",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Boolean> unregisterConnector(String connectorName) {
        connectors.remove(connectorName);
        return Mono.just(true);
    }

    /**
     * 获取模型对接方式
     * @param connectorName 对接方式名称
     * @return 模型对接方式
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting model connector",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<ModelConnector> getConnector(String connectorName) {
        return Mono.justOrEmpty(connectors.get(connectorName));
    }

    /**
     * 获取所有模型对接方式
     * @return 模型对接方式映射
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting all model connectors",
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Map<String, ModelConnector>> getAllConnectors() {
        return Mono.just(connectors);
    }

    /**
     * 检查模型对接方式是否存在
     * @param connectorName 对接方式名称
     * @return 是否存在
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Checking if model connector exists",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Boolean> exists(String connectorName) {
        return Mono.just(connectors.containsKey(connectorName));
    }
}
