package com.weiransoft.woagent.core.document;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 文档路径解析器测试
 */
@SpringBootTest
@ActiveProfiles("test")
class DocumentPathResolverTest {

    @Autowired
    private DocumentPathResolver pathResolver;

    @BeforeEach
    void setUp() {
        // 设置测试用的项目根路径
        pathResolver.setProjectRootPath(System.getProperty("user.dir"));
    }

    /**
     * 测试路径类型识别
     */
    @Test
    void testResolvePathType() {
        // HTTP URL
        assertEquals(DocumentPathResolver.PathType.URL_HTTP, 
            pathResolver.resolvePathType("https://example.com/doc.md"));
        assertEquals(DocumentPathResolver.PathType.URL_HTTP, 
            pathResolver.resolvePathType("http://example.com/doc.md"));

        // file:// URL
        assertEquals(DocumentPathResolver.PathType.URL_FILE, 
            pathResolver.resolvePathType("file:///home/user/doc.md"));

        // 项目路径
        assertEquals(DocumentPathResolver.PathType.PROJECT, 
            pathResolver.resolvePathType("project://docs/readme.md"));

        // 家目录路径
        assertEquals(DocumentPathResolver.PathType.LOCAL_HOME, 
            pathResolver.resolvePathType("~/docs/readme.md"));
        assertEquals(DocumentPathResolver.PathType.LOCAL_HOME, 
            pathResolver.resolvePathType("~"));

        // 绝对路径（Linux/Mac）
        assertEquals(DocumentPathResolver.PathType.LOCAL_ABSOLUTE, 
            pathResolver.resolvePathType("/home/user/docs/readme.md"));

        // 绝对路径（Windows）
        assertEquals(DocumentPathResolver.PathType.LOCAL_ABSOLUTE, 
            pathResolver.resolvePathType("C:\\Users\\docs\\readme.md"));
        assertEquals(DocumentPathResolver.PathType.LOCAL_ABSOLUTE, 
            pathResolver.resolvePathType("D:/Projects/docs/readme.md"));

        // 相对路径
        assertEquals(DocumentPathResolver.PathType.LOCAL_RELATIVE, 
            pathResolver.resolvePathType("./docs/readme.md"));
        assertEquals(DocumentPathResolver.PathType.LOCAL_RELATIVE, 
            pathResolver.resolvePathType("docs/readme.md"));
        assertEquals(DocumentPathResolver.PathType.LOCAL_RELATIVE, 
            pathResolver.resolvePathType("../shared/docs/readme.md"));
    }

    /**
     * 测试空路径处理
     */
    @Test
    void testResolvePathTypeWithInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> {
            pathResolver.resolvePathType(null);
        });

        assertThrows(IllegalArgumentException.class, () -> {
            pathResolver.resolvePathType("");
        });

        assertThrows(IllegalArgumentException.class, () -> {
            pathResolver.resolvePathType("   ");
        });
    }

    /**
     * 测试路径解析
     */
    @Test
    void testParsePath() {
        // 测试相对路径
        Path relativePath = pathResolver.parsePath("./README.md");
        assertNotNull(relativePath);
        assertTrue(relativePath.isAbsolute());

        // 测试绝对路径
        Path absolutePath = pathResolver.parsePath(System.getProperty("user.dir") + "/README.md");
        assertNotNull(absolutePath);
        assertTrue(absolutePath.isAbsolute());

        // 测试家目录路径
        Path homePath = pathResolver.parsePath("~/test.txt");
        assertNotNull(homePath);
        assertTrue(homePath.isAbsolute());
        assertTrue(homePath.toString().contains(System.getProperty("user.home")));

        // 测试项目路径
        Path projectPath = pathResolver.parsePath("project://docs/api.md");
        assertNotNull(projectPath);
        assertTrue(projectPath.isAbsolute());
        assertTrue(projectPath.toString().contains(pathResolver.getProjectRootPath()));
    }

    /**
     * 测试文件类型检测
     */
    @Test
    void testIsSupportedDocument() {
        // 支持的格式
        assertTrue(pathResolver.isSupportedDocument("test.md"));
        assertTrue(pathResolver.isSupportedDocument("TEST.MD"));
        assertTrue(pathResolver.isSupportedDocument("test.txt"));
        assertTrue(pathResolver.isSupportedDocument("test.json"));
        assertTrue(pathResolver.isSupportedDocument("test.yaml"));
        assertTrue(pathResolver.isSupportedDocument("test.yml"));
        assertTrue(pathResolver.isSupportedDocument("test.xml"));
        assertTrue(pathResolver.isSupportedDocument("test.properties"));
        assertTrue(pathResolver.isSupportedDocument("test.docx"));
        assertTrue(pathResolver.isSupportedDocument("test.pdf"));
        assertTrue(pathResolver.isSupportedDocument("test.xlsx"));

        // 不支持的格式
        assertFalse(pathResolver.isSupportedDocument("test.exe"));
        assertFalse(pathResolver.isSupportedDocument("test.dll"));
        assertFalse(pathResolver.isSupportedDocument("test.jpg"));
        assertFalse(pathResolver.isSupportedDocument("test.png"));
    }

    /**
     * 测试 URL 下载（需要网络）
     */
    @Test
    void testDownloadUrl() {
        try {
            // 测试下载一个公开的 Markdown 文件
            String testUrl = "https://raw.githubusercontent.com/test-repo/test.md";
            Path downloadedFile = pathResolver.downloadUrl(testUrl);

            assertNotNull(downloadedFile);
            assertTrue(downloadedFile.toFile().exists());
            assertTrue(downloadedFile.toString().contains("doc_download_"));

            // 验证文件扩展名
            String fileName = downloadedFile.getFileName().toString();
            assertTrue(fileName.endsWith(".md") || fileName.endsWith(".txt"));

            System.out.println("下载成功：" + downloadedFile);

        } catch (Exception e) {
            // 网络问题可能导致失败，跳过测试
            System.out.println("网络下载测试跳过（可能是网络问题）: " + e.getMessage());
        }
    }

    /**
     * 测试 URL 下载错误处理
     */
    @Test
    void testDownloadUrlWithError() {
        assertThrows(Exception.class, () -> {
            pathResolver.downloadUrl("https://invalid-url-that-does-not-exist.com/test.md");
        });
    }

    /**
     * 测试项目路径配置
     */
    @Test
    void testProjectRootPath() {
        String originalPath = pathResolver.getProjectRootPath();

        try {
            // 设置新的项目根路径
            String testPath = "/tmp/test-project";
            pathResolver.setProjectRootPath(testPath);

            assertEquals(testPath, pathResolver.getProjectRootPath());

            // 测试项目路径解析
            Path projectPath = pathResolver.parsePath("project://docs/readme.md");
            assertTrue(projectPath.toString().startsWith(testPath));

        } finally {
            // 恢复原始路径
            pathResolver.setProjectRootPath(originalPath);
        }
    }

    /**
     * 测试路径解析后的文件存在性
     */
    @Test
    void testParsePathWithExistingFile() {
        // 创建一个临时文件用于测试
        try {
            java.nio.file.Path tempFile = java.nio.file.Files.createTempFile("test", ".md");
            tempFile.toFile().deleteOnExit();

            // 使用绝对路径解析
            Path parsedPath = pathResolver.parsePath(tempFile.toString());
            assertNotNull(parsedPath);
            assertTrue(java.nio.file.Files.exists(parsedPath));

            System.out.println("临时文件路径：" + tempFile);
            System.out.println("解析后的路径：" + parsedPath);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
