package com.interview.rag.ingest;


import com.interview.dao.document.DocumentRecord;
import com.interview.rag.config.RagProperties;
import com.interview.rag.ingest.splitter.ChunkSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 文档摄取：原始文本 → 切片 → Embedding → 存 PGVector。
 * 去重：以内容 MD5 为指纹，命中 DONE 直接返回，不再切片；
 * 命中 PROCESSING 说明有并发上传正在处理，同样跳过。
 */
@Service
public class DocumentIngestService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentIngestService.class);

    private final VectorStore vectorStore;
    private final RagProperties  props;
    private final  Map<String, ChunkSplitter> splitters;
    private final DocumentDedupService dedupService;

    public DocumentIngestService(VectorStore vectorStore, RagProperties props,List<ChunkSplitter> splitterList,
                                 DocumentDedupService dedupService) {
        this.vectorStore = vectorStore;
        this.props = props;
        this.splitters = splitterList.stream()
                .collect(Collectors.toMap(ChunkSplitter::name, s->s));
        this.dedupService = dedupService;
    }

    /**
     * 摄取一段文本。
     *
     * @param rawText 原始文本
     * @param source  文档来源名（通常是文件名）
     */
    public IngestResult ingestText(String rawText, String source) {
        return ingestText(null, rawText, source, md5Of(rawText));
    }

    public IngestResult ingestText(String docId, String rawText, String source) {
        return ingestText(docId, rawText, source, md5Of(rawText));
    }
    public IngestResult ingestText(String docId,String rawText, String source,String fileMd5){
        String safeSource = sanitizeSource(source);
        String fingerprint = (fileMd5 == null || fileMd5.isBlank())?md5Of(rawText):fileMd5;
        int byteLength = rawText.getBytes(StandardCharsets.UTF_8).length;

        //1.快速路径；已存在就不碰向量库
        Optional<DocumentDedupService.Lookup> existing= dedupService.findByMd5(fingerprint);
        String effectiveDocId;
        if(existing.isPresent()){
            DocumentDedupService.Lookup hit = existing.get();
            // 只有异步消费者会带着自己占坑时的 docId 进来
            boolean sameDoc = docId != null && !docId.isBlank() && hit.docId().equals(docId);

            if(hit.isDone()){
                logger.info("[Ingest] 重复文件 md5={} docId={}，跳过切片", fingerprint, hit.docId());
                return new IngestResult(hit.docId(), safeSource, hit.chunkCount(),
                        rawText.length(), IngestStatus.DUPLICATE);
            }
            if(hit.isProcessing() && !sameDoc){
                logger.info("[Ingest] 文件正在处理中 md5={} docId={}，跳过", fingerprint, hit.docId());
                return new IngestResult(hit.docId(), safeSource, hit.chunkCount(),
                        rawText.length(), IngestStatus.PROCESSING);
            }
            // FAILED 允许重试；或者当前请求就是持有该 docId 的异步消费者
            effectiveDocId = hit.docId();
        }else{
            effectiveDocId = (docId != null && !docId.isBlank()) ? docId : UUID.randomUUID().toString();
        }
        //2.占坑，唯一索引兜底并发
        DocumentDedupService.Lookup reserved = dedupService.reserve(
                effectiveDocId, safeSource, fingerprint, byteLength);
        // 被别人抢先（docId 不同），或并发下该 docId 已经处理完成，都直接返回
        if(!reserved.docId().equals(effectiveDocId) || reserved.isDone()){
            IngestStatus status = reserved.isDone() ? IngestStatus.DUPLICATE : IngestStatus.PROCESSING;
            logger.info("[Ingest] 并发重复上传 md5={}，复用 docId={}", fingerprint, reserved.docId());
            return new IngestResult(reserved.docId(), safeSource, reserved.chunkCount(),
                    rawText.length(), status);
        }
        try{
        //清理同来源的就切片，保持幂等性，是覆盖

        Map<String, Object> baseMetadata = new HashMap<>();
        baseMetadata.put("source", safeSource);
        baseMetadata.put("docId", effectiveDocId);
        baseMetadata.put("uploadedAt", Instant.now().toString());
        baseMetadata.put("fileMd5", fingerprint);

        List<Document> chunks = resolveSplitter().split(rawText, baseMetadata);

        deleteBySource(safeSource);


        // 统一编号（策略层不负责编号，保证任何策略下 chunkIndex 都连续）
        List<Document> numbered = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            Map<String, Object> metadata = new HashMap<>(chunks.get(i).getMetadata());
            metadata.put("chunkIndex", i + 1);
            numbered.add(new Document(chunks.get(i).getText(), metadata));
        }
        vectorStore.add(numbered);

        dedupService.markDone(effectiveDocId, numbered.size());
        dedupService.supersede(safeSource, fingerprint);

        logger.info("[Ingest] source={} docId={} chars={} chunks={} strategy={}",
                safeSource, effectiveDocId, rawText.length(), numbered.size(), resolveSplitter().name());

        return new IngestResult(effectiveDocId, safeSource, numbered.size(),
                rawText.length(), IngestStatus.CREATED);
    } catch (RuntimeException e) {
            // 标记失败，允许下次上传重试
            dedupService.markFailed(effectiveDocId);
            throw e;
        }
    }

    private ChunkSplitter resolveSplitter() {
        ChunkSplitter splitter = splitters.get(props.getSplitter());
        if(splitter == null){
            logger.warn("[Ingest] 未知切片策略 {}，回退为 token", props.getSplitter());
            splitter = splitters.get("token");
        }
        return splitter;
    }

    /**
     * 来源名清洗：只保留字母/数字/下划线/中文/点/横线。
     * 因为过滤删除是拼表达式，允许引号会导致语法错误。
     */
    private String sanitizeSource(String source){
        if(source == null || source.isBlank()){
            return "upload-"+ UUID.randomUUID();
        }
        String cleaned = source.replaceAll("[^\\w\\u4e00-\\u9fa5\\.\\-_]", "_");
        return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
    }
    /**
     * 按来源删除向量。PgVector 支持 metadata 过滤删除；
     * 换别的向量库若不支持，这里降级为只告警，不影响写入。
     */
    private void deleteBySource(String source){
        try{
            vectorStore.delete("source == '"+source+"'");
        }catch(Exception e){
           logger.warn("[Ingest] 按 source 清理旧切片失败，source={}，err={}", source, e.getMessage());
        }
    }

    private String md5Of(String text){
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
    }
}
