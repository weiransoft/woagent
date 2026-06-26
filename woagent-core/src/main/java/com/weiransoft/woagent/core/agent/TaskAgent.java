package com.weiransoft.woagent.core.agent;

import com.weiransoft.woagent.core.evolution.AgentCodeComponent;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 任务智能体接口
 *
 * 继承自Agent接口，扩展支持动态代码变异能力。
 * TaskAgent是自改进架构中负责实际任务执行的智能体，
 * 其代码组件（prompt、tools、strategy、workflow）可被MetaAgent变异。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public interface TaskAgent extends Agent {

    /**
     * 获取智能体代码组件
     *
     * 返回智能体的可变异代码组件，包括：
     * - PromptComponent: 提示词组件
     * - ToolComponent: 工具组件
     * - StrategyComponent: 策略组件
     * - WorkflowComponent: 工作流组件
     *
     * @return 代码组件列表
     */
    List<AgentCodeComponent> getCodeComponents();

    /**
     * 更新智能体代码组件
     *
     * 接收MetaAgent的变异，更新智能体的代码组件。
     * 更新后智能体应能够使用新的组件执行任务。
     *
     * @param components 新的代码组件
     * @return 是否更新成功
     */
    Mono<Boolean> updateComponents(List<AgentCodeComponent> components);

    /**
     * 获取代码组件版本
     *
     * 用于追踪智能体的代码版本历史，支持回滚和对比。
     *
     * @return 版本标识符，格式如 "v1.0.0"
     */
    String getCodeVersion();

    /**
     * 获取性能指标
     *
     * 返回智能体在历史任务执行中的性能指标，
     * 用于MetaAgent评估变异效果。
     *
     * @return 性能指标映射
     */
    Map<String, Object> getPerformanceMetrics();

    /**
     * 上报执行结果
     *
     * 将任务执行结果上报给PerformanceTracker，
     * 用于性能追踪和进化决策。
     *
     * @param taskId 任务ID
     * @param result 执行结果
     * @param metrics 执行指标
     * @return 是否上报成功
     */
    Mono<Boolean> reportExecutionResult(String taskId, AgentResponse result, Map<String, Object> metrics);

    /**
     * 验证组件安全性
     *
     * 在应用新组件前验证其安全性，
     * 确保不包含恶意代码或违反forbiddenZones。
     *
     * @param components 待验证的组件
     * @return 验证结果，包含是否通过和错误信息
     */
    Mono<ComponentValidationResult> validateComponents(List<AgentCodeComponent> components);

    /**
     * 代码组件验证结果
     */
    class ComponentValidationResult {
        private final boolean valid;
        private final String errorMessage;
        private final List<String> warnings;

        private ComponentValidationResult(boolean valid, String errorMessage, List<String> warnings) {
            this.valid = valid;
            this.errorMessage = errorMessage;
            this.warnings = warnings;
        }

        public static ComponentValidationResult success() {
            return new ComponentValidationResult(true, null, List.of());
        }

        public static ComponentValidationResult success(List<String> warnings) {
            return new ComponentValidationResult(true, null, warnings);
        }

        public static ComponentValidationResult failure(String errorMessage) {
            return new ComponentValidationResult(false, errorMessage, List.of());
        }

        public static ComponentValidationResult failure(String errorMessage, List<String> warnings) {
            return new ComponentValidationResult(false, errorMessage, warnings);
        }

        public boolean isValid() {
            return valid;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public List<String> getWarnings() {
            return warnings;
        }
    }
}
