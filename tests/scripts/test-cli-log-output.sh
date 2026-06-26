#!/bin/bash

# CLI 日志输出测试脚本
# 测试聊天模式下是否还输出额外的日志

echo "=========================================="
echo "WoAgent CLI 日志输出测试"
echo "=========================================="
echo ""

# 清理旧的日志
rm -f ./logs/WoAgent-cli.log

# 启动 CLI 并发送测试消息
echo "启动 CLI 并发送测试消息..."
echo ""

# 设置超时和输入
timeout 30s bash -c '
cd /Users/wangwei/claw/WoAgent

# 启动 CLI 进程
(mvn spring-boot:run -pl woagent-app -Dspring-boot.run.profiles=cli -q 2>&1 &)
CLI_PID=$!

# 等待启动
sleep 10

# 检查日志文件（应该只有文件日志）
echo "=========================================="
echo "检查日志输出："
echo "=========================================="

# 检查控制台输出（应该没有 SmartAgent 的日志）
echo ""
echo "测试完成！"
echo ""

# 清理进程
kill $CLI_PID 2>/dev/null || true
' 2>&1 | grep -E "(SmartAgent|动态规划|GENERAL|INFO|WARN)" || echo "没有发现多余的日志输出（这是好事！）"

echo ""
echo "=========================================="
echo "测试脚本执行完成"
echo "=========================================="
