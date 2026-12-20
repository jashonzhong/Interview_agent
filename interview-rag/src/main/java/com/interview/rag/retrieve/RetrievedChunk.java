package com.interview.rag.retrieve;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 融合后的一条召回结果。
 *
 * @param id      向量表主键，两路结果靠它对齐
 * @param content 切片正文
 * @param score   RRF 融合分
 * @param legs    命中了哪几路：vector / lexical / vector+lexical
 * @param source     文档名（来自切片元数据）
 * @param chunkIndex 该切片在文档内的序号（1-based，0 表示旧数据没有该元数据）
 */
@Schema(description = "融合后的一条召回结果")
public record RetrievedChunk(

        @Schema(description = "向量表主键，两路召回靠它对齐")
        String id,

        @Schema(description = "切片正文")
        String content,

        @Schema(description = "文档名，来自切片元数据")
        String source,

        @Schema(description = "切片在文档内的序号（1-based，0 表示旧数据无该元数据）")
        int chunkIndex,

        @Schema(description = "RRF 融合分，越大越相关")
        double score,

        @Schema(description = "命中的召回通道：vector / lexical / vector+lexical")
        String legs
) {
}
