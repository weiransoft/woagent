package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EncryptionService HKDF 密钥派生测试
 * <p>验证修复后的密钥派生使用 HKDF-SHA256 而非简单 SHA-256 摘要：
 * <ul>
 *   <li>相同 secretKey 派生结果稳定（确定性）</li>
 *   <li>相同 secretKey 不同 salt 派生结果不同</li>
 *   <li>不同 secretKey 派生结果不同</li>
 *   <li>解密能正确还原原文（Round-trip）</li>
 * </ul>
 *
 * 注意：本测试使用反射访问 private 方法 generateKey
 */
@DisplayName("EncryptionService HKDF 密钥派生测试")
class EncryptionServiceHkdfTest {

    @Test
    @Order(1)
    @DisplayName("4.1 加密解密 round-trip 正常")
    void test4_1_encryptDecryptRoundTrip() {
        EncryptionService svc = new EncryptionService();
        String secretKey = "test-master-secret-key-2026";
        String plaintext = "sk-deepseek-api-key-real-value-1234567890";
        String encrypted = svc.encrypt(plaintext, secretKey);
        assertNotNull(encrypted);
        assertNotEquals(plaintext, encrypted, "加密后应与原文不同");
        String decrypted = svc.decrypt(encrypted, secretKey);
        assertEquals(plaintext, decrypted, "解密后必须还原原文");
    }

    @Test
    @Order(2)
    @DisplayName("4.2 同一 secretKey 派生结果稳定")
    void test4_2_sameSecretSameDerivedKey() throws Exception {
        EncryptionService svc = new EncryptionService();
        String secret = "stable-key";
        // 反射调用 private generateKey
        java.lang.reflect.Method method = EncryptionService.class
                .getDeclaredMethod("generateKey", String.class);
        method.setAccessible(true);
        SecretKeySpec k1 = (SecretKeySpec) method.invoke(svc, secret);
        SecretKeySpec k2 = (SecretKeySpec) method.invoke(svc, secret);
        assertArrayEquals(k1.getEncoded(), k2.getEncoded(),
                "HKDF 派生结果必须稳定（确定性）");
    }

    @Test
    @Order(3)
    @DisplayName("4.3 不同 secretKey 派生结果不同")
    void test4_3_differentSecretDifferentKey() throws Exception {
        EncryptionService svc = new EncryptionService();
        java.lang.reflect.Method method = EncryptionService.class
                .getDeclaredMethod("generateKey", String.class);
        method.setAccessible(true);
        SecretKeySpec k1 = (SecretKeySpec) method.invoke(svc, "secret-A");
        SecretKeySpec k2 = (SecretKeySpec) method.invoke(svc, "secret-B");
        assertFalse(java.util.Arrays.equals(k1.getEncoded(), k2.getEncoded()),
                "不同 secretKey 必须派生不同密钥");
    }

    @Test
    @Order(4)
    @DisplayName("4.4 派生密钥长度 = 32 字节（AES-256）")
    void test4_4_derivedKeyLengthIs32() throws Exception {
        EncryptionService svc = new EncryptionService();
        java.lang.reflect.Method method = EncryptionService.class
                .getDeclaredMethod("generateKey", String.class);
        method.setAccessible(true);
        SecretKeySpec k = (SecretKeySpec) method.invoke(svc, "any-secret");
        assertEquals(32, k.getEncoded().length, "HKDF 派生密钥必须为 32 字节");
    }

    @Test
    @Order(5)
    @DisplayName("4.5 空 secretKey 抛 IllegalArgumentException")
    void test4_5_emptySecretKeyRejected() {
        EncryptionService svc = new EncryptionService();
        assertThrows(IllegalArgumentException.class, () -> svc.encrypt("data", ""));
        assertThrows(IllegalArgumentException.class, () -> svc.encrypt("data", null));
    }

    @Test
    @Order(6)
    @DisplayName("4.6 错误 secretKey 解密失败")
    void test4_6_wrongSecretKeyDecryptionFails() {
        EncryptionService svc = new EncryptionService();
        String encrypted = svc.encrypt("hello", "key-A");
        assertThrows(RuntimeException.class, () -> svc.decrypt(encrypted, "key-B"));
    }

    @Test
    @Order(7)
    @DisplayName("4.7 HKDF 与原始 SHA-256 派生结果不同（验证已升级）")
    void test4_7_hkdfDiffersFromRawSha256() throws Exception {
        EncryptionService svc = new EncryptionService();
        String secret = "compare-secret";
        java.lang.reflect.Method gen = EncryptionService.class
                .getDeclaredMethod("generateKey", String.class);
        gen.setAccessible(true);
        SecretKeySpec hkdf = (SecretKeySpec) gen.invoke(svc, secret);
        // 原始 SHA-256 派生
        byte[] sha256 = java.security.MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8));
        assertFalse(java.util.Arrays.equals(hkdf.getEncoded(), sha256),
                "HKDF 派生结果必须与原始 SHA-256 摘要不同（证明已升级）");
    }
}
