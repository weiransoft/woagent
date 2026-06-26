package com.weiransoft.woagent.core.codemap;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 代码地图配置
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Configuration
@ConfigurationProperties(prefix = "woagent.codemap")
public class CodeMapProperties {

    private boolean enabled = true;
    private String filePath = "${WORKSPACE:./AGENTS.md}";
    private String projectRoot = "${WORKSPACE:${user.dir}}";
    private boolean autoGenerateOnStartup = true;
    private long incrementalUpdateDelay = 5000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getProjectRoot() {
        return projectRoot;
    }

    public void setProjectRoot(String projectRoot) {
        this.projectRoot = projectRoot;
    }

    public boolean isAutoGenerateOnStartup() {
        return autoGenerateOnStartup;
    }

    public void setAutoGenerateOnStartup(boolean autoGenerateOnStartup) {
        this.autoGenerateOnStartup = autoGenerateOnStartup;
    }

    public long getIncrementalUpdateDelay() {
        return incrementalUpdateDelay;
    }

    public void setIncrementalUpdateDelay(long incrementalUpdateDelay) {
        this.incrementalUpdateDelay = incrementalUpdateDelay;
    }
}
