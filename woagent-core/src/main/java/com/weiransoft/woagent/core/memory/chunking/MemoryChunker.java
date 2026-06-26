package com.weiransoft.woagent.core.memory.chunking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.*;

/**
 * 记忆分块器
 * 处理长文本的分块存储
 *
 * 根据记忆模块 PRD：
 * - 支持多种分块策略
 * - 支持重叠分块
 * - 支持自定义分块大小
 * - 提供分块元数据
 */
@Component
public class MemoryChunker {

    private static final Logger logger = LoggerFactory.getLogger(MemoryChunker.class);

    /**
     * 分块策略类型
     */
    public enum ChunkingStrategy {
        /**
         * 固定大小分块
         */
        FIXED_SIZE("固定大小", "按固定字符数分块"),

        /**
         * 句子分块
         */
        SENTENCE("句子", "按句子边界分块"),

        /**
         * 段落分块
         */
        PARAGRAPH("段落", "按段落分块"),

        /**
         * 递归分块
         */
        RECURSIVE("递归", "递归分块直到满足大小"),

        /**
         * 标记分块
         */
        DELIMITER("标记", "按指定分隔符分块");

        private final String displayName;
        private final String description;

        ChunkingStrategy(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 文本块
     */
    public static class TextChunk implements Serializable {
        private final String chunkId;
        private final String content;
        private final int startIndex;
        private final int endIndex;
        private final int chunkIndex;
        private final int totalChunks;
        private final Map<String, Object> metadata;

        public TextChunk(String content, int startIndex, int endIndex, int chunkIndex, int totalChunks) {
            this.chunkId = UUID.randomUUID().toString();
            this.content = content;
            this.startIndex = startIndex;
            this.endIndex = endIndex;
            this.chunkIndex = chunkIndex;
            this.totalChunks = totalChunks;
            this.metadata = new HashMap<>();
        }

        public String getChunkId() {
            return chunkId;
        }

        public String getContent() {
            return content;
        }

        public int getStartIndex() {
            return startIndex;
        }

        public int getEndIndex() {
            return endIndex;
        }

        public int getChunkIndex() {
            return chunkIndex;
        }

        public int getTotalChunks() {
            return totalChunks;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }

        public int getLength() {
            return content.length();
        }
        
        /**
         * 获取文本内容
         * @return 文本内容
         */
        public String getText() {
            return content;
        }
    }

    /**
     * 分块结果
     */
    public static class ChunkingResult implements Serializable {
        private final String originalText;
        private final List<TextChunk> chunks;
        private final ChunkingStrategy strategy;
        private final long processingTimeMs;

        public ChunkingResult(String originalText, List<TextChunk> chunks, ChunkingStrategy strategy, long processingTimeMs) {
            this.originalText = originalText;
            this.chunks = chunks;
            this.strategy = strategy;
            this.processingTimeMs = processingTimeMs;
        }

        public String getOriginalText() {
            return originalText;
        }

        public List<TextChunk> getChunks() {
            return chunks;
        }

        public ChunkingStrategy getStrategy() {
            return strategy;
        }

        public long getProcessingTimeMs() {
            return processingTimeMs;
        }

        public int getChunkCount() {
            return chunks.size();
        }

        public int getTotalCharacters() {
            return chunks.stream().mapToInt(TextChunk::getLength).sum();
        }
    }

    /**
     * 分块配置
     */
    public static class ChunkingConfig {
        private int chunkSize = 1000;
        private int overlap = 100;
        private boolean preserveStructure = true;
        private String delimiter = "\n\n";
        private int minChunkSize = 100;

        public int getChunkSize() {
            return chunkSize;
        }

        public ChunkingConfig setChunkSize(int chunkSize) {
            this.chunkSize = chunkSize;
            return this;
        }

        public int getOverlap() {
            return overlap;
        }

        public ChunkingConfig setOverlap(int overlap) {
            this.overlap = overlap;
            return this;
        }

        public boolean isPreserveStructure() {
            return preserveStructure;
        }

        public ChunkingConfig setPreserveStructure(boolean preserveStructure) {
            this.preserveStructure = preserveStructure;
            return this;
        }

        public String getDelimiter() {
            return delimiter;
        }

        public ChunkingConfig setDelimiter(String delimiter) {
            this.delimiter = delimiter;
            return this;
        }

        public int getMinChunkSize() {
            return minChunkSize;
        }

        public ChunkingConfig setMinChunkSize(int minChunkSize) {
            this.minChunkSize = minChunkSize;
            return this;
        }
    }

    private ChunkingConfig config;

    public MemoryChunker() {
        this.config = new ChunkingConfig();
    }

    public MemoryChunker(ChunkingConfig config) {
        this.config = config;
    }

    /**
     * 分块文本
     *
     * @param text 原始文本
     * @param strategy 分块策略
     * @return 分块结果
     */
    public ChunkingResult chunk(String text, ChunkingStrategy strategy) {
        long startTime = System.currentTimeMillis();

        if (text == null || text.isEmpty()) {
            return new ChunkingResult(text, new ArrayList<>(), strategy, 0);
        }

        List<TextChunk> chunks;
        switch (strategy) {
            case FIXED_SIZE:
                chunks = chunkByFixedSize(text);
                break;
            case SENTENCE:
                chunks = chunkBySentence(text);
                break;
            case PARAGRAPH:
                chunks = chunkByParagraph(text);
                break;
            case RECURSIVE:
                chunks = chunkRecursively(text);
                break;
            case DELIMITER:
                chunks = chunkByDelimiter(text);
                break;
            default:
                chunks = chunkByFixedSize(text);
        }

        long processingTime = System.currentTimeMillis() - startTime;
        logger.debug("文本分块完成: {} 个块, 耗时: {}ms", chunks.size(), processingTime);

        return new ChunkingResult(text, chunks, strategy, processingTime);
    }

    /**
     * 固定大小分块
     */
    private List<TextChunk> chunkByFixedSize(String text) {
        List<TextChunk> chunks = new ArrayList<>();
        int textLength = text.length();
        int chunkSize = config.getChunkSize();
        int overlap = config.getOverlap();
        int index = 0;
        int chunkIndex = 0;

        while (index < textLength) {
            int end = Math.min(index + chunkSize, textLength);
            String chunkContent = text.substring(index, end);

            TextChunk chunk = new TextChunk(chunkContent, index, end, chunkIndex, 0);
            chunks.add(chunk);
            chunkIndex++;

            if (end == textLength) {
                break;
            }
            
            // Move index forward by chunkSize - overlap
            // Ensure we move at least 1 char forward to avoid infinite loop
            int step = Math.max(1, chunkSize - overlap);
            index += step;
        }

        int totalChunks = chunks.size();
        for (TextChunk chunk : chunks) {
            chunk.addMetadata("totalChunks", totalChunks);
        }

        return chunks;
    }

    /**
     * 按句子分块
     */
    private List<TextChunk> chunkBySentence(String text) {
        List<TextChunk> chunks = new ArrayList<>();
        List<String> sentences = splitIntoSentences(text);

        if (sentences.isEmpty()) {
            return chunks;
        }

        int startIndex = 0;
        int chunkIndex = 0;

        for (String sentence : sentences) {
            int sentenceStart = text.indexOf(sentence, startIndex);
            if (sentenceStart < 0) {
                sentenceStart = startIndex;
            }
            int sentenceEnd = sentenceStart + sentence.length();

            TextChunk chunk = new TextChunk(sentence, sentenceStart, sentenceEnd, chunkIndex, 0);
            chunks.add(chunk);
            chunkIndex++;

            startIndex = sentenceEnd;
        }

        int totalChunks = chunks.size();
        for (TextChunk chunk : chunks) {
            chunk.addMetadata("totalChunks", totalChunks);
        }

        return chunks;
    }

    /**
     * 分割成句子
     */
    private List<String> splitIntoSentences(String text) {
        List<String> sentences = new ArrayList<>();
        String[] parts = text.split("(?<=[.!?。！？])\\s*");
        for (String part : parts) {
            if (!part.trim().isEmpty()) {
                sentences.add(part);
            }
        }
        return sentences;
    }

    /**
     * 按段落分块
     */
    private List<TextChunk> chunkByParagraph(String text) {
        List<TextChunk> chunks = new ArrayList<>();
        String[] paragraphs = text.split(config.getDelimiter());

        int startIndex = 0;
        int chunkIndex = 0;

        for (String paragraph : paragraphs) {
            if (paragraph.trim().isEmpty()) continue;

            int paragraphStart = text.indexOf(paragraph, startIndex);
            if (paragraphStart < 0) {
                paragraphStart = startIndex;
            }
            int paragraphEnd = paragraphStart + paragraph.length();

            TextChunk chunk = new TextChunk(paragraph.trim(), paragraphStart, paragraphEnd, chunkIndex, 0);
            chunks.add(chunk);
            chunkIndex++;

            startIndex = paragraphEnd + config.getDelimiter().length();
        }

        int totalChunks = chunks.size();
        for (TextChunk chunk : chunks) {
            chunk.addMetadata("totalChunks", totalChunks);
        }

        return chunks;
    }

    /**
     * 递归分块
     */
    private List<TextChunk> chunkRecursively(String text) {
        List<TextChunk> chunks = new ArrayList<>();
        recursiveChunk(text, 0, chunks);
        return chunks;
    }

    private void recursiveChunk(String text, int startIndex, List<TextChunk> chunks) {
        if (text.length() <= config.getChunkSize()) {
            int chunkIndex = chunks.size();
            TextChunk chunk = new TextChunk(text, startIndex, startIndex + text.length(), chunkIndex, 0);
            chunks.add(chunk);
            return;
        }

        int splitPoint = findBestSplitPoint(text);

        String firstPart = text.substring(0, splitPoint);
        String secondPart = text.substring(splitPoint);

        recursiveChunk(firstPart, startIndex, chunks);
        recursiveChunk(secondPart, startIndex + splitPoint, chunks);
    }

    /**
     * 查找最佳分割点
     */
    private int findBestSplitPoint(String text) {
        int chunkSize = config.getChunkSize();
        String[] markers = {"\n\n", "\n", ". ", ", ", " "};

        for (String marker : markers) {
            int searchEnd = Math.min(chunkSize, text.length());
            int lastMarker = text.lastIndexOf(marker, searchEnd);

            if (lastMarker > config.getMinChunkSize()) {
                return lastMarker + marker.length();
            }
        }

        return chunkSize;
    }

    /**
     * 按分隔符分块
     */
    private List<TextChunk> chunkByDelimiter(String text) {
        List<TextChunk> chunks = new ArrayList<>();
        String delimiter = config.getDelimiter();
        if (delimiter == null || delimiter.isEmpty()) {
            TextChunk chunk = new TextChunk(text, 0, text.length(), 0, 0);
            chunks.add(chunk);
            return chunks;
        }

        // 转义分隔符，因为 split 方法的参数是正则表达式
        String escapedDelimiter = delimiter.replaceAll("([\\\\\\[\\](){}*+?|^$.\\\\\\\\])", "\\\\$1");
        String[] parts = text.split(escapedDelimiter);
        int startIndex = 0;
        int chunkIndex = 0;

        for (String part : parts) {
            if (part.trim().isEmpty()) continue;

            int partStart = text.indexOf(part, startIndex);
            if (partStart < 0) {
                partStart = startIndex;
            }
            int partEnd = partStart + part.length();

            TextChunk chunk = new TextChunk(part.trim(), partStart, partEnd, chunkIndex, 0);
            chunks.add(chunk);
            chunkIndex++;

            startIndex = partEnd + delimiter.length();
        }

        int totalChunks = chunks.size();
        for (TextChunk chunk : chunks) {
            chunk.addMetadata("totalChunks", totalChunks);
        }

        return chunks;
    }

    /**
     * 合并块
     *
     * @param chunks 文本块列表
     * @return 合并后的文本
     */
    public String mergeChunks(List<TextChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "";
        }

        chunks.sort(Comparator.comparingInt(TextChunk::getStartIndex));

        StringBuilder merged = new StringBuilder();
        for (TextChunk chunk : chunks) {
            merged.append(chunk.getContent());
        }

        return merged.toString();
    }

    /**
     * 智能合并块，处理重叠部分
     *
     * @param chunks 文本块列表
     * @return 合并后的文本
     */
    public String mergeChunksSmart(List<TextChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "";
        }

        chunks.sort(Comparator.comparingInt(TextChunk::getStartIndex));

        StringBuilder merged = new StringBuilder();
        String previousContent = "";

        for (TextChunk chunk : chunks) {
            String currentContent = chunk.getContent();
            
            // 处理重叠部分
            if (!previousContent.isEmpty()) {
                // 查找最大重叠长度
                int maxOverlap = Math.min(previousContent.length(), currentContent.length());
                int overlapLength = 0;
                
                for (int i = maxOverlap; i > 0; i--) {
                    if (previousContent.endsWith(currentContent.substring(0, i))) {
                        overlapLength = i;
                        break;
                    }
                }
                
                // 只添加非重叠部分
                merged.append(currentContent.substring(overlapLength));
            } else {
                merged.append(currentContent);
            }
            
            previousContent = currentContent;
        }

        return merged.toString();
    }

    /**
     * 合并相关块，基于相似度
     *
     * @param chunks 文本块列表
     * @param similarityThreshold 相似度阈值
     * @return 合并后的文本块列表
     */
    public List<TextChunk> mergeRelatedChunks(List<TextChunk> chunks, double similarityThreshold) {
        if (chunks == null || chunks.isEmpty()) {
            return new ArrayList<>();
        }

        List<TextChunk> mergedChunks = new ArrayList<>();
        List<TextChunk> remainingChunks = new ArrayList<>(chunks);

        while (!remainingChunks.isEmpty()) {
            TextChunk current = remainingChunks.remove(0);
            List<TextChunk> relatedChunks = new ArrayList<>();
            relatedChunks.add(current);

            // 查找相关块
            Iterator<TextChunk> iterator = remainingChunks.iterator();
            while (iterator.hasNext()) {
                TextChunk next = iterator.next();
                double similarity = calculateSimilarity(current.getContent(), next.getContent());
                if (similarity >= similarityThreshold) {
                    relatedChunks.add(next);
                    iterator.remove();
                }
            }

            // 合并相关块
            if (relatedChunks.size() > 1) {
                String mergedContent = mergeChunks(relatedChunks);
                int minStart = relatedChunks.stream().mapToInt(TextChunk::getStartIndex).min().orElse(0);
                int maxEnd = relatedChunks.stream().mapToInt(TextChunk::getEndIndex).max().orElse(0);
                TextChunk mergedChunk = new TextChunk(mergedContent, minStart, maxEnd, mergedChunks.size(), 0);
                mergedChunk.addMetadata("mergedFrom", relatedChunks.size());
                mergedChunks.add(mergedChunk);
            } else {
                mergedChunks.add(current);
            }
        }

        return mergedChunks;
    }

    /**
     * 计算两个文本的相似度
     *
     * @param text1 文本1
     * @param text2 文本2
     * @return 相似度（0-1）
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) {
            return 0;
        }

        Set<String> set1 = new HashSet<>(Arrays.asList(text1.split("\\s+")));
        Set<String> set2 = new HashSet<>(Arrays.asList(text2.split("\\s+")));

        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);

        Set<String> union = new HashSet<>(set1);
        union.addAll(set2);

        if (union.isEmpty()) {
            return 0;
        }

        return (double) intersection.size() / union.size();
    }

    /**
     * 设置配置
     */
    public void setConfig(ChunkingConfig config) {
        this.config = config;
    }

    /**
     * 获取配置
     */
    public ChunkingConfig getConfig() {
        return config;
    }
}
