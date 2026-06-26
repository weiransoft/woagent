package com.weiransoft.woagent.core.security;

import com.weiransoft.woagent.core.entity.User;
import com.weiransoft.woagent.core.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证服务
 * 处理用户登录、登出和 Token 管理
 * 
 * 安全特性：
 * - 密码验证使用 BCrypt 安全哈希
 * - Token 登出时加入黑名单
 * - Token 刷新时使旧 Token 失效
 * - 记录登录日志
 */
@Service
public class AuthenticationService {

    private static final Logger logger = LoggerFactory.getLogger(AuthenticationService.class);

    private final JwtTokenProvider tokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final TokenBlacklistService tokenBlacklistService;

    /**
     * 构造函数，通过构造器注入依赖
     * 
     * @param tokenProvider JWT令牌提供者
     * @param passwordEncoder 密码编码器
     * @param userRepository 用户仓储
     * @param tokenBlacklistService Token 黑名单服务
     */
    public AuthenticationService(JwtTokenProvider tokenProvider, 
                                  PasswordEncoder passwordEncoder, 
                                  UserRepository userRepository,
                                  TokenBlacklistService tokenBlacklistService) {
        this.tokenProvider = tokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    /**
     * 用户注册
     *
     * @param username 用户名
     * @param password 密码
     * @param displayName 显示名称
     * @param email 邮箱
     * @return 注册结果，包含用户信息
     * @throws AuthenticationException 当注册失败时
     */
    public Map<String, Object> register(String username, String password, String displayName, String email) {
        logger.info("用户注册: username={}, email={}", username, email);

        try {
            // 检查用户名是否已存在
            if (userRepository.existsByUsername(username)) {
                throw new AuthenticationException("用户名已存在");
            }

            // 检查邮箱是否已存在
            if (email != null && !email.isEmpty() && userRepository.existsByEmail(email)) {
                throw new AuthenticationException("邮箱已被注册");
            }

            // 创建新用户
            User user = User.create(username, "USER");
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setDisplayName(displayName != null ? displayName : username);
            user.setEmail(email);
            user.setStatus("ACTIVE");

            // 保存用户
            user = userRepository.save(user);

            logger.info("用户注册成功: userId={}, username={}", user.getId(), user.getUsername());

            // 构建返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("userId", user.getId());
            result.put("username", user.getUsername());
            result.put("displayName", user.getDisplayName());
            result.put("email", user.getEmail());
            result.put("role", user.getRole());
            result.put("status", user.getStatus());

            return result;
        } catch (AuthenticationException e) {
            logger.error("用户注册失败: username={}, error={}", username, e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("用户注册异常: username={}, error={}", username, e.getMessage());
            throw new AuthenticationException("注册失败: " + e.getMessage());
        }
    }

    /**
     * 用户登录
     *
     * @param username 用户名
     * @param password 密码
     * @return 登录结果，包含 Token 和用户信息
     * @throws AuthenticationException 当认证失败时
     */
    public Map<String, Object> login(String username, String password) {
        logger.info("用户登录: username={}", username);

        try {
            // 从数据库中查找用户
            User user = userRepository.findByUsername(username)
                    .orElseThrow(() -> new AuthenticationException("用户名或密码错误"));

            // 检查用户状态
            if (!"ACTIVE".equals(user.getStatus())) {
                throw new AuthenticationException("用户账号已被禁用");
            }

            // 验证密码
            if (!passwordEncoder.matches(password, user.getPasswordHash())) {
                throw new AuthenticationException("用户名或密码错误");
            }

            // 更新最后登录时间
            user.setLastLoginAt(Instant.now());
            userRepository.save(user);

            // 生成 JWT Token
            String[] roles = new String[]{user.getRole().toLowerCase()};
            String jwtToken = tokenProvider.generateToken(user.getId(), user.getUsername(), roles);

            // 构建返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("token", jwtToken);
            result.put("tokenType", "Bearer");
            result.put("expiresIn", tokenProvider.getExpirationTime());
            result.put("userId", user.getId());
            result.put("username", user.getUsername());
            result.put("displayName", user.getDisplayName());
            result.put("roles", Arrays.asList(roles));

            logger.info("用户登录成功: userId={}, username={}", user.getId(), user.getUsername());

            return result;
        } catch (AuthenticationException e) {
            logger.error("用户登录失败: username={}, error={}", username, e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("用户登录异常: username={}, error={}", username, e.getMessage());
            throw new AuthenticationException("登录失败: " + e.getMessage());
        }
    }

    /**
     * 刷新 Token
     *
     * @param oldToken 旧的 Token
     * @return 新的 Token
     * @throws AuthenticationException 当刷新失败时
     */
    public Map<String, Object> refreshToken(String oldToken) {
        logger.info("刷新 Token");

        // 检查 Token 是否在黑名单中
        if (tokenBlacklistService.isBlacklisted(oldToken)) {
            throw new AuthenticationException("Token 已失效，请重新登录");
        }

        // 验证旧 Token
        if (!tokenProvider.validateToken(oldToken)) {
            throw new AuthenticationException("Token 无效或已过期");
        }

        // 获取用户信息
        String userId = tokenProvider.getUserIdFromToken(oldToken);
        String username = tokenProvider.getUsernameFromToken(oldToken);
        String[] roles = tokenProvider.getRolesFromToken(oldToken);

        // 将旧 Token 加入黑名单
        tokenBlacklistService.addToBlacklist(oldToken);
        logger.info("旧 Token 已加入黑名单: userId={}", userId);

        // 生成新 Token
        String newToken = tokenProvider.generateToken(userId, username, roles);

        // 构建返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("token", newToken);
        result.put("tokenType", "Bearer");
        result.put("expiresIn", tokenProvider.getExpirationTime());

        logger.info("Token 刷新成功: userId={}", userId);

        return result;
    }

    /**
     * 登出
     * 
     * 将 Token 加入黑名单，使其立即失效
     *
     * @param token Token
     */
    public void logout(String token) {
        logger.info("用户登出: token={}", maskToken(token));

        if (token == null || token.isEmpty()) {
            logger.warn("登出失败：Token 为空");
            return;
        }

        // 验证 Token 是否有效
        if (tokenProvider.validateToken(token)) {
            // 获取用户信息
            String userId = tokenProvider.getUserIdFromToken(token);
            String username = tokenProvider.getUsernameFromToken(token);
            logger.info("用户登出: userId={}, username={}", userId, username);
            
            // 将 Token 加入黑名单
            tokenBlacklistService.addToBlacklist(token);
            logger.info("Token 已加入黑名单，当前黑名单大小: {}", tokenBlacklistService.getBlacklistSize());
        } else {
            logger.warn("登出的 Token 无效或已过期");
        }

        logger.info("用户登出成功");
    }

    /**
     * 验证 Token 是否有效（未被撤销）
     * 
     * @param token JWT Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        
        // 检查 Token 是否在黑名单中
        if (tokenBlacklistService.isBlacklisted(token)) {
            logger.debug("Token 已在黑名单中");
            return false;
        }
        
        // 验证 Token 签名和过期时间
        return tokenProvider.validateToken(token);
    }

    /**
     * 遮盖 Token（用于日志记录）
     *
     * @param token Token
     * @return 遮盖后的 Token
     */
    private String maskToken(String token) {
        if (token == null || token.length() < 10) {
            return "***";
        }
        return token.substring(0, 10) + "***";
    }

    /**
     * 认证异常
     * 用于表示认证过程中的错误
     */
    public static class AuthenticationException extends RuntimeException {
        
        public AuthenticationException(String message) {
            super(message);
        }
        
        public AuthenticationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
