package com.weiransoft.woagent.core.trie;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Trie 树实现
 * 用于高效的关键词匹配和搜索
 * 
 * 功能特性：
 * - 快速插入关键词
 * - 快速查找匹配的关键词
 * - 支持前缀搜索
 * - 支持存储关联数据
 * 
 * 性能优势：
 * - 插入时间复杂度：O(m)，m 为关键词长度
 * - 查找时间复杂度：O(m)，m 为关键词长度
 * - 空间复杂度：O(n*m)，n 为关键词数量，m 为平均关键词长度
 * 
 * 使用场景：
 * - 情感自适应关键词匹配
 * - 记忆印记关键词搜索
 * - 行为模式触发关键词匹配
 * 
 * 示例：
 * <pre>
 * Trie trie = new Trie();
 * 
 * // 插入关键词
 * trie.insert("开心", "happy");
 * trie.insert("快乐", "happy");
 * trie.insert("悲伤", "sad");
 * 
 * // 查找匹配的关键词
 * List<MatchResult> results = trie.search("我今天很开心");
 * // results: [{keyword="开心", data="happy", startIndex=4, endIndex=6}]
 * </pre>
 */
public class Trie {

    /**
     * 根节点
     */
    private final TrieNode root;

    /**
     * 构造方法
     */
    public Trie() {
        this.root = new TrieNode();
    }

    /**
     * 插入关键词
     * 
     * @param keyword 关键词
     * @param data 关联的数据
     */
    public void insert(String keyword, Object data) {
        if (keyword == null || keyword.isEmpty()) {
            return;
        }

        TrieNode current = root;
        for (int i = 0; i < keyword.length(); i++) {
            char character = keyword.charAt(i);
            current = current.addChild(character);
        }

        current.setEndOfWord(true);
        current.setData(data);
    }

    /**
     * 插入关键词（无关联数据）
     * 
     * @param keyword 关键词
     */
    public void insert(String keyword) {
        insert(keyword, null);
    }

    /**
     * 查找关键词是否存在
     * 
     * @param keyword 关键词
     * @return 如果存在返回 true
     */
    public boolean search(String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return false;
        }

        TrieNode node = searchNode(keyword);
        return node != null && node.isEndOfWord();
    }

    /**
     * 查找文本中所有匹配的关键词
     * 
     * @param text 文本
     * @return 匹配结果列表
     */
    public List<MatchResult> searchAll(String text) {
        List<MatchResult> results = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return results;
        }

        for (int i = 0; i < text.length(); i++) {
            List<MatchResult> matches = searchFromIndex(text, i);
            results.addAll(matches);
        }

        return results;
    }

    /**
     * 从指定索引开始搜索匹配的关键词
     * 
     * @param text 文本
     * @param startIndex 起始索引
     * @return 匹配结果列表
     */
    public List<MatchResult> searchFromIndex(String text, int startIndex) {
        List<MatchResult> results = new ArrayList<>();
        if (text == null || startIndex < 0 || startIndex >= text.length()) {
            return results;
        }

        TrieNode current = root;
        for (int i = startIndex; i < text.length(); i++) {
            char character = text.charAt(i);
            if (!current.hasChild(character)) {
                break;
            }

            current = current.getChild(character);
            if (current.isEndOfWord()) {
                String keyword = text.substring(startIndex, i + 1);
                results.add(new MatchResult(keyword, current.getData(), startIndex, i));
            }
        }

        return results;
    }

    /**
     * 查找以指定前缀开头的所有关键词
     * 
     * @param prefix 前缀
     * @return 匹配的关键词列表
     */
    public List<String> searchByPrefix(String prefix) {
        List<String> results = new ArrayList<>();
        if (prefix == null || prefix.isEmpty()) {
            return results;
        }

        TrieNode node = searchNode(prefix);
        if (node == null) {
            return results;
        }

        collectWords(node, prefix, results);
        return results;
    }

    /**
     * 检查是否存在以指定前缀开头的关键词
     * 
     * @param prefix 前缀
     * @return 如果存在返回 true
     */
    public boolean startsWith(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return false;
        }

        return searchNode(prefix) != null;
    }

    /**
     * 删除关键词
     * 
     * @param keyword 关键词
     * @return 如果删除成功返回 true
     */
    public boolean delete(String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return false;
        }

        return delete(root, keyword, 0);
    }

    /**
     * 递归删除关键词
     * 
     * @param node 当前节点
     * @param keyword 关键词
     * @param index 当前索引
     * @return 如果删除成功返回 true
     */
    private boolean delete(TrieNode node, String keyword, int index) {
        if (index == keyword.length()) {
            if (!node.isEndOfWord()) {
                return false;
            }

            node.setEndOfWord(false);
            return node.isLeaf();
        }

        char character = keyword.charAt(index);
        TrieNode child = node.getChild(character);
        if (child == null) {
            return false;
        }

        boolean shouldDeleteChild = delete(child, keyword, index + 1);

        if (shouldDeleteChild) {
            node.getChildren().remove(character);
            return node.isLeaf() && !node.isEndOfWord();
        }

        return false;
    }

    /**
     * 查找节点
     * 
     * @param keyword 关键词
     * @return 节点，如果不存在返回 null
     */
    private TrieNode searchNode(String keyword) {
        TrieNode current = root;
        for (int i = 0; i < keyword.length(); i++) {
            char character = keyword.charAt(i);
            if (!current.hasChild(character)) {
                return null;
            }
            current = current.getChild(character);
        }
        return current;
    }

    /**
     * 收集所有单词
     * 
     * @param node 当前节点
     * @param prefix 当前前缀
     * @param results 结果列表
     */
    private void collectWords(TrieNode node, String prefix, List<String> results) {
        if (node.isEndOfWord()) {
            results.add(prefix);
        }

        for (Map.Entry<Character, TrieNode> entry : node.getChildren().entrySet()) {
            collectWords(entry.getValue(), prefix + entry.getKey(), results);
        }
    }

    /**
     * 匹配结果
     * 存储匹配的关键词及其位置信息
     */
    public static class MatchResult {

        /**
         * 匹配的关键词
         */
        private final String keyword;

        /**
         * 关联的数据
         */
        private final Object data;

        /**
         * 起始索引
         */
        private final int startIndex;

        /**
         * 结束索引
         */
        private final int endIndex;

        /**
         * 构造方法
         * 
         * @param keyword 关键词
         * @param data 关联的数据
         * @param startIndex 起始索引
         * @param endIndex 结束索引
         */
        public MatchResult(String keyword, Object data, int startIndex, int endIndex) {
            this.keyword = keyword;
            this.data = data;
            this.startIndex = startIndex;
            this.endIndex = endIndex;
        }

        /**
         * 获取匹配的关键词
         * 
         * @return 关键词
         */
        public String getKeyword() {
            return keyword;
        }

        /**
         * 获取关联的数据
         * 
         * @return 数据
         */
        public Object getData() {
            return data;
        }

        /**
         * 获取起始索引
         * 
         * @return 起始索引
         */
        public int getStartIndex() {
            return startIndex;
        }

        /**
         * 获取结束索引
         * 
         * @return 结束索引
         */
        public int getEndIndex() {
            return endIndex;
        }

        @Override
        public String toString() {
            return String.format("MatchResult{keyword='%s', startIndex=%d, endIndex=%d}", keyword, startIndex, endIndex);
        }
    }
}
