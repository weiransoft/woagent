-- 修复 chat_messages 表结构以匹配 ChatMessageEntity JPA 实体
-- 运行前请备份数据！

-- 1. 检查当前表是否存在
-- 2. 如果存在，删除旧表（因为结构差异太大无法直接ALTER）
-- 3. 重新创建正确结构的表

-- 注意：以下操作会丢失现有数据，请先备份！

-- 删除旧表（如果存在）
DROP TABLE IF EXISTS chat_messages;

-- 重新创建正确结构的表
CREATE TABLE chat_messages (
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

-- 验证表结构
DESCRIBE chat_messages;
