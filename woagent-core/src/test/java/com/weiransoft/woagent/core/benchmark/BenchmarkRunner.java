package com.weiransoft.woagent.core.benchmark;

import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.io.File;
import java.io.IOException;

/**
 * JMH 基准测试运行器
 *
 * 运行所有基准测试并生成报告：
 * - target/jmh-results/benchmark-results.json
 *
 * 使用方式：
 *   mvn test-compile
 *   java -cp "target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout)" com.weiransoft.woagent.core.benchmark.BenchmarkRunner
 */
public class BenchmarkRunner {

    public static void main(String[] args) throws RunnerException, IOException {
        // 创建结果目录
        File resultsDir = new File("target/jmh-results");
        if (!resultsDir.exists()) {
            resultsDir.mkdirs();
        }

        // 快速模式：每个基准 1-2 秒
        // 完整模式：每个基准 3-5 秒
        boolean quick = args.length > 0 && args[0].equals("quick");
        int warmupIterations = quick ? 1 : 3;
        int measurementIterations = quick ? 2 : 5;
        int warmupTime = quick ? 1 : 3;
        int measurementTime = quick ? 1 : 5;
        int forks = quick ? 1 : 2;

        System.out.println("=== WoAgent JMH 基准测试 ===");
        System.out.println("模式: " + (quick ? "快速" : "完整"));
        System.out.println("预热: " + warmupIterations + " 轮 x " + warmupTime + "s");
        System.out.println("测量: " + measurementIterations + " 轮 x " + measurementTime + "s");
        System.out.println("Fork: " + forks);
        System.out.println();

        Options options = new OptionsBuilder()
                // 包含所有 benchmark 类
                .include("com.weiransoft.woagent.core.benchmark.CacheBenchmark")
                .include("com.weiransoft.woagent.core.benchmark.ContextBenchmark")
                .include("com.weiransoft.woagent.core.benchmark.ResilienceBenchmark")
                .include("com.weiransoft.woagent.core.benchmark.LLMBenchmark")
                .include("com.weiransoft.woagent.core.benchmark.QueryPathBenchmark")
                .warmupIterations(warmupIterations)
                .measurementIterations(measurementIterations)
                .warmupTime(org.openjdk.jmh.runner.options.TimeValue.seconds(warmupTime))
                .measurementTime(org.openjdk.jmh.runner.options.TimeValue.seconds(measurementTime))
                .forks(forks)
                .resultFormat(ResultFormatType.JSON)
                .result("target/jmh-results/benchmark-results.json")
                .build();

        new Runner(options).run();

        System.out.println();
        System.out.println("=== 基准测试完成 ===");
        System.out.println("报告位置: target/jmh-results/benchmark-results.json");
    }
}
