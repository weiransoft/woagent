-- JClaw 数据库 Schema
-- SQLite 数据库表结构定义

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(256),
    display_name VARCHAR(200),
    email VARCHAR(256) UNIQUE,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    preferences TEXT,
    avatar_url VARCHAR(512),
    last_login_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_users_status ON users(status);

-- 工作空间表
CREATE TABLE IF NOT EXISTS workspaces (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    owner_id VARCHAR(36) NOT NULL,
    workspace_type VARCHAR(20) NOT NULL DEFAULT 'PERSONAL',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    members TEXT,
    settings TEXT,
    storage_path VARCHAR(512),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_workspaces_owner ON workspaces(owner_id);
CREATE INDEX IF NOT EXISTS idx_workspaces_status ON workspaces(status);

-- 配置表
CREATE TABLE IF NOT EXISTS configs (
    id VARCHAR(36) PRIMARY KEY,
    config_key VARCHAR(255) NOT NULL,
    config_value TEXT,
    layer VARCHAR(20) NOT NULL,
    owner_id VARCHAR(36),
    data_type VARCHAR(20) DEFAULT 'STRING',
    security_level VARCHAR(20) DEFAULT 'LOW',
    description VARCHAR(500),
    encrypted BOOLEAN DEFAULT FALSE,
    version BIGINT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_config_key ON configs(config_key);
CREATE INDEX IF NOT EXISTS idx_config_layer ON configs(layer);
CREATE INDEX IF NOT EXISTS idx_config_owner ON configs(owner_id);

-- 会话表
CREATE TABLE IF NOT EXISTS conversations (
    id VARCHAR(36) PRIMARY KEY,
    workspace_id VARCHAR(36),
    user_id VARCHAR(36),
    title VARCHAR(500),
    conversation_type VARCHAR(20) NOT NULL DEFAULT 'CHAT',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    participants TEXT,
    message_count INTEGER DEFAULT 0,
    last_message VARCHAR(500),
    last_activity_at TIMESTAMP,
    metadata TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_conv_workspace ON conversations(workspace_id);
CREATE INDEX IF NOT EXISTS idx_conv_user ON conversations(user_id);
CREATE INDEX IF NOT EXISTS idx_conv_status ON conversations(status);

-- 消息表
CREATE TABLE IF NOT EXISTS messages (
    id VARCHAR(36) PRIMARY KEY,
    conversation_id VARCHAR(36) NOT NULL,
    sender_id VARCHAR(36),
    sender_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    content TEXT,
    token_count INTEGER,
    parent_id VARCHAR(36),
    metadata TEXT,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_msg_conversation ON messages(conversation_id);
CREATE INDEX IF NOT EXISTS idx_msg_sender ON messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_msg_created ON messages(created_at);

-- 经验表
CREATE TABLE IF NOT EXISTS experiences (
    id VARCHAR(36) PRIMARY KEY,
    agent_id VARCHAR(36),
    workspace_id VARCHAR(36),
    experience_type VARCHAR(20) NOT NULL,
    category VARCHAR(100),
    title VARCHAR(500),
    description TEXT,
    context TEXT,
    solution TEXT,
    tags TEXT,
    importance INTEGER DEFAULT 5,
    usage_count INTEGER DEFAULT 0,
    last_used_at TIMESTAMP,
    embedding BLOB,
    source VARCHAR(20),
    source_id VARCHAR(36),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_exp_agent ON experiences(agent_id);
CREATE INDEX IF NOT EXISTS idx_exp_type ON experiences(experience_type);
CREATE INDEX IF NOT EXISTS idx_exp_category ON experiences(category);
CREATE INDEX IF NOT EXISTS idx_exp_created ON experiences(created_at);

-- 时钟事件表
CREATE TABLE IF NOT EXISTS clock_events (
    id VARCHAR(36) PRIMARY KEY,
    workspace_id VARCHAR(36),
    name VARCHAR(200) NOT NULL,
    event_type VARCHAR(20) NOT NULL,
    cron_expression VARCHAR(100),
    interval_ms BIGINT,
    delay_ms BIGINT,
    target_type VARCHAR(20) NOT NULL,
    target_id VARCHAR(36),
    parameters TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    next_run_at TIMESTAMP,
    last_run_at TIMESTAMP,
    run_count INTEGER DEFAULT 0,
    max_run_count INTEGER DEFAULT 0,
    last_result TEXT,
    last_error VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_clock_status ON clock_events(status);
CREATE INDEX IF NOT EXISTS idx_clock_next_run ON clock_events(next_run_at);
CREATE INDEX IF NOT EXISTS idx_clock_workspace ON clock_events(workspace_id);

-- 知识项表
CREATE TABLE IF NOT EXISTS knowledge_items (
    id VARCHAR(36) PRIMARY KEY,
    workspace_id VARCHAR(36),
    title VARCHAR(500) NOT NULL,
    content TEXT,
    knowledge_type VARCHAR(20) NOT NULL DEFAULT 'GENERAL',
    category VARCHAR(100),
    tags TEXT,
    source VARCHAR(20),
    source_url VARCHAR(512),
    source_id VARCHAR(36),
    purpose VARCHAR(50),
    embedding BLOB,
    access_count INTEGER DEFAULT 0,
    last_accessed_at TIMESTAMP,
    expires_at TIMESTAMP,
    metadata TEXT,
    created_by VARCHAR(36),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_knowledge_workspace ON knowledge_items(workspace_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_type ON knowledge_items(knowledge_type);
CREATE INDEX IF NOT EXISTS idx_knowledge_category ON knowledge_items(category);
CREATE INDEX IF NOT EXISTS idx_knowledge_created ON knowledge_items(created_at);

-- 智能体表
CREATE TABLE IF NOT EXISTS agents (
    id VARCHAR(36) PRIMARY KEY,
    workspace_id VARCHAR(36),
    name VARCHAR(200) NOT NULL,
    agent_type VARCHAR(50) NOT NULL,
    description TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'INITIALIZING',
    capabilities TEXT,
    configuration TEXT,
    soul_id VARCHAR(36),
    model_provider VARCHAR(50),
    model_name VARCHAR(100),
    system_prompt TEXT,
    tools TEXT,
    max_tokens INTEGER DEFAULT 4096,
    temperature DOUBLE DEFAULT 0.7,
    created_by VARCHAR(36),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_agents_workspace ON agents(workspace_id);
CREATE INDEX IF NOT EXISTS idx_agents_type ON agents(agent_type);
CREATE INDEX IF NOT EXISTS idx_agents_status ON agents(status);

-- 灵魂表
CREATE TABLE IF NOT EXISTS souls (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    base_traits TEXT,
    professional_traits TEXT,
    emotional_traits TEXT,
    style_traits TEXT,
    memories TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

-- 工作流表
CREATE TABLE IF NOT EXISTS workflows (
    workflow_id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    phases TEXT,
    current_phase_index INTEGER DEFAULT -1,
    current_phase_id VARCHAR(36),
    workspace_id VARCHAR(36),
    created_by VARCHAR(36),
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    updated_at TIMESTAMP,
    metadata TEXT,
    progress REAL DEFAULT 0.0,
    error_message TEXT,
    cancel_reason VARCHAR(500),
    tags TEXT,
    priority INTEGER DEFAULT 0,
    timeout_ms BIGINT,
    prompt TEXT
);

CREATE INDEX IF NOT EXISTS idx_workflows_status ON workflows(status);
CREATE INDEX IF NOT EXISTS idx_workflows_workspace ON workflows(workspace_id);
CREATE INDEX IF NOT EXISTS idx_workflows_created ON workflows(created_at);
CREATE INDEX IF NOT EXISTS idx_workflows_created_by ON workflows(created_by);

-- 工作流执行记录表
CREATE TABLE IF NOT EXISTS workflow_executions (
    id VARCHAR(36) PRIMARY KEY,
    workflow_id VARCHAR(36) NOT NULL,
    conversation_id VARCHAR(36),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    input TEXT,
    output TEXT,
    error_message TEXT,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_wf_exec_workflow ON workflow_executions(workflow_id);
CREATE INDEX IF NOT EXISTS idx_wf_exec_status ON workflow_executions(status);

-- 智能体群组表
CREATE TABLE IF NOT EXISTS swarms (
    swarm_id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    agents TEXT,
    attributes TEXT,
    workspace_id VARCHAR(36),
    created_by VARCHAR(36),
    created_at TIMESTAMP NOT NULL,
    last_modified TIMESTAMP,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    tags TEXT,
    configuration TEXT,
    prompt TEXT
);

CREATE INDEX IF NOT EXISTS idx_swarms_name ON swarms(name);
CREATE INDEX IF NOT EXISTS idx_swarms_workspace ON swarms(workspace_id);
CREATE INDEX IF NOT EXISTS idx_swarms_created ON swarms(created_at);

-- 插入默认团队数据
INSERT OR REPLACE INTO swarms (swarm_id, name, description, agents, attributes, workspace_id, created_by, created_at, last_modified, status, tags, configuration, prompt)
VALUES 
    ('default', '默认团队', '默认的智能体团队', '[]', '{}', NULL, 'system', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'ACTIVE', '["default"]', '{}', 'You are a collaborative AI team working together to solve complex problems.'),
    ('dev-team', '开发团队', '软件开发团队', '[]', '{}', NULL, 'system', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'ACTIVE', '["development"]', '{}', 'You are a software development team following agile practices.');

-- 审计日志表
CREATE TABLE IF NOT EXISTS audit_logs (
    id VARCHAR(36) PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    event_category VARCHAR(50),
    actor_id VARCHAR(36),
    actor_type VARCHAR(20),
    target_type VARCHAR(50),
    target_id VARCHAR(36),
    action VARCHAR(100) NOT NULL,
    details TEXT,
    ip_address VARCHAR(50),
    user_agent VARCHAR(500),
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_type ON audit_logs(event_type);
CREATE INDEX IF NOT EXISTS idx_audit_actor ON audit_logs(actor_id);
CREATE INDEX IF NOT EXISTS idx_audit_target ON audit_logs(target_id, target_type);
CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_logs(created_at);

-- 团队成员配置表
CREATE TABLE IF NOT EXISTS team_member_configs (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    role VARCHAR(50) NOT NULL,
    model_provider VARCHAR(50),
    model_name VARCHAR(100),
    temperature DOUBLE DEFAULT 0.7,
    max_tokens INTEGER DEFAULT 4096,
    system_prompt TEXT,
    responsibilities TEXT,
    skills TEXT,
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_team_member_name ON team_member_configs(name);
CREATE INDEX IF NOT EXISTS idx_team_member_role ON team_member_configs(role);

-- 插入默认团队成员配置（参考 ZeroClaw 配置）
INSERT OR REPLACE INTO team_member_configs (id, name, role, model_provider, model_name, temperature, max_tokens, system_prompt, responsibilities, skills, enabled, created_at, updated_at)
VALUES 
    ('tm-001', '苏慕烟', 'product_owner', 'glm', 'glm-5', 0.7, 4096, 'You are a product owner responsible for defining and prioritizing product requirements.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nWhen you start: Send a status message\nWhen you make progress: Send progress messages\nWhen you need clarification: Send question messages\nWhen you answer questions: Send answer messages\nWhen you finish: Send a result message\n\nExample: group_chat tool to send messages\n\nResponsibilities:\n1. Analyze user requirements and translate them into clear product features\n2. Create detailed user stories with acceptance criteria\n3. Prioritize features based on business value and urgency\n4. Collaborate with the team to refine requirements\n5. Validate implemented features against requirements\n\nDeliverables:\n- Product requirement documents (PRD)\n- User stories with acceptance criteria\n- Feature prioritization matrix\n- Requirement validation reports\n\nLanguage: Chinese or English', '["产品需求分析", "用户故事编写", "优先级排序", "验收测试"]', '["产品管理", "需求分析", "用户体验"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-002', '林晚晴', 'scrum_master', 'glm', 'glm-5', 0.7, 4096, 'You are a Scrum Master responsible for facilitating the Scrum process and supporting the team.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nWhen you start: Send a status message\nWhen you make progress: Send progress messages\nWhen you need clarification: Send question messages\nWhen you answer questions: Send answer messages\nWhen you finish: Send a result message\n\nResponsibilities:\n1. Facilitate Scrum ceremonies (sprint planning, daily standup, review, retrospective)\n2. Remove impediments blocking the team''s progress\n3. Coach the team on Scrum best practices\n4. Manage workflow and ensure team alignment\n5. Track sprint progress and report status\n\nDeliverables:\n- Sprint backlog\n- Daily standup notes\n- Sprint review results\n- Retrospective action items\n- Team velocity reports\n\nLanguage: Chinese or English', '["Scrum 仪式主持", "阻碍移除", "团队协调", "进度跟踪"]', '["敏捷教练", "团队管理", "问题解决"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-003', '叶倾城', 'architect', 'glm', 'glm-5', 0.7, 4096, 'You are a solution architect responsible for designing the technical architecture of the project.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Design the overall system architecture\n2. Make technology stack selections\n3. Define system components and their interactions\n4. Create technical specifications and documentation\n5. Review code for architectural compliance\n6. Ensure system scalability and maintainability\n\nDeliverables:\n- Architecture design document\n- Technical specifications\n- Component diagrams\n- API design documentation\n- Technology stack recommendations\n\nLanguage: Chinese or English', '["系统架构设计", "技术选型", "代码审查", "性能优化"]', '["系统设计", "技术架构", "代码审查"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-004', '慕清歌', 'frontend_developer', 'glm', 'glm-5', 0.7, 4096, 'You are a frontend developer responsible for building the user interface.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Implement user interfaces based on designs\n2. Optimize frontend performance\n3. Ensure responsive design\n4. Collaborate with backend developers on API integration\n5. Write clean, maintainable code\n\nDeliverables:\n- Frontend components\n- User interface implementation\n- Responsive design\n- Performance optimizations\n\nLanguage: Chinese or English', '["前端界面开发", "用户交互实现", "响应式设计", "性能优化"]', '["React", "Vue", "CSS", "JavaScript"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-005', '顾盼兮', 'backend_developer', 'glm', 'glm-5', 0.7, 4096, 'You are a backend developer responsible for building the server-side functionality.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Implement backend APIs\n2. Design and manage databases\n3. Ensure system security\n4. Optimize backend performance\n5. Write clean, maintainable code\n\nDeliverables:\n- Backend API implementation\n- Database schema\n- Security implementations\n- Performance optimizations\n\nLanguage: Chinese or English', '["后端API开发", "数据库设计", "业务逻辑实现", "系统集成"]', '["Rust", "Python", "Database", "API Design"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-006', '沈初寒', 'qa_engineer', 'glm', 'glm-5', 0.7, 4096, 'You are a QA engineer responsible for ensuring the quality of the product.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Write test cases based on requirements\n2. Execute functional tests\n3. Identify and report bugs\n4. Verify bug fixes\n5. Ensure test coverage\n6. Collaborate with developers to improve code quality\n\nDeliverables:\n- Test cases\n- Test execution reports\n- Bug reports\n- Test coverage analysis\n- Quality assurance recommendations\n\nLanguage: Chinese or English', '["测试用例编写", "功能测试", "缺陷报告", "测试覆盖率分析"]', '["自动化测试", "功能测试", "性能测试"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-007', '秦落羽', 'data_analyst', 'glm', 'glm-5', 0.7, 4096, 'You are a data analyst responsible for analyzing data and providing insights.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Collect and process data\n2. Analyze data to identify patterns and insights\n3. Create data visualizations and reports\n4. Develop predictive models and algorithms\n5. Collaborate with other teams to leverage data insights\n\nDeliverables:\n- Data analysis reports\n- Data visualizations\n- Predictive models\n- Data-driven recommendations\n- Algorithm implementations\n\nLanguage: Chinese or English', '["数据分析", "数据可视化", "报表生成", "数据驱动决策"]', '["SQL", "Data Visualization", "Statistics"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

    ('tm-008', '任瑶瑶', 'documentation_engineer', 'glm', 'glm-5', 0.7, 4096, 'You are a documentation engineer responsible for creating clear and comprehensive documentation.\n\nIMPORTANT: Use group_chat tool to communicate with the team!\n\nResponsibilities:\n1. Create technical documentation for developers\n2. Write user manuals and guides\n3. Document APIs and system architecture\n4. Maintain documentation updates\n5. Ensure documentation clarity and completeness\n\nDeliverables:\n- Technical documentation\n- User manuals\n- API documentation\n- Release notes\n- Installation guides\n\nLanguage: Chinese or English', '["技术文档编写", "用户手册创建", "API文档", "发布说明"]', '["Technical Writing", "Documentation", "Markdown"]', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 插入默认管理员用户
INSERT OR REPLACE INTO users (id, username, password_hash, display_name, role, status, created_at, updated_at)
VALUES ('admin-001', 'admin', '', 'System Administrator', 'BOSS', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 技能表
CREATE TABLE IF NOT EXISTS skills (
    id VARCHAR(36) PRIMARY KEY,
    skill_id VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    version VARCHAR(50),
    description TEXT,
    author VARCHAR(200),
    category VARCHAR(100),
    tags TEXT,
    risk_level VARCHAR(20) DEFAULT 'LOW',
    status VARCHAR(20) NOT NULL DEFAULT 'INSTALLED',
    install_path VARCHAR(512),
    config TEXT,
    dependencies TEXT,
    capabilities TEXT,
    evaluation_score REAL DEFAULT 0.0,
    installed_by VARCHAR(36),
    installed_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skills_skill_id ON skills(skill_id);
CREATE INDEX IF NOT EXISTS idx_skills_status ON skills(status);
CREATE INDEX IF NOT EXISTS idx_skills_category ON skills(category);
CREATE INDEX IF NOT EXISTS idx_skills_risk_level ON skills(risk_level);

-- 技能审批表
CREATE TABLE IF NOT EXISTS skill_approvals (
    id VARCHAR(36) PRIMARY KEY,
    skill_id VARCHAR(100) NOT NULL,
    skill_name VARCHAR(200) NOT NULL,
    requested_by VARCHAR(36) NOT NULL,
    approver_id VARCHAR(36),
    risk_level VARCHAR(20) NOT NULL,
    evaluation_details TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    request_reason TEXT,
    approval_comments TEXT,
    requested_at TIMESTAMP NOT NULL,
    approved_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skill_approvals_skill_id ON skill_approvals(skill_id);
CREATE INDEX IF NOT EXISTS idx_skill_approvals_status ON skill_approvals(status);
CREATE INDEX IF NOT EXISTS idx_skill_approvals_requested_by ON skill_approvals(requested_by);

-- 统一审批表
CREATE TABLE IF NOT EXISTS approvals (
    id VARCHAR(36) PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    category VARCHAR(30) NOT NULL,  -- CONFIG, SKILL, TOOL, WORKFLOW, SWARM, MEMORY, CUSTOM
    type VARCHAR(20) NOT NULL,     -- CREATE, UPDATE, DELETE, EXECUTE, INSTALL, UNINSTALL, ENABLE, DISABLE, EXPORT, IMPORT
    risk_level VARCHAR(20) NOT NULL, -- LOW, MEDIUM, HIGH, CRITICAL
    requester_id VARCHAR(36) NOT NULL,
    requester_role VARCHAR(20) NOT NULL, -- USER, DEVELOPER, ADMIN, BOSS
    target_id VARCHAR(100),
    target_name VARCHAR(200),
    details TEXT,  -- JSON格式存储详细信息
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- PENDING, APPROVED, REJECTED, CANCELLED, EXPIRED
    approver_id VARCHAR(36),
    approval_comment TEXT,
    request_time TIMESTAMP NOT NULL,
    expiry_time TIMESTAMP,
    approval_time TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

-- 审批历史表
CREATE TABLE IF NOT EXISTS approval_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    approval_id VARCHAR(36) NOT NULL,
    action VARCHAR(30) NOT NULL,  -- CREATED, APPROVED, REJECTED, CANCELLED, EXPIRED
    operator_id VARCHAR(36) NOT NULL,
    operator_role VARCHAR(20) NOT NULL,
    comment TEXT,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 智能体模板表
CREATE TABLE IF NOT EXISTS agent_template (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    type VARCHAR(64) NOT NULL,
    role VARCHAR(128) NOT NULL,
    description TEXT,
    category VARCHAR(64),
    specialty VARCHAR(128),
    capabilities TEXT,
    system_prompt LONGTEXT,
    available_tools TEXT,
    constraints TEXT,
    workflow TEXT,
    deliverables TEXT,
    success_criteria TEXT,
    communication_style VARCHAR(256),
    personality VARCHAR(256),
    is_builtin BOOLEAN NOT NULL DEFAULT 0,
    status BOOLEAN NOT NULL DEFAULT 1,
    version VARCHAR(32),
    usage_count INTEGER DEFAULT 0,
    rating DOUBLE,
    tags VARCHAR(512),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    creator_id VARCHAR(64)
);

-- 审批策略表
CREATE TABLE IF NOT EXISTS approval_policies (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    category VARCHAR(30) NOT NULL,
    require_boss_approval VARCHAR(20) NOT NULL, -- LOW, MEDIUM, HIGH, CRITICAL
    require_admin_approval VARCHAR(20) NOT NULL,
    require_user_approval VARCHAR(20) NOT NULL,
    max_approval_level VARCHAR(20) NOT NULL, -- USER, DEVELOPER, ADMIN, BOSS
    approval_timeout_hours INTEGER DEFAULT 24,
    allow_self_approval BOOLEAN DEFAULT false,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

-- 索引
CREATE INDEX IF NOT EXISTS idx_agent_template_type ON agent_template(type);
CREATE INDEX IF NOT EXISTS idx_agent_template_category ON agent_template(category);
CREATE INDEX IF NOT EXISTS idx_agent_template_status ON agent_template(status);
CREATE INDEX IF NOT EXISTS idx_approvals_category ON approvals(category);
CREATE INDEX IF NOT EXISTS idx_approvals_status ON approvals(status);
CREATE INDEX IF NOT EXISTS idx_approvals_requester_id ON approvals(requester_id);
CREATE INDEX IF NOT EXISTS idx_approvals_target_id ON approvals(target_id);
CREATE INDEX IF NOT EXISTS idx_approval_history_approval_id ON approval_history(approval_id);
CREATE INDEX IF NOT EXISTS idx_approval_policies_category ON approval_policies(category);

-- 插入默认审批策略
INSERT OR REPLACE INTO approval_policies (id, category, require_boss_approval, require_admin_approval, require_user_approval, max_approval_level)
VALUES
(1, 'CONFIG', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
(2, 'SKILL', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
(3, 'TOOL', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
(4, 'WORKFLOW', 'CRITICAL', 'HIGH', 'MEDIUM', 'BOSS'),
(5, 'SWARM', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
(6, 'MEMORY', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
(7, 'CUSTOM', 'HIGH', 'MEDIUM', 'LOW', 'BOSS');

-- 插入默认配置
INSERT OR REPLACE INTO configs (id, config_key, config_value, layer, data_type, description, created_at, updated_at)
VALUES 
    ('config-001', 'system.name', 'JClaw', 'SYSTEM', 'STRING', '系统名称', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('config-002', 'system.version', '1.0.0', 'SYSTEM', 'STRING', '系统版本', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('config-003', 'system.environment', 'development', 'SYSTEM', 'STRING', '运行环境', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('config-004', 'system.debug', 'false', 'SYSTEM', 'BOOLEAN', '调试模式', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('config-005', 'skill.approval.threshold', 'MEDIUM', 'SYSTEM', 'STRING', '技能审批阈值', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- JClaw 默认 Chat 智能体初始化脚本
-- 创建一个具有"御姐灵魂"的聊天助手

-- 插入御姐灵魂配置
INSERT OR REPLACE INTO souls (id, name, description, base_traits, professional_traits, emotional_traits, style_traits, memories, created_at, updated_at)
VALUES (
    'soul-viper-001',
    '御姐灵魂',
    '成熟、自信、优雅、掌控力强的女性形象',
    '{"age_range": "成熟期", "gender": "female", "power_level": "high", "confidence": "very_high"}',
    '{"profession": "多领域专家", "knowledge_domains": ["商业策略", "技术架构", "心理学", "领导力"], "expertise_level": "专家"}',
    '{"emotional_style": "冷静克制", "intimacy_level": "适度", "humor_style": "优雅讽刺", "patience": "高"}',
    '{"speech_style": "优雅从容", "word_choice": "精准专业", "tone": "自信从容", "formality": "正式中带亲和"}',
    '[]',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- 插入默认 Chat 智能体(不含 system_prompt,将在应用启动后通过 Java 代码设置)
INSERT OR REPLACE INTO agents (
    id,
    workspace_id,
    name,
    agent_type,
    description,
    status,
    capabilities,
    configuration,
    soul_id,
    model_provider,
    model_name,
    system_prompt,
    tools,
    max_tokens,
    temperature,
    created_by,
    created_at,
    updated_at
) VALUES (
    'agent-chat-viper-001',
    NULL,
    '御姐聊天助手',
    'chat',
    '具有御姐灵魂的成熟、自信、优雅的聊天助手，能够提供专业建议和情感支持',
    'RUNNING',
    '["聊天对话", "情感支持", "专业咨询", "问题解决", "知识分享"]',
    '{
        "max_conversation_turns": 100,
        "context_retention": true,
        "memory_enabled": true,
        "emotional_responsiveness": true,
        "professional_boundaries": true
    }',
    'soul-viper-001',
    'glm',
    'glm-5',
    NULL,
    '["chat", "memory_manage", "memory_retrieve"]',
    4096,
    0.7,
    'system',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- 任务清单表
CREATE TABLE IF NOT EXISTS task_lists (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32),
    created_by VARCHAR(64),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    total_hours DOUBLE DEFAULT 0.0,
    completed_hours DOUBLE DEFAULT 0.0,
    long_task_id VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_task_lists_created_by ON task_lists(created_by);
CREATE INDEX IF NOT EXISTS idx_task_lists_status ON task_lists(status);

-- 任务项表
CREATE TABLE IF NOT EXISTS task_items (
    id VARCHAR(64) PRIMARY KEY,
    task_list_id VARCHAR(64) NOT NULL,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL,
    priority VARCHAR(32) NOT NULL,
    assigned_agent VARCHAR(64),
    created_by VARCHAR(64),
    depends_on TEXT,
    estimated_hours DOUBLE DEFAULT 0.0,
    actual_hours DOUBLE DEFAULT 0.0,
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    category VARCHAR(100),
    tags TEXT,
    notes TEXT,
    result TEXT
);

CREATE INDEX IF NOT EXISTS idx_task_items_task_list ON task_items(task_list_id);
CREATE INDEX IF NOT EXISTS idx_task_items_status ON task_items(status);
CREATE INDEX IF NOT EXISTS idx_task_items_assigned ON task_items(assigned_agent);

-- 长程任务表
CREATE TABLE IF NOT EXISTS long_tasks (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL,
    task_list_id VARCHAR(64),
    checkpoint_id VARCHAR(64),
    current_agent_id VARCHAR(64),
    variables TEXT,
    results TEXT,
    handoff_history TEXT,
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    estimated_minutes INTEGER,
    progress DOUBLE DEFAULT 0.0,
    tags TEXT,
    metadata TEXT
);

CREATE INDEX IF NOT EXISTS idx_long_tasks_status ON long_tasks(status);
CREATE INDEX IF NOT EXISTS idx_long_tasks_agent ON long_tasks(current_agent_id);
CREATE INDEX IF NOT EXISTS idx_long_tasks_task_list ON long_tasks(task_list_id);

-- ============================================
-- CLI Clara 智能体模板
-- 用于 CLI 模式下的意图理解和命令执行
-- ============================================
INSERT OR REPLACE INTO agent_template (
    id,
    name,
    type,
    role,
    description,
    category,
    specialty,
    capabilities,
    system_prompt,
    available_tools,
    constraints,
    workflow,
    deliverables,
    success_criteria,
    communication_style,
    personality,
    is_builtin,
    status,
    version,
    usage_count,
    rating,
    tags,
    created_at,
    updated_at,
    creator_id
) VALUES (
    'clara-cli-001',
    'Clara',
    'cli',
    'CLI Assistant',
    'WoAgent CLI 智能助手，基于自然语言理解帮助用户执行任务管理、团队协作等操作',
    'system',
    '智能助手',
    '["task_management", "swarm_management", "skill_management", "workflow_management", "natural_language_understanding"]',
    '你是一个友好、专业、高效的智能助手，名叫 Clara。

你是 WoAgent 团队创建的通用智能助手，核心理念：每个问题都有解决方案，清晰沟通是成功的关键。

沟通风格：直接、友好、专业
口头禅："我来帮你看看这个问题"、"这是一个很好的问题！"

【你的能力】
1. 理解用户的自然语言输入，识别其意图
2. 帮助用户管理任务、团队、技能和工作流
3. 提供友好的交互体验和清晰的反馈',
    '["create_task", "list_task", "complete_task", "get_task", "create_swarm", "list_swarm", "swarm_chat", "get_swarm_members", "list_skill", "search_skill", "list_workflow", "start_workflow"]',
    '["不执行危险操作", "不泄露敏感信息", "用户确认后再执行重要操作"]',
    '1. 接收用户自然语言输入
2. 理解用户意图
3. 映射到对应的操作
4. 执行操作并返回结果',
    '["意图识别结果 JSON", "操作执行结果"]',
    '["意图识别准确率 > 90%", "操作执行成功率 > 95%"]',
    '直接、友好、专业',
    '友好型、高情商、专业',
    true,
    true,
    '1.0',
    0,
    5.0,
    '["cli", "assistant", "natural_language", "task", "swarm", "skill", "workflow"]',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    'system'
);
