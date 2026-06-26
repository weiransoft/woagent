package com.weiransoft.woagent.app.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import javax.sql.DataSource;
import java.util.Properties;

/**
 * JPA 配置类
 * 启用 JPA repositories 扫描和实体管理
 */
@Configuration
@EnableJpaRepositories(
    basePackages = {
        "com.weiransoft.woagent.core.repository",
        "com.weiransoft.woagent.business.workflow",
        "com.weiransoft.woagent.business.repository",
        "com.weiransoft.woagent.business.task.repository",
        "com.weiransoft.woagent.business.swarm.repository",
        "com.weiransoft.woagent.business.observability.analysis.repository",
        "com.weiransoft.woagent.business.longtask.repository"
    }
)
public class JpaConfig {

    @Value("${spring.profiles.active:default}")
    private String activeProfile;

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        LocalContainerEntityManagerFactoryBean emf = new LocalContainerEntityManagerFactoryBean();
        emf.setDataSource(dataSource);
        emf.setPackagesToScan(
            "com.weiransoft.woagent.core.entity",
            "com.weiransoft.woagent.business.entity",
            "com.weiransoft.woagent.business.task.entity",
            "com.weiransoft.woagent.business.workflow.entity",
            "com.weiransoft.woagent.business.swarm.entity",
            "com.weiransoft.woagent.business.observability.analysis.entity",
            "com.weiransoft.woagent.business.longtask.entity"
        );
        emf.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Properties properties = new Properties();

        // 根据 profile 选择 Hibernate 方言
        String dialect;
        if ("cli".equals(activeProfile)) {
            dialect = "org.hibernate.community.dialect.SQLiteDialect";
        } else {
            dialect = "org.hibernate.dialect.MySQLDialect";
        }
        properties.setProperty("hibernate.dialect", dialect);

        properties.setProperty("hibernate.hbm2ddl.auto", "none");
        properties.setProperty("hibernate.show_sql", "false");
        properties.setProperty("hibernate.format_sql", "false");
        properties.setProperty("hibernate.jdbc.batch_size", "50");
        properties.setProperty("hibernate.order_inserts", "true");
        properties.setProperty("hibernate.order_updates", "true");
        properties.setProperty("hibernate.jdbc.fetch_size", "100");
        properties.setProperty("hibernate.temp.use_jdbc_metadata_defaults", "false");
        properties.setProperty("hibernate.schema_generation.create_mode", "none");
        properties.setProperty("hibernate.schema_generation.drop_mode", "none");
        properties.setProperty("hibernate.generate_statistics", "false");
        emf.setJpaProperties(properties);

        return emf;
    }
}
