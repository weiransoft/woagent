package com.weiransoft.woagent.api.cli;

import com.weiransoft.woagent.business.skill.ClawHubClient;
import com.weiransoft.woagent.business.skill.SkillManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;

/**
 * 技能命令
 */
@Component
@Command(name = "skill", mixinStandardHelpOptions = true, description = "技能管理命令")
public class SkillCommand implements Runnable {

    private final SkillManager skillManager;
    private final ClawHubClient clawHubClient;

    /**
     * 构造函数，通过构造器注入依赖
     * @param skillManager 技能管理器
     * @param clawHubClient 爪爪中心客户端
     */
    public SkillCommand(SkillManager skillManager, ClawHubClient clawHubClient) {
        this.skillManager = skillManager;
        this.clawHubClient = clawHubClient;
    }

    @Command(name = "search", description = "搜索技能")
    public void search(
            @Option(names = {"--query", "-q"}, required = true, description = "搜索关键词")
            String query,
            @Option(names = {"--category", "-c"}, description = "技能分类")
            String category,
            @Option(names = {"--tags", "-t"}, description = "技能标签")
            List<String> tags,
            @Option(names = {"--limit", "-l"}, description = "结果数量限制")
            int limit
    ) {
        ClawHubClient.SkillSearchOptions options = new ClawHubClient.SkillSearchOptions();
        options.setCategory(category);
        options.setTags(tags);
        options.setLimit(limit);

        skillManager.searchSkills(query, options)
                .doOnSuccess(result -> {
                    System.out.println("搜索结果:");
                    System.out.println("总计: " + result.getTotal());
                    if (result.getSkills() != null) {
                        result.getSkills().forEach(skill -> {
                            System.out.println("- " + skill.getName() + " (" + skill.getId() + ")");
                            System.out.println("  描述: " + skill.getDescription());
                            System.out.println("  分类: " + skill.getCategory());
                            System.out.println("  版本: " + skill.getVersion());
                            System.out.println("  评分: " + skill.getRating());
                            System.out.println();
                        });
                    }
                })
                .doOnError(error -> {
                    System.err.println("搜索技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "list", description = "列出技能")
    public void list(
            @Option(names = {"--category", "-c"}, description = "技能分类")
            String category,
            @Option(names = {"--sort", "-s"}, description = "排序方式")
            String sortBy
    ) {
        ClawHubClient.SkillListOptions options = new ClawHubClient.SkillListOptions();
        options.setCategory(category);
        options.setSortBy(sortBy);

        skillManager.listSkills(options)
                .doOnSuccess(result -> {
                    System.out.println("技能列表:");
                    System.out.println("总计: " + result.getTotal());
                    if (result.getSkills() != null) {
                        result.getSkills().forEach(skill -> {
                            System.out.println("- " + skill.getName() + " (" + skill.getId() + ")");
                            System.out.println("  描述: " + skill.getDescription());
                            System.out.println("  分类: " + skill.getCategory());
                            System.out.println("  版本: " + skill.getVersion());
                            System.out.println("  评分: " + skill.getRating());
                            System.out.println();
                        });
                    }
                })
                .doOnError(error -> {
                    System.err.println("列出技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "install", description = "安装技能")
    public void install(
            @Option(names = {"--id", "-i"}, required = true, description = "技能 ID")
            String skillId,
            @Option(names = {"--version", "-v"}, description = "技能版本")
            String version
    ) {
        // 暂时使用默认用户ID，实际应该从认证信息中获取
        String userId = "user-001";
        skillManager.installSkill(skillId, version, userId)
                .doOnSuccess(skill -> {
                    System.out.println("技能安装成功:");
                    System.out.println("ID: " + skill.getSkillId());
                    System.out.println("名称: " + skill.getName());
                    System.out.println("版本: " + skill.getVersion());
                    System.out.println("状态: " + (skill.isEnabled() ? "启用" : "禁用"));
                })
                .doOnError(error -> {
                    System.err.println("安装技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "uninstall", description = "卸载技能")
    public void uninstall(
            @Option(names = {"--id", "-i"}, required = true, description = "技能 ID")
            String skillId
    ) {
        skillManager.uninstallSkill(skillId)
                .doOnSuccess(v -> {
                    System.out.println("技能卸载成功: " + skillId);
                })
                .doOnError(error -> {
                    System.err.println("卸载技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "enable", description = "启用技能")
    public void enable(
            @Option(names = {"--id", "-i"}, required = true, description = "技能 ID")
            String skillId
    ) {
        skillManager.enableSkill(skillId)
                .doOnSuccess(v -> {
                    System.out.println("技能启用成功: " + skillId);
                })
                .doOnError(error -> {
                    System.err.println("启用技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "disable", description = "禁用技能")
    public void disable(
            @Option(names = {"--id", "-i"}, required = true, description = "技能 ID")
            String skillId
    ) {
        skillManager.disableSkill(skillId)
                .doOnSuccess(v -> {
                    System.out.println("技能禁用成功: " + skillId);
                })
                .doOnError(error -> {
                    System.err.println("禁用技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "update", description = "更新技能")
    public void update(
            @Option(names = {"--id", "-i"}, required = true, description = "技能 ID")
            String skillId
    ) {
        // 暂时使用默认用户ID，实际应该从认证信息中获取
        String userId = "user-001";
        skillManager.updateSkill(skillId, userId)
                .doOnSuccess(skill -> {
                    System.out.println("技能更新成功:");
                    System.out.println("ID: " + skill.getSkillId());
                    System.out.println("名称: " + skill.getName());
                    System.out.println("版本: " + skill.getVersion());
                })
                .doOnError(error -> {
                    System.err.println("更新技能失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "stats", description = "查看技能统计信息")
    public void stats() {
        skillManager.getSkillStats()
                .doOnSuccess(stats -> {
                    System.out.println("技能统计信息:");
                    System.out.println("已安装技能: " + stats.getTotalInstalled());
                    System.out.println("启用技能: " + stats.getEnabledCount());
                    System.out.println("禁用技能: " + stats.getDisabledCount());
                    System.out.println("按分类统计:");
                    stats.getByCategory().forEach((category, count) -> {
                        System.out.println("  " + category + ": " + count);
                    });
                })
                .doOnError(error -> {
                    System.err.println("获取技能统计失败: " + error.getMessage());
                })
                .block();
    }

    @Command(name = "forge", description = "执行技能发现和集成")
    public void forge(
            @Option(names = {"--force", "-f"}, description = "强制执行")
            boolean force
    ) {
        // 这里需要实现 SkillForge 的执行逻辑
        System.out.println("执行技能发现和集成...");
        System.out.println("注意: SkillForge 功能正在开发中");
    }

    @Override
    public void run() {
        System.out.println("技能管理命令");
        System.out.println("使用 --help 查看可用子命令");
    }
}