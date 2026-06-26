#!/usr/bin/env python3
"""
SQLite 到 MySQL 数据迁移脚本
迁移 WoAgent 数据库中的所有数据
"""

import sqlite3
import mysql.connector
import sys
from datetime import datetime

# SQLite 数据库路径
SQLITE_DB = "/Users/wangwei/claw/WoAgent/woagent-app/data/WoAgent.db"

# MySQL 连接信息
MYSQL_CONFIG = {
    "host": "192.168.31.209",
    "port": 3306,
    "user": "user12345",
    "database": "woagent",
    "charset": "utf8mb4"
}

# 需要迁移的表（按依赖顺序）
TABLES = [
    "agents",
    "swarms",
    "swarm_members",
    "task_lists",
    "task_items",
    "workflows",
    "workflow_nodes",
    "workflow_edges",
    "chat_messages",
    "long_tasks",
    "tasks",
    "voting_sessions",
    "votes",
    "approval_history",
    "approvals",
    "audit_logs",
    "configs",
    "memories",
    "souls",
    "rules",
    "rule_executions",
    "skills",
    "cost_records",
]

def migrate_table(sqlite_conn, mysql_conn, table_name):
    """迁移单个表的数据"""
    try:
        # 从 SQLite 读取数据
        sqlite_cursor = sqlite_conn.cursor()
        sqlite_cursor.execute(f"SELECT * FROM {table_name}")
        rows = sqlite_cursor.fetchall()

        if not rows:
            print(f"  表 {table_name}: 无数据，跳过")
            sqlite_cursor.close()
            return 0

        # 获取列名
        sqlite_cursor.execute(f"PRAGMA table_info({table_name})")
        columns = [col[1] for col in sqlite_cursor.fetchall()]
        sqlite_cursor.close()

        # 插入 MySQL
        mysql_cursor = mysql_conn.cursor()

        placeholders = ", ".join(["%s"] * len(columns))
        columns_str = ", ".join(columns)
        insert_sql = f"INSERT INTO {table_name} ({columns_str}) VALUES ({placeholders})"

        # 批量插入
        batch_size = 100
        inserted = 0

        for i in range(0, len(rows), batch_size):
            batch = rows[i:i + batch_size]
            try:
                mysql_cursor.executemany(insert_sql, batch)
                inserted += len(batch)
            except mysql.connector.Error as e:
                # 如果是重复键错误，跳过该行
                for row in batch:
                    try:
                        mysql_cursor.execute(insert_sql, row)
                        inserted += 1
                    except mysql.connector.Error:
                        pass

        mysql_conn.commit()
        mysql_cursor.close()

        print(f"  表 {table_name}: 迁移了 {inserted} 行")
        return inserted

    except sqlite3.OperationalError as e:
        print(f"  表 {table_name}: SQLite 读取错误 - {e}")
        return 0
    except mysql.connector.Error as e:
        print(f"  表 {table_name}: MySQL 写入错误 - {e}")
        return 0

def main():
    print("=" * 60)
    print("WoAgent 数据迁移：SQLite -> MySQL")
    print("=" * 60)

    # 连接 SQLite
    print(f"\n[1] 连接 SQLite: {SQLITE_DB}")
    try:
        sqlite_conn = sqlite3.connect(SQLITE_DB)
        print("    SQLite 连接成功")
    except sqlite3.Error as e:
        print(f"    SQLite 连接失败: {e}")
        sys.exit(1)

    # 连接 MySQL
    print(f"\n[2] 连接 MySQL: {MYSQL_CONFIG['host']}:{MYSQL_CONFIG['port']}")
    try:
        mysql_conn = mysql.connector.connect(**MYSQL_CONFIG)
        print("    MySQL 连接成功")
    except mysql.connector.Error as e:
        print(f"    MySQL 连接失败: {e}")
        sqlite_conn.close()
        sys.exit(1)

    # 迁移数据
    print("\n[3] 开始迁移数据...")
    total_inserted = 0

    for table in TABLES:
        count = migrate_table(sqlite_conn, mysql_conn, table)
        total_inserted += count

    # 关闭连接
    print("\n[4] 关闭连接...")
    sqlite_conn.close()
    mysql_conn.close()

    print("\n" + "=" * 60)
    print(f"迁移完成！共迁移 {total_inserted} 行数据")
    print("=" * 60)

if __name__ == "__main__":
    main()
