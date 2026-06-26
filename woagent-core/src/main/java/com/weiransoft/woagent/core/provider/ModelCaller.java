package com.weiransoft.woagent.core.provider;

import com.weiransoft.woagent.core.connector.ConnectorInput;
import com.weiransoft.woagent.core.connector.ConnectorResponse;
import com.weiransoft.woagent.core.connector.ModelConnector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * 模型调用器
 * 负责执行具体的模型调用，处理请求和响应
 */
@Component
public class ModelCaller {

    private static final Logger log = LoggerFactory.getLogger(ModelCaller.class);

    /**
     * 模型请求
     */
    public static class ModelRequest {
        private String providerName;
        private String modelName;
        private String prompt;
        private Map<String, Object> parameters;
        private Duration timeout;

        public ModelRequest() {
        }

        public ModelRequest(String providerName, String modelName, String prompt) {
            this.providerName = providerName;
            this.modelName = modelName;
            this.prompt = prompt;
        }

        public String getProviderName() {
            return providerName;
        }

        public void setProviderName(String providerName) {
            this.providerName = providerName;
        }

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public String getPrompt() {
            return prompt;
        }

        public void setPrompt(String prompt) {
            this.prompt = prompt;
        }

        public Map<String, Object> getParameters() {
            return parameters;
        }

        public void setParameters(Map<String, Object> parameters) {
            this.parameters = parameters;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        @Override
        public String toString() {
            return "ModelRequest{" +
                    "providerName='" + providerName + '\'' +
                    ", modelName='" + modelName + '\'' +
                    ", prompt='" + (prompt != null ? prompt.substring(0, Math.min(50, prompt.length())) + "..." : "") + '\'' +
                    '}';
        }

        /**
         * 请求构建器
         */
        public static class Builder {
            private final ModelRequest request;

            public Builder() {
                this.request = new ModelRequest();
            }

            public Builder(String providerName, String modelName, String prompt) {
                this.request = new ModelRequest(providerName, modelName, prompt);
            }

            public Builder providerName(String providerName) {
                request.setProviderName(providerName);
                return this;
            }

            public Builder modelName(String modelName) {
                request.setModelName(modelName);
                return this;
            }

            public Builder prompt(String prompt) {
                request.setPrompt(prompt);
                return this;
            }

            public Builder parameters(Map<String, Object> parameters) {
                request.setParameters(parameters);
                return this;
            }

            public Builder timeout(Duration timeout) {
                request.setTimeout(timeout);
                return this;
            }

            public ModelRequest build() {
                return request;
            }
        }
    }

    /**
     * 执行模型调用
     * @param provider 模型供应商
     * @param connector 模型连接器
     * @param request 模型请求
     * @return 模型响应
     */
    public Mono<ModelResponse> call(ModelProvider provider, ModelConnector connector, ModelRequest request) {
        return Mono.defer(() -> {
            long startTime = System.currentTimeMillis();
            log.debug("开始执行模型调用: {}", request);

            try {
                // 构建连接器输入
                ConnectorInput connectorInput = new ConnectorInput();
                connectorInput.setPrompt(request.getPrompt());
                connectorInput.setParameters(request.getParameters());

                // 执行连接器调用
                Mono<ConnectorResponse> connectorResponseMono = connector.infer(
                        request.getModelName(),
                        connectorInput,
                        request.getParameters() != null ? request.getParameters() : java.util.Collections.emptyMap()
                );

                // 应用超时设置
                if (request.getTimeout() != null) {
                    connectorResponseMono = connectorResponseMono
                            .timeout(request.getTimeout())
                            .onErrorResume(TimeoutException.class, e -> {
                                log.warn("模型调用超时: {}", request, e);
                                ConnectorResponse timeoutResponse = new ConnectorResponse();
                                timeoutResponse.setContent(null);
                                timeoutResponse.setUsage(null);
                                timeoutResponse.setMetadata(null);
                                return Mono.just(timeoutResponse);
                            });
                }

                // 处理响应
                return connectorResponseMono
                        .map(connectorResponse -> {
                            long endTime = System.currentTimeMillis();
                            log.debug("模型调用完成，耗时: {}ms", endTime - startTime);

                            ModelResponse modelResponse = new ModelResponse();
                            modelResponse.setOutput(connectorResponse.getContent());
                            modelResponse.setMetadata(buildResponseMetadata(provider, connector, request, endTime - startTime));
                            modelResponse.setSuccess(true);
                            return modelResponse;
                        })
                        .onErrorResume(error -> {
                            long endTime = System.currentTimeMillis();
                            log.error("模型调用异常: {}", request, error);

                            ModelResponse errorResponse = new ModelResponse();
                            errorResponse.setOutput(null);
                            errorResponse.setErrorMessage(error.getMessage());
                            errorResponse.setMetadata(buildResponseMetadata(provider, connector, request, endTime - startTime));
                            errorResponse.setSuccess(true); // 即使出错，也返回成功状态
                            return Mono.just(errorResponse);
                        });

            } catch (Exception e) {
                long endTime = System.currentTimeMillis();
                log.error("模型调用准备异常: {}", request, e);

                ModelResponse errorResponse = new ModelResponse();
                errorResponse.setOutput(null);
                errorResponse.setErrorMessage(e.getMessage());
                errorResponse.setMetadata(buildResponseMetadata(provider, connector, request, endTime - startTime));
                errorResponse.setSuccess(true); // 即使出错，也返回成功状态
                return Mono.just(errorResponse);
            }
        });
    }

    /**
     * 构建响应元数据
     * @param provider 模型供应商
     * @param connector 模型连接器
     * @param request 模型请求
     * @param latency 延迟时间
     * @return 元数据
     */
    private Map<String, Object> buildResponseMetadata(ModelProvider provider, ModelConnector connector, ModelRequest request, long latency) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("provider", provider.getProviderName());
        metadata.put("connector", connector.getConnectorName());
        metadata.put("model", request.getModelName());
        metadata.put("latency_ms", latency);
        metadata.put("timestamp", System.currentTimeMillis());
        return metadata;
    }

    /**
     * 验证模型请求
     * @param request 模型请求
     * @return 是否有效
     */
    public boolean validateRequest(ModelRequest request) {
        if (request == null) {
            log.warn("模型请求为空");
            return false;
        }

        if (request.getProviderName() == null || request.getProviderName().isEmpty()) {
            log.warn("模型供应商名称为空");
            return false;
        }

        if (request.getModelName() == null || request.getModelName().isEmpty()) {
            log.warn("模型名称为空");
            return false;
        }

        if (request.getPrompt() == null || request.getPrompt().isEmpty()) {
            log.warn("提示词为空");
            return false;
        }

        return true;
    }

    /**
     * 执行批量模型调用
     * @param requests 模型请求列表
     * @param provider 模型供应商
     * @param connector 模型连接器
     * @return 模型响应列表
     */
    public Mono<java.util.List<ModelResponse>> batchCall(java.util.List<ModelRequest> requests, ModelProvider provider, ModelConnector connector) {
        if (requests == null || requests.isEmpty()) {
            return Mono.just(new java.util.ArrayList<>());
        }

        java.util.List<Mono<ModelResponse>> responseMonos = requests.stream()
                .map(request -> call(provider, connector, request))
                .collect(java.util.stream.Collectors.toList());

        return Mono.zip(responseMonos, objects -> {
            java.util.List<ModelResponse> responses = new java.util.ArrayList<>();
            for (Object obj : objects) {
                if (obj instanceof ModelResponse) {
                    responses.add((ModelResponse) obj);
                }
            }
            return responses;
        });
    }
}
