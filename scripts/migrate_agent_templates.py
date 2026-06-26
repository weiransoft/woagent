#!/usr/bin/env python3
"""
从 SQLite 导入 Agent 模板到 MySQL
"""

import sqlite3
import mysql.connector
import sys

# SQLite 数据库路径
SQLITE_DB = "/Users/wangwei/claw/WoAgent/woagent-app/data/WoAgent.db"

# MySQL 连接信息
MYSQL_CONFIG = {
    "host": "192.168.31.209",
    "port": 3306,
    "user": "user",
    "password": "user12345",
    "database": "wogent",
    "charset": "utf8mb4"
}

def migrate_agent_templates():
    print("=" * 60)
    print("导入 Agent 模板：SQLite -> MySQL")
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

    # 读取 SQLite 数据
    print("\n[3] 读取 Agent 模板数据...")
    sqlite_cursor = sqlite_conn.cursor()
    sqlite_cursor.execute("SELECT * FROM agent_template")
    rows = sqlite_cursor.fetchall()
    print(f"    找到 {len(rows)} 条记录")

    if not rows:
        print("    没有数据需要导入")
        sqlite_cursor.close()
        sqlite_conn.close()
        mysql_conn.close()
        return

    # 获取列名
    sqlite_cursor.execute("PRAGMA table_info(agent_template)")
    columns = [col[1] for col in sqlite_cursor.fetchall()]
    print(f"    列名: {columns}")
    sqlite_cursor.close()

    # 导入 MySQL
    print("\n[4] 导入到 MySQL...")
    mysql_cursor = mysql_conn.cursor()

    placeholders = ", ".join(["%s"] * len(columns))
    columns_str = ", ".join(columns)
    insert_sql = f"INSERT INTO agent_template ({columns_str}) VALUES ({placeholders}) ON DUPLICATE KEY UPDATE name=VALUES(name)"

    imported = 0
    skipped = 0

    for row in rows:
        try:
            mysql_cursor.execute(insert_sql, row)
            imported += 1
        except mysql.connector.Error as e:
            if "Duplicate" in str(e) or "1062" in str(e):
                skipped += 1
            else:
                print(f"    导入错误: {e}")

    mysql_conn.commit()
    mysql_cursor.close()

    print(f"\n[5] 导入完成!")
    print(f"    成功导入: {imported} 条")
    print(f"    跳过(重复): {skipped} 条")

    # 验证
    print("\n[6] 验证 MySQL 数据...")
    mysql_conn2 = mysql.connector.connect(**MYSQL_CONFIG)
    mysql_cursor2 = mysql_conn2.cursor()
    mysql_cursor2.execute("SELECT COUNT(*) FROM agent_template")
    count = mysql_cursor2.fetchone()[0]
    print(f"    MySQL 中共有 {count} 条 Agent 模板")
    mysql_cursor2.close()
    mysql_conn2.close()

    # 关闭连接
    sqlite_conn.close()
    mysql_conn.close()

    print("\n" + "=" * 60)
    print("导入完成!")
    print("=" * 60)

if __name__ == "__main__":
    migrate_agent_templates()
