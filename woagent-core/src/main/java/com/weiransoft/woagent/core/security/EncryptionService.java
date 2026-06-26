package com.weiransoft.woagent.core.security;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 加密服务
 * 提供 API Key 等敏感信息的加密和解密功能
 * 
 * 使用 AES/GCM/NoPadding 算法进行加密
 */
@Component
public class EncryptionService {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_SIZE = 128;
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;

    /**
     * 加密字符串
     * 
     * @param data 待加密的数据
     * @param secretKey 密钥（从配置文件读取）
     * @return 加密后的字符串（Base64 编码）
     */
    public String encrypt(String data, String secretKey) {
        // 参数校验提前抛出，避免被 catch 块吞掉
        if (secretKey == null || secretKey.isEmpty()) {
            throw new IllegalArgumentException("secretKey 不能为空");
        }
        try {
            // 生成密钥
            SecretKey key = generateKey(secretKey);

            // 生成 IV
            SecureRandom random = new SecureRandom();
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);

            // 初始化 Cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmParameterSpec);

            // 执行加密
            byte[] encrypted = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));

            // 将 IV 和加密数据合并
            byte[] encryptedWithIv = new byte[IV_LENGTH + encrypted.length];
            System.arraycopy(iv, 0, encryptedWithIv, 0, IV_LENGTH);
            System.arraycopy(encrypted, 0, encryptedWithIv, IV_LENGTH, encrypted.length);

            // 返回 Base64 编码的字符串
            return Base64.getEncoder().encodeToString(encryptedWithIv);
        } catch (IllegalArgumentException e) {
            // 参数校验异常直接抛出，不包装
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("加密失败", e);
        }
    }

    /**
     * 解密字符串
     * 
     * @param encryptedData 加密的数据（Base64 编码）
     * @param secretKey 密钥（从配置文件读取）
     * @return 解密后的原始数据
     */
    public String decrypt(String encryptedData, String secretKey) {
        try {
            // 解码 Base64
            byte[] encryptedWithIv = Base64.getDecoder().decode(encryptedData);
            
            // 提取 IV
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(encryptedWithIv, 0, iv, 0, IV_LENGTH);
            
            // 提取加密数据
            byte[] encrypted = new byte[encryptedWithIv.length - IV_LENGTH];
            System.arraycopy(encryptedWithIv, IV_LENGTH, encrypted, 0, encrypted.length);
            
            // 生成密钥
            SecretKey key = generateKey(secretKey);
            
            // 初始化 Cipher
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmParameterSpec);
            
            // 执行解密
            byte[] decrypted = cipher.doFinal(encrypted);
            
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("解密失败", e);
        }
    }

    /**
     * 从密钥字符串生成 AES 密钥
     * <p>使用 HKDF-SHA256 派生密钥：先 SHA-256 提取（PRK），再 HMAC-SHA256 扩展（OKM）。
     * 相比原始的 SHA-256 单次摘要，HKDF 具备：
     * <ul>
     *   <li>显式 salt 提升对相同密码不同应用的隔离</li>
     *   <li>显式 info 绑定上下文（避免跨用途密钥重用）</li>
     *   <li>长度可扩展（按需生成任意长度的密钥材料）</li>
     * </ul>
     *
     * @param secretKey 密钥字符串（用户提供的密码或主密钥材料）
     * @return AES 密钥
     */
    private SecretKey generateKey(String secretKey) {
        if (secretKey == null || secretKey.isEmpty()) {
            throw new IllegalArgumentException("secretKey 不能为空");
        }
        try {
            byte[] ikm = secretKey.getBytes(StandardCharsets.UTF_8);
            // 1. HKDF Extract：使用应用级固定 salt 提取伪随机密钥 (PRK)
            byte[] salt = "WoAgent-EncryptionService-HKDF-Salt".getBytes(StandardCharsets.UTF_8);
            byte[] prk = hkdfExtract(salt, ikm);
            // 2. HKDF Expand：使用上下文 info 派生 32 字节输出（满足 AES-256 强度）
            byte[] info = "WoAgent-EncryptionService-AES-256".getBytes(StandardCharsets.UTF_8);
            byte[] okm = hkdfExpand(prk, info, 32);
            return new SecretKeySpec(okm, ALGORITHM);
        } catch (Exception e) {
            throw new RuntimeException("生成密钥失败", e);
        }
    }

    /**
     * HKDF Extract 步骤
     * PRK = HMAC-SHA256(salt, IKM)
     *
     * @param salt 盐（可为空，此时按 RFC 5869 用 0 长度盐）
     * @param ikm  输入密钥材料
     * @return 32 字节 PRK
     */
    private static byte[] hkdfExtract(byte[] salt, byte[] ikm) throws Exception {
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        // RFC 5869：如果 salt 为空，使用 0 长度的盐
        byte[] effectiveSalt = (salt != null && salt.length > 0) ? salt : new byte[0];
        mac.init(new javax.crypto.spec.SecretKeySpec(effectiveSalt, "HmacSHA256"));
        return mac.doFinal(ikm);
    }

    /**
     * HKDF Expand 步骤
     * OKM = T(1) || T(2) || ... || T(N)
     * T(i) = HMAC-SHA256(PRK, T(i-1) || info || i)
     *
     * @param prk  HKDF Extract 的输出
     * @param info 上下文信息
     * @param len  期望输出长度（字节）
     * @return len 字节的 OKM
     */
    private static byte[] hkdfExpand(byte[] prk, byte[] info, int len) throws Exception {
        if (len <= 0 || len > 255 * 32) {
            throw new IllegalArgumentException("HKDF 输出长度超出范围（必须 1..8160）");
        }
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(prk, "HmacSHA256"));
        byte[] result = new byte[len];
        int pos = 0;
        byte[] t = new byte[0];
        int counter = 1;
        while (pos < len) {
            mac.reset();
            mac.update(t);
            if (info != null) {
                mac.update(info);
            }
            mac.update((byte) counter);
            t = mac.doFinal();
            int copy = Math.min(t.length, len - pos);
            System.arraycopy(t, 0, result, pos, copy);
            pos += copy;
            counter++;
        }
        return result;
    }

    /**
     * 生成随机密钥
     * 
     * @return 随机密钥字符串（Base64 编码）
     */
    public String generateRandomKey() {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance(ALGORITHM);
            keyGenerator.init(KEY_SIZE);
            SecretKey secretKey = keyGenerator.generateKey();
            return Base64.getEncoder().encodeToString(secretKey.getEncoded());
        } catch (Exception e) {
            throw new RuntimeException("生成随机密钥失败", e);
        }
    }
}
