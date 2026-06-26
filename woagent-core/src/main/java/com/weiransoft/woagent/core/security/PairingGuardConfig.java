package com.weiransoft.woagent.core.security;

import com.weiransoft.woagent.core.entity.Config;
import com.weiransoft.woagent.core.repository.ConfigRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;

import java.util.ArrayList;
import java.util.List;

/**
 * 配对守卫配置
 * 管理 PairingGuard 的生命周期和配置
 */
@Configuration
public class PairingGuardConfig {

    private static final Logger logger = LoggerFactory.getLogger(PairingGuardConfig.class);
    private static final String TOKENS_CONFIG_KEY = "WoAgent.security.paired_tokens";

    @Value("${WoAgent.security.require-pairing:true}")
    private boolean requirePairing;

    @Autowired
    @Lazy
    private ConfigRepository configRepository;

    @Autowired
    private ObjectMapper objectMapper;
    
    // 缓存加载的 token，避免重复查询
    private volatile String[] cachedTokens;
    
    // PairingGuard 实例，用于在 @PostConstruct 中加载 token
    private PairingGuard pairingGuard;

    /**
     * 构造方法
     */
    public PairingGuardConfig() {
        logger.info("PairingGuardConfig 构造函数被调用");
    }

    /**
     * 初始化方法
     */
    @PostConstruct
    public void init() {
        logger.info("PairingGuardConfig 初始化方法被调用");
    }

    /**
     * 创建 PairingGuard 实例
     * 使用延迟初始化策略，确保 Repository 完全初始化后才加载 token
     *
     * @return PairingGuard 实例
     */
    @Bean
    public PairingGuard pairingGuard() {
        // 先创建 PairingGuard 实例，暂时不加载 token
        // token 将在 @PostConstruct 方法中加载
        this.pairingGuard = new PairingGuard(requirePairing, new String[0]);
        
        // 每次重启都生成新的配对码并在日志中显示
        if (requirePairing) {
            // 强制生成新的配对码
            String pairingCode = generateNewPairingCode(this.pairingGuard);
            if (pairingCode != null) {
                logger.info("========================================");
                logger.info("配对码: {}", pairingCode);
                logger.info("请在 WoAgent Desktop 中输入此配对码进行配对");
                logger.info("========================================");
            }
        }
        
        return this.pairingGuard;
    }
    
    /**
     * 初始化 PairingGuard，加载已保存的 token
     * 在 Spring 容器完全初始化后执行
     */
    @PostConstruct
    public void initializePairingGuard() {
        logger.info("初始化 PairingGuard，加载已保存的 token...");
        
        try {
            // 加载现有 token
            String[] existingTokens = loadExistingTokens();
            
            // 将已存在的 token 加载到 PairingGuard
            if (existingTokens.length > 0 && this.pairingGuard != null) {
                this.pairingGuard.loadExistingTokens(existingTokens);
                logger.info("成功加载 {} 个已保存的 token，重启后仍然有效", existingTokens.length);
            } else {
                logger.info("没有已保存的 token，需要重新配对");
            }
        } catch (Exception e) {
            logger.error("初始化 PairingGuard 失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成新的配对码
     *
     * @param guard PairingGuard 实例
     * @return 新的配对码
     */
    private String generateNewPairingCode(PairingGuard guard) {
        return guard.generateNewPairingCode();
    }

    /**
     * 加载现有的 token
     * 使用事务确保数据一致性
     *
     * @return token 数组
     */
    @Transactional(readOnly = true)
    public String[] loadExistingTokens() {
        // 如果已经缓存，直接返回缓存的 token
        if (cachedTokens != null) {
            logger.info("使用缓存的 token，共 {} 个", cachedTokens.length);
            return cachedTokens;
        }
        
        List<String> tokens = new ArrayList<>();
        
        try {
            // 延迟加载检查
            if (configRepository == null) {
                logger.warn("ConfigRepository 尚未初始化，跳过 token 加载");
                cachedTokens = new String[0];
                return cachedTokens;
            }
            
            // 从数据库加载 token
            var configOptional = configRepository.findByKey(TOKENS_CONFIG_KEY);
            if (configOptional.isPresent()) {
                Config config = configOptional.get();
                String value = config.getValue();
                if (value != null && !value.isEmpty()) {
                    // 解析 JSON 数组
                    String[] tokenArray = objectMapper.readValue(value, String[].class);
                    for (String token : tokenArray) {
                        if (token != null && !token.isEmpty()) {
                            tokens.add(token);
                        }
                    }
                    logger.info("从数据库加载了 {} 个已配对的 token", tokens.size());
                }
            } else {
                logger.info("Token 配置不存在，将创建新的配对码");
            }
        } catch (JsonProcessingException e) {
            logger.error("解析 token 配置失败: {}", e.getMessage(), e);
        } catch (Exception e) {
            logger.error("加载 token 配置失败: {}", e.getMessage(), e);
        }
        
        cachedTokens = tokens.toArray(new String[0]);
        return cachedTokens;
    }

    /**
     * 保存 token 到数据库
     * 使用事务确保数据一致性
     *
     * @param guard PairingGuard 实例
     */
    @Transactional
    public void saveTokens(PairingGuard guard) {
        try {
            // 获取所有 token 哈希
            String[] hashedTokens = guard.getTokens();
            
            // 转换为 JSON 字符串
            String jsonValue = objectMapper.writeValueAsString(hashedTokens);
            
            // 保存到数据库
            var configOptional = configRepository.findByKey(TOKENS_CONFIG_KEY);
            Config config;
            if (configOptional.isPresent()) {
                config = configOptional.get();
                config.setValue(jsonValue);
                logger.debug("更新已存在的 token 配置");
            } else {
                config = Config.createApplicationConfig(TOKENS_CONFIG_KEY, jsonValue);
                config.setSecurityLevel("HIGH");
                config.setDescription("WoAgent 已配对的 token（SHA-256 哈希）");
                logger.debug("创建新的 token 配置");
            }
            
            configRepository.save(config);
            
            // 更新缓存
            cachedTokens = hashedTokens;
            
            logger.info("已保存 {} 个 token 到数据库", hashedTokens.length);
        } catch (JsonProcessingException e) {
            logger.error("序列化 token 失败: {}", e.getMessage(), e);
        } catch (Exception e) {
            logger.error("保存 token 到数据库失败: {}", e.getMessage(), e);
        }
    }
}
