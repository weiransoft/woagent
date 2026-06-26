package com.weiransoft.woagent.app.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

@Component
public class BuildInfoConfig {

    @Value("${spring.application.name:WoAgent}")
    private String applicationName;

    @Value("${project.version:1.0.0-SNAPSHOT}")
    private String projectVersion;

    public String getBuildInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("WoAgent CLI - 智能命令行助手\n");
        sb.append("Version: ").append(projectVersion).append("\n");

        try {
            java.io.InputStream inputStream = getClass().getClassLoader().getResourceAsStream("META-INF/build-info.properties");
            if (inputStream != null) {
                java.util.Properties properties = new java.util.Properties();
                properties.load(inputStream);
                String buildTime = properties.getProperty("build.time", "");
                if (!buildTime.isEmpty()) {
                    sb.append("Build Time: ").append(buildTime).append("\n");
                }
            }
        } catch (Exception e) {
            // 忽略
        }

        sb.append("Build Timestamp: ").append(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(java.time.ZoneId.systemDefault()).format(Instant.now())).append("\n");

        return sb.toString();
    }

    public static String getVersion() {
        return "1.0.0-SNAPSHOT";
    }

    public static String getBuildTimestamp() {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(java.time.ZoneId.systemDefault()).format(Instant.now());
    }
}
