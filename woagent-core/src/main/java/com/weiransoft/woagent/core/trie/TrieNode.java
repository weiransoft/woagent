package com.weiransoft.woagent.core.trie;

import java.util.HashMap;
import java.util.Map;

/**
 * Trie 树节点
 * 用于构建 Trie 树的数据结构
 * 
 * 功能特性：
 * - 支持任意字符的存储
 * - 标记单词结束位置
 * - 存储关联的数据
 * 
 * 使用场景：
 * - 构建关键词匹配的 Trie 树
 * - 存储情感自适应的关键词
 * - 快速查找匹配的关键词
 */
public class TrieNode {

    /**
     * 子节点映射
     * 键为字符，值为子节点
     */
    private final Map<Character, TrieNode> children;

    /**
     * 是否为单词结束节点
     */
    private boolean isEndOfWord;

    /**
     * 关联的数据
     * 可以存储情感类型、权重等信息
     */
    private Object data;

    /**
     * 构造方法
     */
    public TrieNode() {
        this.children = new HashMap<>();
        this.isEndOfWord = false;
        this.data = null;
    }

    /**
     * 获取子节点
     * 
     * @param character 字符
     * @return 子节点，如果不存在返回 null
     */
    public TrieNode getChild(char character) {
        return children.get(character);
    }

    /**
     * 添加子节点
     * 
     * @param character 字符
     * @return 新创建或已存在的子节点
     */
    public TrieNode addChild(char character) {
        return children.computeIfAbsent(character, k -> new TrieNode());
    }

    /**
     * 检查是否存在子节点
     * 
     * @param character 字符
     * @return 如果存在返回 true
     */
    public boolean hasChild(char character) {
        return children.containsKey(character);
    }

    /**
     * 获取所有子节点
     * 
     * @return 子节点映射
     */
    public Map<Character, TrieNode> getChildren() {
        return children;
    }

    /**
     * 检查是否为单词结束节点
     * 
     * @return 如果是单词结束节点返回 true
     */
    public boolean isEndOfWord() {
        return isEndOfWord;
    }

    /**
     * 设置是否为单词结束节点
     * 
     * @param endOfWord 是否为单词结束节点
     */
    public void setEndOfWord(boolean endOfWord) {
        isEndOfWord = endOfWord;
    }

    /**
     * 获取关联的数据
     * 
     * @return 关联的数据
     */
    public Object getData() {
        return data;
    }

    /**
     * 设置关联的数据
     * 
     * @param data 关联的数据
     */
    public void setData(Object data) {
        this.data = data;
    }

    /**
     * 检查是否为叶子节点
     * 
     * @return 如果没有子节点返回 true
     */
    public boolean isLeaf() {
        return children.isEmpty();
    }
}
