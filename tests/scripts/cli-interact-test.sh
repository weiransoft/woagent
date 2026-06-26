#!/bin/bash

# WoAgent CLI 交互式测试脚本
# 用于测试 CLI 完整流程

cd /Users/wangwei/claw/WoAgent

echo "======================================"
echo "WoAgent CLI 交互测试"
echo "======================================"
echo ""

# 启动 CLI 并在后台运行
java -jar woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar \
    --spring.profiles.active=cli \
    2>&1 &

CLI_PID=$!

echo "CLI 进程已启动 (PID: $CLI_PID)"
echo ""

# 等待启动
sleep 8

# 检查进程是否还在运行
if ps -p $CLI_PID > /dev/null 2>&1; then
    echo "✓ CLI 进程运行正常"
else
    echo "✗ CLI 进程已退出"
    exit 1
fi

# 发送测试命令
echo ""
echo "======================================"
echo "发送测试命令..."
echo "======================================"

# 使用命名管道进行交互
PIPE_FILE="/tmp/woagent_cli_$$"

mkfifo "$PIPE_FILE"

# 发送 help 命令
echo "help" > "$PIPE_FILE" &
sleep 2

# 发送 list tasks 命令
echo "list tasks" > "$PIPE_FILE" &
sleep 2

# 发送 create task 命令
echo "create task 测试任务CLI" > "$PIPE_FILE" &
sleep 2

# 发送 exit 命令
echo "exit" > "$PIPE_FILE" &
sleep 3

# 清理
rm -f "$PIPE_FILE"

# 检查进程是否已退出
if ps -p $CLI_PID > /dev/null 2>&1; then
    echo ""
    echo "CLI 仍在运行中，终止它..."
    kill $CLI_PID 2>/dev/null
else
    echo ""
    echo "✓ CLI 已正常退出"
fi

echo ""
echo "======================================"
echo "测试完成"
echo "======================================"