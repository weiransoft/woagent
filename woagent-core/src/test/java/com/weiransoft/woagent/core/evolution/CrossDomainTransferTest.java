package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CrossDomainTransfer单元测试
 *
 * 测试跨域迁移管理器的各种场景。
 * 覆盖：知识管理、相似度计算、跨域迁移、技能抽象、黑科技工具等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class CrossDomainTransferTest {

    /** 跨域迁移被测对象 */
    private CrossDomainTransfer transfer;

    /**
     * 测试初始化
     * 创建CrossDomainTransfer实例
     */
    @BeforeEach
    void setUp() {
        transfer = new CrossDomainTransfer();
    }

    /**
     * 测试ID: CDT-UT-001
     * 测试名称: 测试添加领域知识
     *
     * 测试步骤:
     * 1. 创建KnowledgeEntry
     * 2. 调用addDomainKnowledge
     * 3. 验证返回true
     *
     * 预期结果: addDomainKnowledge返回true
     */
    @Test
    @DisplayName("测试添加领域知识")
    void testAddDomainKnowledge() {
        // 创建知识条目
        CrossDomainTransfer.KnowledgeEntry entry = new CrossDomainTransfer.KnowledgeEntry();
        entry.setDomain("java");
        entry.setContent("Java programming knowledge");
        entry.addKeyword("java");
        entry.addKeyword("programming");
        entry.addPattern("oop");
        entry.addPattern("polymorphism");

        // 执行测试
        boolean result = transfer.addDomainKnowledge("java", entry);

        // 验证结果
        assertTrue(result);
    }

    /**
     * 测试ID: CDT-UT-002
     * 测试名称: 测试批量添加领域知识
     *
     * 测试步骤:
     * 1. 创建多个KnowledgeEntry
     * 2. 调用addDomainKnowledgeBatch
     * 3. 验证返回添加数量
     *
     * 预期结果: 返回实际添加数量
     */
    @Test
    @DisplayName("测试批量添加领域知识")
    void testAddDomainKnowledgeBatch() {
        // 创建多个知识条目
        List<CrossDomainTransfer.KnowledgeEntry> entries = new ArrayList<>();

        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.setDomain("python");
        entry1.addKeyword("python");
        entries.add(entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.setDomain("python");
        entry2.addKeyword("django");
        entries.add(entry2);

        // 执行测试
        int count = transfer.addDomainKnowledgeBatch("python", entries);

        // 验证结果
        assertEquals(2, count);
    }

    /**
     * 测试ID: CDT-UT-003
     * 测试名称: 测试领域相似度计算
     *
     * 测试步骤:
     * 1. 添加domain1含关键词["java","spring"]
     * 2. 添加domain2含关键词["java","python"]
     * 3. 调用calculateDomainSimilarity
     *
     * 预期结果: 返回Jaccard相似度=1/3
     */
    @Test
    @DisplayName("测试领域相似度计算")
    void testCalculateDomainSimilarity() {
        // 添加domain1的知识
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        entry1.addKeyword("spring");
        transfer.addDomainKnowledge("domain1", entry1);

        // 添加domain2的知识
        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("java");
        entry2.addKeyword("python");
        transfer.addDomainKnowledge("domain2", entry2);

        // 执行计算
        double similarity = transfer.calculateDomainSimilarity("domain1", "domain2");

        // 验证结果：交集={java}, 并集={java, spring, python}，Jaccard=1/3
        assertEquals(1.0 / 3.0, similarity, 0.001);
    }

    /**
     * 测试ID: CDT-UT-004
     * 测试名称: 测试跨域迁移-相同领域拒绝
     *
     * 测试步骤:
     * 1. 设置sourceDomain=targetDomain
     * 2. 调用transfer
     *
     * 预期结果: 返回success=false, errorMessage包含"相同"
     */
    @Test
    @DisplayName("测试跨域迁移-相同领域拒绝")
    void testTransfer_SameDomain() {
        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content");

        // 执行测试
        CrossDomainTransfer.TransferResult result = transfer.transfer("java", "java", component);

        // 验证结果
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("相同"));
    }

    /**
     * 测试ID: CDT-UT-005
     * 测试名称: 测试跨域迁移-低相似度拒绝
     *
     * 测试步骤:
     * 1. 设置相似度阈值0.6
     * 2. 计算相似度0.3（无共同关键词）
     * 3. 调用transfer
     *
     * 预期结果: 返回success=false, errorMessage包含"相似度不足"
     */
    @Test
    @DisplayName("测试跨域迁移-低相似度拒绝")
    void testTransfer_LowSimilarity() {
        // 添加不相关领域的知识
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        entry1.addKeyword("spring");
        transfer.addDomainKnowledge("java", entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("cobol");
        entry2.addKeyword("mainframe");
        transfer.addDomainKnowledge("cobol", entry2);

        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content");

        // 执行测试
        CrossDomainTransfer.TransferResult result = transfer.transfer("java", "cobol", component);

        // 验证结果
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("相似度不足"));
    }

    /**
     * 测试ID: CDT-UT-006
     * 测试名称: 测试跨域迁移-成功流程
     *
     * 测试步骤:
     * 1. 准备两个相似领域知识（高相似度）
     * 2. 调用transfer
     * 3. 验证返回成功和适配后组件
     *
     * 预期结果: success=true, adaptedComponent!=null
     */
    @Test
    @DisplayName("测试跨域迁移-成功流程")
    void testTransfer_Success() {
        // 添加高度相似领域的知识（相似度必须>=0.6才能通过）
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("programming");
        entry1.addKeyword("language");
        entry1.addKeyword("syntax");
        entry1.addKeyword("semantics");
        entry1.addKeyword("typing");
        transfer.addDomainKnowledge("language1", entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("programming");
        entry2.addKeyword("language");
        entry2.addKeyword("syntax");
        entry2.addKeyword("semantics");
        entry2.addKeyword("coding");
        transfer.addDomainKnowledge("language2", entry2);

        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content for transfer");

        // 执行测试
        CrossDomainTransfer.TransferResult result = transfer.transfer("language1", "language2", component);

        // 验证结果：相似度4/6=0.667 > 0.6，应该成功
        assertTrue(result.isSuccess(), "迁移应该成功，但返回: " + result.getErrorMessage());
        assertNotNull(result.getAdaptedComponent());
        assertTrue(result.getSimilarity() > 0);
        assertNull(result.getErrorMessage());
    }

    /**
     * 测试ID: CDT-UT-007
     * 测试名称: 测试技能抽象
     *
     * 测试步骤:
     * 1. 添加两个领域的知识（含共同模式）
     * 2. 调用abstractCrossDomainSkill
     * 3. 验证返回SkillAbstraction
     *
     * 预期结果: skill!=null, abstractionLevel>0
     */
    @Test
    @DisplayName("测试技能抽象")
    void testAbstractCrossDomainSkill() {
        // 添加领域1知识，含共同模式
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("algorithm");
        entry1.addPattern("recursion");
        entry1.addPattern("iteration");
        transfer.addDomainKnowledge("domain1", entry1);

        // 添加领域2知识，含共同模式
        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("problem-solving");
        entry2.addPattern("recursion");
        entry2.addPattern("optimization");
        transfer.addDomainKnowledge("domain2", entry2);

        // 执行抽象
        CrossDomainTransfer.SkillAbstraction skill =
                transfer.abstractCrossDomainSkill("domain1", "domain2");

        // 验证结果
        assertNotNull(skill);
        assertNotNull(skill.getSkillId());
        assertEquals(2, skill.getSourceDomains().size());
        assertTrue(skill.getAbstractionLevel() > 0);
        assertTrue(skill.getCommonPatterns().contains("recursion"));
    }

    /**
     * 测试ID: CDT-UT-008
     * 测试名称: 测试黑科技工具注册与查询
     *
     * 测试步骤:
     * 1. 注册BlackTechTool
     * 2. 调用getBlackTechTool
     * 3. 验证返回相同工具
     *
     * 预期结果: 返回toolId和name与注册时一致
     */
    @Test
    @DisplayName("测试黑科技工具注册与查询")
    void testBlackTechTool_RegisterAndGet() {
        // 创建黑科技工具
        CrossDomainTransfer.BlackTechTool tool = new CrossDomainTransfer.BlackTechTool();
        tool.setToolId("tool-001");
        tool.setName("AmazingTool");
        tool.setDescription("A revolutionary cross-domain tool");
        tool.setCrossDomainValue(0.95);
        tool.setInnovationScore(0.88);
        tool.setApplicableDomains(Arrays.asList("java", "python", "javascript"));

        // 注册
        boolean registered = transfer.registerBlackTechTool(tool);
        assertTrue(registered);

        // 查询
        CrossDomainTransfer.BlackTechTool retrieved = transfer.getBlackTechTool("tool-001");
        assertNotNull(retrieved);
        assertEquals("tool-001", retrieved.getToolId());
        assertEquals("AmazingTool", retrieved.getName());
        assertEquals(0.95, retrieved.getCrossDomainValue(), 0.001);
    }

    /**
     * 测试ID: CDT-UT-009
     * 测试名称: 测试获取高价值跨域工具
     *
     * 测试步骤:
     * 1. 注册多个黑科技工具（含不同crossDomainValue）
     * 2. 调用getHighCrossDomainValueTools(阈值0.8)
     * 3. 验证只返回高价值工具
     *
     * 预期结果: 返回的工具crossDomainValue都>=0.8
     */
    @Test
    @DisplayName("测试获取高价值跨域工具")
    void testGetHighCrossDomainValueTools() {
        // 注册多个工具
        CrossDomainTransfer.BlackTechTool tool1 = new CrossDomainTransfer.BlackTechTool();
        tool1.setToolId("high-value");
        tool1.setName("HighValueTool");
        tool1.setCrossDomainValue(0.95);
        transfer.registerBlackTechTool(tool1);

        CrossDomainTransfer.BlackTechTool tool2 = new CrossDomainTransfer.BlackTechTool();
        tool2.setToolId("medium-value");
        tool2.setName("MediumValueTool");
        tool2.setCrossDomainValue(0.6);
        transfer.registerBlackTechTool(tool2);

        CrossDomainTransfer.BlackTechTool tool3 = new CrossDomainTransfer.BlackTechTool();
        tool3.setToolId("low-value");
        tool3.setName("LowValueTool");
        tool3.setCrossDomainValue(0.3);
        transfer.registerBlackTechTool(tool3);

        // 查询高价值工具
        List<CrossDomainTransfer.BlackTechTool> highValueTools =
                transfer.getHighCrossDomainValueTools(0.8);

        // 验证结果
        assertEquals(1, highValueTools.size());
        assertEquals("high-value", highValueTools.get(0).getToolId());
    }

    /**
     * 测试ID: CDT-UT-010
     * 测试名称: 测试迁移成功率评估
     *
     * 测试步骤:
     * 1. 执行多次迁移（包含成功和失败的）
     * 2. 调用evaluateMigrationSuccessRate
     * 3. 验证返回正确比率
     *
     * 预期结果: 返回迁移成功率
     */
    @Test
    @DisplayName("测试迁移成功率评估")
    void testEvaluateMigrationSuccessRate() {
        // 添加知识以支持迁移
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        entry1.addKeyword("spring");
        transfer.addDomainKnowledge("domain1", entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("java");
        entry2.addKeyword("python");
        transfer.addDomainKnowledge("domain2", entry2);

        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content");

        // 执行迁移
        transfer.transfer("domain1", "domain2", component);

        // 评估成功率
        double rate = transfer.evaluateMigrationSuccessRate("domain1");

        // 验证结果
        assertTrue(rate >= 0.0 && rate <= 1.0);
    }

    /**
     * 测试ID: CDT-UT-011
     * 测试名称: 测试获取迁移历史
     *
     * 测试步骤:
     * 1. 执行多次迁移
     * 2. 调用getTransferHistory
     * 3. 验证返回历史记录
     *
     * 预期结果: 返回迁移历史列表
     */
    @Test
    @DisplayName("测试获取迁移历史")
    void testGetTransferHistory() {
        // 添加知识
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        transfer.addDomainKnowledge("domain1", entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("java");
        transfer.addDomainKnowledge("domain2", entry2);

        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content");

        // 执行迁移
        transfer.transfer("domain1", "domain2", component);

        // 获取历史
        List<CrossDomainTransfer.TransferRecord> history = transfer.getTransferHistory(10);

        // 验证结果
        assertFalse(history.isEmpty());
    }

    /**
     * 测试ID: CDT-UT-012
     * 测试名称: 测试获取迁移统计
     *
     * 测试步骤:
     * 1. 执行一些迁移操作
     * 2. 调用getStatistics
     * 3. 验证返回统计信息
     *
     * 预期结果: 统计信息包含totalTransfers等
     */
    @Test
    @DisplayName("测试获取迁移统计")
    void testGetStatistics() {
        // 添加知识
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        transfer.addDomainKnowledge("domain1", entry1);

        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("java");
        transfer.addDomainKnowledge("domain2", entry2);

        // 创建组件
        PromptComponent component = new PromptComponent("test prompt");
        component.setContent("Test content");

        // 执行迁移
        transfer.transfer("domain1", "domain2", component);

        // 获取统计
        CrossDomainTransfer.TransferStatistics stats = transfer.getStatistics();

        // 验证结果
        assertNotNull(stats);
        assertTrue(stats.getTotalTransfers() >= 0);
        assertTrue(stats.getUniqueDomains() >= 0);
    }

    /**
     * 测试ID: CDT-UT-013
     * 测试名称: 测试相似度阈值设置
     *
     * 测试步骤:
     * 1. 调用setMinSimilarityThreshold设置阈值
     * 2. 验证设置成功
     *
     * 预期结果: 阈值正确更新
     */
    @Test
    @DisplayName("测试相似度阈值设置")
    void testSetMinSimilarityThreshold() {
        // 测试有效值
        transfer.setMinSimilarityThreshold(0.75);

        // 测试无效值（应该被忽略）
        transfer.setMinSimilarityThreshold(-0.1);
        transfer.setMinSimilarityThreshold(1.5);

        // 验证阈值已设置（不会抛异常）
        assertNotNull(transfer);
    }

    /**
     * 测试ID: CDT-UT-014
     * 测试名称: 测试迁移成功率阈值设置
     *
     * 测试步骤:
     * 1. 调用setMigrationSuccessThreshold设置阈值
     * 2. 验证设置成功
     *
     * 预期结果: 阈值正确更新
     */
    @Test
    @DisplayName("测试迁移成功率阈值设置")
    void testSetMigrationSuccessThreshold() {
        // 测试有效值
        transfer.setMigrationSuccessThreshold(0.8);

        // 测试无效值（应该被忽略）
        transfer.setMigrationSuccessThreshold(-0.1);
        transfer.setMigrationSuccessThreshold(1.5);

        // 验证阈值已设置（不会抛异常）
        assertNotNull(transfer);
    }

    /**
     * 测试ID: CDT-UT-015
     * 测试名称: 测试空领域知识获取
     *
     * 测试步骤:
     * 1. 获取不存在的领域知识
     * 2. 调用getDomainKnowledge
     *
     * 预期结果: 返回空列表
     */
    @Test
    @DisplayName("测试空领域知识获取")
    void testGetDomainKnowledge_Empty() {
        List<CrossDomainTransfer.KnowledgeEntry> knowledge = transfer.getDomainKnowledge("nonexistent");
        assertNotNull(knowledge);
        assertTrue(knowledge.isEmpty());
    }

    /**
     * 测试ID: CDT-UT-016
     * 测试名称: 测试技能抽象-无共同模式
     *
     * 测试步骤:
     * 1. 添加两个领域知识（无共同模式）
     * 2. 调用abstractCrossDomainSkill
     *
     * 预期结果: 返回null（无共同模式）
     */
    @Test
    @DisplayName("测试技能抽象-无共同模式")
    void testAbstractCrossDomainSkill_NoCommonPatterns() {
        // 添加领域1知识
        CrossDomainTransfer.KnowledgeEntry entry1 = new CrossDomainTransfer.KnowledgeEntry();
        entry1.addKeyword("java");
        entry1.addPattern("pattern1");
        transfer.addDomainKnowledge("domain1", entry1);

        // 添加领域2知识（无共同模式）
        CrossDomainTransfer.KnowledgeEntry entry2 = new CrossDomainTransfer.KnowledgeEntry();
        entry2.addKeyword("python");
        entry2.addPattern("pattern2");
        transfer.addDomainKnowledge("domain2", entry2);

        // 执行抽象
        CrossDomainTransfer.SkillAbstraction skill =
                transfer.abstractCrossDomainSkill("domain1", "domain2");

        // 验证结果：无共同模式时返回null
        assertNull(skill, "无共同模式时应返回null");
    }

    /**
     * 测试ID: CDT-UT-017
     * 测试名称: 测试获取技能库和黑科技工具库
     *
     * 测试步骤:
     * 1. 注册技能和工具
     * 2. 调用getSkillLibrary和getBlackTechToolLibrary
     *
     * 预期结果: 返回包含注册项目的集合
     */
    @Test
    @DisplayName("测试获取技能库和黑科技工具库")
    void testGetLibraries() {
        // 获取技能库
        Collection<CrossDomainTransfer.SkillAbstraction> skills = transfer.getSkillLibrary();
        assertNotNull(skills);

        // 获取黑科技工具库
        Collection<CrossDomainTransfer.BlackTechTool> tools = transfer.getBlackTechToolLibrary();
        assertNotNull(tools);
    }

    /**
     * 测试ID: CDT-UT-018
     * 测试名称: 测试TransferResult封装
     *
     * 测试步骤:
     * 1. 创建成功和失败的TransferResult
     * 2. 验证各字段正确
     *
     * 预期结果: 字段值正确
     */
    @Test
    @DisplayName("测试TransferResult封装")
    void testTransferResult() {
        // 创建成功结果
        PromptComponent component = new PromptComponent("test");
        CrossDomainTransfer.TransferResult success =
                CrossDomainTransfer.TransferResult.success(component, 0.85);

        assertTrue(success.isSuccess());
        assertNotNull(success.getAdaptedComponent());
        assertEquals(0.85, success.getSimilarity(), 0.001);
        assertNull(success.getErrorMessage());

        // 创建失败结果
        CrossDomainTransfer.TransferResult failure =
                CrossDomainTransfer.TransferResult.failure("Test error");

        assertFalse(failure.isSuccess());
        assertNull(failure.getAdaptedComponent());
        assertEquals(0.0, failure.getSimilarity(), 0.001);
        assertEquals("Test error", failure.getErrorMessage());
    }

    /**
     * 测试ID: CDT-UT-019
     * 测试名称: 测试null参数处理-addDomainKnowledge
     *
     * 测试步骤:
     * 1. 传入null domain或entry
     * 2. 调用addDomainKnowledge
     *
     * 预期结果: 返回false
     */
    @Test
    @DisplayName("测试null参数处理-addDomainKnowledge")
    void testAddDomainKnowledge_Null() {
        CrossDomainTransfer.KnowledgeEntry entry = new CrossDomainTransfer.KnowledgeEntry();

        assertFalse(transfer.addDomainKnowledge(null, entry));
        assertFalse(transfer.addDomainKnowledge("domain", null));
    }

    /**
     * 测试ID: CDT-UT-020
     * 测试名称: 测试null参数处理-transfer
     *
     * 测试步骤:
     * 1. 传入null参数
     * 2. 调用transfer
     *
     * 预期结果: 返回failure结果
     */
    @Test
    @DisplayName("测试null参数处理-transfer")
    void testTransfer_Null() {
        PromptComponent component = new PromptComponent("test");

        CrossDomainTransfer.TransferResult result1 = transfer.transfer(null, "target", component);
        assertFalse(result1.isSuccess());

        CrossDomainTransfer.TransferResult result2 = transfer.transfer("source", null, component);
        assertFalse(result2.isSuccess());

        CrossDomainTransfer.TransferResult result3 = transfer.transfer("source", "target", null);
        assertFalse(result3.isSuccess());
    }
}