package com.weiransoft.woagent.core.document;

/**
 * 文档变化监听器接口
 * 用于监听文档文件的变化事件
 */
public interface DocumentChangeListener {

    /**
     * 文档变化时的回调方法
     * 
     * @param event 文档变化事件
     */
    void onDocumentChange(DocumentChangeEvent event);
}
