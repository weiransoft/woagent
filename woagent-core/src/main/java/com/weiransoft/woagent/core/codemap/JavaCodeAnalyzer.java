package com.weiransoft.woagent.core.codemap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java 代码分析器
 *
 * 功能：
 * 1. 解析 Java 源文件，提取类、接口、枚举等类型定义
 * 2. 分析方法签名、参数、返回值
 * 3. 提取类的继承关系
 * 4. 分析文件导入关系
 *
 * @author WoAgent Team
 * @version 1.0
 */
public class JavaCodeAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(JavaCodeAnalyzer.class);

    private static final Pattern CLASS_PATTERN = Pattern.compile(
            "(?:public |private |protected )?(class |interface |enum )(\\w+)"
    );

    private static final Pattern METHOD_PATTERN = Pattern.compile(
            "(?:public |private |protected )?(static )?(?:final )?(?:\\w+[<\\w, ?>]* )?(\\w+)\\s*\\("
    );

    private static final Pattern EXTENDS_PATTERN = Pattern.compile(
            "extends\\s+(\\w+)"
    );

    private static final Pattern IMPLEMENTS_PATTERN = Pattern.compile(
            "implements\\s+([\\w,\\s]+)"
    );

    private static final Pattern IMPORT_PATTERN = Pattern.compile(
            "import\\s+([\\w.]+);?"
    );

    /**
     * 分析结果
     */
    public static class AnalysisResult {
        public String filePath;
        public String packageName;
        public int lineCount;
        public List<ClassInfo> classes = new ArrayList<>();
        public List<String> imports = new ArrayList<>();

        public static AnalysisResult empty() {
            return new AnalysisResult();
        }
    }

    /**
     * 类信息
     */
    public static class ClassInfo {
        public String name;
        public String qualifiedName;
        public int lineStart;
        public int lineEnd;
        public String type;
        public String extendsClass;
        public List<String> implementsInterfaces = new ArrayList<>();
        public List<MethodInfo> methods = new ArrayList<>();
    }

    /**
     * 方法信息
     */
    public static class MethodInfo {
        public String name;
        public String signature;
        public String returnType;
        public int parameterCount;
        public boolean isStatic;
    }

    /**
     * 分析单个 Java 文件
     */
    public AnalysisResult analyze(String absolutePath, String content) {
        AnalysisResult result = new AnalysisResult();
        result.filePath = absolutePath;

        String[] lines = content.split("\n");
        result.lineCount = lines.length;

        boolean inImportSection = true;
        StringBuilder packageBuffer = new StringBuilder();

        int braceCount = 0;
        ClassInfo currentClass = null;
        int classStartLine = 0;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();

            if (inImportSection) {
                if (line.startsWith("package ")) {
                    packageBuffer.append(line.substring(8).replace(";", "").trim());
                } else if (line.startsWith("import ")) {
                    Matcher importMatcher = IMPORT_PATTERN.matcher(line);
                    if (importMatcher.find()) {
                        result.imports.add(importMatcher.group(1));
                    }
                } else if (!line.isEmpty() && !line.startsWith("//") && !line.startsWith("/*")) {
                    inImportSection = false;
                }
            }

            if (!line.isEmpty() && !line.startsWith("//") && !line.startsWith("/*") && !line.startsWith("*")) {
                Matcher classMatcher = CLASS_PATTERN.matcher(line);
                if (classMatcher.find()) {
                    String type = classMatcher.group(1).trim();
                    String className = classMatcher.group(2);

                    if (currentClass != null) {
                        currentClass.lineEnd = i;
                        result.classes.add(currentClass);
                    }

                    currentClass = new ClassInfo();
                    currentClass.name = className;
                    currentClass.type = type;
                    currentClass.lineStart = i + 1;
                    classStartLine = i;

                    Matcher extendsMatcher = EXTENDS_PATTERN.matcher(line);
                    if (extendsMatcher.find()) {
                        currentClass.extendsClass = extendsMatcher.group(1);
                    }

                    Matcher implementsMatcher = IMPLEMENTS_PATTERN.matcher(line);
                    if (implementsMatcher.find()) {
                        String[] interfaces = implementsMatcher.group(1).split(",");
                        for (String iface : interfaces) {
                            currentClass.implementsInterfaces.add(iface.trim());
                        }
                    }
                }

                if (currentClass != null) {
                    braceCount += countChar(line, '{') - countChar(line, '}');

                    Matcher methodMatcher = METHOD_PATTERN.matcher(line);
                    if (methodMatcher.find()) {
                        String methodName = methodMatcher.group(2);
                        if (!methodName.startsWith("if") && !methodName.startsWith("for") &&
                            !methodName.startsWith("while") && !methodName.startsWith("switch") &&
                            !methodName.startsWith("catch") && !methodName.equals(currentClass.name)) {

                            MethodInfo method = new MethodInfo();
                            method.name = methodName;
                            method.returnType = methodMatcher.group(1);
                            method.isStatic = methodMatcher.group(1) != null && methodMatcher.group(1).contains("static");

                            String params = extractParameters(line, methodMatcher.end());
                            method.parameterCount = params.isEmpty() ? 0 : params.split(",").length;
                            method.signature = method.returnType + " " + methodName + "(" + params + ")";

                            currentClass.methods.add(method);
                        }
                    }

                    if (braceCount <= 0 && classStartLine < i) {
                        currentClass.lineEnd = i + 1;
                        result.classes.add(currentClass);
                        currentClass = null;
                        braceCount = 0;
                    }
                }
            }
        }

        if (currentClass != null) {
            currentClass.lineEnd = lines.length;
            result.classes.add(currentClass);
        }

        result.packageName = packageBuffer.toString();
        return result;
    }

    /**
     * 提取方法参数
     */
    private String extractParameters(String line, int startIndex) {
        int openParen = line.indexOf("(", startIndex);
        if (openParen == -1) return "";

        int closeParen = -1;
        int parenCount = 0;
        for (int i = openParen; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '(') parenCount++;
            else if (c == ')') {
                parenCount--;
                if (parenCount == 0) {
                    closeParen = i;
                    break;
                }
            }
        }

        if (closeParen == -1) return "";
        return line.substring(openParen + 1, closeParen).trim();
    }

    /**
     * 统计字符出现次数
     */
    private int countChar(String str, char c) {
        int count = 0;
        for (char ch : str.toCharArray()) {
            if (ch == c) count++;
        }
        return count;
    }

    /**
     * 从文件分析
     */
    public AnalysisResult analyzeFile(Path filePath) {
        try {
            String content = Files.readString(filePath);
            return analyze(filePath.toString(), content);
        } catch (IOException e) {
            log.error("Failed to analyze file: {}", filePath, e);
            return AnalysisResult.empty();
        }
    }
}
