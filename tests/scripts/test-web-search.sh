#!/bin/bash

# Web Search Skill 测试脚本
# 测试 agent-browser 和 web-search skill 的功能

set -e

echo "========================================="
echo "Web Search Skill 测试"
echo "========================================="

# 测试 1: 检查 agent-browser 是否安装
echo ""
echo "测试 1: 检查 agent-browser 安装状态"
if command -v agent-browser &> /dev/null; then
    echo "✓ agent-browser 已安装：$(agent-browser --version)"
else
    echo "✗ agent-browser 未安装"
    exit 1
fi

# 测试 2: 打开 Bing 搜索页面
echo ""
echo "测试 2: 打开 Bing 搜索页面"
agent-browser open "https://cn.bing.com/search?q=artificial+intelligence"
echo "✓ 页面打开成功"

# 测试 3: 等待页面加载
echo ""
echo "测试 3: 等待页面加载"
agent-browser wait 3000
echo "✓ 页面加载完成"

# 测试 4: 获取页面快照
echo ""
echo "测试 4: 获取页面快照"
SNAPSHOT=$(agent-browser snapshot)
if [ -n "$SNAPSHOT" ]; then
    echo "✓ 获取快照成功 (长度：${#SNAPSHOT})"
else
    echo "✗ 获取快照失败"
fi

# 测试 5: 提取搜索结果
echo ""
echo "测试 5: 提取搜索结果"
RESULTS=$(agent-browser eval "(function(){const r=[];const n=Math.min(10,20);document.querySelectorAll('.b_algo').forEach((e,i)=>{if(i>=n)return;const t=e.querySelector('h2 a'),s=e.querySelector('.b_caption p');r.push({rank:i+1,title:t?t.textContent.trim():'',url:t?t.href:'',snippet:s?s.textContent.trim():''})});return JSON.stringify(r)})()")
if [ -n "$RESULTS" ]; then
    echo "✓ 提取结果成功"
    echo "结果数量：$(echo $RESULTS | python3 -c "import sys,json; print(len(json.load(sys.stdin)))" 2>/dev/null || echo "未知")"
else
    echo "✗ 提取结果失败"
fi

# 测试 6: 关闭浏览器
echo ""
echo "测试 6: 关闭浏览器"
agent-browser close
echo "✓ 浏览器已关闭"

echo ""
echo "========================================="
echo "测试完成！"
echo "========================================="
