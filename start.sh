#!/bin/bash

# WoAgent 快速启动脚本
# 自动生成密钥并启动应用

set -e

echo "========================================="
echo "WoAgent 快速启动脚本"
echo "========================================="
echo ""

# 颜色定义
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# 检查 .env 文件
if [ ! -f .env ]; then
    echo -e "${YELLOW}未找到 .env 文件，正在创建...${NC}"
    touch .env
fi

# 生成 JWT Secret
if [ -z "$JWT_SECRET" ] && ! grep -q "JWT_SECRET=" .env; then
    echo -e "${YELLOW}生成 JWT Secret...${NC}"
    JWT_SECRET=$(openssl rand -base64 64 | tr -d '\n')
    echo "JWT_SECRET=$JWT_SECRET" >> .env
    echo -e "${GREEN}✓ JWT Secret 已生成${NC}"
else
    echo -e "${GREEN}✓ JWT Secret 已存在${NC}"
fi

# 生成加密密钥
if [ -z "$WOAGENT_SECURITY_ENCRYPTION_KEY" ] && ! grep -q "WOAGENT_SECURITY_ENCRYPTION_KEY=" .env; then
    echo -e "${YELLOW}生成加密密钥...${NC}"
    ENCRYPTION_KEY=$(openssl rand -base64 64 | tr -d '\n')
    echo "WOAGENT_SECURITY_ENCRYPTION_KEY=$ENCRYPTION_KEY" >> .env
    echo -e "${GREEN}✓ 加密密钥已生成${NC}"
else
    echo -e "${GREEN}✓ 加密密钥已存在${NC}"
fi

echo ""
echo -e "${GREEN}密钥配置完成！${NC}"
echo ""

# 加载 .env 文件
if [ -f .env ]; then
    echo -e "${YELLOW}加载环境变量...${NC}"
    export $(cat .env | grep -v '^#' | xargs)
    echo -e "${GREEN}✓ 环境变量已加载${NC}"
fi

echo ""
echo "========================================="
echo "配置摘要："
echo "========================================="
echo "JWT Secret 长度: ${#JWT_SECRET} 字符"
echo "加密密钥长度: ${#WOAGENT_SECURITY_ENCRYPTION_KEY} 字符"
echo ""

# 检查 LLM API Keys
if [ -n "$WOAGENT_LLM_OPENAI_API_KEY" ]; then
    echo -e "${GREEN}✓ OpenAI API Key 已配置${NC}"
fi

if [ -n "$WOAGENT_LLM_ALIYUN_API_KEY" ]; then
    echo -e "${GREEN}✓ 阿里云 API Key 已配置${NC}"
fi

if [ -n "$WOAGENT_LLM_MOKA_API_KEYS" ]; then
    KEY_COUNT=$(echo "$WOAGENT_LLM_MOKA_API_KEYS" | tr ',' '\n' | wc -l)
    echo -e "${GREEN}✓ MokaAI API Keys 已配置 ($KEY_COUNT 个)${NC}"
fi

echo ""
echo "========================================="
echo "启动应用..."
echo "========================================="
echo ""

# 启动应用
mvn spring-boot:run

echo ""
echo -e "${GREEN}应用已启动！${NC}"
