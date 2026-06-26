package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FeedbackControlService 真实改进逻辑测试
 * <p>验证修复后的 applyStrategyImprovement 不再仅追加违规列表，
     * 而是真实对内容执行脱敏、格式标准化等修复动作</p>
 */
@DisplayName("FeedbackControlService 真实改进测试")
class FeedbackControlServiceImprovementTest {

    private FeedbackControlService newService() {
        // 真实 CyberneticsConfig + CheckpointService 用于接收 initializeSeedData() 的种子数据
        CyberneticsConfig config = new CyberneticsConfig();
        CheckpointService checkpointService = new CheckpointService(null, null, config);
        return new FeedbackControlService(null, null, checkpointService, null, config);
    }

    @Test
    @Order(1)
    @DisplayName("5.1 脱敏违规真实替换手机号/身份证/银行卡")
    void test5_1_sensitiveDesensitization() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyContentFix", String.class, ValidationViolation.class, String.class);
        m.setAccessible(true);
        ValidationViolation v = new ValidationViolation(
                "rule_sensitive_data", "敏感信息泄露",
                "包含手机号/身份证", Severity.HIGH);
        Object fixResultObj = m.invoke(service, "联系电话 13812345678，身份证 110101199001011234",
                v, "balanced");
        // 反射调用获取 FixResult.content 字段
        java.lang.reflect.Field contentField = fixResultObj.getClass().getDeclaredField("content");
        contentField.setAccessible(true);
        String result = (String) contentField.get(fixResultObj);
        assertFalse(result.contains("13812345678"), "手机号必须脱敏");
        assertFalse(result.contains("110101199001011234"), "身份证必须脱敏");
        assertTrue(result.contains("1**********"), "手机号脱敏后保留首位");
    }

    @Test
    @Order(2)
    @DisplayName("5.2 格式违规真实合并连续空白与空行")
    void test5_2_formatNormalization() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyContentFix", String.class, ValidationViolation.class, String.class);
        m.setAccessible(true);
        ValidationViolation v = new ValidationViolation(
                "rule_format_indent", "格式不规范",
                "包含连续空白", Severity.MEDIUM);
        Object fixResultObj = m.invoke(service, "a   b\t\tc\n\n\n\n\nd", v, "balanced");
        java.lang.reflect.Field contentField = fixResultObj.getClass().getDeclaredField("content");
        contentField.setAccessible(true);
        String result = (String) contentField.get(fixResultObj);
        assertFalse(result.contains("   "), "连续空格必须合并");
        assertFalse(result.contains("\n\n\n\n\n"), "连续空行必须合并");
        assertTrue(result.contains("a b c"), "空白合并为单空格");
    }

    @Test
    @Order(3)
    @DisplayName("5.3 长度违规按策略处理（保守不补全，激进补占位）")
    void test5_3_lengthHandlingByStrategy() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyContentFix", String.class, ValidationViolation.class, String.class);
        m.setAccessible(true);
        ValidationViolation v = new ValidationViolation(
                "rule_length_short", "内容过短", "需要补充", Severity.LOW);
        // 保守策略：仅记录，不修改
        Object conservativeObj = m.invoke(service, "短", v, "conservative");
        java.lang.reflect.Field f1 = conservativeObj.getClass().getDeclaredField("content");
        f1.setAccessible(true);
        String conservativeResult = (String) f1.get(conservativeObj);
        assertEquals("短", conservativeResult, "保守策略不应修改内容");
        // 激进策略：追加占位
        Object aggressiveObj = m.invoke(service, "短", v, "aggressive");
        java.lang.reflect.Field f2 = aggressiveObj.getClass().getDeclaredField("content");
        f2.setAccessible(true);
        String aggressiveResult = (String) f2.get(aggressiveObj);
        assertNotEquals("短", aggressiveResult, "激进策略应追加占位");
        assertTrue(aggressiveResult.contains("已按 aggressive"), "激进策略应标记策略名");
    }

    @Test
    @Order(4)
    @DisplayName("5.4 Karpathy 原则类违规仅记录不修改")
    void test5_4_karpathyPrinciplesSkipped() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyContentFix", String.class, ValidationViolation.class, String.class);
        m.setAccessible(true);
        ValidationViolation v = new ValidationViolation(
                "SimplicityFirst", "复杂度过高", "应简化", Severity.MEDIUM);
        String original = "原始内容不要改";
        Object fixResultObj = m.invoke(service, original, v, "aggressive");
        java.lang.reflect.Field contentField = fixResultObj.getClass().getDeclaredField("content");
        contentField.setAccessible(true);
        String result = (String) contentField.get(fixResultObj);
        assertEquals(original, result, "Karpathy 原则违规不应自动修改");
    }

    @Test
    @Order(5)
    @DisplayName("5.5 applyStrategyImprovement 返回内容含修复摘要与真实修复计数")
    void test5_5_fullImprovementReturnsSummary() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyStrategyImprovement",
                        String.class, String.class, EvaluationReport.class);
        m.setAccessible(true);
        // 构造包含真实修复的违规
        List<ValidationViolation> violations = new ArrayList<>();
        violations.add(new ValidationViolation(
                "rule_sensitive_phone", "手机号", "leak", Severity.HIGH));
        violations.add(new ValidationViolation(
                "SimplicityFirst", "复杂度", "high", Severity.MEDIUM));
        EvaluationReport report = new EvaluationReport();
        report.setViolations(violations);
        String result = (String) m.invoke(service, "电话 13812345678", "balanced", report);
        assertFalse(result.contains("13812345678"), "敏感号码必须被替换");
        assertTrue(result.contains("改进记录"), "必须包含改进摘要");
        assertTrue(result.contains("真实修复 1 项"),
                "摘要中必须包含真实修复计数（应=1，仅脱敏 1 项）");
        assertTrue(result.contains("已修复"), "脱敏必须标记为已修复");
        assertTrue(result.contains("仅记录"), "Karpathy 违规必须标记为仅记录");
    }

    @Test
    @Order(6)
    @DisplayName("5.6 无违规时返回原内容")
    void test5_6_noViolationsReturnsOriginal() throws Exception {
        FeedbackControlService service = newService();
        Method m = FeedbackControlService.class
                .getDeclaredMethod("applyStrategyImprovement",
                        String.class, String.class, EvaluationReport.class);
        m.setAccessible(true);
        EvaluationReport report = new EvaluationReport();
        report.setViolations(new ArrayList<>());
        String result = (String) m.invoke(service, "原文", "balanced", report);
        assertEquals("原文", result, "无违规时必须返回原内容");
    }
}
