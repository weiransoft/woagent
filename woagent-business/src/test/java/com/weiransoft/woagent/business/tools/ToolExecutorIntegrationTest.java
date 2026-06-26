package com.weiransoft.woagent.business.tools;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.core.security.tools.ToolPermissionChecker;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolMetadata;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工具执行器集成测试
 * 
 * 测试策略：
 * 1. 正常场景：测试工具执行的基本功能
 * 2. 异常场景：测试错误处理和异常情况
 * 3. 边界场景：测试边界条件和极限值
 * 4. 性能场景：测试并发执行和响应时间
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工具执行器集成测试")
public class ToolExecutorIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ToolRegistry toolRegistry;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private ToolExecutor toolExecutor;
    private ToolPermissionChecker permissionChecker;

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUpTools() {
        // 创建权限检查器
        permissionChecker = new ToolPermissionChecker();
        
        // 创建工具执行器
        toolExecutor = new ToolExecutor(toolRegistry, permissionChecker);
        
        // 注册测试工具
        registerTestTools();
    }

    /**
     * 注册测试工具
     */
    private void registerTestTools() {
        // 注册回显工具
        toolRegistry.register(createEchoTool()).block();
        
        // 注册计算器工具
        toolRegistry.register(createCalculatorTool()).block();
        
        // 注册延迟工具（用于测试超时）
        toolRegistry.register(createDelayTool()).block();
        
        // 注册危险工具
        toolRegistry.register(createDangerousTool()).block();
    }

    @Nested
    @DisplayName("正常场景测试")
    class NormalScenarioTests {

        /**
         * 测试：执行回显工具
         * 验证工具执行的基本流程
         */
        @Test
        @DisplayName("执行回显工具 - 成功返回结果")
        void testExecuteEchoTool() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("message", "Hello, World!");

            Mono<ToolResult> resultMono = toolExecutor.execute("echo", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "工具执行应该成功");
                        assertNotNull(result.getOutput(), "输出不应为空");
                        assertEquals("echo", result.getToolName(), "工具名称应该是 echo");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals("Hello, World!", output.get("echo"), "输出消息应该匹配输入");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：执行计算器工具 - 加法
         * 验证工具参数处理和计算逻辑
         */
        @Test
        @DisplayName("执行计算器工具 - 加法运算")
        void testExecuteCalculatorAdd() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "add");
            parameters.put("a", 10);
            parameters.put("b", 5);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "计算器执行应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals(15.0, output.get("result"), "加法结果应该是 15.0");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：执行计算器工具 - 减法
         */
        @Test
        @DisplayName("执行计算器工具 - 减法运算")
        void testExecuteCalculatorSubtract() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "subtract");
            parameters.put("a", 10);
            parameters.put("b", 3);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "计算器执行应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals(7.0, output.get("result"), "减法结果应该是 7.0");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：执行计算器工具 - 乘法
         */
        @Test
        @DisplayName("执行计算器工具 - 乘法运算")
        void testExecuteCalculatorMultiply() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "multiply");
            parameters.put("a", 6);
            parameters.put("b", 7);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "计算器执行应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals(42.0, output.get("result"), "乘法结果应该是 42.0");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：执行计算器工具 - 除法
         */
        @Test
        @DisplayName("执行计算器工具 - 除法运算")
        void testExecuteCalculatorDivide() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "divide");
            parameters.put("a", 20);
            parameters.put("b", 4);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "计算器执行应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals(5.0, output.get("result"), "除法结果应该是 5.0");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("异常场景测试")
    class ExceptionScenarioTests {

        /**
         * 测试：执行不存在的工具
         * 验证错误处理
         */
        @Test
        @DisplayName("执行不存在的工具 - 返回工具未找到")
        void testExecuteNonExistentTool() {
            Map<String, Object> parameters = new HashMap<>();

            Mono<ToolResult> resultMono = toolExecutor.execute("non_existent_tool", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertFalse(result.isSuccess(), "执行应该失败");
                        assertEquals(ToolResult.ExecutionStatus.TOOL_NOT_FOUND, result.getStatus(), 
                                "状态应该是工具未找到");
                        assertNotNull(result.getError(), "错误信息不应为空");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：缺少必需参数
         * 验证参数验证
         */
        @Test
        @DisplayName("缺少必需参数 - 返回输入无效")
        void testMissingRequiredParameter() {
            Map<String, Object> parameters = new HashMap<>();
            // 缺少 message 参数

            Mono<ToolResult> resultMono = toolExecutor.execute("echo", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertFalse(result.isSuccess(), "执行应该失败");
                        assertEquals(ToolResult.ExecutionStatus.INVALID_INPUT, result.getStatus(),
                                "状态应该是输入无效");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：除数为零
         * 验证业务逻辑错误处理
         */
        @Test
        @DisplayName("除数为零 - 返回失败结果")
        void testDivisionByZero() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "divide");
            parameters.put("a", 10);
            parameters.put("b", 0);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertFalse(result.isSuccess(), "执行应该失败");
                        assertNotNull(result.getError(), "错误信息不应为空");
                        assertTrue(result.getError().contains("零"), "错误信息应包含'零'");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：不支持的操作
         */
        @Test
        @DisplayName("不支持的操作 - 返回失败结果")
        void testUnsupportedOperation() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "power");
            parameters.put("a", 2);
            parameters.put("b", 3);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertFalse(result.isSuccess(), "执行应该失败");
                        assertTrue(result.getError().contains("不支持"), "错误信息应包含'不支持'");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("边界场景测试")
    class BoundaryScenarioTests {

        /**
         * 测试：空消息
         */
        @Test
        @DisplayName("空消息 - 应该成功处理")
        void testEmptyMessage() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("message", "");

            Mono<ToolResult> resultMono = toolExecutor.execute("echo", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "空消息应该成功处理");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals("", output.get("echo"), "输出应该是空字符串");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：大数值计算
         */
        @Test
        @DisplayName("大数值计算 - 应该正确处理")
        void testLargeNumbers() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "multiply");
            parameters.put("a", Double.MAX_VALUE / 2);
            parameters.put("b", 2);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "大数值计算应该成功");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：负数计算
         */
        @Test
        @DisplayName("负数计算 - 应该正确处理")
        void testNegativeNumbers() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "multiply");
            parameters.put("a", -5);
            parameters.put("b", -3);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.isSuccess(), "负数计算应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) result.getOutput();
                        assertEquals(15.0, output.get("result"), "负负得正，结果应该是 15.0");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：浮点数精度
         */
        @Test
        @DisplayName("浮点数精度 - 应该正确处理")
        void testFloatingPointPrecision() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("operation", "divide");
            parameters.put("a", 1);
            parameters.put("b", 3);

            Mono<ToolResult> resultMono = toolExecutor.execute("calculator", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(toolResult -> {
                        assertTrue(toolResult.isSuccess(), "浮点数计算应该成功");
                        
                        @SuppressWarnings("unchecked")
                        Map<String, Object> output = (Map<String, Object>) toolResult.getOutput();
                        double calcResult = (Double) output.get("result");
                        assertTrue(calcResult > 0.333 && calcResult < 0.334, "结果应该接近 0.333...");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("性能场景测试")
    class PerformanceScenarioTests {

        /**
         * 测试：并发执行
         * 验证工具执行器的线程安全性
         */
        @Test
        @DisplayName("并发执行 - 应该正确处理")
        void testConcurrentExecution() {
            int concurrentCount = 10;
            
            List<Mono<ToolResult>> monos = new ArrayList<>();
            for (int i = 0; i < concurrentCount; i++) {
                Map<String, Object> parameters = new HashMap<>();
                parameters.put("message", "Message " + i);
                monos.add(toolExecutor.execute("echo", parameters));
            }

            StepVerifier.create(reactor.core.publisher.Flux.merge(monos))
                    .expectNextCount(concurrentCount)
                    .verifyComplete();
        }

        /**
         * 测试：执行时间统计
         */
        @Test
        @DisplayName("执行时间统计 - 应该记录执行时间")
        void testExecutionTimeTracking() {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("message", "Test");

            Mono<ToolResult> resultMono = toolExecutor.execute("echo", parameters);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertTrue(result.getExecutionTimeMs() >= 0, "执行时间应该被记录");
                    })
                    .verifyComplete();
        }
    }

    // ========== 测试工具创建方法 ==========

    /**
     * 创建回显工具
     */
    private Tool createEchoTool() {
        return new Tool() {
            private final String toolId = "test-echo-tool";
            private final String name = "echo";

            @Override
            public String getToolId() {
                return toolId;
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public String getDescription() {
                return "回显输入消息";
            }

            @Override
            public List<ToolParameter> getParameters() {
                List<ToolParameter> params = new ArrayList<>();
                params.add(new ToolParameter("message", "string", "消息内容", true));
                return params;
            }

            @Override
            public String validateParameters(Map<String, Object> parameters) {
                if (!parameters.containsKey("message")) {
                    return "缺少必需参数: message";
                }
                return null;
            }

            @Override
            public Mono<ToolResult> execute(ToolExecutionContext context) {
                String message = (String) context.getParameters().get("message");
                Map<String, Object> result = new HashMap<>();
                result.put("echo", message);
                return Mono.just(ToolResult.success(toolId, name, result, 0));
            }

            @Override
            public boolean isDangerous() {
                return false;
            }
        };
    }

    /**
     * 创建计算器工具
     */
    private Tool createCalculatorTool() {
        return new Tool() {
            private final String toolId = "test-calculator-tool";
            private final String name = "calculator";

            @Override
            public String getToolId() {
                return toolId;
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public String getDescription() {
                return "执行简单的数学计算";
            }

            @Override
            public List<ToolParameter> getParameters() {
                List<ToolParameter> params = new ArrayList<>();
                params.add(new ToolParameter("operation", "string", "操作类型", true));
                params.add(new ToolParameter("a", "number", "第一个数字", true));
                params.add(new ToolParameter("b", "number", "第二个数字", true));
                return params;
            }

            @Override
            public Mono<ToolResult> execute(ToolExecutionContext context) {
                String operation = (String) context.getParameters().get("operation");
                Double a = ((Number) context.getParameters().get("a")).doubleValue();
                Double b = ((Number) context.getParameters().get("b")).doubleValue();
                
                double result;
                switch (operation) {
                    case "add":
                        result = a + b;
                        break;
                    case "subtract":
                        result = a - b;
                        break;
                    case "multiply":
                        result = a * b;
                        break;
                    case "divide":
                        if (b == 0) {
                            return Mono.just(ToolResult.failure(toolId, name, "除数不能为零", 0));
                        }
                        result = a / b;
                        break;
                    default:
                        return Mono.just(ToolResult.failure(toolId, name, "不支持的操作: " + operation, 0));
                }
                
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", result);
                return Mono.just(ToolResult.success(toolId, name, resultMap, 0));
            }

            @Override
            public boolean isDangerous() {
                return false;
            }
        };
    }

    /**
     * 创建延迟工具（用于测试超时）
     */
    private Tool createDelayTool() {
        return new Tool() {
            private final String toolId = "test-delay-tool";
            private final String name = "delay";

            @Override
            public String getToolId() {
                return toolId;
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public String getDescription() {
                return "延迟执行工具";
            }

            @Override
            public List<ToolParameter> getParameters() {
                List<ToolParameter> params = new ArrayList<>();
                params.add(new ToolParameter("milliseconds", "number", "延迟毫秒数", true));
                return params;
            }

            @Override
            public Mono<ToolResult> execute(ToolExecutionContext context) {
                long ms = ((Number) context.getParameters().get("milliseconds")).longValue();
                return Mono.delay(Duration.ofMillis(ms))
                        .map(t -> {
                            Map<String, Object> result = new HashMap<>();
                            result.put("delayed", ms);
                            return ToolResult.success(toolId, name, result, ms);
                        });
            }

            @Override
            public boolean isDangerous() {
                return false;
            }
        };
    }

    /**
     * 创建危险工具
     */
    private Tool createDangerousTool() {
        return new Tool() {
            private final String toolId = "test-dangerous-tool";
            private final String name = "dangerous_operation";

            @Override
            public String getToolId() {
                return toolId;
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public String getDescription() {
                return "危险操作工具";
            }

            @Override
            public List<ToolParameter> getParameters() {
                return new ArrayList<>();
            }

            @Override
            public Mono<ToolResult> execute(ToolExecutionContext context) {
                Map<String, Object> result = new HashMap<>();
                result.put("executed", true);
                return Mono.just(ToolResult.success(toolId, name, result, 0));
            }

            @Override
            public boolean isDangerous() {
                return true;
            }
        };
    }
}
