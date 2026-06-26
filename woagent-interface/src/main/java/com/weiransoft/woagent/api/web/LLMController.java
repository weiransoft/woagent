package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import com.weiransoft.woagent.core.llm.LLMService.ModelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

/**
 * LLM 服务控制器
 * 提供 LLM 服务的 RESTful 接口
 * 统一使用 Response 包装类返回结果
 */
@RestController
@RequestMapping("/api/llm")
public class LLMController {

    private static final Logger log = LoggerFactory.getLogger(LLMController.class);

    private final LLMServiceManager llmServiceManager;

    public LLMController(LLMServiceManager llmServiceManager) {
        this.llmServiceManager = llmServiceManager;
        log.info("LLMController 初始化完成");
        log.info("已注册服务: {}", llmServiceManager.getServiceNames());
    }

    /**
     * 获取所有已注册的服务
     * @return 服务名称列表
     */
    @GetMapping("/services")
    public Mono<Response<List<String>>> getServices() {
        return Mono.fromCallable(() -> {
            List<String> serviceNames = llmServiceManager.getServiceNames();
            log.info("获取所有服务: {}", serviceNames);
            return Response.success(serviceNames);
        }).onErrorResume(e -> {
            log.error("获取服务列表失败: {}", e.getMessage());
            return Mono.just(Response.error("1001", "获取服务列表失败: " + e.getMessage()));
        });
    }

    /**
     * 获取可用的服务
     * @return 服务名称列表
     */
    @GetMapping("/services/available")
    public Mono<Response<List<String>>> getAvailableServices() {
        return Mono.fromCallable(() -> {
            List<String> serviceNames = llmServiceManager.getServiceNames();
            log.info("获取可用服务: {}", serviceNames);
            return Response.success(serviceNames);
        }).onErrorResume(e -> {
            log.error("获取可用服务列表失败: {}", e.getMessage());
            return Mono.just(Response.error("1001", "获取可用服务列表失败: " + e.getMessage()));
        });
    }

    /**
     * 获取服务支持的模型列表
     * @param serviceName 服务名称
     * @return 模型列表
     */
    @GetMapping("/services/{serviceName}/models")
    public Mono<Response<List<ModelInfo>>> getModels(@PathVariable("serviceName") String serviceName) {
        log.info("获取服务模型: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> service.getAvailableModels()
                        .map(models -> {
                            log.info("获取到模型列表: {}", models);
                            return Response.success(models);
                        })
                        .defaultIfEmpty(Response.success(List.of())))
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 获取服务当前使用的模型
     * @param serviceName 服务名称
     * @return 当前模型信息
     */
    @GetMapping("/services/{serviceName}/model")
    public Mono<Response<ModelInfo>> getCurrentModel(@PathVariable("serviceName") String serviceName) {
        return Mono.fromCallable(() -> {
            log.info("获取服务当前模型: {}", serviceName);
            return llmServiceManager.getService(serviceName)
                    .map(service -> {
                        ModelInfo modelInfo = service.getCurrentModel();
                        log.info("获取到当前模型: {}", modelInfo);
                        return Response.success(modelInfo);
                    })
                    .orElseGet(() -> {
                        log.warn("服务不存在: {}", serviceName);
                        return Response.<ModelInfo>error("404", "服务不存在: " + serviceName);
                    });
        }).onErrorResume(e -> {
            log.error("获取当前模型失败: {}", e.getMessage());
            return Mono.just(Response.error("1001", "获取当前模型失败: " + e.getMessage()));
        });
    }

    /**
     * 设置服务使用的模型
     * @param serviceName 服务名称
     * @param modelName 模型名称
     * @return 操作结果
     */
    @PostMapping("/services/{serviceName}/model")
    public Mono<Response<Void>> setModel(@PathVariable("serviceName") String serviceName, @RequestParam("modelName") String modelName) {
        return Mono.fromCallable(() -> {
            log.info("设置服务模型: {}, {}", serviceName, modelName);
            return llmServiceManager.getService(serviceName)
                    .map(service -> {
                        service.setModel(modelName);
                        log.info("模型设置成功: {}", modelName);
                        return Response.<Void>success();
                    })
                    .orElseGet(() -> {
                        log.warn("服务不存在: {}", serviceName);
                        return Response.<Void>error("404", "服务不存在: " + serviceName);
                    });
        }).onErrorResume(e -> {
            log.error("设置模型失败: {}", e.getMessage());
            return Mono.just(Response.<Void>error("1001", "设置模型失败: " + e.getMessage()));
        });
    }

    /**
     * 执行单轮对话
     * @param serviceName 服务名称
     * @param request 请求参数
     * @return 响应
     */
    @PostMapping("/services/{serviceName}/chat")
    public Mono<Response<LLMResponse>> chat(@PathVariable("serviceName") String serviceName, @RequestBody Map<String, String> request) {
        log.info("执行单轮对话: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> {
                    String systemPrompt = request.get("systemPrompt");
                    String userMessage = request.get("userMessage");
                    log.info("系统提示: {}, 用户消息: {}", systemPrompt, userMessage);
                    if (systemPrompt != null && !systemPrompt.isEmpty()) {
                        return service.chat(systemPrompt, userMessage)
                                .map(response -> {
                                    log.info("对话响应: {}", response);
                                    return Response.success(response);
                                })
                                .onErrorResume(e -> {
                                    log.error("对话执行失败: {}", e.getMessage());
                                    return Mono.just(Response.error("1001", "对话执行失败: " + e.getMessage()));
                                });
                    } else {
                        return service.chat(userMessage)
                                .map(response -> {
                                    log.info("对话响应: {}", response);
                                    return Response.success(response);
                                })
                                .onErrorResume(e -> {
                                    log.error("对话执行失败: {}", e.getMessage());
                                    return Mono.just(Response.error("1001", "对话执行失败: " + e.getMessage()));
                                });
                    }
                })
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 执行多轮对话
     * @param serviceName 服务名称
     * @param messages 消息列表
     * @return 响应
     */
    @PostMapping("/services/{serviceName}/chat/multi")
    public Mono<Response<LLMResponse>> multiChat(@PathVariable("serviceName") String serviceName, @RequestBody List<Map<String, String>> messages) {
        log.info("执行多轮对话: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> {
                    List<Message> messageList = messages.stream()
                            .map(msg -> {
                                String role = msg.get("role");
                                String content = msg.get("content");
                                if ("system".equals(role)) {
                                    return (Message) new SystemMessage(content);
                                } else {
                                    return (Message) new UserMessage(content);
                                }
                            })
                            .toList();
                    log.info("消息列表: {}", messageList);
                    return service.chat(messageList)
                            .map(response -> {
                                log.info("对话响应: {}", response);
                                return Response.success(response);
                            })
                            .onErrorResume(e -> {
                                log.error("多轮对话执行失败: {}", e.getMessage());
                                return Mono.just(Response.error("1001", "多轮对话执行失败: " + e.getMessage()));
                            });
                })
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 执行流式对话
     * @param serviceName 服务名称
     * @param request 请求参数
     * @return 响应流
     */
    @PostMapping(value = "/services/{serviceName}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@PathVariable("serviceName") String serviceName, @RequestBody Map<String, String> request) {
        try {
            log.info("执行流式对话: {}", serviceName);
            return llmServiceManager.getService(serviceName)
                    .map(service -> {
                        String systemPrompt = request.get("systemPrompt");
                        String userMessage = request.get("userMessage");
                        log.info("系统提示: {}, 用户消息: {}", systemPrompt, userMessage);
                        if (systemPrompt != null && !systemPrompt.isEmpty()) {
                            return service.chatStream(systemPrompt, userMessage);
                        } else {
                            return service.chatStream(userMessage);
                        }
                    })
                    .orElseGet(() -> {
                        log.warn("服务不存在: {}", serviceName);
                        return Flux.error(new RuntimeException("服务不存在: " + serviceName));
                    });
        } catch (Exception e) {
            log.error("执行流式对话失败: {}", e.getMessage());
            return Flux.error(e);
        }
    }

    /**
     * 执行多轮流式对话
     * @param serviceName 服务名称
     * @param messages 消息列表
     * @return 响应流
     */
    @PostMapping(value = "/services/{serviceName}/chat/multi/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> multiChatStream(@PathVariable("serviceName") String serviceName, @RequestBody List<Map<String, String>> messages) {
        try {
            log.info("执行多轮流式对话: {}", serviceName);
            return llmServiceManager.getService(serviceName)
                    .map(service -> {
                        List<Message> messageList = messages.stream()
                                .map(msg -> {
                                    String role = msg.get("role");
                                    String content = msg.get("content");
                                    if ("system".equals(role)) {
                                        return (Message) new SystemMessage(content);
                                    } else {
                                        return (Message) new UserMessage(content);
                                    }
                                })
                                .toList();
                        log.info("消息列表: {}", messageList);
                        return service.chatStream(messageList);
                    })
                    .orElseGet(() -> {
                        log.warn("服务不存在: {}", serviceName);
                        return Flux.error(new RuntimeException("服务不存在: " + serviceName));
                    });
        } catch (Exception e) {
            log.error("执行多轮流式对话失败: {}", e.getMessage());
            return Flux.error(e);
        }
    }

    /**
     * 计算文本的 Token 数量
     * @param serviceName 服务名称
     * @param text 文本
     * @return Token 数量
     */
    @PostMapping("/services/{serviceName}/tokens/text")
    public Mono<Response<Integer>> countTokensText(@PathVariable("serviceName") String serviceName, @RequestBody Map<String, String> text) {
        log.info("计算文本 Token 数量: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> {
                    String content = text.get("text");
                    log.info("文本内容: {}", content);
                    return service.countTokens(content)
                            .map(count -> {
                                log.info("Token 数量: {}", count);
                                return Response.success(count);
                            })
                            .onErrorResume(e -> {
                                log.error("计算 Token 数量失败: {}", e.getMessage());
                                return Mono.just(Response.error("1001", "计算 Token 数量失败: " + e.getMessage()));
                            });
                })
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 计算消息列表的 Token 数量
     * @param serviceName 服务名称
     * @param messages 消息列表
     * @return Token 数量
     */
    @PostMapping("/services/{serviceName}/tokens/messages")
    public Mono<Response<Integer>> countTokensMessages(@PathVariable("serviceName") String serviceName, @RequestBody List<Map<String, String>> messages) {
        log.info("计算消息列表 Token 数量: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> {
                    List<Message> messageList = messages.stream()
                            .map(msg -> {
                                String role = msg.get("role");
                                String content = msg.get("content");
                                if ("system".equals(role)) {
                                    return (Message) new SystemMessage(content);
                                } else {
                                    return (Message) new UserMessage(content);
                                }
                            })
                            .toList();
                    log.info("消息列表: {}", messageList);
                    return service.countTokens(messageList)
                            .map(count -> {
                                log.info("Token 数量: {}", count);
                                return Response.success(count);
                            })
                            .onErrorResume(e -> {
                                log.error("计算消息列表 Token 数量失败: {}", e.getMessage());
                                return Mono.just(Response.error("1001", "计算消息列表 Token 数量失败: " + e.getMessage()));
                            });
                })
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 检查服务健康状态
     * @param serviceName 服务名称
     * @return 健康状态
     */
    @GetMapping("/services/{serviceName}/health")
    public Mono<Response<Boolean>> checkServiceHealth(@PathVariable("serviceName") String serviceName) {
        log.info("检查服务健康状态: {}", serviceName);
        return llmServiceManager.getService(serviceName)
                .map(service -> service.isAvailable()
                        .map(available -> {
                            log.info("服务健康状态: {}", available);
                            return Response.success(available);
                        })
                        .defaultIfEmpty(Response.success(false))
                        .onErrorResume(e -> {
                            log.error("检查服务健康状态失败: {}", e.getMessage());
                            return Mono.just(Response.error("1001", "检查服务健康状态失败: " + e.getMessage()));
                        }))
                .orElseGet(() -> {
                    log.warn("服务不存在: {}", serviceName);
                    return Mono.just(Response.error("404", "服务不存在: " + serviceName));
                });
    }

    /**
     * 获取默认服务
     * @return 默认服务名称
     */
    @GetMapping("/services/default")
    public Mono<Response<String>> getDefaultService() {
        return Mono.fromCallable(() -> {
            String defaultService = llmServiceManager.getDefaultService()
                    .map(LLMService::getName)
                    .orElse(null);
            log.info("获取默认服务: {}", defaultService);
            return Response.success(defaultService);
        }).onErrorResume(e -> {
            log.error("获取默认服务失败: {}", e.getMessage());
            return Mono.just(Response.error("1001", "获取默认服务失败: " + e.getMessage()));
        });
    }

    /**
     * 设置默认服务
     * @param serviceName 服务名称
     * @return 操作结果
     */
    @PostMapping("/services/default")
    public Mono<Response<Void>> setDefaultService(@RequestParam("serviceName") String serviceName) {
        return Mono.fromRunnable(() -> {
            log.info("设置默认服务: {}", serviceName);
            llmServiceManager.setDefaultService(serviceName);
            log.info("默认服务设置成功: {}", serviceName);
        }).subscribeOn(Schedulers.boundedElastic())
        .then(Mono.just(Response.<Void>success()))
        .onErrorResume(e -> {
            log.error("设置默认服务失败: {}", e.getMessage());
            return Mono.just(Response.<Void>error("1001", "设置默认服务失败: " + e.getMessage()));
        });
    }
}
