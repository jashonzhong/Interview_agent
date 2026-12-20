package com.interview.dao.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * 文档上传记录，核心作用是按文件内容指纹去重。
 * file_md5 唯一索引兜底并发上传，避免"先查后插"的竞态。
 */
@Entity
@Table(
        name = "document_record",
        uniqueConstraints = @UniqueConstraint(name = "uk_document_file_md5", columnNames = "file_md5"),
        indexes = @Index(name = "idx_document_file_name", columnList = "file_name")
)
public class DocumentRecord {

    @Id
    @Column(name = "doc_id", length = 36, nullable = false)
    private String docId;

    @Column(name = "file_name", length = 255, nullable = false)
    private String fileName;

    /** 32 位小写十六进制 */
    @Column(name = "file_md5", length = 32, nullable = false)
    private String fileMd5;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "chunk_count", nullable = false)
    private int chunkCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    private DocumentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DocumentRecord() {
    }

    public DocumentRecord(String docId, String fileName, String fileMd5, long fileSize) {
        Instant now = Instant.now();
        this.docId = docId;
        this.fileName = fileName;
        this.fileMd5 = fileMd5;
        this.fileSize = fileSize;
        this.chunkCount = 0;
        this.status = DocumentStatus.PROCESSING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markProcessing() {
        this.status = DocumentStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }

    public void markDone(int chunkCount) {
        this.chunkCount = chunkCount;
        this.status = DocumentStatus.DONE;
        this.updatedAt = Instant.now();
    }

    public void markFailed() {
        this.status = DocumentStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    public String getDocId() { return docId; }
    public String getFileName() { return fileName; }
    public String getFileMd5() { return fileMd5; }
    public long getFileSize() { return fileSize; }
    public int getChunkCount() { return chunkCount; }
    public DocumentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
