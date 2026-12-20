package com.interview.rag.mq;


import com.interview.rag.ingest.DocumentIngestService;
import com.interview.rag.ingest.IngestResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
/**
 * 文档摄取消费者：同步转异步的执行端。
 * 这里不加 try-catch —— 抛异常才会触发重试，重试耗尽后由 DLX 转到死信队列。
 */
@Component
public class DocumentIngestConsumer {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestConsumer.class);

    private final DocumentIngestService ingestService;

    public DocumentIngestConsumer(DocumentIngestService ingestService) {
        this.ingestService = ingestService;
    }
    @RabbitListener(queues = RagMqConfig.INGEST_QUEUE)
    public void onMessage(DocumentIngestMessage message){
        long start = System.currentTimeMillis();
        log.info("[IngestConsumer] 开始处理 docId={} file={} chars={},md5={}",
                message.docId(), message.fileName(), message.content().length(),message.fileMd5());

        IngestResult result = ingestService.ingestText(
                message.docId(), message.content(), message.fileName(),message.fileMd5());

        log.info("[IngestConsumer] 处理完成 docId={} chunks={} status={} 耗时={}ms",
                result.docId(), result.chunkCount(), result.status(),
                System.currentTimeMillis() - start);
    }
}
