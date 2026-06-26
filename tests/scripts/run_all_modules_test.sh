#!/bin/bash
# 运行各模块单元测试并捕获结果
set -e
cd /Users/wangwei/claw/WoAgent
echo "=========================================="
echo "woagent-plugins 模块测试"
echo "=========================================="
mvn -pl woagent-plugins -am test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run:|BUILD)" | tail -10
echo ""
echo "=========================================="
echo "woagent-business 模块测试"
echo "=========================================="
mvn -pl woagent-business test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run:|BUILD)" | tail -10
echo ""
echo "=========================================="
echo "woagent-interface 模块测试"
echo "=========================================="
mvn -pl woagent-interface test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run:|BUILD)" | tail -10
echo ""
echo "=========================================="
echo "woagent-app 模块测试"
echo "=========================================="
mvn -pl woagent-app test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run:|BUILD)" | tail -10
echo ""
echo "=========================================="
echo "woagent-cli 模块测试"
echo "=========================================="
mvn -pl woagent-cli test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run:|BUILD)" | tail -10
