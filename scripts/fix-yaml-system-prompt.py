#!/usr/bin/env python3
"""
修复 YAML 文件中缺少 system-prompt: | 的问题
在所有 `        # xxx角色定义` 前面添加 `      system-prompt: |`
"""

import re
from pathlib import Path

def fix_yaml(file_path: str):
    """修复 YAML 文件中缺少 system-prompt 的问题"""
    print(f"开始修复: {file_path}")
    
    with open(file_path, 'r', encoding='utf-8') as f:
        lines = f.readlines()
    
    fixed_lines = []
    fix_count = 0
    
    for i, line in enumerate(lines):
        # 检查是否是 `        # xxx角色定义` 模式（8个空格缩进）
        if re.match(r'^        # .+角色定义', line):
            # 检查前一行是否已经有 system-prompt: |
            if fixed_lines and 'system-prompt: |' in fixed_lines[-1]:
                # 已经有 system-prompt，不需要修复
                fixed_lines.append(line)
            else:
                # 需要添加 system-prompt: |
                fixed_lines.append('      system-prompt: |\n')
                fixed_lines.append(line)
                fix_count += 1
                print(f"  在第 {i+1} 行前添加 system-prompt: |")
        else:
            fixed_lines.append(line)
    
    # 写回文件
    with open(file_path, 'w', encoding='utf-8') as f:
        f.writelines(fixed_lines)
    
    print(f"修复完成！共修复 {fix_count} 处")
    return fix_count

if __name__ == '__main__':
    yaml_file = Path('/Users/wangwei/claw/WoAgent/woagent-app/src/main/resources/builtin-agent-templates.yml')
    fix_yaml(str(yaml_file))
