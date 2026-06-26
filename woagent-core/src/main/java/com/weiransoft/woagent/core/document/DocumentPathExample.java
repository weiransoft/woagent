package com.weiransoft.woagent.core.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 文档路径支持示例
 * 
 * 演示如何使用 DocumentLoader 和 DocumentPathResolver 加载各种来源的文档
 */
@Component
public class DocumentPathExample implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DocumentPathExample.class);

    @Autowired
    private DocumentLoader documentLoader;

    @Autowired
    private DocumentPathResolver pathResolver;

    @Override
    public void run(String... args) throws Exception {
        log.info("========================================");
        log.info("文档路径支持示例");
        log.info("========================================");

        // 示例 1: 路径类型识别
        demonstratePathTypeResolution();

        // 示例 2: 路径解析
        demonstratePathParsing();

        // 示例 3: 文档加载（实际使用需要取消注释）
        // demonstrateDocumentLoading();

        log.info("========================================");
        log.info("示例完成");
        log.info("========================================");
    }

    /**
     * 演示路径类型识别
     */
    private void demonstratePathTypeResolution() {
        log.info("\n【示例 1: 路径类型识别】");

        String[] testPaths = {
            "https://github.com/user/repo/blob/main/README.md",
            "http://example.com/docs/api.md",
            "file:///home/user/docs/readme.md",
            "project://docs/api.md",
            "~/docs/notes.md",
            "/var/docs/project/readme.md",
            "./docs/guide.md",
            "../shared/docs/api.md"
        };

        for (String path : testPaths) {
            DocumentPathResolver.PathType type = pathResolver.resolvePathType(path);
            log.info("路径：{} => 类型：{}", path, type);
        }
    }

    /**
     * 演示路径解析
     */
    private void demonstratePathParsing() {
        log.info("\n【示例 2: 路径解析】");

        // 设置项目根路径
        pathResolver.setProjectRootPath(System.getProperty("user.dir"));

        String[] testPaths = {
            "~/test.md",
            "project://README.md",
            "./docs/api.md"
        };

        for (String path : testPaths) {
            try {
                java.nio.file.Path resolvedPath = pathResolver.parsePath(path);
                log.info("原始路径：{} => 解析后：{}", path, resolvedPath);
            } catch (Exception e) {
                log.error("解析失败：{} - {}", path, e.getMessage());
            }
        }
    }

    /**
     * 配置示例（代码方式）
     */
    private void demonstrateConfiguration() {
        log.info("\n【示例 4: 配置方式】");

        // 设置项目根路径
        pathResolver.setProjectRootPath("/path/to/project");

        // 或者通过系统属性
        // java -Dproject.root=/path/to/project -jar app.jar

        // 设置默认知识库 ID
        if (documentLoader != null) {
            documentLoader.setDefaultKnowledgeBaseId("my_project_docs");
        }
    }
}
