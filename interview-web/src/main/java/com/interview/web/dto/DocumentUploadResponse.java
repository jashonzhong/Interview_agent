package com.interview.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "文档上传结果")
public record DocumentUploadResponse(

        @Schema(description = "文档 ID", example = "9f8c2b1a-3d4e-4f5a-8b6c-7d8e9f0a1b2c")
        String docId,

        @Schema(description = "文件名", example = "redis-interview.md")
        String fileName,

        @Schema(description = "切片数量；异步提交时为 0", example = "12")
        int chunkCount,

        @Schema(description = "文件字节数", example = "20480")
        long size,

        @Schema(description = "提交时间（ISO-8601）", example = "2026-11-27T01:30:00Z")
        String uploadedAt,

        @Schema(description = "处理状态：DONE 已入库 / EXISTS 内容重复 / PROCESSING 处理中",
                example = "DONE")
        String status
) {
}
