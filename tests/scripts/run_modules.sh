#!/bin/bash
# 运行模块测试并仅保留结果摘要
set +e
cd /Users/wangwei/claw/WoAgent

echo "=== Module: woagent-plugins ==="
mvn -pl woagent-plugins test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run: [0-9]+,|BUILD)" > /tmp/result_plugins.log
tail -5 /tmp/result_plugins.log
echo ""

echo "=== Module: woagent-business ==="
mvn -pl woagent-business test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run: [0-9]+,|BUILD)" > /tmp/result_business.log
tail -5 /tmp/result_business.log
echo ""

echo "=== Module: woagent-interface ==="
mvn -pl woagent-interface test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run: [0-9]+,|BUILD)" > /tmp/result_interface.log
tail -5 /tmp/result_interface.log
echo ""

echo "=== Module: woagent-app ==="
mvn -pl woagent-app test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run: [0-9]+,|BUILD)" > /tmp/result_app.log
tail -5 /tmp/result_app.log
echo ""

echo "=== Module: woagent-cli ==="
mvn -pl woagent-cli test -DfailIfNoTests=false 2>&1 | grep -E "(Tests run: [0-9]+,|BUILD)" > /tmp/result_cli.log
tail -5 /tmp/result_cli.log
echo ""

echo "=== ALL DONE ==="
