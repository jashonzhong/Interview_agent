package com.interview.web.controller;

import com.interview.common.api.Result;
import com.interview.common.exception.BizException;
import com.interview.rag.ingest.DocumentDedupService;
import com.interview.rag.ingest.DocumentIngestService;
import com.interview.rag.ingest.IngestResult;
import com.interview.rag.ingest.IngestStatus;
import com.interview.rag.mq.DocumentIngestMessage;
import com.interview.rag.mq.DocumentIngestProducer;
import com.interview.web.dto.DocumentUploadResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Tag(name = "文档管理", description = "面经文档上传、切分与向量入库，按内容 MD5 去重")
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final Set<String> ALLOWED_EXT = Set.of("md", "txt", "markdown");
    private static final long MAX_BYTES = 5L * 1024L * 1024L;

    private final DocumentIngestService ingestService;
    private final DocumentIngestProducer ingestProducer;
    private final DocumentDedupService dedupService;

    public DocumentController(DocumentIngestService ingestService,
                              DocumentIngestProducer ingestProducer,
                              DocumentDedupService dedupService) {
        this.ingestService = ingestService;
        this.ingestProducer = ingestProducer;
        this.dedupService = dedupService;
    }

    @Operation(summary = "上传文档（同步）",
            description = "等待切分与 Embedding 完成。内容重复时直接返回 EXISTS，不会重复写入向量库")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<DocumentUploadResponse> upload(
            @Parameter(description = "Markdown 或 TXT 文件，最大 5MB")
            @RequestParam("file") MultipartFile file) throws IOException {
        UploadPayload payload = validateAndRead(file);

        IngestResult result = ingestService.ingestText(
                null, payload.content(), payload.fileName(), payload.md5());

        return Result.ok(new DocumentUploadResponse(
                result.docId(),
                payload.fileName(),
                result.chunkCount(),
                payload.size(),
                Instant.now().toString(),
                statusText(result.status())
        ));
    }

    @Operation(summary = "上传文档（异步）",
            description = "立即返回 202 与 docId。内容重复时直接返回 EXISTS，不会重复投递消息")
    @PostMapping(value = "/upload/async", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Result<DocumentUploadResponse>> uploadAsync(
            @Parameter(description = "Markdown 或 TXT 文件，最大 5MB")
            @RequestParam("file") MultipartFile file) throws IOException {
        UploadPayload payload = validateAndRead(file);

        // 入队前先判重，避免重复消息进 MQ
        Optional<DocumentDedupService.Lookup> existing = dedupService.findByMd5(payload.md5());
        if (existing.isPresent()) {
            DocumentDedupService.Lookup hit = existing.get();
            String status = hit.isDone() ? "EXISTS" : "PROCESSING";
            return ResponseEntity.ok(Result.ok(new DocumentUploadResponse(
                    hit.docId(), payload.fileName(), hit.chunkCount(),
                    payload.size(), Instant.now().toString(), status)));
        }

        String docId = UUID.randomUUID().toString();
        DocumentDedupService.Lookup reserved = dedupService.reserve(
                docId, payload.fileName(), payload.md5(), payload.size());

        // 并发下被其他请求抢先，按已有记录返回
        if (!reserved.docId().equals(docId)) {
            String status = reserved.isDone() ? "EXISTS" : "PROCESSING";
            return ResponseEntity.ok(Result.ok(new DocumentUploadResponse(
                    reserved.docId(), payload.fileName(), reserved.chunkCount(),
                    payload.size(), Instant.now().toString(), status)));
        }

        String submittedAt = Instant.now().toString();
        try {
            ingestProducer.submit(new DocumentIngestMessage(
                    docId, payload.fileName(), payload.content(), payload.size(),
                    submittedAt, payload.md5()));
        } catch (RuntimeException e) {
            // 投递失败要释放占坑，否则该 MD5 会一直卡在 PROCESSING
            dedupService.markFailed(docId);
            throw e;
        }

        return ResponseEntity.accepted().body(Result.ok(new DocumentUploadResponse(
                docId, payload.fileName(), 0, payload.size(), submittedAt, "PROCESSING")));
    }

    private String statusText(IngestStatus status) {
        return switch (status) {
            case CREATED -> "DONE";
            case DUPLICATE -> "EXISTS";
            case PROCESSING -> "PROCESSING";
        };
    }

    /** 校验 + 读文本 + 算内容指纹，两个接口共用 */
    private UploadPayload validateAndRead(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BizException(400, "文件为空，请选择 .md 或 .txt 文件");
        }

        String originalName = StringUtils.cleanPath(
                Objects.requireNonNullElse(file.getOriginalFilename(), ""));

        String ext = extensionOf(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException(400, "仅支持 .md / .txt，当前文件类型: " + (ext.isEmpty() ? "未知" : ext));
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(400, "文件超过 5MB 限制");
        }

        byte[] bytes = file.getBytes();
        String md5 = DigestUtils.md5DigestAsHex(bytes);

        String content = new String(bytes, StandardCharsets.UTF_8);
        // 去掉 UTF-8 BOM，否则首个切片开头会带不可见字符，影响检索
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }
        if (content.isBlank()) {
            throw new BizException(400, "文件内容为空");
        }
        return new UploadPayload(originalName, content, file.getSize(), md5);
    }

    private record UploadPayload(String fileName, String content, long size, String md5) {
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
