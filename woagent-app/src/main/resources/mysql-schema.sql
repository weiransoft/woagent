-- WoAgent MySQL 数据库初始化脚本
-- MySQL 8.0
-- 创建时间: 2026-04-01

-- 创建数据库（如果不存在）
CREATE DATABASE IF NOT EXISTS woagent CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE woagent;

-- 智能体表
CREATE TABLE IF NOT EXISTS agents (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50),
    status VARCHAR(32),
    system_prompt TEXT,
    tools TEXT,
    capabilities TEXT,
    version INT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Swarm 群组表
CREATE TABLE IF NOT EXISTS swarms (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32),
    created_by VARCHAR(64),
    workspace_id VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    agent_count INT DEFAULT 0
);

-- Swarm 成员表
CREATE TABLE IF NOT EXISTS swarm_members (
    id VARCHAR(64) PRIMARY KEY,
    swarm_id VARCHAR(64) NOT NULL,
    agent_id VARCHAR(64) NOT NULL,
    role VARCHAR(50),
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (swarm_id) REFERENCES swarms(id) ON DELETE CASCADE
);

-- 聊天消息表
-- 与 ChatMessageEntity (com.weiransoft.woagent.core.entity.ChatMessageEntity) 对应
CREATE TABLE IF NOT EXISTS chat_messages (
    message_id VARCHAR(36) PRIMARY KEY,
    run_id VARCHAR(36),
    task_id VARCHAR(36),
    message_type VARCHAR(50) NOT NULL,
    sender_id VARCHAR(36),
    sender_name VARCHAR(200),
    recipient_id VARCHAR(36),
    content TEXT,
    timestamp TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6),
    metadata TEXT,
    workspace_id VARCHAR(36),
    conversation_id VARCHAR(36),
    is_read BOOLEAN DEFAULT FALSE,
    parent_message_id VARCHAR(36),
    INDEX idx_chat_run (run_id),
    INDEX idx_chat_task (task_id),
    INDEX idx_chat_type (message_type),
    INDEX idx_chat_timestamp (timestamp(6))
);

-- 任务表
CREATE TABLE IF NOT EXISTS tasks (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL,
    priority VARCHAR(32) NOT NULL,
    assignee VARCHAR(64),
    created_by VARCHAR(64),
    task_list_id VARCHAR(64),
    depends_on TEXT,
    estimated_hours DOUBLE DEFAULT 0.0,
    actual_hours DOUBLE DEFAULT 0.0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    tags TEXT,
    metadata TEXT
);

-- 工作流表
CREATE TABLE IF NOT EXISTS workflows (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32),
    created_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    start_node_id VARCHAR(64),
    version INT DEFAULT 1,
    version_description VARCHAR(500),
    parent_version_id VARCHAR(64)
);

-- 工作流节点表
CREATE TABLE IF NOT EXISTS workflow_nodes (
    id VARCHAR(64) PRIMARY KEY,
    workflow_id VARCHAR(64) NOT NULL,
    node_id VARCHAR(64) NOT NULL,
    name VARCHAR(255),
    type VARCHAR(50),
    config TEXT,
    FOREIGN KEY (workflow_id) REFERENCES workflows(id) ON DELETE CASCADE
);

-- 工作流边表
CREATE TABLE IF NOT EXISTS workflow_edges (
    id VARCHAR(64) PRIMARY KEY,
    workflow_id VARCHAR(64) NOT NULL,
    from_node VARCHAR(64) NOT NULL,
    to_node VARCHAR(64) NOT NULL,
    FOREIGN KEY (workflow_id) REFERENCES workflows(id) ON DELETE CASCADE
);

-- 工作流执行表
CREATE TABLE IF NOT EXISTS workflow_executions (
    id VARCHAR(64) PRIMARY KEY,
    workflow_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    context TEXT,
    current_node VARCHAR(64),
    started_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    result TEXT,
    error TEXT,
    FOREIGN KEY (workflow_id) REFERENCES workflows(id) ON DELETE CASCADE
);

-- 任务清单表
CREATE TABLE IF NOT EXISTS task_lists (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32),
    created_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    total_hours DOUBLE DEFAULT 0.0,
    completed_hours DOUBLE DEFAULT 0.0,
    long_task_id VARCHAR(64)
);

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
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    category VARCHAR(100),
    tags TEXT,
    notes TEXT,
    result TEXT,
    FOREIGN KEY (task_list_id) REFERENCES task_lists(id) ON DELETE CASCADE
);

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
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    estimated_minutes INTEGER,
    progress DOUBLE DEFAULT 0.0,
    tags TEXT,
    metadata TEXT
);

-- 投票会话表
CREATE TABLE IF NOT EXISTS voting_sessions (
    id VARCHAR(64) PRIMARY KEY,
    swarm_id VARCHAR(64) NOT NULL,
    topic VARCHAR(500) NOT NULL,
    description TEXT,
    options TEXT NOT NULL,
    voters TEXT,
    strategy VARCHAR(50),
    threshold DOUBLE DEFAULT 0.5,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    FOREIGN KEY (swarm_id) REFERENCES swarms(id) ON DELETE CASCADE
);

-- 投票记录表
CREATE TABLE IF NOT EXISTS votes (
    id VARCHAR(64) PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    voter_id VARCHAR(64) NOT NULL,
    option VARCHAR(100) NOT NULL,
    voted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES voting_sessions(id) ON DELETE CASCADE
);

-- 索引
CREATE INDEX IF NOT EXISTS idx_agents_status ON agents(status);
CREATE INDEX IF NOT EXISTS idx_swarms_created_by ON swarms(created_by);
CREATE INDEX IF NOT EXISTS idx_swarm_members_swarm ON swarm_members(swarm_id);
CREATE INDEX IF NOT EXISTS idx_swarm_members_agent ON swarm_members(agent_id);
CREATE INDEX IF NOT EXISTS idx_chat_messages_swarm ON chat_messages(swarm_id);
CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status);
CREATE INDEX IF NOT EXISTS idx_tasks_assignee ON tasks(assignee);
CREATE INDEX IF NOT EXISTS idx_task_items_task_list ON task_items(task_list_id);
CREATE INDEX IF NOT EXISTS idx_task_items_status ON task_items(status);
CREATE INDEX IF NOT EXISTS idx_long_tasks_status ON long_tasks(status);
CREATE INDEX IF NOT EXISTS idx_workflows_status ON workflows(status);
CREATE INDEX IF NOT EXISTS idx_workflow_executions_workflow ON workflow_executions(workflow_id);

-- 插入默认智能体
INSERT INTO agents (id, name, type, status, system_prompt, created_at, updated_at) VALUES
('8325e346-4807-4738-8913-62502b781594', 'Clara', 'default', 'active',
 '你是一个智能助手，能够理解用户意图并调用工具完成任务。\n\n## 工具使用协议\n\n当需要使用工具时，请按照以下格式输出工具调用：\n```\nTOOL_CALL: {"name": "tool_name", "arguments": {"param": "value"}}\n```\n\n## 可用工具\n\n{tools}\n\n## 工作流程\n\n1. 分析用户意图\n2. 选择合适的工具\n3. 调用工具并获取结果\n4. 根据工具结果继续推理\n5. 重复步骤2-4，直到可以给出最终答案\n\n## 重要提示\n\n- 必须输出实际的TOOL_CALL，不要描述步骤或给出示例\n- 可以在单次响应中调用多个工具\n- 工具执行结果会以[Tool Result]的形式返回\n- 根据工具结果继续推理，直到可以给出最终答案',
 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
