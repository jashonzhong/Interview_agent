package com.interview.rag.ingest;

public enum IngestStatus {
    /** 首次入库，切片已写入 */
    CREATED,
    /** 内容指纹已存在且处理完成，本次跳过 */
    DUPLICATE,
    /** 相同内容正在处理中（并发上传） */
    PROCESSING
}
