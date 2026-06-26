package com.weiransoft.woagent.api.config;

import org.jasypt.encryption.StringEncryptor;
import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Jasypt 加密配置
 * 用于加密 application.yml 中的敏感配置项（API Key、JWT Secret、数据库密码等）
 * 
 * 使用方式：
 * 1. 设置环境变量 JASYPT_ENCRYPTOR_PASSWORD（加密主密码）
 * 2. 使用 Jasypt CLI 加密敏感值：java -cp jasypt-1.9.3.jar org.jasypt.intf.cli.JasyptPBEStringEncryptionCLI
 * 3. 在配置文件中使用 ENC(...) 格式引用加密后的值
 * 
 * 示例：
 *   apiKey: ENC(加密后的密文)
 * 
 * 启动时传递 JVM 参数：
 *   -Djasypt.encryptor.password=你的主密码
 * 或设置环境变量：
 *   export JASYPT_ENCRYPTOR_PASSWORD=你的主密码
 * 
 * @author woagent
 */
@Configuration
public class JasyptConfig {

    private static final Logger log = LoggerFactory.getLogger(JasyptConfig.class);

    /** 加密算法：PBEWithMD5AndDES（默认）或 PBEWithHMACSHA512AndAES_256（更强） */
    private static final String DEFAULT_ALGORITHM = "PBEWithHMACSHA512AndAES_256";

    /** 密钥生成迭代次数 */
    private static final int DEFAULT_KEY_OBTENTION_ITERATIONS = 1000;

    /** 连接池大小 */
    private static final String DEFAULT_POOL_SIZE = "4";

    /** 加密主密码（从环境变量或 JVM 参数读取） */
    @Value("${jasypt.encryptor.password:}")
    private String encryptorPassword;

    /**
     * 创建 Jasypt 字符串加密器
     * 使用 AES-256 算法，支持连接池，线程安全
     * 
     * 如果未配置加密密码，则返回一个透传加密器（不加密），
     * 确保在未配置 Jasypt 时应用仍能正常启动
     * 
     * @return StringEncryptor 实例
     */
    @Bean("jasyptStringEncryptor")
    public StringEncryptor stringEncryptor() {
        if (encryptorPassword == null || encryptorPassword.isEmpty()) {
            log.warn("Jasypt 加密密码未配置，使用透传模式（明文存储）。"
                    + "生产环境请设置 JASYPT_ENCRYPTOR_PASSWORD 环境变量。");
            return new NoOpStringEncryptor();
        }

        log.info("初始化 Jasypt 加密器，算法: {}", DEFAULT_ALGORITHM);

        PooledPBEStringEncryptor encryptor = new PooledPBEStringEncryptor();
        SimpleStringPBEConfig config = new SimpleStringPBEConfig();

        // 加密密码
        config.setPassword(encryptorPassword);
        // 加密算法
        config.setAlgorithm(DEFAULT_ALGORITHM);
        // 密钥迭代次数
        config.setKeyObtentionIterations(String.valueOf(DEFAULT_KEY_OBTENTION_ITERATIONS));
        // 连接池大小
        config.setPoolSize(DEFAULT_POOL_SIZE);
        // 盐生成器类名
        config.setSaltGeneratorClassName("org.jasypt.salt.RandomSaltGenerator");
        // 输出类型：Base64
        config.setStringOutputType("base64");

        encryptor.setConfig(config);
        return encryptor;
    }

    /**
     * 透传加密器（不加密）
     * 当未配置加密密码时使用，确保应用正常启动
     */
    private static class NoOpStringEncryptor implements StringEncryptor {

        @Override
        public String encrypt(String message) {
            log.warn("Jasypt 未配置，使用明文加密（非安全模式）");
            return message;
        }

        @Override
        public String decrypt(String encryptedMessage) {
            // 如果值是 ENC(...) 格式但未配置加密器，尝试移除前缀
            if (encryptedMessage != null && encryptedMessage.startsWith("ENC(") && encryptedMessage.endsWith(")")) {
                log.warn("检测到 ENC(...) 加密值但 Jasypt 未配置，返回原始值");
                return encryptedMessage.substring(4, encryptedMessage.length() - 1);
            }
            return encryptedMessage;
        }
    }
}