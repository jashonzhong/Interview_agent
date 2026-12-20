package com.interview.dao.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 向量库装配：PGVector 的 VectorStore 由 dao 层统一提供。
 *
 * 关键点：
 * 1. 这里不注册 DataSource bean —— 一旦注册，Spring Boot 会认为数据源已被用户接管，
 *    从而放弃 spring.datasource.*（MySQL）的自动配置，JPA 就没库可用了。
 *    所以 PG 数据源只在方法内部创建，只对外暴露带名字的 JdbcTemplate。
 * 2. EmbeddingModel 由 rag 层的 RagConfig 提供（DashScope OpenAI 兼容模式），
 *    这里只做注入，不关心具体厂商 —— 向量库与模型解耦。
 */
@Configuration
@EnableConfigurationProperties(PgVectorProperties.class)
public class PgVectorStoreConfig {

    @Bean
    public JdbcTemplate pgVectorJdbcTemplate(PgVectorProperties props) {
        return new JdbcTemplate(buildDataSource(props));
    }

    @Bean
    public VectorStore vectorStore(JdbcTemplate pgVectorJdbcTemplate,
                                   EmbeddingModel embeddingModel,
                                   PgVectorProperties props) {
        return PgVectorStore.builder(pgVectorJdbcTemplate, embeddingModel)
                .vectorTableName(props.getTableName())
                .dimensions(props.getDimensions())
                .indexType(props.getIndexType())
                .distanceType(props.getDistanceType())
                .initializeSchema(props.isInitializeSchema())
                .build();
    }

    private DataSource buildDataSource(PgVectorProperties props) {
        return DataSourceBuilder.create()
                .driverClassName("org.postgresql.Driver")
                .url(props.getUrl())
                .username(props.getUsername())
                .password(props.getPassword())
                .build();
    }
}
