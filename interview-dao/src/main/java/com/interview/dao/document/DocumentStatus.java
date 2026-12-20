package com.interview.dao.document;


/**
 * PROCESSING:已占坑，正在切片入库
 * DONE:切片已经入库
 * FAILED:上次处理失败，允许重新上传重试
 */
public enum DocumentStatus {
    PROCESSING,
    DONE,
    FAILED
}
