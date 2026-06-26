#!/bin/bash

# 测试文件创建功能
# 验证 TaskExecutor 能够正确创建文件

set -e

echo "========================================"
echo "测试文件创建功能"
echo "========================================"

# 获取用户主目录
USER_HOME=$HOME
WORKSPACE_PATH="$USER_HOME/.WoAgent/workspaces/test-thread-1"

echo "工作空间路径: $WORKSPACE_PATH"

# 清理旧的测试数据
echo "清理旧的测试数据..."
rm -rf "$WORKSPACE_PATH"

# 启动应用
echo "启动 WoAgent 应用..."
cd /Users/wangwei/claw/WoAgent
mvn spring-boot:run -pl WoAgent-app -q &

# 等待应用启动
sleep 10

# 检查工作空间是否创建
echo "检查工作空间目录..."
if [ -d "$WORKSPACE_PATH" ]; then
    echo "✓ 工作空间目录创建成功"
else
    echo "✗ 工作空间目录创建失败"
    exit 1
fi

# 检查 outputs 目录
if [ -d "$WORKSPACE_PATH/outputs" ]; then
    echo "✓ outputs 目录创建成功"
else
    echo "✗ outputs 目录创建失败"
    exit 1
fi

# 停止应用
echo "停止应用..."
pkill -f "WoAgent-app"

echo "========================================"
echo "文件创建功能测试完成"
echo "========================================"
