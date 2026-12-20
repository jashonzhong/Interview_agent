package com.interview.rag.mq;

import java.io.Serializable;

/**
 * 文档摄取消息。
 * 目前把文件内容直接塞进消息体，适合 MB 级以内的文本。
 * 再大就要改成"落对象存储 + 只传路径"，避免 MQ 大消息阻塞。
 */
public record DocumentIngestMessage(
        String docId,
        String fileName,
        String content,
        long size,
        String submittedAt,
        String fileMd5
) implements Serializable {
}
