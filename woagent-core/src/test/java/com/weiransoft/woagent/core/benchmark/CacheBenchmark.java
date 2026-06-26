package com.weiransoft.woagent.core.benchmark;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;

import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 缓存微基准测试
 *
 * 对比不同缓存实现的性能：
 * - ConcurrentHashMap：无锁并发
 * - HashMap：单线程参考
 *
 * 运行方式：
 *   mvn test-compile
 *   java -cp target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout) org.openjdk.jmh.Main CacheBenchmark
 *
 * 报告输出：
 *   target/jmh-results/cache-benchmark.json
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class CacheBenchmark {

    @Param({"1000", "10000", "100000"})
    private int cacheSize;

    @Param({"1", "4", "8"})
    private int threads;

    private ConcurrentHashMap<String, String> concurrentCache;
    private HashMap<String, String> hashCache;

    @Setup(Level.Trial)
    public void setup() {
        concurrentCache = new ConcurrentHashMap<>(cacheSize);
        hashCache = new HashMap<>(cacheSize);
        // 预热缓存，模拟热点数据
        for (int i = 0; i < cacheSize / 2; i++) {
            String key = "key-" + i;
            String value = "value-" + i;
            concurrentCache.put(key, value);
            hashCache.put(key, value);
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        concurrentCache.clear();
        hashCache.clear();
    }

    @Benchmark
    @Threads(1)
    public String concurrentHashMap_SingleGet() {
        int idx = (int) (Math.random() * cacheSize);
        return concurrentCache.get("key-" + idx);
    }

    @Benchmark
    @Threads(4)
    public String concurrentHashMap_MultiGet() {
        int idx = (int) (Math.random() * cacheSize);
        return concurrentCache.get("key-" + idx);
    }

    @Benchmark
    @Threads(8)
    public String concurrentHashMap_HighConcurrencyGet() {
        int idx = (int) (Math.random() * cacheSize);
        return concurrentCache.get("key-" + idx);
    }

    @Benchmark
    @Threads(1)
    public String concurrentHashMap_SinglePut() {
        int idx = (int) (Math.random() * cacheSize);
        return concurrentCache.put("key-" + idx, "value-" + System.nanoTime());
    }

    @Benchmark
    @Threads(4)
    public void concurrentHashMap_MultiPut() {
        int idx = (int) (Math.random() * cacheSize);
        concurrentCache.put("key-" + idx, "value-" + System.nanoTime());
    }

    @Benchmark
    @Threads(1)
    public String concurrentHashMap_MixedReadWrite() {
        int idx = (int) (Math.random() * cacheSize);
        if (idx % 2 == 0) {
            return concurrentCache.get("key-" + idx);
        } else {
            return concurrentCache.put("key-" + idx, "value-" + System.nanoTime());
        }
    }

    @Benchmark
    @Threads(1)
    public String hashMap_SingleGet() {
        int idx = (int) (Math.random() * cacheSize);
        return hashCache.get("key-" + idx);
    }
}
