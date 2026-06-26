#!/usr/bin/env python3
"""创建 MySQL 数据库"""

import mysql.connector

# MySQL 连接信息
MYSQL_CONFIG = {
    "host": "192.168.31.209",
    "port": 3306,
    "user": "user",
    "password": "user12345",
    "charset": "utf8mb4"
}

def create_database():
    print("连接 MySQL 服务器...")
    try:
        conn = mysql.connector.connect(**MYSQL_CONFIG)
        cursor = conn.cursor()

        print("创建数据库 woagent...")
        cursor.execute("CREATE DATABASE IF NOT EXISTS woagent CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci")

        print("数据库 woagent 创建成功!")
        cursor.close()
        conn.close()
        return True

    except mysql.connector.Error as e:
        print(f"错误: {e}")
        return False

if __name__ == "__main__":
    create_database()
