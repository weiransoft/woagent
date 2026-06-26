package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SecurityManager 单元测试")
class SecurityManagerTest {

    private SecurityManager securityManager;

    @BeforeEach
    void setUp() {
        securityManager = new SecurityManager();
    }

    @Test
    @DisplayName("生成 UUID")
    void testGenerateUUID() {
        String uuid = securityManager.generateUUID();
        assertNotNull(uuid);
        assertEquals(36, uuid.length());
    }

    @Test
    @DisplayName("加密密码 - 成功")
    void testEncryptPassword() {
        String password = "password123";
        StepVerifier.create(securityManager.encryptPassword(password))
                .expectNextMatches(encrypted -> encrypted != null && !encrypted.equals(password))
                .verifyComplete();
    }

    @Test
    @DisplayName("验证密码 - 匹配")
    void testVerifyPassword_Match() {
        String password = "password123";
        
        securityManager.encryptPassword(password)
                .flatMap(encrypted -> securityManager.verifyPassword(password, encrypted))
                .as(StepVerifier::create)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("验证密码 - 不匹配")
    void testVerifyPassword_Mismatch() {
        String password = "password123";
        String wrongPassword = "wrongPassword";
        
        securityManager.encryptPassword(password)
                .flatMap(encrypted -> securityManager.verifyPassword(wrongPassword, encrypted))
                .as(StepVerifier::create)
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("生成 Token - 成功")
    void testGenerateToken() {
        String userId = "user-123";
        
        StepVerifier.create(securityManager.generateToken(userId))
                .expectNextMatches(token -> token != null && token.length() > 0)
                .verifyComplete();
    }

    @Test
    @DisplayName("验证 Token - 有效")
    void testVerifyToken_Valid() {
        String userId = "user-123";
        
        securityManager.generateToken(userId)
                .flatMap(token -> securityManager.verifyToken(token))
                .as(StepVerifier::create)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("获取用户ID - 成功")
    void testGetUserIdFromToken() {
        String userId = "user-123";
        
        securityManager.generateToken(userId)
                .flatMap(token -> securityManager.getUserIdFromToken(token))
                .as(StepVerifier::create)
                .expectNext(userId)
                .verifyComplete();
    }
    
    @Test
    @DisplayName("验证 Token - 无效格式")
    void testVerifyToken_InvalidFormat() {
        StepVerifier.create(securityManager.verifyToken("invalid-token-string"))
                .expectNext(false)
                .verifyComplete();
    }
}
