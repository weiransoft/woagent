package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.config.SystemConfigService;
import com.weiransoft.woagent.core.security.AuthenticationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Map;

/**
 * 认证控制器
 * 提供登录、登出、刷新 Token 等接口
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationService authenticationService;
    private final SystemConfigService systemConfigService;

    /**
     * 构造函数，通过构造器注入依赖
     * @param authenticationService 认证服务
     * @param systemConfigService 系统配置服务
     */
    public AuthController(AuthenticationService authenticationService, SystemConfigService systemConfigService) {
        this.authenticationService = authenticationService;
        this.systemConfigService = systemConfigService;
    }

    /**
     * 用户注册
     * @param request 注册请求
     * @return 注册结果
     */
    @PostMapping("/register")
    public Mono<Response<Map<String, Object>>> register(@Valid @RequestBody RegisterRequest request) {
        // 检查是否开启用户注册（同步检查，非阻塞）
        if (!systemConfigService.isRegistrationEnabled()) {
            logger.warn("用户注册被禁用");
            return Mono.just(Response.error("系统未开启用户注册功能"));
        }

        logger.info("收到注册请求: username={}", request.getUsername());
        return Mono.fromCallable(() -> 
            authenticationService.register(
                request.getUsername(), 
                request.getPassword(),
                request.getDisplayName(),
                request.getEmail()
            )
        )
        .subscribeOn(Schedulers.boundedElastic())
        .map(Response::success)
        .onErrorResume(e -> {
            logger.error("注册失败: {}", e.getMessage());
            return Mono.just(Response.error("注册失败: " + e.getMessage()));
        });
    }

    /**
     * 用户登录
     * @param request 登录请求
     * @return 登录结果
     */
    @PostMapping("/login")
    public Mono<Response<Map<String, Object>>> login(@Valid @RequestBody LoginRequest request) {
        logger.info("收到登录请求: username={}", request.getUsername());
        return Mono.fromCallable(() -> 
            authenticationService.login(
                request.getUsername(), 
                request.getPassword()
            )
        )
        .subscribeOn(Schedulers.boundedElastic())
        .map(Response::success)
        .onErrorResume(e -> {
            logger.error("登录失败: {}", e.getMessage());
            return Mono.just(Response.error("登录失败: " + e.getMessage()));
        });
    }

    /**
     * 刷新 Token
     * @param request 刷新 Token 请求
     * @return 新的 Token
     */
    @PostMapping("/refresh")
    public Mono<Response<Map<String, Object>>> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        logger.info("收到刷新 Token 请求");
        return Mono.fromCallable(() -> 
            authenticationService.refreshToken(request.getToken())
        )
        .subscribeOn(Schedulers.boundedElastic())
        .map(Response::success)
        .onErrorResume(e -> {
            logger.error("刷新 Token 失败: {}", e.getMessage());
            return Mono.just(Response.error("刷新 Token 失败: " + e.getMessage()));
        });
    }

    /**
     * 用户登出
     * @param request 登出请求
     * @return 登出结果
     */
    @PostMapping("/logout")
    public Mono<Response<Void>> logout(@Valid @RequestBody LogoutRequest request) {
        logger.info("收到登出请求");
        return Mono.fromRunnable(() -> 
            authenticationService.logout(request.getToken())
        )
        .subscribeOn(Schedulers.boundedElastic())
        .then(Mono.just(Response.<Void>success(null, "登出成功")))
        .onErrorResume(e -> {
            logger.error("登出失败: {}", e.getMessage());
            return Mono.just(Response.<Void>error("登出失败: " + e.getMessage()));
        });
    }

    /**
     * 登录请求
     */
    public static class LoginRequest {
        
        @NotBlank(message = "用户名不能为空")
        private String username;
        
        @NotBlank(message = "密码不能为空")
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    /**
     * 注册请求
     */
    public static class RegisterRequest {
        
        @NotBlank(message = "用户名不能为空")
        private String username;
        
        @NotBlank(message = "密码不能为空")
        private String password;
        
        private String displayName;
        
        private String email;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }
    }

    /**
     * 刷新 Token 请求
     */
    public static class RefreshTokenRequest {
        
        @NotBlank(message = "Token 不能为空")
        private String token;

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }
    }

    /**
     * 登出请求
     */
    public static class LogoutRequest {
        
        @NotBlank(message = "Token 不能为空")
        private String token;

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }
    }
}
