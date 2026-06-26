package com.weiransoft.woagent.app.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

/**
 * OpenTelemetry 配置类 (2026-06-10 启用)
 *
 * 修复: P2 改进项 - 在 woagent-app 启用 OpenTelemetry, 提供分布式追踪能力
 *
 * 启用条件:
 * - woagent.observability.otel.enabled=true (默认 true)
 * - OTLP endpoint 通过 woagent.observability.otel.endpoint 配置
 * - 关闭时回退到 NoOp 实现, 不会影响应用启动
 *
 * 核心特性:
 * 1. OTLP gRPC 导出器: 通过 gRPC 协议将 trace 导出到 OpenTelemetry Collector / Jaeger / Tempo
 * 2. W3C TraceContext 传播: 与 OpenTelemetry 标准兼容
 * 3. 服务资源标识: 自动添加 service.name, service.version, deployment.environment
 * 4. 批处理 Span 处理器: 减少网络开销, 提高吞吐量
 * 5. 主 OpenTelemetry Bean: 替换默认的 NoOp 实现
 *
 * 关联文档:
 * - docs/prd/observability_module_prd.md
 * - docs/implementation/observability-analysis-implementation-progress.md
 */
@Configuration
public class OpenTelemetryConfig {

    private static final Logger logger = LoggerFactory.getLogger(OpenTelemetryConfig.class);

    /**
     * 服务名称, 用于在 Trace 系统中标识本服务
     */
    @Value("${spring.application.name:WoAgent}")
    private String serviceName;

    /**
     * 服务版本, 用于在 Trace 系统中标识本服务版本
     */
    @Value("${woagent.observability.otel.service-version:1.0.0}")
    private String serviceVersion;

    /**
     * 部署环境, 用于在 Trace 系统中区分 dev / production
     */
    @Value("${spring.profiles.active:dev}")
    private String deploymentEnvironment;

    /**
     * OTLP gRPC endpoint, 用于将 trace 导出到 collector
     * 默认为 localhost:4317 (OpenTelemetry Collector 默认 gRPC 端口)
     */
    @Value("${woagent.observability.otel.endpoint:http://localhost:4317}")
    private String otlpEndpoint;

    /**
     * 是否启用 OpenTelemetry
     * 设为 false 时回退到 NoOp, 不会影响应用启动
     */
    @Value("${woagent.observability.otel.enabled:true}")
    private boolean otelEnabled;

    /**
     * 配置 OpenTelemetry SDK (主 Bean)
     *
     * 重要: 标记为 @Primary, 覆盖 OpenTelemetry API 默认的 NoOp 实现
     * 当 otel.enabled=false 时, 此 Bean 返回 NoOp 风格的实现
     *
     * @return OpenTelemetry 实例
     */
    @Bean
    @Primary
    @ConditionalOnProperty(name = "woagent.observability.otel.enabled", havingValue = "true", matchIfMissing = true)
    public OpenTelemetry openTelemetry() {
        logger.info("[OpenTelemetry] 初始化 SDK: service={}, version={}, env={}, endpoint={}",
                serviceName, serviceVersion, deploymentEnvironment, otlpEndpoint);

        try {
            // 1. 构造服务资源属性, 用于在 Trace 后端标识服务
            Resource serviceResource = Resource.getDefault().merge(
                    Resource.create(Attributes.builder()
                            .put("service.name", serviceName)
                            .put("service.version", serviceVersion)
                            .put("deployment.environment", deploymentEnvironment)
                            .build())
            );

            // 2. 构造 OTLP gRPC 导出器
            // 注意: gRPC 端点必须去除协议前缀, 仅保留 host:port
            String grpcEndpoint = normalizeGrpcEndpoint(otlpEndpoint);
            OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
                    .setEndpoint(grpcEndpoint)
                    .setTimeout(Duration.ofSeconds(10))
                    .build();

            // 3. 构造批处理 Span 处理器 (平衡实时性与吞吐)
            BatchSpanProcessor spanProcessor = BatchSpanProcessor.builder(spanExporter)
                    .setMaxQueueSize(2048)
                    .setMaxExportBatchSize(512)
                    .setScheduleDelay(Duration.ofSeconds(5))
                    .build();

            // 4. 构造 TracerProvider
            SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
                    .addSpanProcessor(spanProcessor)
                    .setResource(serviceResource)
                    .build();

            // 5. 构造 OpenTelemetry SDK
            OpenTelemetrySdk sdk = OpenTelemetrySdk.builder()
                    .setTracerProvider(tracerProvider)
                    .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                    .build();

            // 6. 注册 JVM 关闭钩子, 确保优雅关闭时刷新缓冲区
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("[OpenTelemetry] 应用关闭, 刷新并关闭 SDK");
                tracerProvider.close();
            }, "otel-shutdown-hook"));

            logger.info("[OpenTelemetry] SDK 初始化成功, 已配置 OTLP gRPC 导出器");
            return sdk;
        } catch (Throwable t) {
            // 防御性编程: OTel 初始化失败不应阻止应用启动
            logger.error("[OpenTelemetry] SDK 初始化失败, 回退到 NoOp: {}", t.getMessage(), t);
            return OpenTelemetry.noop();
        }
    }

    /**
     * 当 otel.enabled=false 时, 提供 NoOp 风格的 OpenTelemetry 实例
     * 避免 @Autowired OpenTelemetry 失败
     */
    @Bean
    @ConditionalOnProperty(name = "woagent.observability.otel.enabled", havingValue = "false")
    public OpenTelemetry noopOpenTelemetry() {
        logger.info("[OpenTelemetry] 已禁用, 使用 NoOp 实现");
        return OpenTelemetry.noop();
    }

    /**
     * Tracer Bean, 用于在业务代码中创建 Span
     * 调用示例: Tracer tracer; tracer.spanBuilder("my-operation").startSpan();
     *
     * @param openTelemetry OpenTelemetry SDK 实例
     * @return Tracer 实例
     */
    @Bean
    public Tracer tracer(OpenTelemetry openTelemetry) {
        return openTelemetry.getTracer("com.weiransoft.woagent", serviceVersion);
    }

    /**
     * 标准化 gRPC endpoint
     * OpenTelemetry Java SDK 的 OTLP gRPC exporter 仅接受 host:port 格式,
     * 因此需要去除 http:// / https:// 前缀
     *
     * @param endpoint 原始 endpoint
     * @return 标准化后的 endpoint
     */
    private String normalizeGrpcEndpoint(String endpoint) {
        if (endpoint == null) {
            return "http://localhost:4317";
        }
        String normalized = endpoint.trim();
        if (normalized.startsWith("http://")) {
            normalized = normalized.substring("http://".length());
        } else if (normalized.startsWith("https://")) {
            normalized = normalized.substring("https://".length());
        }
        return normalized;
    }
}
