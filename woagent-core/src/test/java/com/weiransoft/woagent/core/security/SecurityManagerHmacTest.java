package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SecurityManager HMAC 签名单元测试
 * <p>验证修复后的 token 生成/校验使用真实 HMAC-SHA256 签名，
 * 任何伪造或篡改的 token 都会被拒绝</p>
 */
@DisplayName("SecurityManager HMAC 签名测试")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SecurityManagerHmacTest {

    private SecurityManager securityManager;
    private byte[] testKey;

    @BeforeEach
    void setUp() {
        // 32 字节测试密钥
        testKey = "this-is-a-32-byte-test-key!!xyzw".getBytes(StandardCharsets.UTF_8);
        assertEquals(32, testKey.length, "测试密钥长度必须为 32 字节");
        securityManager = new SecurityManager(testKey);
    }

    @Test
    @Order(1)
    @DisplayName("1.1 真实 HMAC：生成 token 通过验证")
    void test1_1_generatedTokenValidates() {
        String token = securityManager.generateToken("alice").block();
        assertNotNull(token);
        assertTrue(token.contains("."), "token 必须包含 . 分隔符");
        Boolean valid = securityManager.verifyToken(token).block();
        assertTrue(valid, "合法生成的 token 必须通过验证");
    }

    @Test
    @Order(2)
    @DisplayName("1.2 HMAC 防伪：篡改 payload 后验证失败")
    void test1_2_tamperedPayloadFailsVerification() {
        String token = securityManager.generateToken("alice").block();
        // 篡改 payload 部分（修改 userId 编码）
        String[] parts = token.split("\\.");
        byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[0]);
        String payload = new String(payloadBytes, StandardCharsets.UTF_8);
        // 替换 alice 为 admin
        String tamperedPayload = payload.replace("alice", "admin");
        String tamperedEncodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(tamperedPayload.getBytes(StandardCharsets.UTF_8));
        String tamperedToken = tamperedEncodedPayload + "." + parts[1];
        Boolean valid = securityManager.verifyToken(tamperedToken).block();
        assertFalse(valid, "篡改 payload 后的 token 必须被拒绝");
    }

    @Test
    @Order(3)
    @DisplayName("1.3 HMAC 防伪：篡改签名后验证失败")
    void test1_3_tamperedSignatureFailsVerification() {
        String token = securityManager.generateToken("alice").block();
        String[] parts = token.split("\\.");
        // 篡改签名的最后一个字符，确保一定与原字符不同，避免原字符恰好为 'A' 时篡改变成无变化
        char originalLastChar = parts[1].charAt(parts[1].length() - 1);
        char tamperedLastChar = (originalLastChar == 'A') ? 'B' : 'A';
        String tamperedSig = parts[1].substring(0, parts[1].length() - 1) + tamperedLastChar;
        String tamperedToken = parts[0] + "." + tamperedSig;
        Boolean valid = securityManager.verifyToken(tamperedToken).block();
        assertFalse(valid, "篡改签名后的 token 必须被拒绝");
    }

    @Test
    @Order(4)
    @DisplayName("1.4 伪造攻击：使用不同密钥签名的 token 被拒绝")
    void test1_4_forgedTokenFromDifferentKeyFails() {
        // 用另一组密钥签发
        byte[] otherKey = "another-32-byte-secret-keyxyzw!!".getBytes(StandardCharsets.UTF_8);
        assertEquals(32, otherKey.length);
        SecurityManager otherManager = new SecurityManager(otherKey);
        String forgedToken = otherManager.generateToken("admin").block();
        // 用原始 securityManager 验证
        Boolean valid = securityManager.verifyToken(forgedToken).block();
        assertFalse(valid, "用其他密钥签发的 token 必须被拒绝");
    }

    @Test
    @Order(5)
    @DisplayName("1.5 getUserIdFromToken：从合法 token 中正确提取 userId")
    void test1_5_getUserIdFromToken() {
        String token = securityManager.generateToken("alice").block();
        String userId = securityManager.getUserIdFromToken(token).block();
        assertEquals("alice", userId);
    }

    @Test
    @Order(6)
    @DisplayName("1.6 非法输入：null/空 token 被拒绝")
    void test1_6_nullAndEmptyTokenRejected() {
        assertFalse(securityManager.verifyToken(null).block());
        assertFalse(securityManager.verifyToken("").block());
        assertFalse(securityManager.verifyToken("not.a.valid.token").block());
        assertFalse(securityManager.verifyToken("only-one-part").block());
    }

    @Test
    @Order(7)
    @DisplayName("1.7 非法输入：非法 base64 payload 被拒绝")
    void test1_7_invalidBase64PayloadRejected() {
        String invalidToken = "!!!notbase64!!!.signature";
        assertFalse(securityManager.verifyToken(invalidToken).block());
    }

    @Test
    @Order(8)
    @DisplayName("1.8 userId 包含特殊字符（管道符）正确转义与反解析")
    void test1_8_specialCharsInUserIdHandledCorrectly() {
        // 包含 | 和 \ 的用户 ID
        String trickyUserId = "user|with|pipe\\and\\backslash";
        String token = securityManager.generateToken(trickyUserId).block();
        assertTrue(securityManager.verifyToken(token).block(), "特殊字符 userId 必须能正确验证");
        String extracted = securityManager.getUserIdFromToken(token).block();
        assertEquals(trickyUserId, extracted, "特殊字符 userId 必须能正确反解析");
    }

    @Test
    @Order(9)
    @DisplayName("1.9 userId null 抛 IllegalArgumentException")
    void test1_9_nullUserIdThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> securityManager.generateToken(null).block());
        assertThrows(IllegalArgumentException.class,
                () -> securityManager.generateToken("").block());
    }

    @Test
    @Order(10)
    @DisplayName("1.10 密钥长度 < 32 字节抛 IllegalArgumentException")
    void test1_10_shortKeyRejected() {
        byte[] shortKey = new byte[]{1, 2, 3, 4};
        assertThrows(IllegalArgumentException.class, () -> new SecurityManager(shortKey));
        assertThrows(IllegalArgumentException.class, () -> new SecurityManager(null));
    }
}
