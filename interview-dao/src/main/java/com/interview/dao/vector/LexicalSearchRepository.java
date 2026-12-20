package com.interview.dao.vector;


import com.interview.dao.config.PgVectorProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 词法检索：直接查 PGVector 表上的全文索引，不走向量。
 * 两路条件：
 * - to_tsvector('simple', content) @@ plainto_tsquery('simple', ?)  → 英文/缩写精确匹配（ABA、CMS GC、Redis）
 * - content ILIKE '%q%'                                            → 中文短语兜底（simple 配置无法切中文词）
 * 排序 = ts_rank + trigram similarity 加权。
 */
@Repository
public class  LexicalSearchRepository{

    private static final Logger log = LoggerFactory.getLogger(LexicalSearchRepository.class);

    private  final JdbcTemplate jdbcTemplate;
    private final PgVectorProperties props;

    public LexicalSearchRepository(@Qualifier("pgVectorJdbcTemplate") JdbcTemplate jdbcTemplate, PgVectorProperties props) {
        this.jdbcTemplate = jdbcTemplate;
        this.props = props;
    }

    public List<ChunkHit> search(String query,int topK){
        if(query==null||query.isBlank()){
            return List.of();
        }
        //表名来自于配置文件，属于可信输入
        String sql = """
                 SELECT id::text AS id, content,
                 metadata->>'source' AS source,
                 COALESCE((metadata->>'chunkIndex')::int, 0) AS chunk_index,
                 ts_rank(to_tsvector('simple', content), plainto_tsquery('simple', ?)) * 0.35
                 + similarity(content, ?) * 0.35
                 + CASE WHEN COALESCE(metadata->>'headingPath',' ') ILIKE ? THEN 0.30 ELSE 0 END AS score
                 FROM %s
                 WHERE to_tsvector('simple',content) @@ plainto_tsquery('simple',?)
                 OR content ILIKE ?
                 ORDER BY score DESC
                 LIMIT ?
                """.formatted(props.getTableName());
        try{
            String like ="%"+query+"%";
            return jdbcTemplate.query(
                    sql,
                    (rs,rowNum)-> new ChunkHit(rs.getString("id"),rs.getString("content"), rs.getString("source"),rs.getInt("chunk_index") ,rs.getDouble("score")),
                    query,query,like,query,like,topK
            );
        }catch (Exception e){
            // 词法路失败不能拖垮问答，降级成纯向量
            log.warn("[Lexical] 检索失败，本次降级为纯向量：{}", e.getMessage());
            return List.of();

        }
    }
}
