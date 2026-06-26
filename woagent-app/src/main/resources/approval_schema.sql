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
CREATE INDEX IF NOT EXISTS idx_approvals_category ON approvals(category);
CREATE INDEX IF NOT EXISTS idx_approvals_status ON approvals(status);
CREATE INDEX IF NOT EXISTS idx_approvals_requester_id ON approvals(requester_id);
CREATE INDEX IF NOT EXISTS idx_approvals_target_id ON approvals(target_id);
CREATE INDEX IF NOT EXISTS idx_approval_history_approval_id ON approval_history(approval_id);
CREATE INDEX IF NOT EXISTS idx_approval_policies_category ON approval_policies(category);

-- 插入默认审批策略
INSERT OR IGNORE INTO approval_policies (category, require_boss_approval, require_admin_approval, require_user_approval, max_approval_level) VALUES
('CONFIG', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
('SKILL', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
('TOOL', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
('WORKFLOW', 'CRITICAL', 'HIGH', 'MEDIUM', 'BOSS'),
('SWARM', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
('MEMORY', 'HIGH', 'MEDIUM', 'LOW', 'BOSS'),
('CUSTOM', 'HIGH', 'MEDIUM', 'LOW', 'BOSS');