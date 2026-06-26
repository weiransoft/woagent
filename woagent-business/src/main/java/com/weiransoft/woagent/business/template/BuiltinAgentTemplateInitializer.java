package com.weiransoft.woagent.business.template;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import com.weiransoft.woagent.core.repository.AgentTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 内置角色模板初始化器
 *
 * 在应用启动时自动加载内置角色模板到数据库
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Component
@ConditionalOnProperty(name = "woagent.template.init-enabled", havingValue = "true", matchIfMissing = true)
public class BuiltinAgentTemplateInitializer implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(BuiltinAgentTemplateInitializer.class);

    /**
     * 内置模板文件路径
     */
    private static final String BUILTIN_TEMPLATES_FILE = "builtin-agent-templates.json";

    /**
     * 智能体模板仓库
     */
    private final AgentTemplateRepository templateRepository;

    /**
     * 构造函数
     * @param templateRepository 智能体模板仓库
     */
    @Autowired(required = false)
    public BuiltinAgentTemplateInitializer(AgentTemplateRepository templateRepository) {
        this.templateRepository = templateRepository;
    }

    /**
     * 应用启动时执行
     * @param args 应用参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        logger.info("开始初始化内置角色模板...");

        try {
            List<AgentTemplateEntity> templates = loadTemplatesFromJson();
            if (templates.isEmpty()) {
                logger.warn("未从 JSON 文件加载到任何模板");
                return;
            }

            int savedCount = 0;
            for (AgentTemplateEntity template : templates) {
                try {
                    templateRepository.save(template);
                    savedCount++;
                } catch (Exception e) {
                    logger.warn("保存模板失败（跳过）: {}, 错误: {}", template.getName(), e.getMessage());
                }
            }
            logger.info("内置角色模板初始化完成，成功保存 {} 个模板", savedCount);
        } catch (Exception e) {
            logger.error("初始化内置角色模板失败: {}", e.getMessage());
        }
    }

    /**
     * 从 JSON 文件加载模板
     * @return 模板列表
     * @throws IOException IO 异常
     */
    private List<AgentTemplateEntity> loadTemplatesFromJson() throws IOException {
        List<AgentTemplateEntity> templates = new ArrayList<>();

        ClassPathResource resource = new ClassPathResource(BUILTIN_TEMPLATES_FILE);
        if (!resource.exists()) {
            logger.warn("内置模板文件不存在: {}", BUILTIN_TEMPLATES_FILE);
            return templates;
        }

        try (InputStream inputStream = resource.getInputStream()) {
            ObjectMapper objectMapper = new ObjectMapper();

            // 直接解析为模板列表
            templates = objectMapper.readValue(inputStream, new TypeReference<List<AgentTemplateEntity>>() {});

            // 设置内置标志
            for (AgentTemplateEntity template : templates) {
                template.setIsBuiltin(true);
                template.setStatus(true);
                template.setVersion("1.0");
                template.setUsageCount(0);
            }
        }

        return templates;
    }
}
