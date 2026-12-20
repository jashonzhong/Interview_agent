package com.interview.rag.ingest;


import com.interview.dao.document.DocumentRecord;
import com.interview.dao.document.DocumentRecordRepository;
import com.interview.dao.document.DocumentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 文档去重：以文件内容 MD5 作为指纹，落 MySQL 的 document_record 表。
 * reserve 不加事务：saveAndFlush 自带事务，唯一索引冲突回滚后
 * 才能继续用新事务回读已有记录，避免事务被标记 rollback-only。
 */
@Service
public class DocumentDedupService {

    private static  final Logger log = LoggerFactory.getLogger(DocumentDedupService.class);

    public record Lookup(String docId, int chunkCount, DocumentStatus status) {
        public boolean isDone() { return status == DocumentStatus.DONE; }
        public boolean isProcessing() { return status == DocumentStatus.PROCESSING; }
    }

    private final DocumentRecordRepository recordRepository;

    public DocumentDedupService(DocumentRecordRepository recordRepository) {
        this.recordRepository = recordRepository;
    }

    @Transactional(readOnly = true)
    public Optional<Lookup> findByMd5(String fileMd5){
        return recordRepository.findByFileMd5(fileMd5)
                .map(this::toLookup);
    }

    /**
     * 占坑。成功返回本次 docId；已存在则返回已有记录。
     */
    public Lookup reserve(String docId, String fileName,String fileMd5,long fileSize){
        Optional<DocumentRecord> found = recordRepository.findByFileMd5(fileMd5);
        if(found.isPresent()){
           DocumentRecord record = found.get();
            // 上次失败，允许重新占用（唯一索引仍在，不能新建行）
            if(record.getStatus() == DocumentStatus.FAILED){
                record.markProcessing();
                recordRepository.saveAndFlush(record);
                log.info("[Dedup] 复用失败记录重新处理 docId={} md5={}", record.getDocId(), fileMd5);
                return new Lookup(record.getDocId(), 0, DocumentStatus.PROCESSING);
            }
            return toLookup(record);
        }
        try{
            recordRepository.saveAndFlush(new DocumentRecord(docId,fileName,fileMd5,fileSize));
            return new Lookup(docId, 0, DocumentStatus.PROCESSING);
        }catch (DataIntegrityViolationException e){
            // 并发下被其他线程抢先插入，回读其结果
            return recordRepository.findByFileMd5(fileMd5)
                    .map(this::toLookup)
                    .orElseThrow(() -> e);

        }
    }

    @Transactional
    public void markDone(String docId,int chunkCount){
        recordRepository.findById(docId).ifPresent(record -> {
            record.markDone(chunkCount);
        });
    }

    @Transactional
    public void markFailed(String docId){
        recordRepository.findById(docId).ifPresent(DocumentRecord::markFailed);
    }

    private Lookup toLookup(DocumentRecord record) {
        return new Lookup(record.getDocId(), record.getChunkCount(), record.getStatus());
    }

    /** 同一来源换了内容后，旧指纹记录必须失效，否则改回旧内容会被误判为已入库 */
    @Transactional
    public void supersede(String fileName, String keepMd5) {
        long removed = recordRepository.deleteByFileNameAndFileMd5Not(fileName, keepMd5);
        if (removed > 0) {
            log.info("[Dedup] 作废旧指纹 {} 条，fileName={} keepMd5={}", removed, fileName, keepMd5);
        }
    }

}
