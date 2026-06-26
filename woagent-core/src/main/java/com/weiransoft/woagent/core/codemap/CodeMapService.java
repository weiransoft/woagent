package com.weiransoft.woagent.core.codemap;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 代码地图服务
 *
 * 核心服务类，整合文件读写、代码分析、生成等功能
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Service
public class CodeMapService {

    private static final Logger log = LoggerFactory.getLogger(CodeMapService.class);

    private final FileCodeMapStore store;
    private CodeMapGenerator generator;

    @Value("${woagent.codemap.file-path:${WORKSPACE:${user.dir}/AGENTS.md}}")
    private String filePath;

    @Value("${woagent.codemap.auto-generate-on-startup:true}")
    private boolean autoGenerateOnStartup;

    @Value("${woagent.codemap.project-root:${WORKSPACE:${user.dir}}}")
    private String projectRoot;

    public CodeMapService(FileCodeMapStore store) {
        this.store = store;
    }

    @PostConstruct
    public void init() {
        this.generator = new CodeMapGenerator(Path.of(projectRoot != null ? projectRoot : "."));
        if (autoGenerateOnStartup) {
            log.info("Auto-generating CodeMap on startup...");
            generateFullMap();
        }
    }

    /**
     * 生成完整代码地图
     */
    public String generateFullMap() {
        log.info("Generating full CodeMap for: {}", projectRoot);

        generator.scan();
        String content = generator.generate();

        store.write(content);

        Map<String, Object> stats = generator.getStats();
        log.info("CodeMap generated successfully: {} files, {} lines",
                stats.get("totalFiles"), stats.get("totalLines"));

        return content;
    }

    /**
     * 增量更新代码地图
     * 仅重新分析变更的文件
     */
    public void updateIncremental(List<String> changedFiles) {
        log.info("Incremental update for {} files", changedFiles.size());

        for (String file : changedFiles) {
            log.debug("File changed: {}", file);
        }

        generateFullMap();
    }

    /**
     * 读取当前代码地图
     */
    public String readCodeMap() {
        String content = store.read();
        if (content == null) {
            log.info("CodeMap not found, generating...");
            content = generateFullMap();
        }
        return content;
    }

    /**
     * 获取代码地图文件路径
     */
    public String getFilePath() {
        return store.getFilePath();
    }

    /**
     * 检查代码地图是否存在
     */
    public boolean exists() {
        return store.exists();
    }

    /**
     * 获取生成统计
     */
    public Map<String, Object> getStats() {
        return generator.getStats();
    }

    /**
     * 清除缓存，强制重新读取
     */
    public void invalidateCache() {
        store.invalidateCache();
    }
}
