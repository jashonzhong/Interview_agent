package com.interview.rag.mq;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 文档摄取的 MQ 生产者：只负责投递，不关心切片和 Embedding 怎么做。
 */
@Component
public class DocumentIngestProducer {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestProducer.class);

    private final RabbitTemplate rabbitTemplate;

    public DocumentIngestProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void submit(DocumentIngestMessage message){
        rabbitTemplate.convertAndSend(
                RagMqConfig.INGEST_EXCHANGE,
                RagMqConfig.INGEST_ROUTING_KEY,
                message);

        log.info("[IngestProducer] 已投递 docId={} file={} size={}B",
                message.docId(), message.fileName(), message.size());
    }
}
