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
import org.openjdk.jmh.annotations.Warmup;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 上下文构建微基准测试
 *
 * 模拟多轮对话的上下文构建过程：
 * - 字符串拼接 vs StringBuilder vs ArrayList
 *
 * 这是 ContextManager.buildContext 的关键路径基准。
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class ContextBenchmark {

    @Param({"10", "50", "100"})
    private int messageCount;

    private List<String> messages;

    @Setup(Level.Trial)
    public void setup() {
        messages = new ArrayList<>(messageCount);
        for (int i = 0; i < messageCount; i++) {
            messages.add("Message " + i + ": 这是一条测试消息，用于评估上下文构建性能。" +
                    "我们需要在多轮对话中保持历史消息，并按需构建发送给 LLM 的完整上下文。");
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        messages.clear();
    }

    @Benchmark
    public String stringConcat_BuildContext() {
        String result = "";
        for (String msg : messages) {
            result = result + msg + "\n";
        }
        return result;
    }

    @Benchmark
    public String stringBuilder_BuildContext() {
        StringBuilder sb = new StringBuilder(messageCount * 100);
        for (String msg : messages) {
            sb.append(msg).append("\n");
        }
        return sb.toString();
    }

    @Benchmark
    public String stringJoin_BuildContext() {
        return String.join("\n", messages);
    }

    @Benchmark
    public int tokenEstimation() {
        int totalChars = 0;
        for (String msg : messages) {
            totalChars += msg.length();
        }
        // 简单估算：英文 4 字符 = 1 token
        return totalChars / 4;
    }

    @Benchmark
    public int contextTruncation() {
        int maxLength = 4000;
        int currentLength = 0;
        int keptMessages = 0;
        for (String msg : messages) {
            if (currentLength + msg.length() > maxLength) {
                break;
            }
            currentLength += msg.length();
            keptMessages++;
        }
        return keptMessages;
    }
}
