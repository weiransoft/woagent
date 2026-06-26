#!/bin/bash
# WoAgent CLI 启动脚本

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

mkdir -p logs

# 获取构建时间戳
BUILD_INFO=""
if [ -f "woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar" ]; then
    JAR_TIME=$(stat -f "%Sm" woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar 2>/dev/null || stat -c "%y" woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar 2>/dev/null)
    if [ -n "$JAR_TIME" ]; then
        BUILD_INFO="JAR Build: $JAR_TIME"
    fi
fi

echo ""
echo "╔══════════════════════════════════════════════════════════════╗"
echo "║                    WoAgent CLI                               ║"
echo "║               智能命令行助手 v1.0.0                          ║"
echo "╚══════════════════════════════════════════════════════════════╝"
if [ -n "$BUILD_INFO" ]; then
    echo "$BUILD_INFO"
fi
echo "启动中..."
echo ""

# 检查 LLM 配置
if [ -z "$LLM_API_KEY" ]; then
    echo "⚠️  环境变量 LLM_API_KEY 未设置，LLM 功能可能不可用"
    echo "   请设置: export LLM_API_KEY=your-api-key"
fi
if [ -z "$LLM_BASE_URL" ]; then
    echo "ℹ️  使用默认 LLM_BASE_URL"
fi
if [ -z "$LLM_MODEL" ]; then
    echo "ℹ️  使用默认 LLM_MODEL"
fi
echo ""

# 网络诊断
echo "正在检查网络连接..."
if command -v ping &> /dev/null; then
    echo "测试 DNS 解析..."
    ping -c 2 dashscope.aliyuncs.com > /dev/null 2>&1
    if [ $? -eq 0 ]; then
        echo "✅ DNS 解析正常"
    else
        echo "⚠️  DNS 解析可能存在问题，尝试使用备选 DNS 服务器"
    fi
fi

exec java \
    -XX:+ExitOnOutOfMemoryError \
    -Xms256m -Xmx512m \
    -Dhibernate.ddl-auto=none \
    -Dhibernate.show_sql=false \
    -Dhibernate.format_sql=false \
    -Dhibernate.generate_statistics=false \
    -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.show-sql=false \
    -Dspring.datasource.initialization-mode=never \
    -Dspring.sql.init.mode=never \
    -Dspring.main.banner-mode=off \
    -Dspring.main.log-startup-info=false \
    -Dspring.main.allow-bean-definition-overriding=true \
    -Dlogging.config=classpath:logback-cli.xml \
    -Dlogging.level.root=OFF \
    -Dlogging.level.com.weiransoft.woagent=OFF \
    -Dlogging.level.org.springframework=OFF \
    -Dlogging.level.org.hibernate=OFF \
    -Dorg.hibernate.SQL=OFF \
    -Djdk.tls.client.protocols=TLSv1.2 \
    -Dhttps.protocols=TLSv1.2 \
    -Dio.netty.handler.ssl.defaultServersProtocols=TLSv1.2 \
    -Dio.netty.handler.ssl.clientProtocols=TLSv1.2 \
    -Dcom.azure.sdk.httpclient.tls.protocols=TLSv1.2 \
    -Djava.net.preferIPv4Stack=true \
    -Djava.net.useSystemProxies=true \
    -Dsun.net.inetaddr.ttl=0 \
    -Dsun.net.inetaddr.negative.ttl=0 \
    -Dsun.net.inetaddr.maximum.ttl=0 \
    -Dnetworkaddress.cache.ttl=0 \
    -Dnetworkaddress.cache.negative.ttl=0 \
    -Djava.net.preferIPv6Stack=false \
    -Djava.net.preferIPv6Addresses=false \
    -DsocksProxyHost= \
    -DsocksProxyPort= \
    -Dhttp.proxyHost= \
    -Dhttp.proxyPort= \
    -Dhttps.proxyHost= \
    -Dhttps.proxyPort= \
    -Djava.net.DNSCache.disable=true \
    -jar woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar \
    --spring.profiles.active=cli