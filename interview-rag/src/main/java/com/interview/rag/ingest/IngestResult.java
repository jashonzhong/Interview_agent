package com.interview.rag.ingest;

/**
 * 文档摄取结果。
 *
 * @param docId      本次摄取的文档唯一标识（UUID），写入向量元数据，便于后续按文档删除
 * @param source     清洗后的文档来源名
 * @param chunkCount 切片数量
 * @param charCount  原始字符数
 * @param status     摄取状态,CREATED/DUPLICATE/PROCESSING
 */
public record IngestResult(String docId, String source, int chunkCount, int charCount, IngestStatus status) {
}
