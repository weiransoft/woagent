#!/usr/bin/env python3
"""
YAML 到 JSON 转换脚本
将 builtin-agent-templates.yml 转换为 builtin-agent-templates.json
确保数据完全同步，包含所有 78 个模板和 soul 字段
"""

import yaml
import json
import sys
from pathlib import Path

def convert_yaml_to_json(yaml_file: str, json_file: str):
    """
    将 YAML 模板文件转换为 JSON 格式
    
    Args:
        yaml_file: YAML 文件路径
        json_file: JSON 文件路径
    """
    print(f"开始转换: {yaml_file} -> {json_file}")
    
    # 读取 YAML 文件
    with open(yaml_file, 'r', encoding='utf-8') as f:
        yaml_data = yaml.safe_load(f)
    
    # 提取模板数据
    builtin_templates = yaml_data.get('builtin-agent-templates', {})
    
    # 转换模板结构
    json_templates = []
    template_count = 0
    
    # 遍历所有分类
    for category_name, category_data in builtin_templates.items():
        if category_name in ['version', 'description']:
            continue
            
        if not isinstance(category_data, dict):
            continue
        
        # 遍历分类下的所有模板
        for template_key, template_data in category_data.items():
            if not isinstance(template_data, dict):
                continue
            
            # 构建 JSON 模板对象
            json_template = convert_template(template_data, category_name, template_key)
            json_templates.append(json_template)
            template_count += 1
    
    # 写入 JSON 文件
    with open(json_file, 'w', encoding='utf-8') as f:
        json.dump(json_templates, f, ensure_ascii=False, indent=2)
    
    print(f"转换完成！共转换 {template_count} 个模板")
    return template_count

def convert_template(template_data: dict, category: str, template_key: str) -> dict:
    """
    转换单个模板从 YAML 结构到 JSON 结构
    
    Args:
        template_data: YAML 模板数据
        category: 分类名称
        template_key: 模板键名
    
    Returns:
        JSON 格式的模板字典
    """
    # 生成 ID
    template_type = template_data.get('type', f"{category}/{template_key}")
    template_id = f"builtin_{template_type.replace('/', '_')}"
    
    # 转换 capabilities 列表为 JSON 字符串
    capabilities = template_data.get('capabilities', [])
    capabilities_json = json.dumps(capabilities, ensure_ascii=False)
    
    # 转换 available-tools 列表为 JSON 字符串
    available_tools = template_data.get('available-tools', [])
    available_tools_json = json.dumps(available_tools, ensure_ascii=False)
    
    # 转换 constraints 列表为 JSON 字符串
    constraints = template_data.get('constraints', [])
    constraints_json = json.dumps(constraints, ensure_ascii=False)
    
    # 转换 soul 对象为 JSON 字符串
    soul = template_data.get('soul', {})
    soul_json = json.dumps(soul, ensure_ascii=False) if soul else None
    
    # 获取 system-prompt
    system_prompt = template_data.get('system-prompt', '')
    
    # 构建 JSON 模板
    json_template = {
        "id": template_id,
        "name": template_data.get('role', template_key),
        "type": template_type,
        "role": template_data.get('role', template_key),
        "description": template_data.get('description', ''),
        "category": category,
        "specialty": template_data.get('specialty', ''),
        "capabilities": capabilities_json,
        "systemPrompt": system_prompt,
        "availableTools": available_tools_json,
        "constraints": constraints_json,
        "soul": soul_json,
        "isBuiltin": True,
        "status": True,
        "version": "1.0",
        "usageCount": 0,
        "tags": json.dumps([category, template_key], ensure_ascii=False)
    }
    
    return json_template

def main():
    """主函数"""
    # 获取项目根目录（脚本在 scripts/ 目录下）
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    resources_dir = project_root / 'woagent-app' / 'src' / 'main' / 'resources'
    
    yaml_file = resources_dir / 'builtin-agent-templates.yml'
    json_file = resources_dir / 'builtin-agent-templates.json'
    
    # 检查 YAML 文件是否存在
    if not yaml_file.exists():
        print(f"错误: YAML 文件不存在: {yaml_file}")
        sys.exit(1)
    
    # 执行转换
    try:
        count = convert_yaml_to_json(str(yaml_file), str(json_file))
        if count == 0:
            print("警告: 未转换任何模板")
            sys.exit(1)
        print(f"成功转换 {count} 个模板")
    except Exception as e:
        print(f"转换失败: {e}")
        import traceback
        traceback.print_exc()
        sys.exit(1)

if __name__ == '__main__':
    main()
