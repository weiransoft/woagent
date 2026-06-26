package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 列出工作流意图
 *
 * @since 1.0.0
 */
public class ListWorkflowIntent extends Intent {

    @Override
    public String getIntentName() {
        return "list_workflow";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        // IWorkflowEngine 可能没有 listWorkflows 方法，这里返回空列表或错误信息
        return Mono.just("工作流列表功能需要 IWorkflowEngine 支持");
    }
}
