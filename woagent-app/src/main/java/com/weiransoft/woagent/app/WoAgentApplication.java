package com.weiransoft.woagent.app;

import com.weiransoft.woagent.business.mcp.McpConfiguration;
import com.weiransoft.woagent.business.skill.SkillManager;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.swarm.communication.AgentCommunication;
import com.weiransoft.woagent.business.task.TaskManager;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.bridge.SessionBridge;
import com.weiransoft.woagent.cli.bridge.SkillBridge;
import com.weiransoft.woagent.cli.bridge.SwarmBridge;
import com.weiransoft.woagent.cli.bridge.TaskBridge;
import com.weiransoft.woagent.cli.bridge.WorkflowBridge;
import com.weiransoft.woagent.cli.config.CLIProperties;
import com.weiransoft.woagent.cli.ui.REPL;
import com.weiransoft.woagent.core.context.SessionManager;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.web.SpringDataWebAutoConfiguration;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import javax.sql.DataSource;

/**
 * WoAgent 应用主类
 */
@SpringBootApplication(
    exclude = {
        R2dbcAutoConfiguration.class,
        SpringDataWebAutoConfiguration.class,
        MailSenderAutoConfiguration.class,
        WebSocketServletAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        UserDetailsServiceAutoConfiguration.class
    },
    scanBasePackages = {
        "com.weiransoft.woagent.app",
        "com.weiransoft.woagent.business",
        "com.weiransoft.woagent.core",
        "com.weiransoft.woagent.plugins",
        "com.weiransoft.woagent.cli",
        "com.weiransoft.woagent.api",
        "com.weiransoft.woagent.interfaces"
    }
)
@EnableConfigurationProperties({CLIProperties.class})
@EnableScheduling
@Import(McpConfiguration.class)
public class WoAgentApplication {

    /**
     * 主方法
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(WoAgentApplication.class, args);
    }

    /**
     * CLI Profile 的 TaskScheduler
     */
    @Bean
    @Profile("cli")
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("cli-scheduler-");
        scheduler.initialize();
        return scheduler;
    }

    /**
     * CLI Profile 的 JdbcTemplate
     * 用于 SQLite 数据库初始化
     */
    @Bean
    @Profile("cli")
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    /**
     * CLI Profile 的 DataSource
     * 初始化 SQLite 数据库
     */
    @Bean
    @Profile("cli")
    public DataSource dataSource() {
        org.springframework.jdbc.datasource.SimpleDriverDataSource ds = new org.springframework.jdbc.datasource.SimpleDriverDataSource();
        ds.setDriverClass(org.sqlite.JDBC.class);
        ds.setUrl("jdbc:sqlite:./data/WoAgent.db");

        if (needsInitialization(ds)) {
            initializeDatabase(ds);
        } else {
            // 数据库已存在，执行增量迁移（添加缺失的列）
            runSchemaMigration((DataSource) ds);
        }

        return ds;
    }

    /**
     * 检查是否需要初始化数据库
     * 如果数据库文件不存在或表为空，则需要初始化
     */
    private boolean needsInitialization(DataSource dataSource) {
        try {
            org.springframework.jdbc.core.JdbcTemplate jdbcTemplate = new org.springframework.jdbc.core.JdbcTemplate(dataSource);
            Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'", Integer.class);
            boolean needsInit = count == null || count == 0;
            if (needsInit) {
                System.out.println("[INFO] 数据库为空或表不存在，需要初始化...");
            } else {
                System.out.println("[INFO] 数据库已存在，跳过初始化 (表数量: " + count + ")");
            }
            return needsInit;
        } catch (Exception e) {
            System.out.println("[INFO] 数据库不存在，需要初始化...");
            return true;
        }
    }

    /**
     * 执行增量 Schema 迁移
     * 为已存在的数据库添加缺失的列，避免全量重建
     */
    private void runSchemaMigration(DataSource dataSource) {
        org.springframework.jdbc.core.JdbcTemplate jdbcTemplate = new org.springframework.jdbc.core.JdbcTemplate(dataSource);

        // audit_logs 表缺失的列迁移
        String[][] auditLogMigrations = {
            {"after_data", "TEXT"},
            {"before_data", "TEXT"},
            {"client_info", "TEXT"},
            {"device_fingerprint", "TEXT"},
            {"duration_ms", "INTEGER"},
            {"error_message", "TEXT"},
            {"event_type", "TEXT"},
            {"extra_data", "TEXT"},
            {"granted", "INTEGER DEFAULT 1"},
            {"is_read", "INTEGER DEFAULT 0"},
            {"location", "TEXT"},
            {"object_id", "TEXT"},
            {"object_type", "TEXT"},
            {"reason", "TEXT"},
            {"request_id", "TEXT"},
            {"risk_level", "TEXT DEFAULT 'low'"},
            {"session_id", "TEXT"},
            {"source_system", "TEXT"},
            {"status_code", "TEXT"},
            {"tags", "TEXT"},
            {"user_agent", "TEXT"},
            {"workspace_id", "TEXT"},
        };

        for (String[] migration : auditLogMigrations) {
            addColumnIfNotExists(jdbcTemplate, "audit_logs", migration[0], migration[1]);
        }
    }

    /**
     * 如果列不存在则添加列（SQLite 兼容方式）
     */
    private void addColumnIfNotExists(org.springframework.jdbc.core.JdbcTemplate jdbcTemplate,
                                      String tableName, String columnName, String columnType) {
        try {
            // SQLite 的 PRAGMA table_info 返回列信息列表，每行包含 name 字段
            var rows = jdbcTemplate.queryForList("PRAGMA table_info(" + tableName + ")");
            boolean columnExists = rows.stream()
                .anyMatch(row -> {
                    Object name = row.get("name");
                    return name != null && name.toString().equalsIgnoreCase(columnName);
                });
            if (!columnExists) {
                jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + columnType);
            }
        } catch (Exception e) {
            // 列可能已存在或添加失败，忽略错误
        }
    }

    /**
     * 初始化 SQLite 数据库表结构
     */
    private void initializeDatabase(DataSource dataSource) {
        System.out.println("[INFO] 开始初始化 SQLite 数据库...");
        org.springframework.jdbc.core.JdbcTemplate jdbcTemplate = new org.springframework.jdbc.core.JdbcTemplate(dataSource);

        try {
            ClassPathResource resource = new ClassPathResource("schema-sqlite.sql");
            StringBuilder currentStatement = new StringBuilder();
            int successCount = 0;
            int errorCount = 0;
            int tableCount = 0;

            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(resource.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmedLine = line.trim();

                    if (trimmedLine.startsWith("--") || trimmedLine.isEmpty()) {
                        continue;
                    }

                    currentStatement.append(line).append("\n");

                    int semicolonCount = 0;
                    boolean inSingleQuote = false;
                    for (char c : line.toCharArray()) {
                        if (c == '\'' && !inSingleQuote) {
                            inSingleQuote = true;
                        } else if (c == '\'' && inSingleQuote) {
                            inSingleQuote = false;
                        } else if (c == ';' && !inSingleQuote) {
                            semicolonCount++;
                        }
                    }

                    if (semicolonCount > 0 && !inSingleQuote) {
                        String sql = currentStatement.toString().trim();
                        currentStatement = new StringBuilder();

                        try {
                            jdbcTemplate.execute(sql);
                            successCount++;
                            if (sql.toUpperCase().startsWith("CREATE TABLE")) {
                                tableCount++;
                                System.out.println("[DEBUG] 创建表成功");
                            }
                        } catch (Exception e) {
                            errorCount++;
                            if (errorCount <= 5) {
                                String[] parts = e.getMessage() != null ? e.getMessage().split("\n") : new String[]{"Unknown error"};
                                System.out.println("[WARN] SQL 失败: " + parts[0]);
                            }
                        }
                    }
                }
            }

            String remaining = currentStatement.toString().trim();
            if (!remaining.isEmpty() && !remaining.startsWith("--")) {
                try {
                    jdbcTemplate.execute(remaining);
                    successCount++;
                } catch (Exception e) {
                    errorCount++;
                }
            }

            System.out.println("[INFO] SQLite 初始化完成，表: " + tableCount + " 个，成功: " + successCount + " 条，失败: " + errorCount + " 条");

            try {
                int templateCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM agent_template WHERE is_builtin = 1", Integer.class);
                System.out.println("[INFO] 已加载 " + templateCount + " 个内置角色模板");
            } catch (Exception e) {
                System.out.println("[WARN] 无法统计角色模板");
            }

        } catch (Exception e) {
            System.err.println("[ERROR] 数据库初始化失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * CLI Profile 的 CommandLineRunner
     * 当激活 cli profile 时启动交互式 CLI
     */
    @Bean
    @Profile("cli")
    public CommandLineRunner cliRunner(REPL repl) {
        return args -> {
            repl.start();
        };
    }

    /**
     * CLI 专用 Bean - TaskBridge
     */
    @Bean
    @Profile("cli")
    public TaskBridge taskBridge(TaskManager taskManager) {
        return new TaskBridge(taskManager);
    }

    /**
     * CLI 专用 Bean - SwarmBridge
     */
    @Bean
    @Profile("cli")
    public SwarmBridge swarmBridge(SwarmManager swarmManager, AgentCommunication agentCommunication) {
        return new SwarmBridge(swarmManager, agentCommunication);
    }

    /**
     * CLI 专用 Bean - SkillBridge
     */
    @Bean
    @Profile("cli")
    public SkillBridge skillBridge(SkillManager skillManager) {
        return new SkillBridge(skillManager);
    }

    /**
     * CLI 专用 Bean - WorkflowBridge
     */
    @Bean
    @Profile("cli")
    public WorkflowBridge workflowBridge(
            WorkflowEngine workflowEngine,
            WorkflowTemplateManager workflowTemplateManager) {
        return new WorkflowBridge(workflowEngine, workflowTemplateManager);
    }

    /**
     * CLI 专用 Bean - SessionBridge
     */
    @Bean
    @Profile("cli")
    public SessionBridge sessionBridge(SessionManager sessionManager) {
        return new SessionBridge(sessionManager);
    }

    /**
     * CLI 专用 Bean - ToolBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.ToolBridge toolBridge(
            com.weiransoft.woagent.business.tools.ToolRegistry toolRegistry,
            com.weiransoft.woagent.business.tools.ToolExecutor toolExecutor) {
        return new com.weiransoft.woagent.cli.bridge.ToolBridge(toolRegistry, toolExecutor);
    }

    /**
     * CLI 专用 Bean - AgentBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.AgentBridge agentBridge(
            com.weiransoft.woagent.core.agent.AgentManager agentManager) {
        return new com.weiransoft.woagent.cli.bridge.AgentBridge(agentManager);
    }

    /**
     * CLI 专用 Bean - ConfigBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.ConfigBridge configBridge(
            com.weiransoft.woagent.core.config.LayeredConfigManager layeredConfigManager) {
        return new com.weiransoft.woagent.cli.bridge.ConfigBridge(layeredConfigManager);
    }

    /**
     * CLI 专用 Bean - ProvidersBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.ProvidersBridge providersBridge(
            com.weiransoft.woagent.core.llm.LLMServiceManager llmServiceManager) {
        return new com.weiransoft.woagent.cli.bridge.ProvidersBridge(llmServiceManager);
    }

    /**
     * CLI 专用 Bean - SecurityBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.SecurityBridge securityBridge(
            com.weiransoft.woagent.core.security.SecurityManager securityManager) {
        return new com.weiransoft.woagent.cli.bridge.SecurityBridge(securityManager);
    }

    /**
     * CLI 专用 Bean - MemoryBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.MemoryBridge memoryBridge(
            com.weiransoft.woagent.core.memory.MemoryManager memoryManager) {
        return new com.weiransoft.woagent.cli.bridge.MemoryBridge(memoryManager);
    }

    /**
     * CLI 专用 Bean - CostBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.CostBridge costBridge(
            com.weiransoft.woagent.core.cost.service.CostTracker costTracker,
            com.weiransoft.woagent.core.cost.service.CostStorage costStorage) {
        return new com.weiransoft.woagent.cli.bridge.CostBridge(costTracker, costStorage);
    }

    /**
     * CLI 专用 Bean - ChannelBridge
     */
    @Bean
    @Profile("cli")
    public com.weiransoft.woagent.cli.bridge.ChannelBridge channelBridge(
            com.weiransoft.woagent.core.channels.ChannelManager channelManager) {
        return new com.weiransoft.woagent.cli.bridge.ChannelBridge(channelManager);
    }

    /**
     * CLI 专用 Bean - ServiceBridge
     */
    @Bean
    @Profile("cli")
    public ServiceBridge serviceBridge(
            TaskBridge taskBridge,
            SwarmBridge swarmBridge,
            SkillBridge skillBridge,
            WorkflowBridge workflowBridge,
            SessionBridge sessionBridge,
            com.weiransoft.woagent.cli.bridge.ToolBridge toolBridge,
            com.weiransoft.woagent.cli.bridge.AgentBridge agentBridge,
            com.weiransoft.woagent.cli.bridge.ConfigBridge configBridge,
            com.weiransoft.woagent.cli.bridge.ProvidersBridge providersBridge,
            com.weiransoft.woagent.cli.bridge.SecurityBridge securityBridge,
            com.weiransoft.woagent.cli.bridge.MemoryBridge memoryBridge,
            com.weiransoft.woagent.cli.bridge.CostBridge costBridge,
            com.weiransoft.woagent.cli.bridge.ChannelBridge channelBridge,
            com.weiransoft.woagent.business.template.AgentTemplateService agentTemplateService,
            com.weiransoft.woagent.core.llm.LLMServiceManager llmServiceManager,
            com.weiransoft.woagent.business.skill.SkillExecutor skillExecutor,
            com.weiransoft.woagent.business.swarm.service.SwarmService swarmService,
            com.weiransoft.woagent.business.longtask.manager.TaskListManager taskListManager,
            com.weiransoft.woagent.core.agent.AgentManager agentManager) {
        return new ServiceBridge(taskBridge, swarmBridge, skillBridge, workflowBridge, sessionBridge, toolBridge, agentBridge,
                configBridge, providersBridge, securityBridge, memoryBridge, costBridge, channelBridge,
                agentTemplateService, llmServiceManager,
                skillExecutor, swarmService, taskListManager, agentManager);
    }

    /**
     * CLI 专用 Bean - REPL
     */
    @Bean
    @Profile("cli")
    public REPL repl(ServiceBridge serviceBridge, CLIProperties cliProperties) {
        return new REPL(serviceBridge, cliProperties);
    }
}