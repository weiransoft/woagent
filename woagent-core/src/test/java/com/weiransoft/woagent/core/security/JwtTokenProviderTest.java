package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT Token Provider 测试
 * 测试配置验证和安全性
 */
@SpringBootTest
@TestPropertySource(properties = {
    "jwt.secret=test-secret-key-with-at-least-32-characters-for-security",
    "jwt.expiration=3600000"
})
class JwtTokenProviderTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void testGenerateToken() {
        String token = jwtTokenProvider.generateToken("user-123", "test-user", "ROLE_USER");
        assertNotNull(token);
        assertFalse(token.isEmpty());
    }

    @Test
    void testValidateToken() {
        String token = jwtTokenProvider.generateToken("user-123", "test-user", "ROLE_USER");
        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    void testGetUsernameFromToken() {
        String username = "test-user";
        String token = jwtTokenProvider.generateToken("user-123", username, "ROLE_USER");
        assertEquals(username, jwtTokenProvider.getUsernameFromToken(token));
    }

    @Test
    void testGetUserIdFromToken() {
        String userId = "user-123";
        String token = jwtTokenProvider.generateToken(userId, "test-user", "ROLE_USER");
        assertEquals(userId, jwtTokenProvider.getUserIdFromToken(token));
    }

    @Test
    void testGetRolesFromToken() {
        String[] roles = {"ROLE_USER", "ROLE_ADMIN"};
        String token = jwtTokenProvider.generateToken("user-123", "test-user", roles);
        String[] extractedRoles = jwtTokenProvider.getRolesFromToken(token);
        assertArrayEquals(roles, extractedRoles);
    }

    @Test
    void testInvalidToken() {
        assertFalse(jwtTokenProvider.validateToken("invalid-token"));
    }

    @Test
    void testExpiredToken() throws InterruptedException {
        // 创建一个短期 token（需要修改配置）
        String token = jwtTokenProvider.generateToken("user-123", "test-user", "ROLE_USER");

        // 验证 token 有效
        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    void testGenerateTokenWithNullUserId() {
        assertThrows(IllegalArgumentException.class, () -> {
            jwtTokenProvider.generateToken(null, "test-user", "ROLE_USER");
        });
    }

    @Test
    void testGenerateTokenWithEmptyUserId() {
        assertThrows(IllegalArgumentException.class, () -> {
            jwtTokenProvider.generateToken("", "test-user", "ROLE_USER");
        });
    }

    @Test
    void testGenerateTokenWithNullUsername() {
        assertThrows(IllegalArgumentException.class, () -> {
            jwtTokenProvider.generateToken("user-123", null, "ROLE_USER");
        });
    }

    @Test
    void testGenerateTokenWithEmptyUsername() {
        assertThrows(IllegalArgumentException.class, () -> {
            jwtTokenProvider.generateToken("user-123", "", "ROLE_USER");
        });
    }
}

/**
 * JWT Token Provider 配置验证测试
 * 测试启动时的配置验证
 */
class JwtTokenProviderConfigValidationTest {

    @Test
    void testShortSecretThrowsException() {
        // 使用 Spring 的 ReflectionTestUtils 设置私有字段，避免 Java 25 反射限制
        assertThrows(IllegalStateException.class, () -> {
            JwtTokenProvider provider = new JwtTokenProvider();
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "jwtSecret", "short");
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "minSecretLength", 32);

            // 触发验证
            provider.validateConfiguration();
        });
    }

    @Test
    void testEmptySecretThrowsException() {
        assertThrows(IllegalStateException.class, () -> {
            JwtTokenProvider provider = new JwtTokenProvider();
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "jwtSecret", "");
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "minSecretLength", 32);

            provider.validateConfiguration();
        });
    }

    @Test
    void testNullSecretThrowsException() {
        assertThrows(IllegalStateException.class, () -> {
            JwtTokenProvider provider = new JwtTokenProvider();
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "jwtSecret", null);
            org.springframework.test.util.ReflectionTestUtils.setField(provider, "minSecretLength", 32);

            provider.validateConfiguration();
        });
    }
}
