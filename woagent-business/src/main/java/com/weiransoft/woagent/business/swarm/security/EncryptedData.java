package com.weiransoft.woagent.business.swarm.security;

import java.time.Instant;
import java.util.Arrays;

/**
 * 加密数据
 * 封装加密后的数据
 */
public class EncryptedData {

    /**
     * 初始化向量
     */
    private final byte[] iv;

    /**
     * 密文
     */
    private final byte[] ciphertext;

    /**
     * 加密时间
     */
    private final Instant encryptedAt;

    /**
     * 构造方法
     * 
     * @param iv 初始化向量
     * @param ciphertext 密文
     * @param encryptedAt 加密时间
     */
    public EncryptedData(byte[] iv, byte[] ciphertext, Instant encryptedAt) {
        this.iv = iv != null ? Arrays.copyOf(iv, iv.length) : null;
        this.ciphertext = ciphertext != null ? Arrays.copyOf(ciphertext, ciphertext.length) : null;
        this.encryptedAt = encryptedAt;
    }

    /**
     * 获取 IV（返回副本）
     */
    public byte[] getIv() {
        return iv != null ? Arrays.copyOf(iv, iv.length) : null;
    }

    /**
     * 获取密文（返回副本）
     */
    public byte[] getCiphertext() {
        return ciphertext != null ? Arrays.copyOf(ciphertext, ciphertext.length) : null;
    }

    public Instant getEncryptedAt() {
        return encryptedAt;
    }

    /**
     * 转换为 Base64 字符串
     */
    public String toBase64() {
        return java.util.Base64.getEncoder().encodeToString(ciphertext);
    }
}
