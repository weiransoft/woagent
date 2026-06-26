package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.exceptions.BusinessException;
import com.weiransoft.woagent.common.exceptions.ErrorCode;
import com.weiransoft.woagent.common.exceptions.WoAgentException;
import com.weiransoft.woagent.common.models.Response;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.MissingRequestValueException;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 统一处理系统中的所有异常
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Response<Object>> handleBusinessException(BusinessException ex) {
        logger.warn("业务异常: code={}, message={}", ex.getBusinessErrorCode().getCode(), ex.getMessage());
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ex.getBusinessErrorCode().getCode(), ex.getMessage()));
    }

    /**
     * 处理 WoAgent 异常
     */
    @ExceptionHandler(WoAgentException.class)
    public ResponseEntity<Response<Object>> handleWoAgentException(WoAgentException ex) {
        logger.error("WoAgent 异常: code={}, message={}", ex.getErrorCode(), ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Response.error(ex.getErrorCode(), ex.getMessage()));
    }

    /**
     * 处理参数验证异常（@Valid）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Response<Map<String, String>>> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex) {
        logger.warn("参数验证异常: {}", ex.getMessage());
        
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "参数验证失败", errors));
    }

    /**
     * 处理约束验证异常（@Validated）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Response<Map<String, String>>> handleConstraintViolationException(
            ConstraintViolationException ex) {
        logger.warn("约束验证异常: {}", ex.getMessage());
        
        Map<String, String> errors = ex.getConstraintViolations().stream()
            .collect(Collectors.toMap(
                violation -> violation.getPropertyPath().toString(),
                ConstraintViolation::getMessage
            ));
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "约束验证失败", errors));
    }

    /**
     * 处理参数类型不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Response<Object>> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException ex) {
        logger.warn("参数类型不匹配异常: {}", ex.getMessage());
        
        String message = String.format("参数 '%s' 类型不正确，期望类型: %s", 
            ex.getName(), 
            ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown");
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_FORMAT.getCode(), message));
    }

    /**
     * 处理 HTTP 消息不可读异常
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Response<Object>> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException ex) {
        logger.warn("HTTP 消息不可读异常: {}", ex.getMessage());
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_FORMAT.getCode(), "请求体格式错误"));
    }

    /**
     * 处理缺少请求参数异常
     */
    @ExceptionHandler(MissingRequestValueException.class)
    public ResponseEntity<Response<Object>> handleMissingRequestValueException(
            MissingRequestValueException ex) {
        logger.warn("缺少请求参数：{}", ex.getMessage());
        
        String message = String.format("缺少必需的请求参数：%s", ex.getMessage());
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), message));
    }

    /**
     * 处理认证异常
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Response<Object>> handleAuthenticationException(AuthenticationException ex) {
        logger.warn("认证异常: {}", ex.getMessage());
        
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(Response.error(ErrorCode.USERNAME_OR_PASSWORD_ERROR.getCode(), "用户名或密码错误"));
    }

    /**
     * 处理授权异常
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Response<Object>> handleAccessDeniedException(AccessDeniedException ex) {
        logger.warn("授权异常: {}", ex.getMessage());
        
        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(Response.error(ErrorCode.PERMISSION_DENIED.getCode(), "权限不足"));
    }

    /**
     * 处理其他未捕获的异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Object>> handleException(Exception ex) {
        logger.error("未捕获的异常: {}", ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Response.error(ErrorCode.UNKNOWN_ERROR.getCode(), "系统内部错误"));
    }
    
    /**
     * 处理运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Response<Object>> handleRuntimeException(RuntimeException ex) {
        logger.error("运行时异常: {}", ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Response.error(ErrorCode.UNKNOWN_ERROR.getCode(), "系统运行时错误: " + ex.getMessage()));
    }
    
    /**
     * 处理空指针异常
     */
    @ExceptionHandler(NullPointerException.class)
    public ResponseEntity<Response<Object>> handleNullPointerException(NullPointerException ex) {
        logger.error("空指针异常: {}", ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Response.error(ErrorCode.UNKNOWN_ERROR.getCode(), "系统内部错误：空指针异常"));
    }
    
    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Response<Object>> handleIllegalArgumentException(IllegalArgumentException ex) {
        logger.error("非法参数异常: {}", ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "非法参数: " + ex.getMessage()));
    }
    
    /**
     * 处理非法状态异常
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Response<Object>> handleIllegalStateException(IllegalStateException ex) {
        logger.error("非法状态异常: {}", ex.getMessage(), ex);
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Response.error(ErrorCode.UNKNOWN_ERROR.getCode(), "非法状态: " + ex.getMessage()));
    }
}
