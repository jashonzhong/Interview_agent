package com.interview.rag.ingest.splitter;


import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

/**
 * 切片策略。
 * 只负责"把一篇文档切成若干切片"，不关心向量化和入库，
 * 这样换策略（固定长度 / Markdown 语义 / 后续的 PDF 版面分析）不影响服务层。
 */
public interface ChunkSplitter {

    /** 策略名，对应配置 interview.rag.splitter */
    String name();


    /**
     * @param text         文档全文
     * @param baseMetadata 需要带到每个切片上的元数据（source、docId、uploadedAt）
     */
    List<Document> split(String text, Map<String, Object> baseMetadata);
}
