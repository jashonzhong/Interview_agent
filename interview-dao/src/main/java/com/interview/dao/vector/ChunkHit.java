package com.interview.dao.vector;
/** 词法检索命中的一个切片 */
public record ChunkHit (
        String id,
        String content,
        String source,
        int chunkIndex,
        double score
){
}
