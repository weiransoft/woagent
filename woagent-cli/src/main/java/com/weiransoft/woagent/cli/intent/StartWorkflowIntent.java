package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 启动工作流意图
 *
 * @since 1.0.0
 */
public class StartWorkflowIntent extends Intent {

    private String workflowId;

    @Override
    public String getIntentName() {
        return "start_workflow";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getWorkflowBridge().startWorkflow(workflowId).map(r -> (Object) r);
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }
}
