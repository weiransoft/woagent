package com.weiransoft.woagent.core.codemap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 代码地图上下文增强器
 *
 * 功能：
 * 1. 读取 AGENTS.md 获取代码结构
 * 2. 根据任务上下文提取相关代码元素
 * 3. 格式化为 Agent 可理解的格式
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Component
public class CodeMapEnhancer {

    private static final Logger log = LoggerFactory.getLogger(CodeMapEnhancer.class);

    private final FileCodeMapStore store;
    private volatile Map<String, Object> parsedCache;
    private volatile long lastParseTime = 0;
    private static final long CACHE_TTL_MS = 30000;

    public CodeMapEnhancer(FileCodeMapStore store) {
        this.store = store;
    }

    /**
     * 增强上下文
     * 根据任务关键词提取相关代码元素
     */
    public String enhanceContext(String taskQuery) {
        String content = store.read();
        if (content == null) {
            return "# CodeMap not available\n";
        }

        Map<String, Object> parsed = parseCodeMap(content);
        List<String> relevantSections = extractRelevantSections(parsed, taskQuery);

        StringBuilder enhanced = new StringBuilder();
        enhanced.append("# Code Context for: ").append(taskQuery).append("\n\n");
        enhanced.append(String.join("\n\n", relevantSections));
        enhanced.append("\n");
        return enhanced.toString();
    }

    /**
     * 搜索代码元素
     */
    public List<CodeElement> search(String query) {
        String content = store.read();
        if (content == null) {
            return Collections.emptyList();
        }

        Map<String, Object> parsed = parseCodeMap(content);
        return searchElements(parsed, query);
    }

    /**
     * 获取模块概览
     */
    public List<ModuleOverview> getModuleOverviews() {
        String content = store.read();
        if (content == null) {
            return Collections.emptyList();
        }

        Map<String, Object> parsed = parseCodeMap(content);
        return extractModuleOverviews(parsed);
    }

    /**
     * 获取类的详细信息
     */
    public ClassDetail getClassDetail(String className) {
        String content = store.read();
        if (content == null) {
            return null;
        }

        return findClassDetail(content, className);
    }

    /**
     * 解析代码地图
     */
    private Map<String, Object> parseCodeMap(String content) {
        long now = System.currentTimeMillis();
        if (parsedCache != null && (now - lastParseTime) < CACHE_TTL_MS) {
            return parsedCache;
        }

        Map<String, Object> parsed = new LinkedHashMap<>();

        String[] lines = content.split("\n");
        String currentSection = null;
        StringBuilder sectionContent = new StringBuilder();
        List<Map<String, String>> modules = new ArrayList<>();
        List<Map<String, String>> classes = new ArrayList<>();
        Map<String, String> header = new LinkedHashMap<>();

        for (String line : lines) {
            if (line.startsWith("# ")) {
                header.put("title", line.substring(2).trim());
            } else if (line.startsWith("> ")) {
                header.put("info", line.substring(2).trim());
            } else if (line.startsWith("## ")) {
                if (currentSection != null) {
                    parsed.put(currentSection, sectionContent.toString());
                }
                currentSection = line.substring(3).trim();
                sectionContent = new StringBuilder();
            } else if (currentSection != null) {
                sectionContent.append(line).append("\n");
            }
        }

        if (currentSection != null) {
            parsed.put(currentSection, sectionContent.toString());
        }

        parsed.put("_header", header);
        parsedCache = parsed;
        lastParseTime = now;

        return parsed;
    }

    /**
     * 提取相关部分
     */
    private List<String> extractRelevantSections(Map<String, Object> parsed, String query) {
        List<String> relevant = new ArrayList<>();
        String lowerQuery = query.toLowerCase();

        Map<String, String> header = (Map<String, String>) parsed.get("_header");
        if (header != null) {
            relevant.add("# " + header.get("title"));
            relevant.add("> " + header.get("info"));
        }

        if (lowerQuery.contains("module") || lowerQuery.contains("结构")) {
            String modules = (String) parsed.get("MODULES");
            if (modules != null) {
                relevant.add("## MODULES\n" + modules);
            }
        }

        if (lowerQuery.contains("class") || lowerQuery.contains("service") || lowerQuery.contains("manager")) {
            String classes = (String) parsed.get("CLASSES");
            if (classes != null) {
                String[] classLines = classes.split("\n");
                StringBuilder relevantClasses = new StringBuilder();
                for (String cl : classLines) {
                    if (cl.toLowerCase().contains(lowerQuery) ||
                        cl.contains("Service") || cl.contains("Manager") ||
                        cl.contains("Controller") || cl.contains("Repository")) {
                        relevantClasses.append(cl).append("\n");
                    }
                }
                if (relevantClasses.length() > 0) {
                    relevant.add("## CLASSES\n" + relevantClasses);
                }
            }
        }

        if (lowerQuery.contains("call") || lowerQuery.contains("chain") || lowerQuery.contains("流程")) {
            String chains = (String) parsed.get("CALL CHAINS");
            if (chains != null) {
                relevant.add("## CALL CHAINS\n" + chains);
            }
        }

        if (relevant.isEmpty()) {
            String modules = (String) parsed.get("MODULES");
            if (modules != null) {
                relevant.add("## MODULES\n" + modules);
            }
        }

        return relevant;
    }

    /**
     * 搜索代码元素
     */
    private List<CodeElement> searchElements(Map<String, Object> parsed, String query) {
        List<CodeElement> results = new ArrayList<>();
        String lowerQuery = query.toLowerCase();

        String classes = (String) parsed.get("CLASSES");
        if (classes != null) {
            Pattern classPattern = Pattern.compile("\\| `(\\w+)` \\| `([^`]+)` \\| (\\d+) \\|");
            Matcher matcher = classPattern.matcher(classes);
            while (matcher.find()) {
                String className = matcher.group(1);
                String file = matcher.group(2);
                int methods = Integer.parseInt(matcher.group(3));

                if (className.toLowerCase().contains(lowerQuery) ||
                    file.toLowerCase().contains(lowerQuery)) {
                    results.add(new CodeElement(className, "class", file, methods));
                }
            }
        }

        results.sort((a, b) -> Integer.compare(b.relevance, a.relevance));
        return results;
    }

    /**
     * 提取模块概览
     */
    private List<ModuleOverview> extractModuleOverviews(Map<String, Object> parsed) {
        List<ModuleOverview> modules = new ArrayList<>();

        String modulesContent = (String) parsed.get("MODULES");
        if (modulesContent != null) {
            Pattern modulePattern = Pattern.compile("- \\*\\*/([^\\*]+)\\*\\* \\((\\d+)f, (\\d+)l\\)");
            Matcher matcher = modulePattern.matcher(modulesContent);
            while (matcher.find()) {
                modules.add(new ModuleOverview(
                        matcher.group(1),
                        Integer.parseInt(matcher.group(2)),
                        Integer.parseInt(matcher.group(3))
                ));
            }
        }

        return modules;
    }

    /**
     * 查找类详情
     */
    private ClassDetail findClassDetail(String content, String className) {
        return null;
    }

    /**
     * 代码元素
     */
    public static class CodeElement {
        public String name;
        public String type;
        public String file;
        public int relevance;

        public CodeElement(String name, String type, String file, int relevance) {
            this.name = name;
            this.type = type;
            this.file = file;
            this.relevance = relevance;
        }
    }

    /**
     * 模块概览
     */
    public static class ModuleOverview {
        public String name;
        public int fileCount;
        public int lineCount;

        public ModuleOverview(String name, int fileCount, int lineCount) {
            this.name = name;
            this.fileCount = fileCount;
            this.lineCount = lineCount;
        }
    }

    /**
     * 类详情
     */
    public static class ClassDetail {
        public String name;
        public String file;
        public int methodCount;
        public String extendsClass;
        public List<String> methods;
    }
}
