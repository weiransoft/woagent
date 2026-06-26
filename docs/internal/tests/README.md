# WoAgent Gateway API 测试工具

## 目录结构

```
tests/
├── README.md                    # 测试工具使用说明
├── TEST_CASES.md               # 测试用例文档
├── requirements.txt            # Python 依赖
└── scripts/
    ├── test_gateway_api.py     # Python 测试脚本
    └── test_gateway_api.sh     # Shell 测试脚本
```

## 快速开始

### 1. 环境准备

#### Python 环境

```bash
cd /Users/wangwei/claw/WoAgent/tests
pip3 install -r requirements.txt
```

#### Shell 环境

```bash
# macOS
brew install curl jq bc

# Ubuntu/Debian
apt-get install curl jq bc
```

### 2. 启动 WoAgent 服务

```bash
cd /Users/wangwei/claw/WoAgent
./mvnw spring-boot:run -pl WoAgent-interface
```

服务默认运行在 `http://localhost:8080`

### 3. 运行测试

#### 使用 Python 脚本

```bash
# 基本用法
python3 scripts/test_gateway_api.py

# 指定 API 地址
python3 scripts/test_gateway_api.py --base-url http://localhost:8080

# 详细输出
python3 scripts/test_gateway_api.py --verbose

# 指定远程服务器
python3 scripts/test_gateway_api.py --base-url http://192.168.1.100:8080
```

#### 使用 Shell 脚本

```bash
# 基本用法
bash scripts/test_gateway_api.sh

# 指定 API 地址
export WoAgent_BASE_URL=http://localhost:8080
bash scripts/test_gateway_api.sh

# 或直接运行
bash scripts/test_gateway_api.sh
```

## 测试覆盖范围

### 功能测试

- ✅ 健康检查接口 (`/api/health`)
- ✅ 认证接口 (`/api/auth/login`)
- ✅ 配对接口 (`/api/pair`)
- ✅ LLM 服务接口 (`/api/llm/chat`)
- ✅ 技能管理接口 (`/api/skills`)
- ✅ 工作流接口 (`/api/workflows`)
- ✅ 智能体接口 (`/api/agents`)
- ✅ Prompt 管理接口 (`/api/prompts`)

### 测试场景

1. **正常场景**: 验证接口在正常输入下的响应
2. **异常场景**: 验证接口在错误输入下的处理
3. **边界场景**: 验证接口在边界条件下的行为
4. **安全场景**: 验证接口的认证和授权机制
5. **集成场景**: 验证多个接口的组合使用

## 测试报告

测试完成后会输出详细的测试报告：

```
================================================================================
  测试报告
================================================================================

测试统计:
  总测试数：25
  通过：23
  失败：2
  跳过：0
  通过率：92.00%

⚠️  有 2 个测试失败，请检查日志
```

## 自定义测试

### Python 脚本扩展示例

```python
from test_gateway_api import WoAgentAPITester

# 创建测试器
tester = WoAgentAPITester(base_url="http://localhost:8080", verbose=True)

# 运行特定测试
tester.test_health_check()
tester.test_auth_login()
tester.test_skill_list()

# 输出报告
tester.print_test_report()
```

### Shell 脚本自定义

编辑 `test_gateway_api.sh`，添加新的测试函数：

```bash
test_custom_api() {
    print_separator "自定义接口测试"
    
    log_info "测试自定义接口"
    
    local response=$(curl -s -w "\n%{http_code}" \
        "${BASE_URL}/api/custom" \
        -H "Authorization: Bearer $AUTH_TOKEN")
    
    # ... 测试逻辑
}

# 在 main 函数中调用
main() {
    # ...
    test_custom_api
    # ...
}
```

## 持续集成

### GitLab CI 示例

```yaml
test:
  stage: test
  image: python:3.11
  before_script:
    - pip install -r tests/requirements.txt
    - apt-get update && apt-get install -y curl jq bc
  script:
    - python3 tests/scripts/test_gateway_api.py --verbose
  artifacts:
    when: always
    reports:
      junit: test-results.xml
```

### Jenkins 示例

```groovy
pipeline {
    agent any
    
    stages {
        stage('测试') {
            steps {
                sh 'pip install -r tests/requirements.txt'
                sh 'python3 tests/scripts/test_gateway_api.py --verbose'
            }
        }
    }
    
    post {
        always {
            junit 'test-results.xml'
        }
    }
}
```

## 故障排查

### 常见问题

#### 1. 连接被拒绝

**错误**: `Connection refused`

**原因**: WoAgent 服务未启动

**解决**: 
```bash
cd /Users/wangwei/claw/WoAgent
./mvnw spring-boot:run -pl WoAgent-interface
```

#### 2. 认证失败

**错误**: `401 Unauthorized`

**原因**: Token 过期或无效

**解决**: 重新运行测试，会自动获取新的 token

#### 3. Python 依赖缺失

**错误**: `ModuleNotFoundError: No module named 'requests'`

**解决**:
```bash
pip3 install -r tests/requirements.txt
```

#### 4. Shell 工具缺失

**错误**: `jq: command not found`

**解决**:
```bash
# macOS
brew install jq

# Ubuntu/Debian
apt-get install jq
```

## 性能测试

### 使用 wrk 进行性能测试

```bash
# 安装 wrk
brew install wrk  # macOS
apt-get install wrk  # Ubuntu

# 测试健康检查接口
wrk -t12 -c400 -d30s http://localhost:8080/api/health

# 测试带认证的接口
wrk -t12 -c400 -d30s \
  -H "Authorization: Bearer YOUR_TOKEN" \
  http://localhost:8080/api/skills
```

### 性能指标

- **响应时间**: P50 < 100ms, P95 < 200ms
- **吞吐量**: > 1000 requests/s
- **错误率**: < 0.1%

## 安全测试

### 使用 OWASP ZAP

1. 下载并安装 [OWASP ZAP](https://www.zaproxy.org/)
2. 配置代理指向 WoAgent 服务
3. 运行自动扫描
4. 查看安全报告

### 常见安全问题

- SQL 注入
- XSS 攻击
- CSRF 攻击
- 认证绕过
- 权限提升

## 贡献指南

### 添加新测试

1. Fork 项目
2. 创建测试分支 (`git checkout -b feature/new-test`)
3. 添加测试用例
4. 运行测试确保通过
5. 提交更改 (`git commit -m 'Add new test case'`)
6. 推送到远程 (`git push origin feature/new-test`)
7. 创建 Pull Request

### 测试规范

- 每个测试用例必须有清晰的描述
- 测试必须可重复执行
- 测试之间不能有依赖
- 测试必须有明确的断言
- 失败测试必须提供有用的错误信息

## 许可证

MIT License

## 联系方式

- 技术支持：support@WoAgent.com
- 问题反馈：https://github.com/WoAgent/WoAgent/issues
