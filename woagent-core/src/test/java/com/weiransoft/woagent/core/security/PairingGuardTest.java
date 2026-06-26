package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PairingGuard 测试
 *
 * 测试配对守卫的核心功能：
 * 1. 配对码生成
 * 2. 配对验证
 * 3. Token认证
 * 4. 防暴力破解
 * 5. 并发生成
 *
 * @author woagent
 * @since 2026-04-11
 */
@DisplayName("PairingGuard 单元测试")
class PairingGuardTest {

    /**
     * 测试需要配对的PairingGuard
     */
    private PairingGuard pairingGuardWithPairing;

    /**
     * 测试不需要配对的PairingGuard
     */
    private PairingGuard pairingGuardWithoutPairing;

    @BeforeEach
    void setUp() {
        pairingGuardWithPairing = new PairingGuard(true, null);
        pairingGuardWithoutPairing = new PairingGuard(false, null);
    }

    // ==================== 配对码生成测试 ====================

    @Test
    @DisplayName("生成配对码")
    void testGeneratePairingCode() {
        String code = pairingGuardWithPairing.getPairingCode();
        assertNotNull(code, "配对码不应该为null");
        assertEquals(6, code.length(), "配对码长度应该是6位");
        assertTrue(code.matches("\\d{6}"), "配对码应该是6位数字");
    }

    @Test
    @DisplayName("生成新配对码")
    void testGenerateNewPairingCode() {
        String firstCode = pairingGuardWithPairing.getPairingCode();

        String newCode = pairingGuardWithPairing.generateNewPairingCode();

        assertNotNull(newCode, "新配对码不应该为null");
        assertEquals(6, newCode.length(), "新配对码长度应该是6位");
        assertNotEquals(firstCode, newCode, "新配对码应该与旧的配对码不同");
    }

    @Test
    @DisplayName("不需要配对时获取配对码返回null")
    void testGetPairingCodeWhenNotRequired() {
        String code = pairingGuardWithoutPairing.getPairingCode();
        assertNull(code, "不需要配对时配对码应该是null");
    }

    @Test
    @DisplayName("不需要配对时生成新配对码返回null")
    void testGenerateNewPairingCodeWhenNotRequired() {
        String code = pairingGuardWithoutPairing.generateNewPairingCode();
        assertNull(code, "不需要配对时生成新配对码应该返回null");
    }

    // ==================== 配对码唯一性测试 ====================

    @Test
    @DisplayName("配对码唯一性")
    void testPairingCodeUniqueness() {
        Set<String> codes = new HashSet<>();
        int iterations = 1000;

        for (int i = 0; i < iterations; i++) {
            PairingGuard guard = new PairingGuard(true, null);
            String code = guard.getPairingCode();
            codes.add(code);
        }

        double uniquenessRate = (double) codes.size() / iterations;
        assertTrue(uniquenessRate > 0.90,
            "配对码唯一性应该超过90%，实际: " + (uniquenessRate * 100) + "%");
    }

    @Test
    @DisplayName("配对码范围验证")
    void testPairingCodeRange() {
        for (int i = 0; i < 100; i++) {
            PairingGuard guard = new PairingGuard(true, null);
            String code = guard.getPairingCode();
            int codeInt = Integer.parseInt(code);
            assertTrue(codeInt >= 100000 && codeInt <= 999999,
                "配对码应该在100000-999999范围内，实际: " + codeInt);
        }
    }

    // ==================== 配对验证测试 ====================

    @Test
    @DisplayName("正确的配对码验证成功")
    void testTryPairWithCorrectCode() {
        String code = pairingGuardWithPairing.getPairingCode();

        PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(code);

        assertTrue(result.isSuccess(), "正确的配对码应该验证成功");
        assertNotNull(result.getToken(), "成功的配对应该返回token");
        assertFalse(result.isLocked(), "成功的配对不应该被锁定");
    }

    @Test
    @DisplayName("错误的配对码验证失败")
    void testTryPairWithWrongCode() {
        String correctCode = pairingGuardWithPairing.getPairingCode();
        String wrongCode = String.format("%06d", (Integer.parseInt(correctCode) + 1) % 900000 + 100000);

        PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(wrongCode);

        assertFalse(result.isSuccess(), "错误的配对码应该验证失败");
        assertNull(result.getToken(), "失败的配对不应该返回token");
        assertFalse(result.isLocked(), "单次失败不应该被锁定");
    }

    @Test
    @DisplayName("配对成功后生成新的配对码")
    void testNewPairingCodeAfterSuccess() {
        String oldCode = pairingGuardWithPairing.getPairingCode();

        pairingGuardWithPairing.tryPair(oldCode);

        String newCode = pairingGuardWithPairing.getPairingCode();
        assertNotEquals(oldCode, newCode, "配对成功后应该生成新的配对码");
    }

    // ==================== 防暴力破解测试 ====================

    @Test
    @DisplayName("多次失败后锁定")
    void testLockoutAfterMultipleFailures() throws InterruptedException {
        String correctCode = pairingGuardWithPairing.getPairingCode();
        String wrongCode = "000000";

        for (int i = 0; i < 4; i++) {
            PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(wrongCode);
            assertFalse(result.isSuccess(), "第" + (i + 1) + "次错误不应该成功");
            assertFalse(result.isLocked(), "第" + (i + 1) + "次错误不应该触发锁定");
        }

        PairingGuard.PairingResult lockedResult = pairingGuardWithPairing.tryPair(wrongCode);
        assertFalse(lockedResult.isSuccess(), "第5次错误应该失败");
        assertTrue(lockedResult.isLocked(), "第5次错误应该触发锁定");
        assertTrue(lockedResult.getLockoutSeconds() > 0, "锁定时间应该大于0");
    }

    @Test
    @DisplayName("锁定期间验证失败")
    void testVerifyFailsDuringLockout() throws InterruptedException {
        String wrongCode = "000000";

        for (int i = 0; i < 5; i++) {
            pairingGuardWithPairing.tryPair(wrongCode);
        }

        String correctCode = pairingGuardWithPairing.getPairingCode();
        PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(correctCode);

        assertFalse(result.isSuccess(), "锁定期间验证应该失败");
        assertTrue(result.isLocked(), "应该仍然处于锁定状态");
    }

    // ==================== Token认证测试 ====================

    @Test
    @DisplayName("有效token认证成功")
    void testIsAuthenticatedWithValidToken() {
        String code = pairingGuardWithPairing.getPairingCode();
        PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(code);
        String token = result.getToken();

        assertTrue(pairingGuardWithPairing.isAuthenticated(token), "有效的token应该认证成功");
    }

    @Test
    @DisplayName("无效token认证失败")
    void testIsAuthenticatedWithInvalidToken() {
        assertFalse(pairingGuardWithPairing.isAuthenticated("invalid-token"),
            "无效的token应该认证失败");
    }

    @Test
    @DisplayName("不需要配对时所有token都有效")
    void testIsAuthenticatedWhenPairingNotRequired() {
        assertTrue(pairingGuardWithoutPairing.isAuthenticated("any-token"),
            "不需要配对时所有token都应该有效");
    }

    // ==================== 状态查询测试 ====================

    @Test
    @DisplayName("初始状态未配对")
    void testIsPairedInitially() {
        assertFalse(pairingGuardWithPairing.isPaired(), "初始状态应该未配对");
        assertFalse(pairingGuardWithoutPairing.isPaired(), "初始状态应该未配对");
    }

    @Test
    @DisplayName("配对成功后状态为已配对")
    void testIsPairedAfterSuccess() {
        String code = pairingGuardWithPairing.getPairingCode();
        pairingGuardWithPairing.tryPair(code);

        assertTrue(pairingGuardWithPairing.isPaired(), "配对成功后应该标记为已配对");
    }

    @Test
    @DisplayName("获取已配对的tokens")
    void testGetTokens() {
        String code = pairingGuardWithPairing.getPairingCode();
        pairingGuardWithPairing.tryPair(code);

        String[] tokens = pairingGuardWithPairing.getTokens();
        assertNotNull(tokens, "tokens不应该为null");
        assertEquals(1, tokens.length, "应该有一个已配对的token");
    }

    @Test
    @DisplayName("加载已存在的tokens")
    void testLoadExistingTokens() {
        String code = pairingGuardWithPairing.getPairingCode();
        PairingGuard.PairingResult result = pairingGuardWithPairing.tryPair(code);
        String token = result.getToken();

        String hashedToken = PairingGuard.hashToken(token);

        PairingGuard newGuard = new PairingGuard(true, new String[]{hashedToken});

        assertTrue(newGuard.isAuthenticated(token), "加载的token应该有效");
        assertTrue(newGuard.isPaired(), "加载token后应该标记为已配对");
    }

    // ==================== Token哈希测试 ====================

    @Test
    @DisplayName("Token哈希一致性")
    void testHashTokenConsistency() {
        String token = "test-token-123";

        String hash1 = PairingGuard.hashToken(token);
        String hash2 = PairingGuard.hashToken(token);

        assertEquals(hash1, hash2, "同一个token的哈希应该一致");
        assertNotEquals(token, hash1, "哈希值应该与原始token不同");
    }

    @Test
    @DisplayName("不同token哈希不同")
    void testDifferentTokensHashDifferently() {
        String hash1 = PairingGuard.hashToken("token-1");
        String hash2 = PairingGuard.hashToken("token-2");

        assertNotEquals(hash1, hash2, "不同token的哈希应该不同");
    }

    @Test
    @DisplayName("哈希值长度")
    void testHashLength() {
        String hash = PairingGuard.hashToken("any-token");

        assertEquals(64, hash.length(), "SHA-256哈希应该是64字符（十六进制）");
        assertTrue(hash.matches("[0-9a-f]+"), "哈希应该只包含十六进制字符");
    }

    // ==================== 并发测试 ====================

    @Test
    @DisplayName("并发生成配对码")
    void testConcurrentPairingCodeGeneration() throws InterruptedException {
        Set<String> codes = java.util.concurrent.ConcurrentHashMap.newKeySet();
        int threadCount = 10;
        int codesPerThread = 100;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < codesPerThread; j++) {
                    PairingGuard guard = new PairingGuard(true, null);
                    codes.add(guard.getPairingCode());
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        int totalCodes = threadCount * codesPerThread;
        double uniquenessRate = (double) codes.size() / totalCodes;

        assertTrue(uniquenessRate > 0.90,
            "并发生成的配对码唯一性应该超过90%，实际: " + (uniquenessRate * 100) + "%");
    }

    // ==================== 需要配对标志测试 ====================

    @Test
    @DisplayName("需要配对标志")
    void testIsRequirePairing() {
        assertTrue(pairingGuardWithPairing.isRequirePairing(), "应该设置需要配对");
        assertFalse(pairingGuardWithoutPairing.isRequirePairing(), "不应该设置需要配对");
    }
}