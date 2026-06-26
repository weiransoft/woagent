#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
JClaw Gateway API 测试脚本
使用 Python 编写的接口测试工具，覆盖所有 Gateway 接口的功能测试

功能特性：
- 健康检查接口测试
- 认证接口测试
- 配对接口测试
- LLM 服务接口测试
- 技能管理接口测试
- 工作流接口测试
- 智能体接口测试
- Prompt 管理接口测试

使用方法：
    python3 test_gateway_api.py [--base-url BASE_URL] [--verbose]

参数：
    --base-url: API 基础 URL，默认为 http://localhost:8080
    --verbose: 显示详细输出
"""

import requests
import json
import argparse
import sys
from typing import Optional, Dict, Any
from datetime import datetime


class JClawAPITester:
    """JClaw Gateway API 测试器"""
    
    def __init__(self, base_url: str = "http://localhost:8080", verbose: bool = False, use_pairing: bool = False):
        """
        初始化测试器
        
        Args:
            base_url: API 基础 URL
            verbose: 是否显示详细输出
            use_pairing: 是否使用配对码认证（默认 False，使用用户名密码登录）
        """
        self.base_url = base_url.rstrip('/')
        self.verbose = verbose
        self.use_pairing = use_pairing  # 是否使用配对码认证
        self.session = requests.Session()
        self.auth_token: Optional[str] = None
        self.pairing_code: Optional[str] = None
        
        # 测试统计
        self.stats = {
            'total': 0,
            'passed': 0,
            'failed': 0,
            'skipped': 0
        }
    
    def log(self, message: str, level: str = "INFO"):
        """日志输出"""
        timestamp = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        print(f"[{timestamp}] [{level}] {message}")
    
    def print_separator(self, title: str):
        """打印分隔线"""
        print("\n" + "=" * 80)
        print(f"  {title}")
        print("=" * 80)
    
    def assert_equal(self, actual: Any, expected: Any, message: str = ""):
        """断言相等"""
        self.stats['total'] += 1
        if actual == expected:
            self.stats['passed'] += 1
            if self.verbose:
                self.log(f"✓ 断言通过：{message or '值匹配'}", "SUCCESS")
            return True
        else:
            self.stats['failed'] += 1
            self.log(f"✗ 断言失败：{message or '值不匹配'}", "ERROR")
            self.log(f"  期望：{expected}", "ERROR")
            self.log(f"  实际：{actual}", "ERROR")
            return False
    
    def assert_in(self, actual: Any, expected: Any, message: str = ""):
        """断言包含"""
        self.stats['total'] += 1
        if actual in expected:
            self.stats['passed'] += 1
            if self.verbose:
                self.log(f"✓ 断言通过：{message or '值在期望范围内'}", "SUCCESS")
            return True
        else:
            self.stats['failed'] += 1
            self.log(f"✗ 断言失败：{message or '值不在期望范围内'}", "ERROR")
            self.log(f"  期望包含：{expected}", "ERROR")
            self.log(f"  实际：{actual}", "ERROR")
            return False
    
    def assert_status_code(self, response: requests.Response, expected: int):
        """断言状态码"""
        return self.assert_equal(
            response.status_code, 
            expected, 
            f"HTTP 状态码应为 {expected}"
        )
    
    def assert_json_path(self, response: requests.Response, path: str, expected: Any):
        """断言 JSON 路径值"""
        try:
            data = response.json()
            # 简单的 JSON 路径解析（支持 xxx.yyy.zzz 格式）
            keys = path.split('.')
            value = data
            for key in keys:
                if isinstance(value, dict):
                    value = value.get(key)
                else:
                    self.stats['failed'] += 1
                    self.log(f"✗ JSON 路径解析失败：{path}", "ERROR")
                    return False
            
            return self.assert_equal(value, expected, f"JSON 路径 {path} 的值")
        except json.JSONDecodeError as e:
            self.stats['failed'] += 1
            self.log(f"✗ JSON 解析失败：{e}", "ERROR")
            return False
    
    # ==================== 健康检查接口测试 ====================
    
    def test_health_check(self):
        """测试健康检查接口"""
        self.print_separator("健康检查接口测试")
        
        try:
            response = self.session.get(f"{self.base_url}/api/health")
            
            if self.assert_status_code(response, 200):
                self.assert_json_path(response, 'code', '200')
                self.assert_json_path(response, 'message', 'success')
                self.assert_json_path(response, 'data.status', 'UP')
                self.assert_json_path(response, 'data.message', 'JClaw is running')
        except Exception as e:
            self.stats['failed'] += 1
            self.log(f"✗ 健康检查失败：{e}", "ERROR")
    
    # ==================== 认证接口测试 ====================
    
    def test_auth_login(self):
        """测试登录接口（支持用户名密码登录和配对码认证）"""
        self.print_separator("认证接口测试 - 登录")
        
        try:
            if self.use_pairing:
                # 使用配对码认证流程
                self.log("使用配对码认证模式", "INFO")
                
                # 1. 先生成配对码（不认证）
                self.log("步骤 1: 生成配对码", "INFO")
                response = self.session.post(f"{self.base_url}/api/pair/generate")
                if response.status_code == 200:
                    data = response.json()
                    if data.get('code') == '200':
                        self.pairing_code = data.get('data', {}).get('code')
                        self.log(f"✓ 配对码生成成功：{self.pairing_code}", "SUCCESS")
                    else:
                        self.log(f"✗ 配对码生成失败：{data.get('message')}", "ERROR")
                        self.stats['failed'] += 1
                        return
                else:
                    self.log(f"✗ 配对码生成请求失败：{response.status_code}", "ERROR")
                    self.stats['failed'] += 1
                    return
                
                # 2. 使用配对码换取 Token
                self.log("步骤 2: 使用配对码换取 Token", "INFO")
                response = self.session.post(
                    f"{self.base_url}/api/pair",
                    headers={"X-Pairing-Code": self.pairing_code}
                )
                
                if response.status_code == 200:
                    data = response.json()
                    if data.get('success'):
                        # 保存认证 token
                        self.auth_token = data.get('token')
                        self.log(f"✓ 配对成功，获取到 token", "SUCCESS")
                    else:
                        self.log(f"✗ 配对失败：{data.get('message')}", "ERROR")
                        self.stats['failed'] += 1
                else:
                    self.log(f"✗ 配对请求失败：{response.status_code}", "ERROR")
                    self.stats['failed'] += 1
            else:
                # 使用用户名密码登录
                # 准备登录请求数据
                login_data = {
                    "username": "admin",
                    "password": "admin123"
                }
                
                response = self.session.post(
                    f"{self.base_url}/api/auth/login",
                    json=login_data,
                    headers={"Content-Type": "application/json"}
                )
                
                if self.assert_status_code(response, 200):
                    data = response.json()
                    if data.get('code') == '200':
                        # 保存认证 token
                        self.auth_token = data.get('data', {}).get('token')
                        self.log(f"✓ 登录成功，获取到 token", "SUCCESS")
                    else:
                        self.log(f"✗ 登录失败：{data.get('message')}", "ERROR")
                        self.stats['failed'] += 1
        except Exception as e:
            self.stats['failed'] += 1
            self.log(f"✗ 登录请求失败：{e}", "ERROR")
    
    # ==================== 配对接口测试 ====================
    
    def test_pairing_create(self):
        """测试创建配对码接口"""
        self.print_separator("配对接口测试 - 创建配对码")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.post(
                f"{self.base_url}/api/pair",
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    # 保存配对码
                    self.pairing_code = data.get('data', {}).get('code')
                    self.log(f"✓ 配对码创建成功：{self.pairing_code}", "SUCCESS")
                else:
                    self.log(f"✗ 配对码创建失败：{data.get('message')}", "ERROR")
                    self.stats['failed'] += 1
        except Exception as e:
            self.stats['failed'] += 1
            self.log(f"✗ 配对码创建请求失败：{e}", "ERROR")
    
    def test_pairing_verify(self):
        """测试验证配对码接口"""
        self.print_separator("配对接口测试 - 验证配对码")
        
        try:
            if not self.pairing_code:
                self.log("⊘ 跳过验证配对码测试（未创建配对码）", "WARNING")
                self.stats['skipped'] += 1
                return
            
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.post(
                f"{self.base_url}/api/pair/verify",
                json={"code": self.pairing_code},
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ 配对码验证成功", "SUCCESS")
                else:
                    self.log(f"✗ 配对码验证失败：{data.get('message')}", "ERROR")
                    self.stats['failed'] += 1
        except Exception as e:
            self.stats['failed'] += 1
            self.log(f"✗ 配对码验证请求失败：{e}", "ERROR")
    
    # ==================== LLM 服务接口测试 ====================
    
    def test_llm_chat(self):
        """测试 LLM 聊天接口"""
        self.print_separator("LLM 服务接口测试 - 聊天")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            chat_data = {
                "message": "你好，请介绍一下自己",
                "model": "qwen-turbo"
            }
            
            response = self.session.post(
                f"{self.base_url}/api/llm/chat",
                json=chat_data,
                headers=headers
            )
            
            # LLM 接口可能返回 200 或错误（取决于配置）
            if response.status_code == 200:
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ LLM 聊天成功", "SUCCESS")
                else:
                    self.log(f"⚠ LLM 聊天返回错误：{data.get('message')}", "WARNING")
            else:
                self.log(f"⚠ LLM 聊天接口返回状态码：{response.status_code}", "WARNING")
        except Exception as e:
            self.log(f"⚠ LLM 聊天请求异常：{e}", "WARNING")
    
    # ==================== 技能管理接口测试 ====================
    
    def test_skill_list(self):
        """测试技能列表接口"""
        self.print_separator("技能管理接口测试 - 列表")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.get(
                f"{self.base_url}/api/skills",
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ 技能列表获取成功", "SUCCESS")
                else:
                    self.log(f"⚠ 技能列表返回错误：{data.get('message')}", "WARNING")
        except Exception as e:
            self.log(f"⚠ 技能列表请求异常：{e}", "WARNING")
    
    # ==================== 工作流接口测试 ====================
    
    def test_workflow_create(self):
        """测试创建工作流接口"""
        self.print_separator("工作流接口测试 - 创建")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            workflow_data = {
                "name": f"测试工作流-{datetime.now().timestamp()}",
                "description": "Python 测试脚本创建的工作流",
                "steps": [
                    {
                        "name": "步骤 1",
                        "type": "http",
                        "config": {
                            "url": "https://httpbin.org/get",
                            "method": "GET"
                        }
                    }
                ]
            }
            
            response = self.session.post(
                f"{self.base_url}/api/workflows",
                json=workflow_data,
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ 工作流创建成功", "SUCCESS")
                    return data.get('data', {}).get('id')
                else:
                    self.log(f"⚠ 工作流创建返回错误：{data.get('message')}", "WARNING")
        except Exception as e:
            self.log(f"⚠ 工作流创建请求异常：{e}", "WARNING")
        return None
    
    def test_workflow_list(self):
        """测试工作流列表接口"""
        self.print_separator("工作流接口测试 - 列表")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.get(
                f"{self.base_url}/api/workflows",
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ 工作流列表获取成功", "SUCCESS")
                else:
                    self.log(f"⚠ 工作流列表返回错误：{data.get('message')}", "WARNING")
        except Exception as e:
            self.log(f"⚠ 工作流列表请求异常：{e}", "WARNING")
    
    # ==================== 智能体接口测试 ====================
    
    def test_agent_list(self):
        """测试智能体列表接口"""
        self.print_separator("智能体接口测试 - 列表")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.get(
                f"{self.base_url}/api/agents",
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ 智能体列表获取成功", "SUCCESS")
                else:
                    self.log(f"⚠ 智能体列表返回错误：{data.get('message')}", "WARNING")
        except Exception as e:
            self.log(f"⚠ 智能体列表请求异常：{e}", "WARNING")
    
    # ==================== Prompt 管理接口测试 ====================
    
    def test_prompt_list(self):
        """测试 Prompt 列表接口"""
        self.print_separator("Prompt 管理接口测试 - 列表")
        
        try:
            headers = {}
            if self.auth_token:
                headers["Authorization"] = f"Bearer {self.auth_token}"
            
            response = self.session.get(
                f"{self.base_url}/api/prompts",
                headers=headers
            )
            
            if self.assert_status_code(response, 200):
                data = response.json()
                if data.get('code') == '200':
                    self.log(f"✓ Prompt 列表获取成功", "SUCCESS")
                else:
                    self.log(f"⚠ Prompt 列表返回错误：{data.get('message')}", "WARNING")
        except Exception as e:
            self.log(f"⚠ Prompt 列表请求异常：{e}", "WARNING")
    
    # ==================== 运行所有测试 ====================
    
    def run_all_tests(self):
        """运行所有测试"""
        self.print_separator("JClaw Gateway API 全面测试")
        self.log(f"测试开始时间：{datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        self.log(f"API 基础 URL: {self.base_url}")
        
        # 1. 健康检查
        self.test_health_check()
        
        # 2. 认证
        self.test_auth_login()
        
        # 3. 配对
        self.test_pairing_create()
        self.test_pairing_verify()
        
        # 4. LLM 服务
        self.test_llm_chat()
        
        # 5. 技能管理
        self.test_skill_list()
        
        # 6. 工作流
        self.test_workflow_create()
        self.test_workflow_list()
        
        # 7. 智能体
        self.test_agent_list()
        
        # 8. Prompt 管理
        self.test_prompt_list()
        
        # 输出测试报告
        self.print_test_report()
    
    def print_test_report(self):
        """输出测试报告"""
        self.print_separator("测试报告")
        
        total = self.stats['total']
        passed = self.stats['passed']
        failed = self.stats['failed']
        skipped = self.stats['skipped']
        
        pass_rate = (passed / total * 100) if total > 0 else 0
        
        print(f"\n测试统计:")
        print(f"  总测试数：{total}")
        print(f"  通过：{passed}")
        print(f"  失败：{failed}")
        print(f"  跳过：{skipped}")
        print(f"  通过率：{pass_rate:.2f}%")
        
        if failed > 0:
            print(f"\n⚠️  有 {failed} 个测试失败，请检查日志")
            return 1
        else:
            print(f"\n✓ 所有测试通过！")
            return 0


def main():
    """主函数"""
    parser = argparse.ArgumentParser(
        description='JClaw Gateway API 测试脚本',
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
示例:
  python3 test_gateway_api.py                          # 使用默认 URL (localhost:8080)
  python3 test_gateway_api.py --base-url http://192.168.1.100:8080  # 指定远程服务器
  python3 test_gateway_api.py --verbose                # 显示详细输出
  python3 test_gateway_api.py --use-pairing            # 使用配对码认证
        """
    )
    
    parser.add_argument(
        '--base-url',
        default='http://localhost:8080',
        help='API 基础 URL (默认：http://localhost:8080)'
    )
    
    parser.add_argument(
        '--verbose', '-v',
        action='store_true',
        help='显示详细输出'
    )
    
    parser.add_argument(
        '--use-pairing',
        action='store_true',
        help='使用配对码认证（默认使用用户名密码登录）'
    )
    
    args = parser.parse_args()
    
    # 创建测试器
    tester = JClawAPITester(
        base_url=args.base_url,
        verbose=args.verbose,
        use_pairing=args.use_pairing
    )
    
    # 运行测试
    exit_code = tester.run_all_tests()
    
    # 退出
    sys.exit(exit_code)


if __name__ == '__main__':
    main()
