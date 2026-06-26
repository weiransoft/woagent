#!/bin/bash
# SQLite 到 MySQL 数据迁移脚本
# 使用方法: bash migrate_sqlite_to_mysql.sh

set -e

# SQLite 数据库路径
SQLITE_DB="/Users/wangwei/claw/WoAgent/woagent-app/data/WoAgent.db"

# MySQL 连接信息
MYSQL_HOST="192.168.31.209"
MYSQL_PORT="3306"
MYSQL_USER="user12345"
MYSQL_DB="woagent"

echo "=== 开始数据迁移 ==="
echo "SQLite: $SQLITE_DB"
echo "MySQL: $MYSQL_HOST:$MYSQL_PORT/$MYSQL_DB"

# 迁移智能体表
echo "迁移 agents 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM agents;" | \
sed 's/\t/","/g; s/^/("/; s/$/");/; s/NULL/NULL/g' > /tmp/agents_data.sql 2>/dev/null || true

# 迁移 swarms 表
echo "迁移 swarms 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM swarms;" > /tmp/swarms_data.tsv 2>/dev/null || true

# 迁移 swarm_members 表
echo "迁移 swarm_members 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM swarm_members;" > /tmp/swarm_members_data.tsv 2>/dev/null || true

# 迁移 task_lists 表
echo "迁移 task_lists 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM task_lists;" > /tmp/task_lists_data.tsv 2>/dev/null || true

# 迁移 task_items 表
echo "迁移 task_items 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM task_items;" > /tmp/task_items_data.tsv 2>/dev/null || true

# 迁移 workflows 表
echo "迁移 workflows 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM workflows;" > /tmp/workflows_data.tsv 2>/dev/null || true

# 迁移 workflow_nodes 表
echo "迁移 workflow_nodes 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM workflow_nodes;" > /tmp/workflow_nodes_data.tsv 2>/dev/null || true

# 迁移 workflow_edges 表
echo "迁移 workflow_edges 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM workflow_edges;" > /tmp/workflow_edges_data.tsv 2>/dev/null || true

# 迁移 chat_messages 表
echo "迁移 chat_messages 表..."
sqlite3 -header -separator $'\t' "$SQLITE_DB" "SELECT * FROM chat_messages;" > /tmp/chat_messages_data.tsv 2>/dev/null || true

echo "=== 数据导出完成 ==="
echo "TSV 文件已保存到 /tmp/ 目录"
echo ""
echo "请使用以下命令导入 MySQL："
echo "mysql -h $MYSQL_HOST -P $MYSQL_PORT -u $MYSQL_USER -p$MYSQL_DB < mysql-schema.sql"
echo ""
echo "然后使用 mysqlimport 或 LOAD DATA LOCAL INFILE 导入 TSV 文件"
