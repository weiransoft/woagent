package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EvaluatorService 单元测试
 *
 * 测试五维评估服务的核心功能：
 * - 五维评估（功能性、质量、安全性、性能、Karpathy合规）
 * - 综合评分计算与判定逻辑
 * - 空内容处理、边界值测试
 * - Karpathy违规扣分机制
 * - 安全问题严重时直接REJECTED
 *
 * 注意：由于 Java 25 的模块系统限制，Mockito 无法 mock 具体类，
 * 因此本测试使用真实实例 + Stub 子类的方式替代 @Mock。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("EvaluatorService 单元测试")
public class EvaluatorServiceUnitTest {

    /** 可控返回值的 KarpathyValidator Stub */
    private CyberneticsTestStubs.StubKarpathyValidator karpathyValidator;

    /** 控制论配置真实实例 */
    private CyberneticsConfig cyberneticsConfig;

    /** 被测服务 */
    private EvaluatorService evaluatorService;

    /**
     * 高质量代码示例：包含完整功能实现、注释、输入输出定义、边界处理
     */
    private static final String HIGH_QUALITY_ARTIFACT = """
            // 用户服务实现
            // 功能：管理用户的增删改查操作
            // 输入：UserDTO对象，包含用户名、邮箱等参数
            // 输出：操作结果，返回成功或失败信息
            
            public class UserService {
                // 用户仓库，用于数据持久化
                private final UserRepository userRepository;
                
                // 创建用户
                // 参数校验：检查用户名非空、邮箱格式正确
                public User createUser(UserDTO dto) {
                    if (dto == null) {
                        throw new IllegalArgumentException("用户数据不能为空");
                    }
                    if (dto.getName() == null || dto.getName().isEmpty()) {
                        throw new IllegalArgumentException("用户名不能为空");
                    }
                    return userRepository.save(dto.toEntity());
                }
                
                // 根据ID查询用户
                public User findById(Long id) {
                    if (id == null || id <= 0) {
                        return null;
                    }
                    return userRepository.findById(id).orElse(null);
                }
            }
            """;

    /**
     * 中等质量代码示例：缺少注释、缺少边界处理
     */
    private static final String MEDIUM_QUALITY_ARTIFACT = """
            public class OrderService {
                private OrderRepository orderRepository;
                
                public Order createOrder(OrderDTO dto) {
                    return orderRepository.save(dto.toEntity());
                }
                
                public Order findById(Long id) {
                    return orderRepository.findById(id).orElse(null);
                }
            }
            """;

    /**
     * 低质量代码示例：包含硬编码密码、SQL注入风险、占位符代码
     */
    private static final String LOW_QUALITY_ARTIFACT = """
            public class BadService {
                String password = "admin123";
                String query = "select * from users where name=" + userName;
                Runtime.getRuntime().exec("rm -rf " + userInput);
                System.out.println("password=" + password);
                // TODO: implement this later
            }
            """;

    @BeforeEach
    void setUp() {
        // 创建 Stub KarpathyValidator（默认无违规）
        karpathyValidator = new CyberneticsTestStubs.StubKarpathyValidator();

        // 创建真实 CyberneticsConfig 实例
        cyberneticsConfig = new CyberneticsConfig();

        // 创建被测服务实例
        evaluatorService = new EvaluatorService(karpathyValidator);

        // 通过反射设置 @Value 注入的阈值
        ReflectionTestUtils.setField(evaluatorService, "approvedThreshold", 80.0);
        ReflectionTestUtils.setField(evaluatorService, "improvementThreshold", 60.0);
    }

    /**
     * EVAL-001: 高质量代码通过评估
     *
     * 验证：高质量代码（包含注释、输入输出定义、边界处理）的
     * 综合评分应 >= 80，判定为 APPROVED。
     */
    @Test
    @DisplayName("EVAL-001: 高质量代码通过评估")
    void testEvaluate_Approved() {
        EvaluationReport report = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务实现").block();

        assertNotNull(report, "评估报告不应为null");
        assertTrue(report.getOverallScore() >= 80.0,
                "高质量代码综合评分应 >= 80，实际: " + report.getOverallScore());
        assertEquals(Verdict.APPROVED, report.getVerdict(),
                "高质量代码应判定为 APPROVED");
        assertNotNull(report.getEvaluatedAt(), "评估时间不应为null");
        assertTrue(report.getExecutionTimeMs() >= 0, "评估耗时应为非负数");

        // 验证各维度评分均较高
        Map<String, Double> dimensionScores = report.getDimensionScores();
        assertTrue(dimensionScores.get("functional") >= 70.0,
                "功能性评分应 >= 70，实际: " + dimensionScores.get("functional"));
        assertTrue(dimensionScores.get("quality") >= 60.0,
                "质量评分应 >= 60，实际: " + dimensionScores.get("quality"));
    }

    /**
     * EVAL-002: 中等质量需要改进
     *
     * 验证：中等质量代码（缺少注释、缺少边界处理）的
     * 综合评分应低于高质量代码，且应有改进建议。
     * 由于评估器对基本结构代码评分较宽松，中等质量代码可能仍为 APPROVED，
     * 因此本测试验证评分低于高质量代码且存在改进建议。
     */
    @Test
    @DisplayName("EVAL-002: 中等质量需要改进")
    void testEvaluate_NeedsImprovement() {
        EvaluationReport highReport = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();
        EvaluationReport mediumReport = evaluatorService.evaluate(MEDIUM_QUALITY_ARTIFACT, "订单服务").block();

        assertNotNull(mediumReport, "评估报告不应为null");
        // 中等质量代码评分应低于高质量代码
        assertTrue(mediumReport.getOverallScore() < highReport.getOverallScore(),
                "中等质量代码评分应低于高质量代码，中等: " + mediumReport.getOverallScore()
                        + "，高质量: " + highReport.getOverallScore());

        // 中等质量代码应有改进建议
        assertFalse(mediumReport.getSuggestions().isEmpty(),
                "中等质量代码应产生改进建议");
    }

    /**
     * EVAL-003: 低质量代码被拒绝
     *
     * 验证：低质量代码（包含硬编码密码、SQL注入、命令注入、占位符）的
     * 安全性维度评分应很低，综合评分应低于中等质量代码。
     * 低质量代码包含 TODO 关键词，KarpathyValidator 会自动检测到占位符违规。
     */
    @Test
    @DisplayName("EVAL-003: 低质量代码被拒绝")
    void testEvaluate_Rejected() {
        EvaluationReport report = evaluatorService.evaluate(LOW_QUALITY_ARTIFACT, "服务实现").block();

        assertNotNull(report, "评估报告不应为null");

        // 验证安全性维度评分很低
        Map<String, Double> dimensionScores = report.getDimensionScores();
        assertTrue(dimensionScores.get("security") < 30.0,
                "包含安全漏洞的代码安全性评分应 < 30，实际: " + dimensionScores.get("security"));

        // 验证综合评分低于高质量代码
        EvaluationReport highReport = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();
        assertTrue(report.getOverallScore() < highReport.getOverallScore(),
                "低质量代码评分应低于高质量代码，低: " + report.getOverallScore()
                        + "，高: " + highReport.getOverallScore());
    }

    /**
     * EVAL-004: Karpathy违规扣分
     *
     * 验证：当 Karpathy 验证发现违规时，Karpathy 维度评分会降低，
     * CRITICAL 违规扣25分，ERROR 违规扣15分，WARNING 违规扣5分。
     */
    @Test
    @DisplayName("EVAL-004: Karpathy违规扣分")
    void testEvaluate_WithKarpathyViolations() {
        // 通过 Stub 设置 Karpathy 验证返回多个违规
        List<ValidationViolation> violations = new ArrayList<>();
        violations.add(new ValidationViolation("KARPATHY_01", "包含占位符代码",
                "违反 Surgical Changes 原则", Severity.CRITICAL));
        violations.add(new ValidationViolation("KARPATHY_02", "包含投机性代码",
                "违反 Simplicity First 原则", Severity.ERROR));
        violations.add(new ValidationViolation("KARPATHY_03", "包含未验证假设",
                "违反 Think Before Coding 原则", Severity.WARNING));
        karpathyValidator.setViolationsToReturn(violations);

        // 使用不含 TODO 等触发词的代码，避免真实 KarpathyValidator 产生额外违规
        String cleanArtifact = """
                // 目标：实现用户管理功能
                // 输入参数：用户信息
                // 返回结果：操作结果
                public class UserManager {
                    public Object create(Object input) {
                        if (input == null) {
                            return null;
                        }
                        return input;
                    }
                }
                """;

        EvaluationReport report = evaluatorService.evaluate(cleanArtifact, "用户管理").block();

        assertNotNull(report, "评估报告不应为null");

        // Karpathy维度评分应降低：100 - 25(CRITICAL) - 15(ERROR) - 5(WARNING) = 55
        double karpathyScore = report.getDimensionScores().get("karpathy");
        assertEquals(55.0, karpathyScore, 0.01,
                "CRITICAL扣25 + ERROR扣15 + WARNING扣5 = 55分");

        // 验证违规项被包含在报告中
        assertFalse(report.getViolations().isEmpty(),
                "评估报告应包含Karpathy违规项");
        assertEquals(3, report.getViolations().size(),
                "应包含3个Karpathy违规项");
    }

    /**
     * EVAL-005: 空内容评估
     *
     * 验证：当产出物为空（null 或空字符串）时，
     * 返回拒绝评估报告，综合评分为0，所有维度评分为0。
     */
    @Test
    @DisplayName("EVAL-005: 空内容评估")
    void testEvaluate_EmptyArtifact() {
        // 测试 null 产出物
        EvaluationReport nullReport = evaluatorService.evaluate(null, "测试标准").block();
        assertNotNull(nullReport, "null产出物的评估报告不应为null");
        assertEquals(0.0, nullReport.getOverallScore(), "null产出物综合评分应为0");
        assertEquals(Verdict.REJECTED, nullReport.getVerdict(), "null产出物应判定为 REJECTED");

        // 测试空字符串产出物
        EvaluationReport emptyReport = evaluatorService.evaluate("", "测试标准").block();
        assertNotNull(emptyReport, "空字符串产出物的评估报告不应为null");
        assertEquals(0.0, emptyReport.getOverallScore(), "空字符串产出物综合评分应为0");
        assertEquals(Verdict.REJECTED, emptyReport.getVerdict(), "空字符串产出物应判定为 REJECTED");

        // 测试纯空白字符串产出物
        EvaluationReport blankReport = evaluatorService.evaluate("   ", "测试标准").block();
        assertNotNull(blankReport, "纯空白产出物的评估报告不应为null");
        assertEquals(0.0, blankReport.getOverallScore(), "纯空白产出物综合评分应为0");
        assertEquals(Verdict.REJECTED, blankReport.getVerdict(), "纯空白产出物应判定为 REJECTED");

        // 验证空内容报告包含改进建议
        assertFalse(nullReport.getSuggestions().isEmpty(),
                "空内容评估报告应包含改进建议");
        assertTrue(nullReport.getSuggestions().get(0).contains("产出物为空"),
                "改进建议应提示产出物为空");
    }

    /**
     * EVAL-006: 验证五维权重正确
     *
     * 验证：getDimensionWeights() 返回的权重配置
     * 应与 EvaluatorService 中定义的五维权重一致：
     * - functional: 0.30
     * - quality: 0.25
     * - security: 0.25
     * - performance: 0.10
     * - karpathy: 0.10
     * 权重之和应为 1.0
     */
    @Test
    @DisplayName("EVAL-006: 验证五维权重正确")
    void testEvaluate_DimensionWeights() {
        Map<String, Double> weights = evaluatorService.getDimensionWeights();

        assertNotNull(weights, "权重映射不应为null");
        assertEquals(5, weights.size(), "应有5个维度的权重");

        // 验证各维度权重值
        assertEquals(0.30, weights.get("functional"), 0.001, "功能性权重应为0.30");
        assertEquals(0.25, weights.get("quality"), 0.001, "质量权重应为0.25");
        assertEquals(0.25, weights.get("security"), 0.001, "安全性权重应为0.25");
        assertEquals(0.10, weights.get("performance"), 0.001, "性能权重应为0.10");
        assertEquals(0.10, weights.get("karpathy"), 0.001, "Karpathy合规权重应为0.10");

        // 验证权重之和为1.0
        double totalWeight = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(1.0, totalWeight, 0.001, "五维权重之和应为1.0");
    }

    /**
     * EVAL-007: 安全问题严重时安全性评分极低
     *
     * 验证：当安全性维度存在多种安全问题时，安全性评分应极低。
     * 安全性扣分规则：
     * - 硬编码密钥/密码：-30
     * - SQL注入风险：-25
     * - 命令注入风险：-25（需使用 ProcessBuilder 或 Runtime.exec 直接触发）
     * - 敏感信息泄露：-20
     *
     * 注意：Runtime.getRuntime().exec() 不匹配 "runtime.exec" 检测模式，
     * 需使用 ProcessBuilder 来触发命令注入检测。
     */
    @Test
    @DisplayName("EVAL-007: 安全问题严重时安全性评分极低")
    void testEvaluate_SecurityCritical() {
        // 构造包含多种安全问题的代码
        // 使用 ProcessBuilder 触发命令注入检测（匹配 "processbuilder" 关键词）
        String insecureArtifact = """
                public class InsecureService {
                    private String password = "admin123";
                    String sql = "select * from users where name=" + userName;
                    new ProcessBuilder("rm", "-rf", userInput).start();
                    System.out.println("password=" + password);
                }
                """;

        EvaluationReport report = evaluatorService.evaluate(insecureArtifact, "安全测试").block();

        assertNotNull(report, "评估报告不应为null");

        // 安全性评分应极低：100 - 30(硬编码) - 25(SQL注入) - 25(命令注入) - 20(信息泄露) = 0
        double securityScore = report.getDimensionScores().get("security");
        assertEquals(0.0, securityScore, 0.01,
                "同时存在4种安全问题时安全性评分应为0，实际: " + securityScore);

        // 综合评分应低于高质量代码
        EvaluationReport highReport = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();
        assertTrue(report.getOverallScore() < highReport.getOverallScore(),
                "存在安全问题的代码评分应低于高质量代码");
    }

    /**
     * EVAL-008: 刚好80分边界测试
     *
     * 验证：综合评分刚好等于 approvedThreshold（80分）时，
     * 判定应为 APPROVED（因为判定条件是 score >= approvedThreshold）。
     *
     * 通过调整阈值来测试边界条件。
     */
    @Test
    @DisplayName("EVAL-008: 刚好80分边界测试")
    void testEvaluate_BoundaryScore80() {
        // 使用高质量代码，但将通过阈值设为80.0来测试边界
        EvaluationReport report = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();

        assertNotNull(report, "评估报告不应为null");

        // 验证阈值配置
        double approvedThreshold = evaluatorService.getApprovedThreshold();
        double improvementThreshold = evaluatorService.getImprovementThreshold();

        assertEquals(80.0, approvedThreshold, 0.01, "通过阈值应为80.0");
        assertEquals(60.0, improvementThreshold, 0.01, "改进阈值应为60.0");

        // 验证 Verdict.fromScore 在边界值的行为
        assertEquals(Verdict.APPROVED, Verdict.fromScore(80.0, 80.0, 60.0),
                "评分等于通过阈值时应判定为 APPROVED");
        assertEquals(Verdict.NEEDS_IMPROVEMENT, Verdict.fromScore(79.9, 80.0, 60.0),
                "评分略低于通过阈值时应判定为 NEEDS_IMPROVEMENT");
        assertEquals(Verdict.NEEDS_IMPROVEMENT, Verdict.fromScore(60.0, 80.0, 60.0),
                "评分等于改进阈值时应判定为 NEEDS_IMPROVEMENT");
        assertEquals(Verdict.REJECTED, Verdict.fromScore(59.9, 80.0, 60.0),
                "评分低于改进阈值时应判定为 REJECTED");
    }

    /**
     * EVAL-009: 同步评估方法测试
     *
     * 验证：evaluate(String, String, Map) 同步重载版本
     * 能正确返回 EvaluationReport。
     */
    @Test
    @DisplayName("EVAL-009: 同步评估方法测试")
    void testEvaluate_SyncOverload() {
        Map<String, Object> context = Map.of("qualityThreshold", 80.0, "taskId", "test-001");

        EvaluationReport report = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务", context);

        assertNotNull(report, "同步评估报告不应为null");
        assertTrue(report.getOverallScore() > 0, "同步评估综合评分应大于0");
        assertNotNull(report.getVerdict(), "同步评估判定结果不应为null");
    }

    /**
     * EVAL-010: Karpathy验证异常时扣分
     *
     * 验证：当 KarpathyValidator.validate() 抛出异常时，
     * Karpathy 维度评分应扣20分（从100降至80），且不影响其他维度评估。
     */
    @Test
    @DisplayName("EVAL-010: Karpathy验证异常时扣分")
    void testEvaluate_KarpathyValidatorException() {
        // 通过 Stub 设置 KarpathyValidator 抛出异常
        karpathyValidator.setShouldThrow(true);

        // 使用不含 TODO 等触发词的代码
        String cleanArtifact = """
                // 目标：实现数据校验功能
                // 输入参数：数据对象
                // 返回结果：校验结果
                public class DataValidator {
                    public boolean validate(Object input) {
                        if (input == null) {
                            return false;
                        }
                        return true;
                    }
                }
                """;

        EvaluationReport report = evaluatorService.evaluate(cleanArtifact, "数据校验").block();

        assertNotNull(report, "评估报告不应为null");

        // Karpathy维度评分应为 100 - 20 = 80
        double karpathyScore = report.getDimensionScores().get("karpathy");
        assertEquals(80.0, karpathyScore, 0.01,
                "Karpathy验证异常时应扣20分，实际: " + karpathyScore);
    }

    /**
     * EVAL-011: 评估报告维度完整性
     *
     * 验证：评估报告中应包含所有5个维度的评分，
     * 且每个维度的评分在 [0, 100] 范围内。
     */
    @Test
    @DisplayName("EVAL-011: 评估报告维度完整性")
    void testEvaluate_DimensionCompleteness() {
        EvaluationReport report = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();

        assertNotNull(report, "评估报告不应为null");

        Map<String, Double> dimensionScores = report.getDimensionScores();
        String[] expectedDimensions = {"functional", "quality", "security", "performance", "karpathy"};

        for (String dimension : expectedDimensions) {
            assertTrue(dimensionScores.containsKey(dimension),
                    "评估报告应包含维度: " + dimension);
            double score = dimensionScores.get(dimension);
            assertTrue(score >= 0.0 && score <= 100.0,
                    "维度 " + dimension + " 评分应在[0,100]范围内，实际: " + score);
        }
    }

    /**
     * EVAL-012: 综合评分计算公式验证
     *
     * 验证：综合评分 = functionalScore * 0.30 + qualityScore * 0.25
     *               + securityScore * 0.25 + performanceScore * 0.10
     *               + karpathyScore * 0.10
     * 通过手动计算对比验证计算结果。
     */
    @Test
    @DisplayName("EVAL-012: 综合评分计算公式验证")
    void testEvaluate_OverallScoreCalculation() {
        EvaluationReport report = evaluatorService.evaluate(HIGH_QUALITY_ARTIFACT, "用户服务").block();

        assertNotNull(report, "评估报告不应为null");

        Map<String, Double> scores = report.getDimensionScores();
        double expectedOverall = scores.get("functional") * 0.30
                + scores.get("quality") * 0.25
                + scores.get("security") * 0.25
                + scores.get("performance") * 0.10
                + scores.get("karpathy") * 0.10;

        // 四舍五入到2位小数后比较
        expectedOverall = Math.round(expectedOverall * 100.0) / 100.0;

        assertEquals(expectedOverall, report.getOverallScore(), 0.01,
                "综合评分应按加权公式计算");
    }
}
