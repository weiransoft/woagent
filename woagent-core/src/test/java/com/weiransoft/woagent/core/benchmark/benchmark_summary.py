#!/usr/bin/env python3
"""
JMH 基准测试结果解析与汇总脚本
读取 target/jmh-results/benchmark-results.json 并生成可读汇总。
"""
import json
import os
import sys
from collections import defaultdict

def main():
    results_path = "woagent-core/target/jmh-results/benchmark-results.json"
    if not os.path.exists(results_path):
        print(f"未找到结果文件: {results_path}")
        sys.exit(1)

    with open(results_path) as f:
        data = json.load(f)

    # 按基准类分组
    by_class = defaultdict(list)
    for bench in data:
        full_name = bench.get("benchmark", "")
        # 类名提取
        parts = full_name.split(".")
        class_name = parts[-2] if len(parts) >= 2 else "Unknown"
        method_name = parts[-1] if parts else "Unknown"

        score = bench.get("primaryMetric", {}).get("score", 0)
        score_unit = bench.get("primaryMetric", {}).get("scoreUnit", "")
        score_error = bench.get("primaryMetric", {}).get("scoreError", 0)
        params = bench.get("params", {})

        by_class[class_name].append({
            "method": method_name,
            "params": params,
            "score": score,
            "unit": score_unit,
            "error": score_error,
        })

    # 输出汇总
    print("=" * 80)
    print("WoAgent JMH 基准测试结果汇总")
    print("=" * 80)

    for class_name in sorted(by_class.keys()):
        items = by_class[class_name]
        print(f"\n{'=' * 80}")
        print(f"  类别: {class_name}")
        print(f"{'=' * 80}")
        print(f"  {'方法':<45} {'参数':<30} {'分数':>12} {'单位':<10}")
        print(f"  {'-'*45} {'-'*30} {'-'*12} {'-'*10}")
        for item in sorted(items, key=lambda x: (x["method"], str(x["params"]))):
            method = item["method"][:43]
            params = str(item["params"])[:28] if item["params"] else "-"
            print(f"  {method:<45} {params:<30} {item['score']:>10.3f} {item['unit']:<10}")

    # 关键性能指标总结
    print(f"\n{'=' * 80}")
    print("  关键性能指标摘要")
    print(f"{'=' * 80}")

    # 1. 缓存性能
    cache_items = by_class.get("CacheBenchmark", [])
    print("\n[1] 缓存性能对比")
    print("-" * 60)
    for item in cache_items:
        if "SingleGet" in item["method"] or "HighConcurrency" in item["method"]:
            if "concurrentHashMap" in item["method"]:
                print(f"  ConcurrentHashMap {item['method']:35s} {item['params']}: {item['score']:.3f} {item['unit']}")
            elif "hashMap" in item["method"]:
                print(f"  HashMap          {item['method']:35s} {item['params']}: {item['score']:.3f} {item['unit']}")

    # 2. 上下文构建
    ctx_items = by_class.get("ContextBenchmark", [])
    print("\n[2] 上下文构建性能")
    print("-" * 60)
    for item in ctx_items:
        if "BuildContext" in item["method"]:
            print(f"  {item['method']:35s} {item['params']}: {item['score']:.3f} {item['unit']}")

    # 3. 弹性保护开销
    res_items = by_class.get("ResilienceBenchmark", [])
    print("\n[3] Resilience4j 弹性保护开销")
    print("-" * 60)
    for item in res_items:
        print(f"  {item['method']:35s} -: {item['score']:.3f} {item['unit']}")

    # 4. LLM 调用
    llm_items = by_class.get("LLMBenchmark", [])
    print("\n[4] LLM 调用路径")
    print("-" * 60)
    for item in llm_items:
        print(f"  {item['method']:35s} {item['params']}: {item['score']:.3f} {item['unit']}")

    # 5. 查询路径
    qry_items = by_class.get("QueryPathBenchmark", [])
    print("\n[5] 查询路径性能")
    print("-" * 60)
    for item in qry_items:
        print(f"  {item['method']:35s} {item['params']}: {item['score']:.3f} {item['unit']}")

    print(f"\n{'=' * 80}")
    print("  总结")
    print(f"{'=' * 80}")
    print(f"  基准类别: {len(by_class)}")
    total_benchmarks = sum(len(items) for items in by_class.values())
    print(f"  总基准数: {total_benchmarks}")
    print(f"  报告文件: {results_path}")
    print(f"  报告大小: {os.path.getsize(results_path) / 1024:.1f} KB")

if __name__ == "__main__":
    main()
