package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.entity.SkillApprovalEntity;
import com.weiransoft.woagent.core.entity.SkillEntity;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.repository.SkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 技能管理器
 * 负责管理技能的安装、卸载、启用、禁用等操作
 * 整合 ClawHub 和 MCP 功能，提供统一的技能管理接口
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
@CacheConfig(cacheNames = "skills")
public class SkillManager {

    private static final Logger logger = LoggerFactory.getLogger(SkillManager.class);

    /**
     * 技能注册表
     */
    private final SkillRegistry skillRegistry;

    /**
     * ClawHub 客户端
     */
    private final ClawHubClient clawHubClient;

    /**
     * 已安装的技能
     */
    private final Map<String, InstalledSkill> installedSkills;

    /**
     * 技能执行器
     */
    private final SkillExecutor skillExecutor;

    /**
     * 技能仓库
     */
    private final SkillRepository skillRepository;

    /**
     * 构造方法
     */
    public SkillManager(SkillRegistry skillRegistry, ClawHubClient clawHubClient, SkillRepository skillRepository, ToolExecutor toolExecutor, LLMService llmService) {
        this.skillRegistry = skillRegistry;
        this.clawHubClient = clawHubClient;
        this.skillRepository = skillRepository;
        this.installedSkills = new ConcurrentHashMap<>();
        this.skillExecutor = new SkillExecutor(skillRegistry, toolExecutor, llmService);
    }

    /**
     * 初始化方法，在所有依赖注入完成后调用
     */
    @jakarta.annotation.PostConstruct
    public void init() {
        loadSkillsFromDatabase();
        loadSkillsFromLocalDirectory();
    }

    /**
     * 从本地目录加载 Skills
     * 支持 ~/.agents/skills/ 目录
     */
    private void loadSkillsFromLocalDirectory() {
        String userHome = System.getProperty("user.home");
        Path localSkillsDir = Paths.get(userHome, ".agents", "skills");

        if (!Files.exists(localSkillsDir)) {
            logger.info("本地 Skills 目录不存在: {}", localSkillsDir);
            return;
        }

        try (Stream<Path> paths = Files.list(localSkillsDir)) {
            List<Path> skillDirs = paths
                    .filter(Files::isDirectory)
                    .filter(dir -> Files.exists(dir.resolve("SKILL.md")))
                    .toList();

            for (Path skillDir : skillDirs) {
                try {
                    loadLocalSkill(skillDir);
                } catch (Exception e) {
                    logger.warn("加载本地 Skill 失败: {}, 错误: {}", skillDir, e.getMessage());
                }
            }
            logger.info("本地 Skills 加载完成，共 {} 个", skillDirs.size());
        } catch (IOException e) {
            logger.error("扫描本地 Skills 目录失败: {}", e.getMessage());
        }
    }

    /**
     * 获取本地 Skill 的完整文档内容
     * @param skillName Skill 名称
     * @return SKILL.md 原文，如果不存在返回 null
     */
    public Mono<String> getSkillContent(String skillName) {
        return Mono.fromCallable(() -> {
            String userHome = System.getProperty("user.home");
            Path skillDir = Paths.get(userHome, ".agents", "skills", skillName);
            Path skillMd = skillDir.resolve("SKILL.md");
            if (Files.exists(skillMd)) {
                return Files.readString(skillMd);
            }
            return null;
        });
    }

    /**
     * 加载单个本地 Skill
     */
    private void loadLocalSkill(Path skillDir) throws IOException {
        Path skillMd = skillDir.resolve("SKILL.md");
        String content = Files.readString(skillMd);

        String name = skillDir.getFileName().toString();
        String description = "";
        String version = "local";
        String author = "local";
        String category = "local";
        List<String> allowedTools = new ArrayList<>();

        for (String line : content.split("\n")) {
            if (line.startsWith("name:")) {
                name = line.substring(5).trim();
            } else if (line.startsWith("description:")) {
                description = line.substring(12).trim();
            } else if (line.startsWith("allowed-tools:")) {
                String toolsStr = line.substring(13).trim();
                for (String tool : toolsStr.split(",")) {
                    tool = tool.trim();
                    if (!tool.isEmpty()) {
                        allowedTools.add(tool);
                    }
                }
            }
        }

        String skillId = "local-" + name;
        InstalledSkill skill = new InstalledSkill(
                skillId,
                name,
                description,
                version,
                author,
                Instant.now(),
                true
        );
        skill.setCategory(category);
        installedSkills.put(skillId, skill);

        // 将本地 Skill 注册到 Registry
        Skill skillForRegistry = new Skill(name, description);
        skillForRegistry.setSkillId(skillId);
        skillForRegistry.setVersion(version);
        skillForRegistry.setCategory(category);
        skillForRegistry.setAllowedTools(allowedTools);
        skillRegistry.register(skillForRegistry).block();

        logger.debug("加载本地 Skill: {} from {}, allowed-tools: {}", name, skillDir, allowedTools);
    }

    /**
     * 从数据库加载已安装的技能
     */
    private void loadSkillsFromDatabase() {
        try {
            // 直接使用 Flux 类型，避免类型转换问题
            skillRepository.findAll().subscribe(
                    skillEntity -> {
                        InstalledSkill installedSkill = new InstalledSkill(
                                skillEntity.getSkillId(),
                                skillEntity.getName(),
                                skillEntity.getDescription(),
                                skillEntity.getVersion(),
                                skillEntity.getAuthor(), // 添加author参数
                                skillEntity.getInstalledAt().toInstant(java.time.ZoneOffset.UTC),
                                "ENABLED".equals(skillEntity.getStatus())
                        );
                        installedSkill.setCategory(skillEntity.getCategory());
                        installedSkills.put(skillEntity.getSkillId(), installedSkill);
                    },
                    error -> logger.error("加载技能时发生错误: {}", error.getMessage()),
                    () -> logger.info("技能加载完成，共 {} 个技能", installedSkills.size())
            );
        } catch (Exception e) {
            logger.error("加载技能时发生异常: {}", e.getMessage(), e);
            // 忽略异常，继续初始化
        }
    }

    /**
     * 搜索技能
     *
     * @param query 搜索关键词
     * @param options 搜索选项
     * @return 搜索结果 Mono
     */
    public Mono<ClawHubClient.SkillSearchResult> searchSkills(String query, ClawHubClient.SkillSearchOptions options) {
        logger.debug("搜索技能: {}", query);
        return clawHubClient.searchSkills(query, options);
    }

    /**
     * 列出技能
     *
     * @param options 列表选项
     * @return 搜索结果 Mono
     */
    public Mono<ClawHubClient.SkillSearchResult> listSkills(ClawHubClient.SkillListOptions options) {
        logger.debug("列出技能");
        return clawHubClient.listSkills(options);
    }

    /**
     * 推荐技能
     *
     * @param context 当前上下文
     * @param currentSkills 当前已安装的技能
     * @return 推荐的技能列表 Mono
     */
    public Mono<List<ClawHubClient.SkillInfo>> recommendSkills(String context, List<String> currentSkills) {
        logger.debug("推荐技能");
        return clawHubClient.recommendSkills(context, currentSkills);
    }

    /**
     * 安装技能
     *
     * @param skillId 技能 ID
     * @param version 版本（可选）
     * @param userId 用户 ID（用于审批）
     * @return 安装的技能 Mono
     */
    @CacheEvict(value = "skills", allEntries = true)
    public Mono<InstalledSkill> installSkill(String skillId, String version, String userId) {
        logger.info("安装技能: {}@{}, 用户: {}", skillId, version, userId);

        // 检查是否已安装
        if (installedSkills.containsKey(skillId)) {
            logger.warn("技能已安装: {}", skillId);
            return Mono.just(installedSkills.get(skillId));
        }

        // 获取技能信息
        return getSkillInfo(skillId)
                .flatMap(skillInfo -> {
                    if (skillInfo == null) {
                        return Mono.error(new IllegalStateException("获取技能信息失败: " + skillId));
                    }

                    // 评估技能风险
                    String riskLevel = evaluateSkillRisk(skillInfo);
                    logger.info("技能风险评估结果: {} - {}", skillId, riskLevel);

                    // 检查是否需要审批
                    if (requiresApproval(riskLevel)) {
                        logger.info("技能需要审批: {} - {}", skillId, riskLevel);
                        // 创建审批记录
                        return createApprovalRequest(skillId, skillInfo, riskLevel, userId)
                                .then(Mono.error(new IllegalStateException("技能需要 BOSS 审批，请等待审批通过后再安装")));
                    }

                    // 下载技能
                    return clawHubClient.downloadSkill(skillId, version)
                            .flatMap(downloadInfo -> {
                                if (downloadInfo == null) {
                                    return Mono.error(new IllegalStateException("无法获取技能下载信息: " + skillId + ", 请检查技能是否存在或网络连接"));
                                }

                                // 1. 下载技能包
                                return downloadSkillPackage(downloadInfo.getDownloadUrl())
                                        .flatMap(skillPackage -> {
                                            if (skillPackage == null || skillPackage.length == 0) {
                                                return Mono.error(new IllegalStateException("技能包下载失败，内容为空: " + skillId));
                                            }

                                            // 2. 解压到指定目录
                                            return extractSkillPackage(skillPackage, skillId)
                                                    .flatMap(skillDir -> {
                                                        if (skillDir == null) {
                                                            return Mono.error(new IllegalStateException("解压技能包失败: " + skillId));
                                                        }

                                                        // 3. 解析技能配置
                                                        return parseSkillConfig(skillDir, skillId, downloadInfo.getVersion())
                                                                .flatMap(skill -> {
                                                                    // 4. 注册技能到注册表
                                                                    return skillRegistry.register(skill)
                                                                            .flatMap(registered -> {
                                                                                // 创建已安装技能记录
                                                                                InstalledSkill installedSkill = new InstalledSkill(
                                                                                        skillId,
                                                                                        skill.getName(),
                                                                                        skill.getDescription(),
                                                                                        downloadInfo.getVersion(),
                                                                                        "system", // 作者信息
                                                                                        Instant.now(),
                                                                                        true // 默认为启用状态
                                                                                );
                                                                                installedSkill.setCategory(skill.getCategory());

                                                                                // 保存到数据库
                                                                                return saveSkillToDatabase(skill, installedSkill, riskLevel, userId, skillDir)
                                                                                        .then(Mono.fromCallable(() -> {
                                                                                            installedSkills.put(skillId, installedSkill);
                                                                                            logger.info("技能安装成功: {}", skillId);
                                                                                            return installedSkill;
                                                                                        }));
                                                                            });
                                                                });
                                                    });
                            })
                            .onErrorResume(e -> {
                                logger.error("安装技能失败: {}", e.getMessage());
                                return Mono.error(new IllegalStateException("技能安装失败: " + skillId + ", 错误: " + e.getMessage()));
                            });
                    });
        });
    }

    /**
     * 评估技能风险等级
     * @param skillInfo 技能信息
     * @return 风险等级
     */
    private String evaluateSkillRisk(ClawHubClient.SkillInfo skillInfo) {
        // 这里应该实现更复杂的风险评估逻辑
        // 暂时基于技能类别和描述进行简单评估
        if (skillInfo.getCategory() != null && (
                skillInfo.getCategory().contains("System") ||
                skillInfo.getCategory().contains("Network") ||
                skillInfo.getCategory().contains("Security")
        )) {
            return "HIGH";
        }
        if (skillInfo.getDescription() != null && (
                skillInfo.getDescription().contains("admin") ||
                skillInfo.getDescription().contains("root") ||
                skillInfo.getDescription().contains("system")
        )) {
            return "MEDIUM";
        }
        return "LOW";
    }

    /**
     * 保存技能到数据库
     * @param skill 技能对象
     * @param installedSkill 已安装技能
     * @param riskLevel 风险等级
     * @param userId 用户 ID
     * @param installPath 安装路径
     * @return 完成信号 Mono
     */
    @Transactional
    @ReactiveJpaOperation
    private Mono<Void> saveSkillToDatabase(Skill skill, InstalledSkill installedSkill, String riskLevel, String userId, String installPath) {
        SkillEntity skillEntity = new SkillEntity();
        skillEntity.setSkillId(skill.getSkillId());
        skillEntity.setName(skill.getName());
        skillEntity.setVersion(installedSkill.getVersion());
        skillEntity.setDescription(skill.getDescription());
        skillEntity.setCategory(skill.getCategory());
        skillEntity.setRiskLevel(riskLevel);
        skillEntity.setStatus(installedSkill.isEnabled() ? "ENABLED" : "DISABLED");
        skillEntity.setInstallPath(installPath);
        skillEntity.setInstalledBy(userId);
        skillEntity.setInstalledAt(LocalDateTime.now());
        
        return skillRepository.save(skillEntity)
                .doOnSuccess(e -> logger.info("技能保存到数据库成功: {}", skill.getSkillId()))
                .then();
    }

    /**
     * 判断是否需要审批
     * @param riskLevel 风险等级
     * @return 是否需要审批
     */
    private boolean requiresApproval(String riskLevel) {
        // 风险等级为 MEDIUM 或 HIGH 时需要审批
        return "MEDIUM".equals(riskLevel) || "HIGH".equals(riskLevel);
    }

    /**
     * 创建审批请求
     * @param skillId 技能 ID
     * @param skillInfo 技能信息
     * @param riskLevel 风险等级
     * @param userId 用户 ID
     * @return 完成信号 Mono
     */
    @Transactional
    @ReactiveJpaOperation
    private Mono<Void> createApprovalRequest(String skillId, ClawHubClient.SkillInfo skillInfo, String riskLevel, String userId) {
        SkillApprovalEntity approval = new SkillApprovalEntity();
        approval.setSkillId(skillId);
        approval.setSkillName(skillInfo.getName());
        approval.setRequestedBy(userId);
        approval.setRiskLevel(riskLevel);
        approval.setEvaluationDetails("技能风险评估: " + riskLevel);
        approval.setStatus("PENDING");
        approval.setRequestReason("用户请求安装技能: " + skillInfo.getName());
        approval.setRequestedAt(LocalDateTime.now());
        
        return skillRepository.saveApproval(approval)
                .doOnSuccess(e -> logger.info("创建审批请求成功: {} - {}", skillId, riskLevel))
                .then();
    }



    /**
     * 卸载技能
     *
     * @param skillId 技能 ID
     * @return 完成信号 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SKILL_UNINSTALL,
            message = "卸载技能：#skillId",
            recordParameters = true,
            recordDuration = true
    )
    @CacheEvict(value = "skills", allEntries = true)
    @Transactional
    @ReactiveJpaOperation
    public Mono<Void> uninstallSkill(String skillId) {
        logger.info("卸载技能: {}", skillId);

        // 检查是否已安装
        if (!installedSkills.containsKey(skillId)) {
            logger.warn("技能未安装: {}", skillId);
            return Mono.empty();
        }

        // 从注册表中移除技能
        Mono<Void> unregisterMono = skillRegistry.unregister(skillId)
                .onErrorResume(e -> {
                    logger.warn("从注册表移除技能失败: {}", e.getMessage());
                    return Mono.empty();
                }).then();

        // 从数据库中删除
        Mono<Void> deleteMono = skillRepository.deleteBySkillId(skillId)
                .onErrorResume(e -> {
                    logger.warn("从数据库删除技能失败: {}", e.getMessage());
                    return Mono.empty();
                })
                .then();

        // 清理技能文件
        Mono<Void> cleanupMono = Mono.fromRunnable(() -> {
            String skillDir = System.getProperty("user.dir") + "/skills/" + skillId;
            Path skillPath = Paths.get(skillDir);
            try {
                deleteDirectory(skillPath);
                logger.debug("技能文件清理成功: {}", skillDir);
            } catch (Exception e) {
                logger.error("清理技能文件时发生错误: {}", e.getMessage());
            }
        });

        return Mono.when(unregisterMono, deleteMono, cleanupMono)
                .then(Mono.fromRunnable(() -> {
                    // 从已安装技能中移除
                    installedSkills.remove(skillId);
                    logger.info("技能卸载成功: {}", skillId);
                }));
    }

    /**
     * 启用技能
     *
     * @param skillId 技能 ID
     * @return 完成信号 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SKILL_ENABLE,
            message = "启用技能：#skillId",
            recordParameters = true,
            recordDuration = true
    )
    @CacheEvict(value = "skills", allEntries = true)
    @ReactiveJpaOperation
    public Mono<Void> enableSkill(String skillId) {
        logger.info("启用技能: {}", skillId);

        InstalledSkill skill = installedSkills.get(skillId);
        if (skill == null) {
            return Mono.error(new IllegalStateException("技能未安装: " + skillId));
        }

        skill.setEnabled(true);
        
        // 更新数据库
        Mono<Void> updateMono = skillRepository.findBySkillId(skillId)
                .flatMap(skillEntity -> {
                    skillEntity.setStatus("ENABLED");
                    skillEntity.setUpdatedAt(LocalDateTime.now());
                    return skillRepository.update(skillEntity)
                            .onErrorResume(e -> {
                                logger.warn("更新数据库失败: {}", e.getMessage());
                                return Mono.empty();
                            });
                })
                .then();
            
        return updateMono
                .then(Mono.fromRunnable(() -> {
                    logger.info("技能启用成功: {}", skillId);
                }));
    }

    /**
     * 禁用技能
     *
     * @param skillId 技能 ID
     * @return 完成信号 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SKILL_DISABLE,
            message = "禁用技能：#skillId",
            recordParameters = true,
            recordDuration = true
    )
    @CacheEvict(value = "skills", allEntries = true)
    @ReactiveJpaOperation
    public Mono<Void> disableSkill(String skillId) {
        logger.info("禁用技能: {}", skillId);

        InstalledSkill skill = installedSkills.get(skillId);
        if (skill == null) {
            return Mono.error(new IllegalStateException("技能未安装: " + skillId));
        }

        skill.setEnabled(false);
        
        // 更新数据库
        Mono<Void> updateMono = skillRepository.findBySkillId(skillId)
                .flatMap(skillEntity -> {
                    skillEntity.setStatus("DISABLED");
                    skillEntity.setUpdatedAt(LocalDateTime.now());
                    return skillRepository.update(skillEntity)
                            .onErrorResume(e -> {
                                logger.warn("更新数据库失败: {}", e.getMessage());
                                return Mono.empty();
                            });
                })
                .then();
            
        return updateMono
                .then(Mono.fromRunnable(() -> {
                    logger.info("技能禁用成功: {}", skillId);
                }));
    }

    /**
     * 更新技能
     *
     * @param skillId 技能 ID
     * @param userId 用户 ID（用于审批）
     * @return 更新后的技能 Mono
     */
    @CacheEvict(value = "skills", allEntries = true)
    public Mono<InstalledSkill> updateSkill(String skillId, String userId) {
        logger.info("更新技能: {}, 用户: {}", skillId, userId);

        // 检查是否已安装
        if (!installedSkills.containsKey(skillId)) {
            return Mono.error(new IllegalStateException("技能未安装: " + skillId));
        }

        // 卸载旧版本
        return uninstallSkill(skillId)
                .then(installSkill(skillId, null, userId))
                .doOnSuccess(skill -> logger.info("技能更新成功: {}", skillId));
    }

    /**
     * 执行技能
     *
     * @param skillName 技能名称
     * @param arguments 技能参数
     * @return 执行结果 Mono
     */
    public Mono<SkillExecutionResult> executeSkill(String skillName, Map<String, Object> arguments) {
        logger.debug("执行技能: {}", skillName);
        return skillExecutor.execute(skillName, arguments)
                .onErrorResume(e -> {
                    logger.error("执行技能失败: {}", e.getMessage());
                    // 执行失败时，返回一个默认的执行结果
                    SkillExecutionResult result = new SkillExecutionResult();
                    result.setSuccess(false);
                    result.setOutput(Map.of("error", "技能执行失败: " + e.getMessage()));
                    result.setDurationMs(0);
                    return Mono.just(result);
                });
    }

    /**
     * 获取已安装的技能
     *
     * @return 已安装的技能列表 Mono
     */
    @Cacheable(key = "'installed_skills'")
    public Mono<List<InstalledSkill>> getInstalledSkills() {
        return Mono.fromCallable(() -> {
            List<InstalledSkill> skills = new ArrayList<>(installedSkills.values());
            skills.sort(Comparator.comparing(InstalledSkill::getInstalledAt).reversed());
            return skills;
        });
    }

    /**
     * 获取本地已安装的 Skills（不查询远程 ClawHub）
     */
    public Mono<List<InstalledSkill>> getLocalInstalledSkills() {
        return Mono.fromCallable(() -> {
            List<InstalledSkill> skills = installedSkills.values().stream()
                    .filter(s -> s.getId().startsWith("local-"))
                    .sorted(Comparator.comparing(InstalledSkill::getInstalledAt).reversed())
                    .toList();
            return skills;
        });
    }

    /**
     * 获取技能详情
     *
     * @param skillId 技能 ID
     * @return 技能详情 Mono
     */
    @Cacheable(key = "'skill_info:' + #skillId")
    public Mono<ClawHubClient.SkillInfo> getSkillInfo(String skillId) {
        return clawHubClient.getSkill(skillId);
    }

    /**
     * 获取技能统计信息
     *
     * @return 统计信息 Mono
     */
    @Cacheable(key = "'skill_stats'")
    public Mono<SkillStats> getSkillStats() {
        return Mono.fromCallable(() -> {
            int totalInstalled = installedSkills.size();
            int enabledCount = (int) installedSkills.values().stream().filter(InstalledSkill::isEnabled).count();
            int disabledCount = totalInstalled - enabledCount;

            Map<String, Integer> byCategory = new HashMap<>();
            for (InstalledSkill skill : installedSkills.values()) {
                String category = skill.getCategory() != null ? skill.getCategory() : "Other";
                byCategory.put(category, byCategory.getOrDefault(category, 0) + 1);
            }

            return new SkillStats(totalInstalled, enabledCount, disabledCount, byCategory);
        });
    }

    /**
     * 下载技能包
     *
     * @param downloadUrl 下载 URL
     * @return 技能包字节数组 Mono
     */
    private Mono<byte[]> downloadSkillPackage(String downloadUrl) {
        return Mono.fromCallable(() -> {
            logger.debug("下载技能包: {}", downloadUrl);
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(30))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(downloadUrl))
                    .timeout(Duration.ofMinutes(5))
                    .build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                logger.error("下载技能包失败，状态码：{}", response.statusCode());
                throw new RuntimeException("下载技能包失败，状态码：" + response.statusCode());
            }
            return response.body();
        });
    }

    /**
     * 解压技能包
     *
     * @param skillPackage 技能包字节数组
     * @param skillId 技能 ID
     * @return 解压后的目录路径 Mono
     */
    private Mono<String> extractSkillPackage(byte[] skillPackage, String skillId) {
        return Mono.fromCallable(() -> {
            // 创建技能目录
            String skillDir = System.getProperty("user.dir") + "/skills/" + skillId;
            Path skillPath = Paths.get(skillDir);
            if (Files.exists(skillPath)) {
                // 清理旧的技能目录
                deleteDirectory(skillPath);
            }
            Files.createDirectories(skillPath);

            // 解压技能包
            try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(skillPackage))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    Path entryPath = skillPath.resolve(entry.getName());
                    if (entry.isDirectory()) {
                        Files.createDirectories(entryPath);
                    } else {
                        Files.createDirectories(entryPath.getParent());
                        try (OutputStream os = Files.newOutputStream(entryPath)) {
                            byte[] buffer = new byte[1024];
                            int len;
                            while ((len = zis.read(buffer)) > 0) {
                                os.write(buffer, 0, len);
                            }
                        }
                    }
                    zis.closeEntry();
                }
            } catch (Exception e) {
                logger.error("解压技能包失败：{}", e.getMessage(), e);
                throw new RuntimeException("解压技能包失败：" + e.getMessage(), e);
            }
            logger.debug("技能包解压成功：{}", skillDir);
            return skillDir;
        });
    }

    /**
     * 解析技能配置
     *
     * @param skillDir 技能目录
     * @param skillId 技能 ID
     * @param version 技能版本
     * @return 技能实例 Mono
     */
    private Mono<Skill> parseSkillConfig(String skillDir, String skillId, String version) {
        return Mono.fromCallable(() -> {
            // 读取技能配置文件
            Path configPath = Paths.get(skillDir, "skill.json");
            if (!Files.exists(configPath)) {
                logger.error("技能配置文件不存在: {}", configPath);
                throw new IllegalStateException("技能配置文件不存在: " + configPath);
            }

            // 使用 Jackson 解析技能配置文件
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode rootNode = mapper.readTree(configPath.toFile());

            // 解析基本信息
            String name = rootNode.has("name") ? rootNode.get("name").asText() : "未知技能";
            String description = rootNode.has("description") ? rootNode.get("description").asText() : "";
            String category = rootNode.has("category") ? rootNode.get("category").asText() : "Utilities";

            // 创建技能实例
            Skill skill = new Skill(name, description);
            skill.setSkillId(skillId);
            skill.setCategory(category);
            skill.setVersion(version);

            // 解析输入参数
            if (rootNode.has("parameters")) {
                com.fasterxml.jackson.databind.JsonNode paramsNode = rootNode.get("parameters");
                if (paramsNode.isArray()) {
                    for (com.fasterxml.jackson.databind.JsonNode paramNode : paramsNode) {
                        String paramName = paramNode.has("name") ? paramNode.get("name").asText() : "";
                        String paramDescription = paramNode.has("description") ? paramNode.get("description").asText() : "";
                        String paramType = paramNode.has("type") ? paramNode.get("type").asText() : "string";
                        boolean paramRequired = paramNode.has("required") ? paramNode.get("required").asBoolean() : false;

                        if (!paramName.isEmpty()) {
                            SkillParameter parameter = new SkillParameter(paramName, paramDescription, paramType, paramRequired);
                            skill.addInputParameter(parameter);
                        }
                    }
                }
            }

            // 解析技能步骤
            if (rootNode.has("steps")) {
                com.fasterxml.jackson.databind.JsonNode stepsNode = rootNode.get("steps");
                if (stepsNode.isArray()) {
                    for (com.fasterxml.jackson.databind.JsonNode stepNode : stepsNode) {
                        String stepId = stepNode.has("id") ? stepNode.get("id").asText() : "step" + System.currentTimeMillis();
                        String stepTypeStr = stepNode.has("type") ? stepNode.get("type").asText() : "TOOL_CALL";
                        SkillStep.StepType stepType;

                        try {
                            stepType = SkillStep.StepType.valueOf(stepTypeStr.toUpperCase());
                        } catch (IllegalArgumentException e) {
                            logger.warn("无效的步骤类型: {}, 使用默认类型 TOOL_CALL", stepTypeStr);
                            stepType = SkillStep.StepType.TOOL_CALL;
                        }

                        SkillStep step = new SkillStep(stepId, stepType);

                        // 解析步骤参数
                        if (stepNode.has("parameters")) {
                            com.fasterxml.jackson.databind.JsonNode stepParamsNode = stepNode.get("parameters");
                            if (stepParamsNode.isObject()) {
                                stepParamsNode.fields().forEachRemaining(entry -> {
                                    String key = entry.getKey();
                                    com.fasterxml.jackson.databind.JsonNode valueNode = entry.getValue();
                                    Object value;

                                    if (valueNode.isTextual()) {
                                        value = valueNode.asText();
                                    } else if (valueNode.isNumber()) {
                                        value = valueNode.numberValue();
                                    } else if (valueNode.isBoolean()) {
                                        value = valueNode.asBoolean();
                                    } else if (valueNode.isArray()) {
                                        List<Object> arrayValue = new ArrayList<>();
                                        valueNode.forEach(item -> {
                                            if (item.isTextual()) {
                                                arrayValue.add(item.asText());
                                            } else if (item.isNumber()) {
                                                arrayValue.add(item.numberValue());
                                            } else if (item.isBoolean()) {
                                                arrayValue.add(item.asBoolean());
                                            }
                                        });
                                        value = arrayValue;
                                    } else if (valueNode.isObject()) {
                                        Map<String, Object> objectValue = new HashMap<>();
                                        valueNode.fields().forEachRemaining(item -> {
                                            String itemKey = item.getKey();
                                            com.fasterxml.jackson.databind.JsonNode itemValueNode = item.getValue();
                                            if (itemValueNode.isTextual()) {
                                                objectValue.put(itemKey, itemValueNode.asText());
                                            } else if (itemValueNode.isNumber()) {
                                                objectValue.put(itemKey, itemValueNode.numberValue());
                                            } else if (itemValueNode.isBoolean()) {
                                                objectValue.put(itemKey, itemValueNode.asBoolean());
                                            }
                                        });
                                        value = objectValue;
                                    } else {
                                        value = null;
                                    }

                                    step.setParam(key, value);
                                });
                            }
                        }

                        skill.addStep(step);
                    }
                }
            }

            logger.debug("技能配置解析成功: {}, 步骤数: {}, 参数数: {}", 
                skill.getName(), skill.getSteps().size(), skill.getInputParameters().size());
            return skill;
        });
    }

    /**
     * 删除目录
     *
     * @param directory 目录路径
     * @throws IOException 异常
     */
    private void deleteDirectory(Path directory) throws IOException {
        if (Files.exists(directory)) {
            Files.walk(directory)
                    .sorted(Comparator.reverseOrder())
                    .map(Path::toFile)
                    .forEach(File::delete);
        }
    }

    // 数据模型类

    /**
     * 已安装的技能
     */
    public static class InstalledSkill {
        private final String skillId;
        private final String name;
        private final String description;
        private final String version;
        private final String author; // 添加作者字段
        private final Instant installedAt;
        private boolean enabled;
        private String category;

        public InstalledSkill(String skillId, String name, String description, String version, String author, Instant installedAt, boolean enabled) {
            this.skillId = skillId;
            this.name = name;
            this.description = description;
            this.version = version;
            this.author = author;
            this.installedAt = installedAt;
            this.enabled = enabled;
        }

        public String getId() { return skillId; } // 添加getId方法
        public String getSkillId() { return skillId; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getVersion() { return version; }
        public String getAuthor() { return author; } // 添加getAuthor方法
        public Instant getInstalledAt() { return installedAt; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }

    /**
     * 技能统计信息
     */
    public static class SkillStats {
        private final int totalInstalled;
        private final int enabledCount;
        private final int disabledCount;
        private final Map<String, Integer> byCategory;

        public SkillStats(int totalInstalled, int enabledCount, int disabledCount, Map<String, Integer> byCategory) {
            this.totalInstalled = totalInstalled;
            this.enabledCount = enabledCount;
            this.disabledCount = disabledCount;
            this.byCategory = byCategory;
        }

        public int getTotalInstalled() { return totalInstalled; }
        public int getEnabledCount() { return enabledCount; }
        public int getDisabledCount() { return disabledCount; }
        public Map<String, Integer> getByCategory() { return byCategory; }
    }

    // Getters

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    public ClawHubClient getClawHubClient() {
        return clawHubClient;
    }

    public SkillExecutor getSkillExecutor() {
        return skillExecutor;
    }
}
