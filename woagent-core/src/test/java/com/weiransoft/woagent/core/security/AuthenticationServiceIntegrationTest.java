package com.weiransoft.woagent.core.security;

import com.weiransoft.woagent.core.entity.User;
import com.weiransoft.woagent.core.repository.UserRepository;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 认证服务集成测试
 * 
 * 测试内容：
 * 1. 用户登录功能
 * 2. Token 刷新功能
 * 3. 用户登出功能
 * 4. Token 验证功能
 */
@ActiveProfiles("test")
@DisplayName("AuthenticationService 集成测试")
class AuthenticationServiceIntegrationTest extends AbstractCoreIntegrationTest {

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String testUsername;
    private String testPassword;
    private String testUserId;

    @BeforeEach
    @Override
    public void setUp() {
        super.setUp();
        testUsername = "testuser_" + System.currentTimeMillis();
        testPassword = "testpassword123";
        
        // 清理可能存在的测试用户
        userRepository.findByUsername(testUsername).ifPresent(user -> {
            userRepository.delete(user);
        });
        
        // 创建测试用户
        User user = User.create(testUsername, "USER");
        user.setPasswordHash(passwordEncoder.encode(testPassword));
        user.setDisplayName("测试用户");
        user.setEmail(testUsername + "@example.com");
        user.setStatus("ACTIVE");
        
        User savedUser = userRepository.save(user);
        testUserId = savedUser.getId();
        
        logger.info("测试用户创建成功: userId={}, username={}", testUserId, testUsername);
    }

    @Test
    @DisplayName("用户登录 - 成功")
    void testLogin_Success() {
        // 执行登录
        Map<String, Object> result = authenticationService.login(testUsername, testPassword);
        
        // 验证结果
        assertNotNull(result, "登录结果不应为空");
        assertTrue(result.containsKey("token"), "结果应包含 token");
        assertTrue(result.containsKey("userId"), "结果应包含 userId");
        assertTrue(result.containsKey("username"), "结果应包含 username");
        assertTrue(result.containsKey("displayName"), "结果应包含 displayName");
        assertTrue(result.containsKey("roles"), "结果应包含 roles");
        
        String token = (String) result.get("token");
        assertNotNull(token, "token 不应为空");
        assertTrue(token.length() > 0, "token 应有内容");
        
        assertEquals(testUserId, result.get("userId"), "userId 应匹配");
        assertEquals(testUsername, result.get("username"), "username 应匹配");
        assertEquals("测试用户", result.get("displayName"), "displayName 应匹配");
        
        @SuppressWarnings("unchecked")
        java.util.List<String> roles = (java.util.List<String>) result.get("roles");
        assertNotNull(roles, "roles 不应为空");
        assertEquals(1, roles.size(), "应有一个角色");
        assertEquals("user", roles.get(0), "角色应为 user");
        
        logger.info("用户登录成功: token={}, userId={}, username={}", 
                   maskToken(token), result.get("userId"), result.get("username"));
    }

    @Test
    @DisplayName("用户登录 - 用户不存在")
    void testLogin_UserNotFound() {
        String nonExistentUsername = "nonexistent_user_" + System.currentTimeMillis();
        
        assertThrows(
            AuthenticationService.AuthenticationException.class,
            () -> authenticationService.login(nonExistentUsername, "password123"),
            "应该抛出 AuthenticationException"
        );
        
        logger.info("用户不存在测试通过: username={}", nonExistentUsername);
    }

    @Test
    @DisplayName("用户登录 - 密码错误")
    void testLogin_WrongPassword() {
        assertThrows(
            AuthenticationService.AuthenticationException.class,
            () -> authenticationService.login(testUsername, "wrongpassword"),
            "应该抛出 AuthenticationException"
        );
        
        logger.info("密码错误测试通过: username={}", testUsername);
    }

    @Test
    @DisplayName("用户登录 - 用户被禁用")
    void testLogin_UserDisabled() {
        // 更新用户状态为禁用
        User user = userRepository.findByUsername(testUsername).orElseThrow();
        user.setStatus("INACTIVE");
        userRepository.save(user);
        
        assertThrows(
            AuthenticationService.AuthenticationException.class,
            () -> authenticationService.login(testUsername, testPassword),
            "应该抛出 AuthenticationException"
        );
        
        logger.info("用户被禁用测试通过: username={}", testUsername);
    }

    @Test
    @DisplayName("刷新 Token - 成功")
    void testRefreshToken_Success() {
        // 首先登录获取旧 Token
        Map<String, Object> loginResult = authenticationService.login(testUsername, testPassword);
        String oldToken = (String) loginResult.get("token");
        
        assertNotNull(oldToken, "登录应返回有效的 token");
        
        // 刷新 Token
        Map<String, Object> refreshResult = authenticationService.refreshToken(oldToken);
        
        assertNotNull(refreshResult, "刷新结果不应为空");
        assertTrue(refreshResult.containsKey("token"), "结果应包含 token");
        
        String newToken = (String) refreshResult.get("token");
        assertNotNull(newToken, "新 token 不应为空");
        assertNotEquals(oldToken, newToken, "新 token 应与旧 token 不同");
        
        logger.info("Token 刷新成功: oldToken={}, newToken={}", 
                   maskToken(oldToken), maskToken(newToken));
    }

    @Test
    @DisplayName("刷新 Token - Token 已在黑名单中")
    void testRefreshToken_AlreadyBlacklisted() {
        // 首先登录并登出,使 Token 加入黑名单
        Map<String, Object> loginResult = authenticationService.login(testUsername, testPassword);
        String token = (String) loginResult.get("token");
        
        authenticationService.logout(token);
        
        // 尝试刷新已登出的 Token
        assertThrows(
            AuthenticationService.AuthenticationException.class,
            () -> authenticationService.refreshToken(token),
            "应该抛出 AuthenticationException"
        );
        
        logger.info("已黑名单 Token 刷新测试通过: token={}", maskToken(token));
    }

    @Test
    @DisplayName("刷新 Token - Token 无效")
    void testRefreshToken_InvalidToken() {
        String invalidToken = "invalid.token.string";
        
        assertThrows(
            AuthenticationService.AuthenticationException.class,
            () -> authenticationService.refreshToken(invalidToken),
            "应该抛出 AuthenticationException"
        );
        
        logger.info("无效 Token 刷新测试通过: token={}", invalidToken);
    }

    @Test
    @DisplayName("登出 - 成功")
    void testLogout_Success() {
        // 首先登录
        Map<String, Object> loginResult = authenticationService.login(testUsername, testPassword);
        String token = (String) loginResult.get("token");
        
        assertNotNull(token, "登录应返回有效的 token");
        
        // 执行登出
        assertDoesNotThrow(() -> authenticationService.logout(token), "登出不应抛出异常");
        
        logger.info("用户登出成功: username={}", testUsername);
    }

    @Test
    @DisplayName("登出 - Token 为空")
    void testLogout_EmptyToken() {
        assertDoesNotThrow(() -> authenticationService.logout(null), "登出空 Token 不应抛出异常");
        assertDoesNotThrow(() -> authenticationService.logout(""), "登出空字符串 Token 不应抛出异常");
        
        logger.info("空 Token 登出测试通过");
    }

    @Test
    @DisplayName("验证 Token - 有效")
    void testValidateToken_Valid() {
        // 首先登录
        Map<String, Object> loginResult = authenticationService.login(testUsername, testPassword);
        String token = (String) loginResult.get("token");
        
        assertNotNull(token, "登录应返回有效的 token");
        
        // 验证 Token
        boolean isValid = authenticationService.validateToken(token);
        
        assertTrue(isValid, "有效的 Token 应通过验证");
        logger.info("有效 Token 验证通过: token={}", maskToken(token));
    }

    @Test
    @DisplayName("验证 Token - 已登出")
    void testValidateToken_LoggedOut() {
        // 首先登录并登出
        Map<String, Object> loginResult = authenticationService.login(testUsername, testPassword);
        String token = (String) loginResult.get("token");
        
        authenticationService.logout(token);
        
        // 验证已登出的 Token
        boolean isValid = authenticationService.validateToken(token);
        
        assertFalse(isValid, "已登出的 Token 应验证失败");
        logger.info("已登出 Token 验证测试通过: token={}", maskToken(token));
    }

    @Test
    @DisplayName("验证 Token - 无效格式")
    void testValidateToken_InvalidFormat() {
        String invalidToken = "invalid.token.string";
        
        boolean isValid = authenticationService.validateToken(invalidToken);
        
        assertFalse(isValid, "无效格式的 Token 应验证失败");
        logger.info("无效格式 Token 验证测试通过: token={}", invalidToken);
    }

    @Test
    @DisplayName("登录后用户最后登录时间更新")
    void testLogin_UpdatesLastLoginTime() {
        // 首先获取用户初始状态
        User user = userRepository.findByUsername(testUsername).orElseThrow();
        Instant initialLastLoginAt = user.getLastLoginAt();
        
        // 等待一小段时间,确保时间差能被检测到
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 执行登录
        authenticationService.login(testUsername, testPassword);
        
        // 重新加载用户
        User updatedUser = userRepository.findByUsername(testUsername).orElseThrow();
        Instant updatedLastLoginAt = updatedUser.getLastLoginAt();
        
        assertNotNull(updatedLastLoginAt, "最后登录时间不应为空");
        if (initialLastLoginAt != null) {
            assertTrue(updatedLastLoginAt.isAfter(initialLastLoginAt), 
                      "最后登录时间应更新");
        }
        
        logger.info("最后登录时间更新测试通过: initial={}, updated={}", 
                   initialLastLoginAt, updatedLastLoginAt);
    }

    // ========== 辅助方法 ==========

    /**
     * 遮盖 Token(用于日志记录)
     * 
     * @param token Token
     * @return 遮盖后的 Token
     */
    private String maskToken(String token) {
        if (token == null || token.length() < 10) {
            return "***";
        }
        return token.substring(0, 10) + "***";
    }
}
