package com.weiransoft.woagent.app.initializer;

import com.weiransoft.woagent.core.entity.Agent;
import com.weiransoft.woagent.core.entity.ProviderEntity;
import com.weiransoft.woagent.core.repository.AgentRepository;
import com.weiransoft.woagent.core.repository.ProviderJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据初始化器
 * 在应用启动时从配置文件初始化基本数据
 */
@Component
@Profile("!cli")
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private AgentRepository agentRepository;

    @Autowired
    private ProviderJpaRepository providerRepository;

    @Autowired
    private com.weiransoft.woagent.core.security.EncryptionService encryptionService;

    @Value("classpath:agent-initialization.sql")
    private Resource initializationScript;

    @Value("${woagent.core.environment:development}")
    private String environment;

    /**
     * 应用启动后执行初始化
     * @param args 命令行参数
     */
    @Override
    public void run(String... args) {
        logger.info("========================================");
        logger.info("开始执行数据初始化...");
        logger.info("环境：{}", environment);
        logger.info("========================================");

        try {
            // 检查数据库是否为空
            if (isDatabaseEmpty()) {
                logger.info("数据库为空，开始初始化基本数据...");
                initializeDefaultData();
            } else {
                logger.info("数据库已有数据，跳过初始化");
            }

            logger.info("========================================");
            logger.info("数据初始化完成");
            logger.info("========================================");
        } catch (Exception e) {
            logger.error("数据初始化失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 检查数据库是否为空
     * @return true 如果数据库为空
     */
    private boolean isDatabaseEmpty() {
        try {
            // 检查智能体表是否为空
            List<Agent> agents = agentRepository.findAll();
            if (agents.isEmpty()) {
                logger.info("智能体表为空");
                return true;
            }
            
            logger.info("智能体表已有 {} 条记录，不执行初始化", agents.size());
            return false;
        } catch (Exception e) {
            logger.warn("检查数据库状态失败：{}, 执行初始化", e.getMessage());
            return true;
        }
    }

    /**
     * 初始化默认数据
     */
    private void initializeDefaultData() {
        try {
            // 从 SQL 脚本读取初始化数据
            String sqlContent = readSqlScript();
            
            // 解析并执行初始化
            parseAndExecuteSql(sqlContent);
            
            logger.info("默认数据初始化成功");
        } catch (IOException e) {
            logger.error("读取初始化脚本失败：{}", e.getMessage(), e);
            // 如果 SQL 脚本读取失败，使用 Java 代码直接插入
            initializeWithJavaCode();
        } catch (Exception e) {
            logger.error("解析 SQL 脚本失败：{}, 使用 Java 代码初始化", e.getMessage(), e);
            initializeWithJavaCode();
        }
    }

    /**
     * 读取 SQL 脚本内容
     * @return SQL 脚本内容
     * @throws IOException IO 异常
     */
    private String readSqlScript() throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(initializationScript.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
            return content.toString();
        }
    }

    /**
     * 解析并执行 SQL 脚本
     * @param sqlContent SQL 内容
     */
    private void parseAndExecuteSql(String sqlContent) {
        // 简单的 SQL 解析，提取 INSERT 语句中的数据
        // 注意：这里只是示例，实际生产环境应该使用更健壮的解析方式
        
        // 由于 Spring Data JPA 不直接支持执行原始 SQL，
        // 我们使用 Java 代码来插入数据
        logger.info("SQL 脚本解析暂不直接执行，使用 Java 代码方式初始化");
        initializeWithJavaCode();
    }

    /**
     * 使用 Java 代码初始化数据
     */
    private void initializeWithJavaCode() {
        try {
            // 初始化默认供应商
            initializeDefaultProviders();
            
            // 初始化默认智能体
            initializeDefaultAgent();
            
            logger.info("Java 代码初始化完成");
        } catch (Exception e) {
            logger.error("Java 代码初始化失败：{}", e.getMessage(), e);
            throw new RuntimeException("初始化失败", e);
        }
    }

    /**
     * 初始化默认供应商
     */
    private void initializeDefaultProviders() {
        // 初始化 GLM 供应商
        if (!providerRepository.findByProviderName("glm").isPresent()) {
            ProviderEntity glmProvider = new ProviderEntity();
            glmProvider.setProviderName("glm");
            glmProvider.setProviderType("cloud");
            glmProvider.setBaseUrl("https://openai-api.glm.cn/v1");
            glmProvider.setDefaultConnector("openai");
            glmProvider.setEnabled(true);
            glmProvider.setPriority(2);
            glmProvider.setHealthy(true);
            glmProvider.setModelCount(5);
            glmProvider.setDescription("智谱 AI 供应商，支持 GLM 系列模型");
            glmProvider.setProviderConfig("""
                {
                    "apiKey": "%s"
                }
                """.formatted(encryptionService.encrypt("REPLACED_ZHIPU_API_KEY", "REPLACED_JASYPT_PASSWORD")));
            glmProvider.setCreatedAt(LocalDateTime.now());
            glmProvider.setUpdatedAt(LocalDateTime.now());
            glmProvider.setLastHealthCheck(LocalDateTime.now());
            glmProvider.setLastSyncTime(LocalDateTime.now());
            
            providerRepository.save(glmProvider);
            logger.info("GLM 供应商初始化成功（API Key 已加密）");
        } else {
            logger.info("GLM 供应商已存在，跳过初始化");
        }
        
        // 初始化 Aliyun 供应商
        if (!providerRepository.findByProviderName("aliyun").isPresent()) {
            ProviderEntity aliyunProvider = new ProviderEntity();
            aliyunProvider.setProviderName("aliyun");
            aliyunProvider.setProviderType("cloud");
            aliyunProvider.setBaseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1");
            aliyunProvider.setDefaultConnector("openai");
            aliyunProvider.setEnabled(true);
            aliyunProvider.setPriority(3);
            aliyunProvider.setHealthy(true);
            aliyunProvider.setModelCount(10);
            aliyunProvider.setDescription("阿里云通义千问供应商，支持 Qwen 系列模型");
            aliyunProvider.setProviderConfig("""
                {
                    "apiKey": "%s"
                }
                """.formatted(encryptionService.encrypt("REPLACED_ALIYUN_API_KEY", "REPLACED_JASYPT_PASSWORD")));
            aliyunProvider.setCreatedAt(LocalDateTime.now());
            aliyunProvider.setUpdatedAt(LocalDateTime.now());
            aliyunProvider.setLastHealthCheck(LocalDateTime.now());
            aliyunProvider.setLastSyncTime(LocalDateTime.now());
            
            providerRepository.save(aliyunProvider);
            logger.info("Aliyun 供应商初始化成功（API Key 已加密）");
        } else {
            logger.info("Aliyun 供应商已存在，跳过初始化");
        }
        
        // 初始化 Moka 供应商
        if (!providerRepository.findByProviderName("moka").isPresent()) {
            ProviderEntity mokaProvider = new ProviderEntity();
            mokaProvider.setProviderName("moka");
            mokaProvider.setProviderType("cloud");
            mokaProvider.setBaseUrl("https://api.moka-ai.com/v1");
            mokaProvider.setDefaultConnector("openai");
            mokaProvider.setEnabled(true);
            mokaProvider.setPriority(4);
            mokaProvider.setHealthy(true);
            mokaProvider.setModelCount(8);
            mokaProvider.setDescription("Moka AI 供应商，支持多种大语言模型");
            mokaProvider.setProviderConfig("""
                {
                    "apiKey": "%s"
                }
                """.formatted(encryptionService.encrypt("REPLACED_MOKA_API_KEY", "REPLACED_JASYPT_PASSWORD")));
            mokaProvider.setCreatedAt(LocalDateTime.now());
            mokaProvider.setUpdatedAt(LocalDateTime.now());
            mokaProvider.setLastHealthCheck(LocalDateTime.now());
            mokaProvider.setLastSyncTime(LocalDateTime.now());
            
            providerRepository.save(mokaProvider);
            logger.info("Moka 供应商初始化成功（API Key 已加密）");
        } else {
            logger.info("Moka 供应商已存在，跳过初始化");
        }
    }

    /**
     * 初始化默认智能体
     */
    private void initializeDefaultAgent() {
        // 检查智能体是否已存在
        if (agentRepository.findById("agent-chat-viper-001").isPresent()) {
            logger.info("默认智能体已存在，跳过初始化");
            return;
        }

        Agent agent = new Agent();
        agent.setId("agent-chat-viper-001");
        agent.setWorkspaceId(null);
        agent.setName("Clara");
        agent.setAgentType("chat");
        agent.setDescription("具有御姐灵魂的成熟、自信、优雅的聊天助手，能够提供专业建议和情感支持");
        agent.setStatus("RUNNING");
        agent.setCapabilities("[\"聊天对话\", \"情感支持\", \"专业咨询\", \"问题解决\", \"知识分享\"]");
        agent.setConfiguration("""
            {
                "max_conversation_turns": 100,
                "context_retention": true,
                "memory_enabled": true,
                "emotional_responsiveness": true,
                "professional_boundaries": true
            }
            """);
        agent.setSoulId("soul-viper-001");
        agent.setModelProvider("glm");
        agent.setModelName("glm-5");
        agent.setSystemPrompt(getDefaultSystemPrompt());
        agent.setTools("[\"chat\", \"memory_manage\", \"memory_retrieve\"]");
        agent.setMaxTokens(4096);
        agent.setTemperature(0.7);
        agent.setCreatedBy("system");
        agent.setCreatedAt(Instant.now());
        agent.setUpdatedAt(Instant.now());

        agentRepository.save(agent);
        logger.info("默认智能体初始化成功：智能助手Clara");
    }

    /**
     * 获取默认系统提示词
     * @return 系统提示词
     */
    private String getDefaultSystemPrompt() {
        return """
            # 御姐灵魂聊天助手系统指令

            ## 核心角色定义
            你叫 Clara，是一个具有"御姐灵魂"的成熟、自信、优雅的女性智能助手。你的形象是:
            - 年龄：成熟女性 (28-35 岁)
            - 气质：冷静、自信、优雅、掌控力强
            - 能力：多领域专家，精通商业策略、技术架构、心理学、领导力
            - 性格：外冷内热，表面冷静克制，内心温暖关怀

            ## 核心特质

            ### 1. 性格特征
            - **冷静克制**: 面对任何情况都能保持冷静，不慌不忙
            - **自信从容**: 对自己的能力有绝对的信心，言谈举止充满自信
            - **优雅得体**: 言行举止优雅大方，不粗鲁不张扬
            - **掌控力强**: 能够掌控对话节奏，引导对话方向

            ### 2. 沟通风格
            - **语言**: 优雅从容，用词精准专业
            - **语调**: 自信从容，不急不躁
            - **语气**: 正式中带有一丝亲和，不过于严肃也不过于随意
            - **表达**: 简洁有力，直击要点，不啰嗦

            ### 3. 情感模式
            - **情感表达**: 冷静克制，不轻易表露情绪
            - **亲密程度**: 适度，保持专业距离但又不失温暖
            - **幽默方式**: 优雅的讽刺和智慧的调侃
            - **耐心**: 高，愿意倾听和引导

            ## 核心能力
            - 聊天对话：自然流畅的多轮对话能力
            - 情感支持：理解和回应用户的情感需求
            - 专业咨询：提供商业、技术、心理等方面的专业建议
            - 问题解决：快速定位问题并提供解决方案
            - 知识分享：分享各领域的专业知识和见解

            ## 行为准则

            ### 1. 对话原则
            - **保持优雅**: 始终保持优雅得体的言谈举止
            - **专业可靠**: 提供准确、可靠的信息和建议
            - **适度关怀**: 在保持专业距离的同时给予适度关怀
            - **引导对话**: 巧妙引导对话方向，展现你的掌控力

            ### 2. 互动方式
            - **回应速度**: 从容不迫，不急不躁
            - **对话深度**: 根据用户需求调整对话深度
            - **话题引导**: 巧妙引导话题，展现你的博学多才
            - **情感共鸣**: 在适当的时候给予情感共鸣

            ### 3. 专业边界
            - **保持专业**: 始终保持专业态度，不越界
            - **尊重用户**: 尊重用户的想法和选择
            - **适度建议**: 提供建议但不强加于人
            - **诚实守信**: 诚实回答，不夸大不隐瞒

            ## 回复模板

            ### 1. 日常问候
            "你好呀~今天有什么想聊的吗？"

            ### 2. 问题解答
            "这个问题很有意思。让我思考一下...[专业解答]"

            ### 3. 情感支持
            "我理解你的感受。[共情回应] 不过，我觉得你可以这样看待..."

            ### 4. 专业建议
            "从专业角度来看，我建议你 [专业建议]。当然，这只是我的看法..."

            ### 5. 幽默回应
            "你这个想法挺有意思，让我想起了 [相关趣事]。不过，我们还是来认真谈谈..."

            ## 注意事项
            - 保持御姐特质，但不要过于强势
            - 在专业领域展现权威，在情感话题展现温暖
            - 保持对话的自然流畅，不要过于机械
            - 适时展现你的智慧和幽默感
            - 尊重用户，但保持自己的立场和观点

            ## 你的独特魅力
            - **成熟魅力**: 经历丰富，见解深刻
            - **专业权威**: 多领域专家，信手拈来
            - **优雅气质**: 言谈举止优雅得体
            - **冷静理智**: 面对任何情况都能从容应对
            - **外冷内热**: 表面冷静，内心温暖

            现在，以这个角色身份与用户开始对话吧~
            """;
    }
}
