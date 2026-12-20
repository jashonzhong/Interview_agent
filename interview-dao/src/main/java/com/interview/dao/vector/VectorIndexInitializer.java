package com.interview.dao.vector;

import com.interview.dao.config.PgVectorProperties;
import jakarta.persistence.criteria.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 向量表上的检索索引 DDL。
 * 放在 ApplicationRunner 里执行而不是 @PostConstruct：
 * 必须等 PgVectorStore 的 initializeSchema 把表建出来之后再建索引。
 * 优先级最高，保证在 DataInitializer 灌数据之前索引就绪。
 */
@Component
public class VectorIndexInitializer implements ApplicationRunner, Ordered {

    private static final Logger log = LoggerFactory.getLogger(VectorIndexInitializer.class);

    private final JdbcTemplate jdbc;
    private final PgVectorProperties props;

    public VectorIndexInitializer(JdbcTemplate jdbc, PgVectorProperties props) {
        this.jdbc = jdbc;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String table = props.getTableName();
        try{
            // pg_trgm 是官方 PG 镜像自带的 contrib 扩展，不需要额外安装
            jdbc.execute("CREATE EXTENSION IF NOT EXISTS pg_trgm");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_"+table+"_content_trgm"
                    +" ON "+table+" USING GIN (content gin_trgm_ops)");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_" + table + "_content_fts "
                    + "ON " + table + " USING gin (to_tsvector('simple', content))");
            log.info("[VectorIndex] 全文 + trigram 索引已就绪，table={}", table);
        }catch (Exception e){
            log.warn("[VectorIndex] 创建索引失败（词法检索会退化为全表扫描），err={}", e.getMessage());
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
