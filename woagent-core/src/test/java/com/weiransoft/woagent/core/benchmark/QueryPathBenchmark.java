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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 查询路径微基准测试
 *
 * 评估典型查询路径的性能开销：
 * - HashMap 查询 vs ConcurrentHashMap 查询
 * - 倒排索引构建与查询
 * - 关键词搜索（精确匹配 vs 子串匹配）
 * - 排序与过滤
 * - 集合操作
 *
 * 运行方式：
 *   mvn test-compile
 *   java -cp target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout) org.openjdk.jmh.Main QueryPathBenchmark
 *
 * 报告输出：
 *   target/jmh-results/query-benchmark.json
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class QueryPathBenchmark {

    @Param({"1000", "10000"})
    private int documentCount;

    @Param({"3", "5", "10"})
    private int keywordsPerDocument;

    @Param({"2", "3"})
    private int queryKeywords;

    private Map<String, Set<String>> invertedIndex;        // 倒排索引：keyword -> docIds
    private Map<String, Map<String, Object>> documentStore; // 文档存储：docId -> doc
    private Map<String, String> hashMap;                    // 单线程 HashMap
    private Map<String, String> concurrentMap;              // 并发 ConcurrentHashMap
    private String[] allKeywords;
    private String[] documentIds;
    private String[] sampleQueries;

    @Setup(Level.Trial)
    public void setup() {
        // 初始化数据
        invertedIndex = new HashMap<>();
        documentStore = new HashMap<>();
        hashMap = new HashMap<>();
        concurrentMap = new ConcurrentHashMap<>();
        documentIds = new String[documentCount];
        allKeywords = new String[500];
        Random random = new Random(42); // 固定随机种子，保证结果可重现

        // 生成关键词词典
        String[] words = {"项目", "会议", "技术", "架构", "性能", "优化", "测试", "部署", "数据库", "缓存",
                          "微服务", "容器", "安全", "监控", "日志", "API", "前端", "后端", "算法", "数据",
                          "开发", "运维", "持续集成", "云原生", "分布式", "高可用", "弹性", "可扩展", "稳定", "高效"};

        // 构建文档集
        for (int i = 0; i < documentCount; i++) {
            String docId = "doc-" + i;
            documentIds[i] = docId;
            String value = "value-" + i;
            hashMap.put(docId, value);
            concurrentMap.put(docId, value);

            // 为每个文档随机选择关键词
            String[] docKeywords = new String[keywordsPerDocument];
            for (int k = 0; k < keywordsPerDocument; k++) {
                String keyword = words[random.nextInt(words.length)];
                docKeywords[k] = keyword;
                invertedIndex.computeIfAbsent(keyword, x -> new HashSet<>()).add(docId);
            }

            Map<String, Object> doc = new HashMap<>();
            doc.put("id", docId);
            doc.put("title", "Title " + i);
            doc.put("content", String.join(" ", docKeywords));
            documentStore.put(docId, doc);
        }

        // 准备查询关键词
        sampleQueries = new String[100];
        for (int i = 0; i < sampleQueries.length; i++) {
            sampleQueries[i] = words[random.nextInt(words.length)];
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        invertedIndex.clear();
        documentStore.clear();
        hashMap.clear();
        concurrentMap.clear();
    }

    /**
     * 基准1：HashMap 单线程点查询
     */
    @Benchmark
    @Threads(1)
    public String hashMap_PointLookup() {
        int idx = (int) (Math.random() * documentCount);
        return hashMap.get(documentIds[idx]);
    }

    /**
     * 基准2：ConcurrentHashMap 单线程点查询
     */
    @Benchmark
    @Threads(1)
    public String concurrentMap_PointLookup() {
        int idx = (int) (Math.random() * documentCount);
        return concurrentMap.get(documentIds[idx]);
    }

    /**
     * 基准3：ConcurrentHashMap 高并发点查询
     */
    @Benchmark
    @Threads(8)
    public String concurrentMap_ConcurrentLookup() {
        int idx = (int) (Math.random() * documentCount);
        return concurrentMap.get(documentIds[idx]);
    }

    /**
     * 基准4：倒排索引 - 单关键词查询
     */
    @Benchmark
    public Set<String> invertedIndex_SingleKeywordQuery() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        return invertedIndex.getOrDefault(keyword, Collections.emptySet());
    }

    /**
     * 基准5：倒排索引 - 多关键词交集查询
     */
    @Benchmark
    public Set<String> invertedIndex_MultiKeywordIntersection() {
        String k1 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        String k2 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        Set<String> s1 = invertedIndex.getOrDefault(k1, Collections.emptySet());
        Set<String> s2 = invertedIndex.getOrDefault(k2, Collections.emptySet());
        // 复制并求交集
        Set<String> result = new HashSet<>(s1);
        result.retainAll(s2);
        return result;
    }

    /**
     * 基准6：倒排索引 - 多关键词并集查询
     */
    @Benchmark
    public Set<String> invertedIndex_MultiKeywordUnion() {
        String k1 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        String k2 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        Set<String> s1 = invertedIndex.getOrDefault(k1, Collections.emptySet());
        Set<String> s2 = invertedIndex.getOrDefault(k2, Collections.emptySet());
        Set<String> result = new HashSet<>(s1);
        result.addAll(s2);
        return result;
    }

    /**
     * 基准7：列表查询 - 关键词子串搜索
     */
    @Benchmark
    public List<String> listScan_KeywordSearch() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        List<String> results = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : documentStore.entrySet()) {
            String content = (String) entry.getValue().get("content");
            if (content != null && content.contains(keyword)) {
                results.add(entry.getKey());
            }
        }
        return results;
    }

    /**
     * 基准8：列表查询 - 关键词匹配前 10 个
     */
    @Benchmark
    public List<String> listScan_KeywordSearchTop10() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        List<String> results = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : documentStore.entrySet()) {
            String content = (String) entry.getValue().get("content");
            if (content != null && content.contains(keyword)) {
                results.add(entry.getKey());
                if (results.size() >= 10) {
                    break;
                }
            }
        }
        return results;
    }

    /**
     * 基准9：过滤 + 排序（按文档ID排序）
     */
    @Benchmark
    public List<String> filterAndSort() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        List<String> results = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : documentStore.entrySet()) {
            String content = (String) entry.getValue().get("content");
            if (content != null && content.contains(keyword)) {
                results.add(entry.getKey());
            }
        }
        Collections.sort(results);
        return results;
    }

    /**
     * 基准10：完整查询管道（倒排索引 + 排序 + Top-N）
     * 模拟真实业务查询
     */
    @Benchmark
    public List<String> fullQueryPipeline() {
        String k1 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        String k2 = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        // 关键词查询（倒排索引）
        Set<String> s1 = invertedIndex.getOrDefault(k1, Collections.emptySet());
        Set<String> s2 = invertedIndex.getOrDefault(k2, Collections.emptySet());
        // 交集
        Set<String> intersection = new HashSet<>(s1);
        intersection.retainAll(s2);
        // 排序
        List<String> sorted = new ArrayList<>(intersection);
        Collections.sort(sorted);
        // Top 10
        return sorted.subList(0, Math.min(10, sorted.size()));
    }

    /**
     * 基准11：数组二分搜索
     */
    @Benchmark
    public int binarySearch_SortedArray() {
        int target = (int) (Math.random() * documentCount);
        int[] sorted = new int[documentCount];
        for (int i = 0; i < documentCount; i++) {
            sorted[i] = i;
        }
        return Arrays.binarySearch(sorted, target);
    }

    /**
     * 基准12：集合大小判断（Hot Path 优化）
     */
    @Benchmark
    public boolean checkSetSize() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        Set<String> s = invertedIndex.get(keyword);
        return s != null && !s.isEmpty();
    }

    /**
     * 基准13：字符串前缀匹配
     */
    @Benchmark
    public boolean stringPrefixMatch() {
        int idx = (int) (Math.random() * documentCount);
        return documentIds[idx].startsWith("doc-");
    }

    /**
     * 基准14：字符串去小写比较
     */
    @Benchmark
    public boolean stringIgnoreCaseMatch() {
        String keyword = sampleQueries[(int) (Math.random() * sampleQueries.length)];
        return keyword.toLowerCase(Locale.ROOT).equals("项目");
    }
}
