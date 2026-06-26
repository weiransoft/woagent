package com.weiransoft.woagent.business.cybernetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Karpathy原则验证器
 *
 * 基于 Karpathy 四大核心原则对内容进行验证：
 * 1. Think Before Coding（三思而后行）- 禁止未验证假设
 * 2. Simplicity First（简单优先）- 禁止投机性代码
 * 3. Surgical Changes（精准修改）- 禁止占位符代码
 * 4. Goal-Driven（目标驱动）- 要求明确目标定义
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Component
public class KarpathyValidator {

    private static final Logger logger = LoggerFactory.getLogger(KarpathyValidator.class);

    /**
     * 验证内容是否符合 Karpathy 四大核心原则
     *
     * @param content 待验证的内容文本
     * @return 违规项列表，如果内容符合原则则返回空列表
     */
    public List<ValidationViolation> validate(String content) {
        if (content == null || content.isEmpty()) {
            logger.debug("待验证内容为空，跳过Karpathy验证");
            return Collections.emptyList();
        }

        List<ValidationViolation> violations = new ArrayList<>();

        // 原则1：Think Before Coding - 禁止未验证假设
        validateNoUnverifiedAssumptions(content, violations);

        // 原则2：Simplicity First - 禁止投机性代码
        validateNoSpeculativeCode(content, violations);

        // 原则3：Surgical Changes - 禁止占位符代码
        validateNoPlaceholderCode(content, violations);

        // 原则4：Goal-Driven - 要求明确目标定义
        validateHasClearGoals(content, violations);

        logger.debug("Karpathy验证完成，发现违规项: {}", violations.size());
        return violations;
    }

    /**
     * 验证内容不包含未验证假设
     *
     * 对应 Karpathy 原则：Think Before Coding（三思而后行）
     * 检测"假设"、"assume"等关键词
     *
     * @param content    待验证内容
     * @param violations 违规项列表（输出参数）
     */
    private void validateNoUnverifiedAssumptions(String content, List<ValidationViolation> violations) {
        String lowerContent = content.toLowerCase();
        if (lowerContent.contains("假设") || lowerContent.contains("assume")
                || lowerContent.contains("假设是") || lowerContent.contains("assume is")) {
            violations.add(new ValidationViolation(
                    "rule_karpathy_no_assumption",
                    "包含未验证假设",
                    "内容包含未验证的假设，违反 Think Before Coding 原则",
                    Severity.WARNING
            ));
        }
    }

    /**
     * 验证内容不包含投机性代码
     *
     * 对应 Karpathy 原则：Simplicity First（简单优先）
     * 禁止为未来预留代码、添加"以后可能用到"的功能
     *
     * @param content    待验证内容
     * @param violations 违规项列表（输出参数）
     */
    private void validateNoSpeculativeCode(String content, List<ValidationViolation> violations) {
        String lowerContent = content.toLowerCase();
        if (lowerContent.contains("以后可能") || lowerContent.contains("为未来")
                || lowerContent.contains("预留") || lowerContent.contains("暂时不用")
                || lowerContent.contains("先留着") || lowerContent.contains("future")) {
            violations.add(new ValidationViolation(
                    "rule_karpathy_no_speculative",
                    "包含投机性代码",
                    "内容包含为未来预留的代码，违反 Simplicity First 原则",
                    Severity.ERROR
            ));
        }
    }

    /**
     * 验证内容不包含占位符代码
     *
     * 对应 Karpathy 原则：Surgical Changes（精准修改）
     * 禁止使用 TODO/FIXME/mock/简化/占位 等标记
     *
     * @param content    待验证内容
     * @param violations 违规项列表（输出参数）
     */
    private void validateNoPlaceholderCode(String content, List<ValidationViolation> violations) {
        String lowerContent = content.toLowerCase();
        if (lowerContent.contains("todo") || lowerContent.contains("fixme")
                || lowerContent.contains("mock") || lowerContent.contains("stub")
                || lowerContent.contains("简化实现") || lowerContent.contains("模拟实现")
                || lowerContent.contains("占位实现") || lowerContent.contains("placeholder")) {
            violations.add(new ValidationViolation(
                    "rule_karpathy_no_placeholder",
                    "包含占位符代码",
                    "内容包含 TODO/FIXME/mock/简化实现 等占位符标记，违反 Surgical Changes 原则",
                    Severity.CRITICAL
            ));
        }
    }

    /**
     * 验证内容包含明确的目标定义
     *
     * 对应 Karpathy 原则：Goal-Driven（目标驱动）
     * 内容应包含目标、功能或描述等明确信息
     *
     * @param content    待验证内容
     * @param violations 违规项列表（输出参数）
     */
    private void validateHasClearGoals(String content, List<ValidationViolation> violations) {
        String lowerContent = content.toLowerCase();
        boolean hasGoals = lowerContent.contains("goal") || lowerContent.contains("目标")
                || lowerContent.contains("目的") || lowerContent.contains("objective");
        boolean hasDescription = content.length() > 10;

        if (!hasGoals && !hasDescription) {
            violations.add(new ValidationViolation(
                    "rule_karpathy_goal_defined",
                    "缺少明确目标定义",
                    "内容缺少明确目标定义，违反 Goal-Driven 原则",
                    Severity.WARNING
            ));
        }
    }
}
