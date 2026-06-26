package com.weiransoft.woagent.business.cybernetics;

import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 控制论模块测试共享 Stub 类
 *
 * 由于 Java 25 的模块系统限制，Mockito 无法 mock 具体类，
 * 因此使用 Stub 子类替代 @Mock。
 * 本文件集中定义所有测试所需的 Stub 类，供多个测试类共享使用。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
public final class CyberneticsTestStubs {

    private CyberneticsTestStubs() {
    }

    /**
     * KarpathyValidator Stub 子类
     *
     * 继承 KarpathyValidator，支持通过 setViolationsToReturn 方法
     * 控制验证返回结果，替代 Mockito @Mock。
     */
    public static class StubKarpathyValidator extends KarpathyValidator {
        /** 预设的违规项列表，默认为空（无违规） */
        private List<ValidationViolation> violationsToReturn = new ArrayList<>();

        /** 是否在验证时抛出异常 */
        private boolean shouldThrow = false;

        /** 异常消息 */
        private String exceptionMessage = "验证服务不可用";

        @Override
        public List<ValidationViolation> validate(String content) {
            if (shouldThrow) {
                throw new RuntimeException(exceptionMessage);
            }
            return violationsToReturn;
        }

        /**
         * 设置验证返回的违规项列表
         *
         * @param violations 违规项列表
         */
        public void setViolationsToReturn(List<ValidationViolation> violations) {
            this.violationsToReturn = violations != null ? violations : new ArrayList<>();
        }

        /**
         * 设置验证时是否抛出异常
         *
         * @param shouldThrow 是否抛出异常
         */
        public void setShouldThrow(boolean shouldThrow) {
            this.shouldThrow = shouldThrow;
        }
    }

    /**
     * EvaluatorService Stub 子类
     *
     * 继承 EvaluatorService，支持通过 setReportToReturn 方法
     * 控制评估返回结果，替代 Mockito @Mock。
     */
    public static class StubEvaluatorService extends EvaluatorService {
        /** 预设的评估报告 */
        private EvaluationReport reportToReturn;

        /** 每次迭代的评估报告序列（可选，优先于 reportToReturn） */
        private List<EvaluationReport> reportSequence = new ArrayList<>();

        /** 当前序列索引 */
        private int sequenceIndex = 0;

        public StubEvaluatorService(KarpathyValidator kv) {
            super(kv);
        }

        @Override
        public Mono<EvaluationReport> evaluate(String artifact, String criteria) {
            EvaluationReport report;
            if (!reportSequence.isEmpty() && sequenceIndex < reportSequence.size()) {
                report = reportSequence.get(sequenceIndex++);
            } else {
                report = reportToReturn;
            }
            return Mono.just(report);
        }

        @Override
        public EvaluationReport evaluate(String artifact, String criteria, Map<String, Object> context) {
            EvaluationReport report;
            if (!reportSequence.isEmpty() && sequenceIndex < reportSequence.size()) {
                report = reportSequence.get(sequenceIndex++);
            } else {
                report = reportToReturn;
            }
            return report;
        }

        /**
         * 设置评估返回的报告
         *
         * @param report 评估报告
         */
        public void setReportToReturn(EvaluationReport report) {
            this.reportToReturn = report;
        }

        /**
         * 设置评估报告序列（每次迭代返回序列中的下一个报告）
         *
         * @param reports 评估报告序列
         */
        public void setReportSequence(List<EvaluationReport> reports) {
            this.reportSequence = reports != null ? reports : new ArrayList<>();
            this.sequenceIndex = 0;
        }

        /**
         * 创建并配置一个带有默认阈值的 StubEvaluatorService
         *
         * @param kv    KarpathyValidator 实例
         * @param config CyberneticsConfig 实例
         * @return 配置好的 StubEvaluatorService
         */
        public static StubEvaluatorService createWithDefaults(KarpathyValidator kv) {
            StubEvaluatorService stub = new StubEvaluatorService(kv);
            ReflectionTestUtils.setField(stub, "approvedThreshold", 80.0);
            ReflectionTestUtils.setField(stub, "improvementThreshold", 60.0);
            return stub;
        }
    }

    /**
     * GuardService Stub 子类
     *
     * 继承 GuardService，支持通过 setResultToReturn 方法
     * 控制 Guard 验证返回结果，替代 Mockito @Mock。
     */
    public static class StubGuardService extends GuardService {
        /** 预设的 Guard 验证结果 */
        private GuardValidationResult resultToReturn;

        public StubGuardService(KarpathyValidator kv, CyberneticsConfig config) {
            super(kv, config);
        }

        @Override
        public Mono<GuardValidationResult> preValidate(String content) {
            return Mono.just(resultToReturn);
        }

        /**
         * 设置 Guard 验证返回的结果
         *
         * @param result Guard 验证结果
         */
        public void setResultToReturn(GuardValidationResult result) {
            this.resultToReturn = result;
        }
    }

    /**
     * FeedbackControlService Stub 子类
     *
     * 继承 FeedbackControlService，支持通过 setResultToReturn 方法
     * 控制反馈闭环返回结果，替代 Mockito @Mock。
     */
    public static class StubFeedbackControlService extends FeedbackControlService {
        /** 预设的反馈闭环结果 */
        private FeedbackLoopResult resultToReturn;

        /** 是否在执行时抛出异常 */
        private boolean shouldThrow = false;

        public StubFeedbackControlService(EvaluatorService evaluatorService, GuardService guardService,
                                          CheckpointService checkpointService, StrategyPoolConfig strategyPoolConfig,
                                          CyberneticsConfig cyberneticsConfig) {
            super(evaluatorService, guardService, checkpointService, strategyPoolConfig, cyberneticsConfig);
        }

        @Override
        public Mono<FeedbackLoopResult> executeWithFeedback(FeedbackLoopRequest request) {
            if (shouldThrow) {
                return Mono.error(new RuntimeException("反馈闭环执行异常"));
            }
            return Mono.justOrEmpty(resultToReturn);
        }

        /**
         * 设置反馈闭环返回的结果
         *
         * @param result 反馈闭环结果
         */
        public void setResultToReturn(FeedbackLoopResult result) {
            this.resultToReturn = result;
        }

        /**
         * 设置执行时是否抛出异常
         *
         * @param shouldThrow 是否抛出异常
         */
        public void setShouldThrow(boolean shouldThrow) {
            this.shouldThrow = shouldThrow;
        }
    }
}
