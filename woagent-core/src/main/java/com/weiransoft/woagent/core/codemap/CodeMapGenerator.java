package com.weiransoft.woagent.core.codemap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 代码地图生成器
 *
 * 功能：
 * 1. 扫描项目目录，收集所有源文件
 * 2. 分析每个源文件，提取类、方法、模块信息
 * 3. 生成 AGENTS.md 文件
 *
 * @author WoAgent Team
 * @version 1.0
 */
public class CodeMapGenerator {

    private static final Logger log = LoggerFactory.getLogger(CodeMapGenerator.class);

    private static final Set<String> EXCLUDE_DIRS = Set.of(
            "node_modules", ".git", "__pycache__", "target", "build", "dist",
            ".gradle", ".idea", ".vscode", "vendor", "venv", ".cache", ".test",
            "test", "tests", ".mvn"
    );

    private static final Set<String> INCLUDE_EXTENSIONS = Set.of(
            ".java", ".py", ".js", ".ts", ".go", ".rs", ".c", ".cpp", ".cs",
            ".md", ".yml", ".yaml", ".xml", ".json", ".properties", ".sql"
    );

    private static final Pattern FRAMEWORK_PATTERN = Pattern.compile(
            "spring|django|flask|react|vue|angular|nextjs|nestjs|fastapi|gin|echo|beego"
    );

    private final Path projectRoot;
    private final JavaCodeAnalyzer javaAnalyzer;
    private final Map<String, List<FileAnalysis>> moduleMap = new LinkedHashMap<>();
    private final Set<String> detectedLanguages = new LinkedHashSet<>();
    private final Set<String> detectedFrameworks = new LinkedHashSet<>();
    private int totalFiles = 0;
    private int totalLines = 0;

    public CodeMapGenerator(Path projectRoot) {
        this.projectRoot = projectRoot;
        this.javaAnalyzer = new JavaCodeAnalyzer();
    }

    /**
     * 扫描项目
     */
    public void scan() {
        log.info("Scanning project: {}", projectRoot);
        scanDirectory(projectRoot);
        log.info("Scan complete: {} files, {} lines", totalFiles, totalLines);
    }

    private void scanDirectory(Path dir) {
        if (!Files.exists(dir) || !Files.isDirectory(dir)) {
            return;
        }

        try (var stream = Files.list(dir)) {
            var entries = stream.toList();

            for (var entry : entries) {
                String name = entry.getFileName().toString();

                if (Files.isDirectory(entry)) {
                    if (shouldExclude(name)) {
                        continue;
                    }
                    scanDirectory(entry);
                } else if (shouldInclude(entry)) {
                    analyzeFile(entry);
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan directory: {}", dir, e);
        }
    }

    private boolean shouldExclude(String name) {
        return name.startsWith(".") || EXCLUDE_DIRS.contains(name);
    }

    private boolean shouldInclude(Path file) {
        String ext = getExtension(file);
        return INCLUDE_EXTENSIONS.contains(ext);
    }

    private String getExtension(Path file) {
        String name = file.getFileName().toString();
        int dotIndex = name.lastIndexOf('.');
        return dotIndex > 0 ? name.substring(dotIndex).toLowerCase() : "";
    }

    private void analyzeFile(Path file) {
        try {
            String ext = getExtension(file);
            String relativePath = projectRoot.relativize(file).toString();
            totalFiles++;

            if (".java".equals(ext)) {
                detectedLanguages.add("java");
                JavaCodeAnalyzer.AnalysisResult result = javaAnalyzer.analyzeFile(file);

                for (String imp : result.imports) {
                    if (FRAMEWORK_PATTERN.matcher(imp.toLowerCase()).find()) {
                        detectedFrameworks.add(capitalize(imp.split("\\.")[2]));
                    }
                }

                String moduleName = extractModuleName(relativePath);
                FileAnalysis analysis = new FileAnalysis(relativePath, ext, result.lineCount, result);
                moduleMap.computeIfAbsent(moduleName, k -> new ArrayList<>()).add(analysis);
                totalLines += result.lineCount;
            } else if (".py".equals(ext)) {
                detectedLanguages.add("python");
                int lines = Files.readString(file).split("\n").length;
                totalLines += lines;

                String moduleName = extractModuleName(relativePath);
                FileAnalysis analysis = new FileAnalysis(relativePath, ext, lines, null);
                moduleMap.computeIfAbsent(moduleName, k -> new ArrayList<>()).add(analysis);
            } else if (".md".equals(ext)) {
                detectedLanguages.add("markdown");
                int lines = Files.readString(file).split("\n").length;
                totalLines += lines;

                String moduleName = extractModuleName(relativePath);
                FileAnalysis analysis = new FileAnalysis(relativePath, ext, lines, null);
                moduleMap.computeIfAbsent(moduleName, k -> new ArrayList<>()).add(analysis);
            } else {
                detectedLanguages.add(detectLanguage(ext));
                int lines = Files.readString(file).split("\n").length;
                totalLines += lines;

                String moduleName = extractModuleName(relativePath);
                FileAnalysis analysis = new FileAnalysis(relativePath, ext, lines, null);
                moduleMap.computeIfAbsent(moduleName, k -> new ArrayList<>()).add(analysis);
            }
        } catch (IOException e) {
            log.error("Failed to analyze file: {}", file, e);
        }
    }

    private String extractModuleName(String relativePath) {
        String[] parts = relativePath.split("/");
        if (parts.length > 0) {
            String first = parts[0];
            if (first.equals("src")) {
                return parts.length > 1 ? parts[1] : "root";
            }
            if (first.equals("docs") || first.equals("test") || first.equals("tests")) {
                return first;
            }
            if (first.equals("woagent-app") || first.equals("woagent-core") ||
                first.equals("woagent-business") || first.equals("woagent-common") ||
                first.equals("woagent-interface") || first.equals("woagent-plugins")) {
                return first;
            }
            return first;
        }
        return "root";
    }

    private String detectLanguage(String ext) {
        return switch (ext) {
            case ".js" -> "javascript";
            case ".ts" -> "typescript";
            case ".go" -> "go";
            case ".rs" -> "rust";
            case ".cpp", ".cc", ".cxx" -> "cpp";
            case ".cs" -> "csharp";
            case ".yml", ".yaml" -> "yaml";
            case ".xml" -> "xml";
            case ".json" -> "json";
            case ".properties" -> "properties";
            case ".sql" -> "sql";
            default -> ext.substring(1);
        };
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }

    /**
     * 生成 AGENTS.md 内容
     */
    public String generate() {
        StringBuilder md = new StringBuilder();

        md.append("# ").append(projectRoot.getFileName()).append("\n\n");
        md.append("> ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        md.append(" | ").append(totalFiles).append(" files | ").append(totalLines).append(" lines\n");
        md.append("> langs: ").append(String.join(", ", detectedLanguages)).append("\n");
        md.append("> frameworks: ").append(detectedFrameworks.isEmpty() ? "none" : String.join(", ", detectedFrameworks)).append("\n\n");

        md.append("## MODULES\n\n");
        for (Map.Entry<String, List<FileAnalysis>> entry : moduleMap.entrySet()) {
            String moduleName = entry.getKey();
            List<FileAnalysis> files = entry.getValue();
            int fileCount = files.size();
            int lineCount = files.stream().mapToInt(f -> f.lineCount).sum();

            md.append("- **/").append(moduleName).append("** (").append(fileCount).append("f, ").append(lineCount).append("l)\n");

            List<String> mainClasses = files.stream()
                    .filter(f -> f.javaResult != null)
                    .flatMap(f -> f.javaResult.classes.stream())
                    .map(c -> c.name)
                    .distinct()
                    .limit(5)
                    .collect(Collectors.toList());

            if (!mainClasses.isEmpty()) {
                md.append("  - classes: ").append(String.join(", ", mainClasses)).append("\n");
            }
        }
        md.append("\n");

        md.append("## CLASSES\n\n");
        List<ClassEntry> allClasses = new ArrayList<>();
        for (Map.Entry<String, List<FileAnalysis>> entry : moduleMap.entrySet()) {
            String moduleName = entry.getKey();
            for (FileAnalysis file : entry.getValue()) {
                if (file.javaResult != null) {
                    for (JavaCodeAnalyzer.ClassInfo cls : file.javaResult.classes) {
                        String layer = LayerDetector.detectLayerName(file.relativePath);
                        allClasses.add(new ClassEntry(cls.name, file.relativePath, cls.methods.size(), layer, cls.extendsClass));
                    }
                }
            }
        }

        allClasses.sort((a, b) -> Integer.compare(b.methodCount, a.methodCount));

        String currentLayer = null;
        for (ClassEntry cls : allClasses.subList(0, Math.min(80, allClasses.size()))) {
            if (!cls.layer.equals(currentLayer)) {
                currentLayer = cls.layer;
                md.append("\n### ").append(currentLayer.toUpperCase()).append("\n\n");
                md.append("| class | file | methods | extends |\n");
                md.append("|-------|------|--------|--------|\n");
            }
            md.append("| `").append(cls.name).append("` | `").append(cls.file).append("` | ").append(cls.methodCount);
            md.append(" | ").append(cls.extendsClass != null ? cls.extendsClass : "-").append(" |\n");
        }
        md.append("\n");

        md.append("## CALL CHAINS\n\n");
        md.append("```\n");
        if (hasLayer("controller") && hasLayer("service")) {
            md.append("API → Service → Data\n");
        }
        if (hasLayer("service") && hasLayer("repository")) {
            md.append("Service → Repository\n");
        }
        if (hasLayer("core") && hasLayer("service")) {
            md.append("Core → Service\n");
        }
        md.append("```\n\n");

        md.append("### Entry Points\n\n");
        for (Map.Entry<String, List<FileAnalysis>> entry : moduleMap.entrySet()) {
            for (FileAnalysis file : entry.getValue()) {
                String name = file.relativePath.toLowerCase();
                if (name.contains("main.java") || name.contains("application.java") ||
                    name.contains("app.java") || name.contains("server.java")) {
                    md.append("- `file:").append(file.relativePath).append("`\n");
                }
            }
        }
        md.append("\n");

        md.append("---\n\n");
        md.append("*Generated by WoAgent CodeMap v1.0*\n");

        return md.toString();
    }

    private boolean hasLayer(String keyword) {
        for (String module : moduleMap.keySet()) {
            if (module.toLowerCase().contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取统计数据
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalFiles", totalFiles);
        stats.put("totalLines", totalLines);
        stats.put("languages", new ArrayList<>(detectedLanguages));
        stats.put("frameworks", new ArrayList<>(detectedFrameworks));
        stats.put("moduleCount", moduleMap.size());
        return stats;
    }

    private static class FileAnalysis {
        String relativePath;
        String extension;
        int lineCount;
        JavaCodeAnalyzer.AnalysisResult javaResult;

        FileAnalysis(String relativePath, String extension, int lineCount, JavaCodeAnalyzer.AnalysisResult javaResult) {
            this.relativePath = relativePath;
            this.extension = extension;
            this.lineCount = lineCount;
            this.javaResult = javaResult;
        }
    }

    private static class ClassEntry {
        String name;
        String file;
        int methodCount;
        String layer;
        String extendsClass;

        ClassEntry(String name, String file, int methodCount, String layer, String extendsClass) {
            this.name = name;
            this.file = file;
            this.methodCount = methodCount;
            this.layer = layer;
            this.extendsClass = extendsClass;
        }
    }
}
