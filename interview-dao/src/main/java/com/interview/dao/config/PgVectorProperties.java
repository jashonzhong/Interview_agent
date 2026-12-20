package com.interview.dao.config;

import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * PGVector 连接与索引配置，对应 application.yaml 里的 app.pgvector.*
 *
 * 为什么单独一套连接参数？
 * MySQL 是业务主库（spring.datasource.*），PGVector 只存向量，两个库必须分开。
 */
@ConfigurationProperties(prefix = "app.pgvector")
public class PgVectorProperties {

    private String url = "jdbc:postgresql://localhost:5432/interview_copilot";
    private String username = "ic";
    private String password = "ic123";

    /** 向量表名 */
    private String tableName = "vector_store";

    /** 与 Embedding 模型输出维度必须一致，bge-small-zh-v1.5 默认 1024 */
    private int dimensions = 1024;

    private boolean initializeSchema = true;

    private PgVectorStore.PgIndexType indexType = PgVectorStore.PgIndexType.HNSW;

    private PgVectorStore.PgDistanceType distanceType = PgVectorStore.PgDistanceType.COSINE_DISTANCE;

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }

    public int getDimensions() { return dimensions; }
    public void setDimensions(int dimensions) { this.dimensions = dimensions; }

    public boolean isInitializeSchema() { return initializeSchema; }
    public void setInitializeSchema(boolean initializeSchema) { this.initializeSchema = initializeSchema; }

    public PgVectorStore.PgIndexType getIndexType() { return indexType; }
    public void setIndexType(PgVectorStore.PgIndexType indexType) { this.indexType = indexType; }

    public PgVectorStore.PgDistanceType getDistanceType() { return distanceType; }
    public void setDistanceType(PgVectorStore.PgDistanceType distanceType) { this.distanceType = distanceType; }
}
