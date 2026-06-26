package com.weiransoft.woagent.core.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 密码编码器
 * 使用 BCrypt 算法进行密码加密， * 
 * BCrypt 是专门为密码存储设计的哈希算法，具有以下优势：
 * 1. 内置盐值：每次加密都会生成不同的盐值
 * 2. 自适应成本因子：可以调整计算复杂度
 * 3. 抗彩虹表攻击：设计上比 SHA-256 更安全
 * 4. 广泛支持：Spring Security 默认使用 BCrypt
 */
@Component
public class PasswordEncoder {

    /**
     * BCrypt 密码编码器实例
     * 使用强度 12（推荐值，范围 4-31）
     */
    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder(12);

    /**
     * 加密密码
     * 
     * @param rawPassword 原始密码
     * @return 加密后的密码（BCrypt 哈希格式）
     */
    public String encode(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("密码不能为空");
        }
        return delegate.encode(rawPassword);
    }

    /**
     * 验证密码
     * 
     * @param rawPassword 原始密码
     * @param encodedPassword 加密后的密码（BCrypt 哈希格式）
     * @return 是否匹配
     */
    public boolean matches(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        return delegate.matches(rawPassword, encodedPassword);
    }
}
