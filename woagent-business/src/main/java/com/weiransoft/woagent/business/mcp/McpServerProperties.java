package com.weiransoft.woagent.business.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 服务器配置属性
 * 从 application.yml 中读取 woagent.mcp 配置
 *
 * 配置示例：
 * woagent:
 *   mcp:
 *     enabled: true
 *     servers:
 *       - name: duckduckgo-search
 *         command: npx
 *         args:
 *           - "-y"
 *           - "duckduckgo-websearch"
 *         env: {}
 *       - name: duckduckgo-advanced
 *         command: npx
 *         args:
 *           - "-y"
 *           - "@ericthered926/duckduckgo-mcp-server"
 *         env: {}
 */
@ConfigurationProperties(prefix = "woagent.mcp")
public class McpServerProperties {

    /** 是否启用 MCP 服务器集成 */
    private boolean enabled = false;

    /** MCP 服务器配置列表 */
    private List<McpServerConfig> servers = new ArrayList<>();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public List<McpServerConfig> getServers() { return servers; }
    public void setServers(List<McpServerConfig> servers) { this.servers = servers; }

    /**
     * 单个 MCP 服务器配置
     */
    public static class McpServerConfig {
        /** 服务器名称（唯一标识） */
        private String name;

        /** 启动命令（如 npx、python） */
        private String command;

        /** 命令参数 */
        private List<String> args = new ArrayList<>();

        /** 环境变量 */
        private Map<String, String> env = new HashMap<>();

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCommand() { return command; }
        public void setCommand(String command) { this.command = command; }
        public List<String> getArgs() { return args; }
        public void setArgs(List<String> args) { this.args = args; }
        public Map<String, String> getEnv() { return env; }
        public void setEnv(Map<String, String> env) { this.env = env; }

        /**
         * 转换为 McpStdioClient 的配置格式
         */
        public McpStdioClient.McpServerConfig toStdioConfig() {
            McpStdioClient.McpServerConfig config = new McpStdioClient.McpServerConfig();
            config.setName(this.name);
            config.setCommand(this.command);
            config.setArgs(this.args);
            config.setEnv(this.env);
            return config;
        }
    }
}
