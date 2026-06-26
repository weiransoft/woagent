package com.weiransoft.woagent.business.observability.analysis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 分析异常单元测试
 * 
 * 测试策略：
 * 1. 测试各种构造方法
 * 2. 测试错误代码
 * 3. 测试异常链
 * 
 * 测试原则：
 * - 不依赖 Spring 容器
 * - 纯单元测试
 */
@DisplayName("分析异常单元测试")
public class AnalysisExceptionTest {

    /**
     * 测试：构造方法 - 仅消息
     */
    @Test
    @DisplayName("构造方法 - 仅消息")
    void testConstructorWithMessage() {
        AnalysisException exception = new AnalysisException("测试错误消息");
        
        assertNotNull(exception, "异常不应为空");
        assertEquals("测试错误消息", exception.getMessage(), "错误消息应一致");
        assertEquals("ANALYSIS_ERROR", exception.getErrorCode(), "错误代码应为默认值");
        assertNull(exception.getCause(), "异常原因应为 null");
    }

    /**
     * 测试：构造方法 - 消息和原因
     */
    @Test
    @DisplayName("构造方法 - 消息和原因")
    void testConstructorWithMessageAndCause() {
        Throwable cause = new RuntimeException("根本原因");
        AnalysisException exception = new AnalysisException("测试错误消息", cause);
        
        assertNotNull(exception, "异常不应为空");
        assertEquals("测试错误消息", exception.getMessage(), "错误消息应一致");
        assertEquals("ANALYSIS_ERROR", exception.getErrorCode(), "错误代码应为默认值");
        assertEquals(cause, exception.getCause(), "异常原因应一致");
    }

    /**
     * 测试：构造方法 - 错误代码和消息
     */
    @Test
    @DisplayName("构造方法 - 错误代码和消息")
    void testConstructorWithErrorCodeAndMessage() {
        AnalysisException exception = new AnalysisException("CUSTOM_ERROR", "自定义错误");
        
        assertNotNull(exception, "异常不应为空");
        assertEquals("自定义错误", exception.getMessage(), "错误消息应一致");
        assertEquals("CUSTOM_ERROR", exception.getErrorCode(), "错误代码应一致");
        assertNull(exception.getCause(), "异常原因应为 null");
    }

    /**
     * 测试：构造方法 - 错误代码、消息和原因
     */
    @Test
    @DisplayName("构造方法 - 错误代码、消息和原因")
    void testConstructorWithAllParameters() {
        Throwable cause = new IllegalArgumentException("参数无效");
        AnalysisException exception = new AnalysisException("VALIDATION_ERROR", "参数验证失败", cause);
        
        assertNotNull(exception, "异常不应为空");
        assertEquals("参数验证失败", exception.getMessage(), "错误消息应一致");
        assertEquals("VALIDATION_ERROR", exception.getErrorCode(), "错误代码应一致");
        assertEquals(cause, exception.getCause(), "异常原因应一致");
        assertEquals("IllegalArgumentException", exception.getCause().getClass().getSimpleName(), "原因类型应一致");
    }

    /**
     * 测试：错误代码 - 默认值
     */
    @Test
    @DisplayName("错误代码 - 默认值为 ANALYSIS_ERROR")
    void testDefaultErrorCode() {
        AnalysisException exception1 = new AnalysisException("消息 1");
        AnalysisException exception2 = new AnalysisException("消息 2", new RuntimeException());
        
        assertEquals("ANALYSIS_ERROR", exception1.getErrorCode(), "默认错误代码应一致");
        assertEquals("ANALYSIS_ERROR", exception2.getErrorCode(), "默认错误代码应一致");
    }

    /**
     * 测试：错误代码 - 自定义值
     */
    @Test
    @DisplayName("错误代码 - 支持自定义值")
    void testCustomErrorCode() {
        AnalysisException exception1 = new AnalysisException("PARSE_ERROR", "解析失败");
        AnalysisException exception2 = new AnalysisException("TIMEOUT_ERROR", "超时错误");
        AnalysisException exception3 = new AnalysisException("NETWORK_ERROR", "网络错误", new Exception());
        
        assertEquals("PARSE_ERROR", exception1.getErrorCode(), "自定义错误代码应一致");
        assertEquals("TIMEOUT_ERROR", exception2.getErrorCode(), "自定义错误代码应一致");
        assertEquals("NETWORK_ERROR", exception3.getErrorCode(), "自定义错误代码应一致");
    }

    /**
     * 测试：异常链 - 保留原始堆栈
     */
    @Test
    @DisplayName("异常链 - 保留原始堆栈信息")
    void testExceptionChain() {
        Throwable rootCause = new IllegalStateException("根本原因");
        Throwable intermediate = new RuntimeException("中间原因", rootCause);
        AnalysisException exception = new AnalysisException("分析失败", intermediate);
        
        assertNotNull(exception.getCause(), "直接原因不应为空");
        assertEquals(intermediate, exception.getCause(), "直接原因应一致");
        assertEquals(rootCause, exception.getCause().getCause(), "根本原因应一致");
    }

    /**
     * 测试：异常类型 - 是 RuntimeException 的子类
     */
    @Test
    @DisplayName("异常类型 - 是 RuntimeException 的子类")
    void testExceptionType() {
        AnalysisException exception = new AnalysisException("测试");
        
        assertTrue(exception instanceof RuntimeException, "应是 RuntimeException 的子类");
        assertTrue(exception instanceof Exception, "应是 Exception 的子类");
        assertTrue(exception instanceof Throwable, "应是 Throwable 的子类");
    }

    /**
     * 测试：实际使用场景 - LLM 调用失败
     */
    @Test
    @DisplayName("实际使用场景 - LLM 调用失败")
    void testRealWorldScenarioLLMFailure() {
        Throwable cause = new RuntimeException("大模型服务不可用");
        AnalysisException exception = new AnalysisException("LLM_SERVICE_ERROR", "AI 分析服务暂时不可用，请稍后重试", cause);
        
        assertEquals("LLM_SERVICE_ERROR", exception.getErrorCode(), "错误代码应准确描述错误类型");
        assertEquals("AI 分析服务暂时不可用，请稍后重试", exception.getMessage(), "错误消息应对用户友好");
        assertNotNull(exception.getCause(), "应保留原始异常用于调试");
    }

    /**
     * 测试：实际使用场景 - 参数验证失败
     */
    @Test
    @DisplayName("实际使用场景 - 参数验证失败")
    void testRealWorldScenarioValidationFailure() {
        AnalysisException exception = new AnalysisException("VALIDATION_ERROR", "agentId 不能为空");
        
        assertEquals("VALIDATION_ERROR", exception.getErrorCode(), "错误代码应准确描述错误类型");
        assertEquals("agentId 不能为空", exception.getMessage(), "错误消息应明确说明问题");
    }

    /**
     * 测试：实际使用场景 - 数据不存在
     */
    @Test
    @DisplayName("实际使用场景 - 数据不存在")
    void testRealWorldScenarioDataNotFound() {
        AnalysisException exception = new AnalysisException("DATA_NOT_FOUND", "未找到 Trace: trace-123");
        
        assertEquals("DATA_NOT_FOUND", exception.getErrorCode(), "错误代码应准确描述错误类型");
        assertEquals("未找到 Trace: trace-123", exception.getMessage(), "错误消息应包含关键信息");
    }
}
