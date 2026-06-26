package com.weiransoft.woagent.core.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 文件权限存储实现
 * 基于文件的权限数据持久化
 * 
 * 功能特性：
 * - 将权限数据保存到JSON文件
 * - 从JSON文件加载权限数据
 * - 初始化默认权限和角色
 * - 线程安全的操作
 */
public class FilePermissionStorage implements PermissionStorage {

    private static final Logger logger = LoggerFactory.getLogger(FilePermissionStorage.class);
    private static final String STORAGE_DIR = "data/security";
    private static final String USER_PERMISSIONS_FILE = "user_permissions.json";
    private static final String USER_ROLES_FILE = "user_roles.json";
    private static final String ROLE_PERMISSIONS_FILE = "role_permissions.json";

    private final ObjectMapper objectMapper;
    private final Path storagePath;
    private final Map<String, Set<String>> userPermissionsCache = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> userRolesCache = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> rolePermissionsCache = new ConcurrentHashMap<>();

    /**
     * 构造方法
     */
    public FilePermissionStorage() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        
        this.storagePath = Paths.get(STORAGE_DIR);
        try {
            Files.createDirectories(storagePath);
            loadData();
            initDefaultPermissions();
            logger.info("文件权限存储初始化完成");
        } catch (IOException e) {
            logger.error("初始化文件权限存储失败", e);
        }
    }

    @Override
    public void saveUserPermissions(String userId, Set<String> permissions) {
        userPermissionsCache.put(userId, permissions);
        saveData();
    }

    @Override
    public Set<String> loadUserPermissions(String userId) {
        return userPermissionsCache.getOrDefault(userId, Collections.emptySet());
    }

    @Override
    public void saveUserRoles(String userId, Set<String> roles) {
        userRolesCache.put(userId, roles);
        saveData();
    }

    @Override
    public Set<String> loadUserRoles(String userId) {
        return userRolesCache.getOrDefault(userId, Collections.emptySet());
    }

    @Override
    public void saveRolePermissions(String role, Set<String> permissions) {
        rolePermissionsCache.put(role, permissions);
        saveData();
    }

    @Override
    public Set<String> loadRolePermissions(String role) {
        return rolePermissionsCache.getOrDefault(role, Collections.emptySet());
    }

    @Override
    public void initDefaultPermissions() {
        // 初始化默认角色和权限
        if (!rolePermissionsCache.containsKey("ADMIN")) {
            Set<String> adminPermissions = new HashSet<>();
            adminPermissions.add("system:*");
            adminPermissions.add("tool:*");
            adminPermissions.add("soul:*");
            adminPermissions.add("workflow:*");
            adminPermissions.add("agent:*");
            rolePermissionsCache.put("ADMIN", adminPermissions);
        }

        if (!rolePermissionsCache.containsKey("USER")) {
            Set<String> userPermissions = new HashSet<>();
            userPermissions.add("tool:read");
            userPermissions.add("soul:read");
            userPermissions.add("workflow:read");
            rolePermissionsCache.put("USER", userPermissions);
        }

        if (!rolePermissionsCache.containsKey("DEVELOPER")) {
            Set<String> devPermissions = new HashSet<>();
            devPermissions.add("tool:execute");
            devPermissions.add("soul:write");
            devPermissions.add("workflow:write");
            devPermissions.add("agent:create");
            rolePermissionsCache.put("DEVELOPER", devPermissions);
        }

        saveData();
    }

    @Override
    public void close() {
        saveData();
    }

    @Override
    public Set<String> getAllUserIds() {
        // 合并用户权限和用户角色中的所有用户ID
        Set<String> userIds = new HashSet<>();
        userIds.addAll(userPermissionsCache.keySet());
        userIds.addAll(userRolesCache.keySet());
        return userIds;
    }

    @Override
    public Set<String> getAllRoles() {
        // 返回所有角色
        return new HashSet<>(rolePermissionsCache.keySet());
    }

    /**
     * 加载数据
     */
    private void loadData() {
        try {
            // 加载用户权限
            Path userPermissionsPath = storagePath.resolve(USER_PERMISSIONS_FILE);
            if (Files.exists(userPermissionsPath)) {
                Map<String, Set<String>> data = objectMapper.readValue(userPermissionsPath.toFile(), 
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Set.class));
                userPermissionsCache.putAll(data);
            }

            // 加载用户角色
            Path userRolesPath = storagePath.resolve(USER_ROLES_FILE);
            if (Files.exists(userRolesPath)) {
                Map<String, Set<String>> data = objectMapper.readValue(userRolesPath.toFile(), 
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Set.class));
                userRolesCache.putAll(data);
            }

            // 加载角色权限
            Path rolePermissionsPath = storagePath.resolve(ROLE_PERMISSIONS_FILE);
            if (Files.exists(rolePermissionsPath)) {
                Map<String, Set<String>> data = objectMapper.readValue(rolePermissionsPath.toFile(), 
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Set.class));
                rolePermissionsCache.putAll(data);
            }

            logger.debug("加载权限数据完成: {} users, {} roles", 
                userPermissionsCache.size(), rolePermissionsCache.size());
        } catch (IOException e) {
            logger.error("加载权限数据失败", e);
        }
    }

    /**
     * 保存数据
     */
    private void saveData() {
        try {
            // 保存用户权限
            Path userPermissionsPath = storagePath.resolve(USER_PERMISSIONS_FILE);
            objectMapper.writeValue(userPermissionsPath.toFile(), userPermissionsCache);

            // 保存用户角色
            Path userRolesPath = storagePath.resolve(USER_ROLES_FILE);
            objectMapper.writeValue(userRolesPath.toFile(), userRolesCache);

            // 保存角色权限
            Path rolePermissionsPath = storagePath.resolve(ROLE_PERMISSIONS_FILE);
            objectMapper.writeValue(rolePermissionsPath.toFile(), rolePermissionsCache);

            logger.debug("保存权限数据完成");
        } catch (IOException e) {
            logger.error("保存权限数据失败", e);
        }
    }
}
