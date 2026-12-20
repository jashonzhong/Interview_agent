package com.interview.rag.mq;


import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 文档摄取相关队列声明。
 *
 * 队列带 DLX：消费失败重试耗尽后进入死信队列，避免消息被无限重投或直接丢弃。
 */
@Configuration
public class RagMqConfig {

    public static final String INGEST_EXCHANGE = "doc.ingest.exchange";
    public static final String INGEST_QUEUE = "doc.ingest.queue";
    public static final String INGEST_ROUTING_KEY = "doc.ingest";

    public static final String INGEST_DLX = "doc.ingest.dlx";
    public static final String INGEST_DLQ = "docingest.queue.dlq";
    public static final String INGEST_DLQ_ROUTING_KEY = "doc.ingest.dlq";

    @Bean
    public DirectExchange ingestExchange() {
        return new DirectExchange(INGEST_EXCHANGE,true,false);
    }

    @Bean
    public Queue ingestQueue(){
        return QueueBuilder.durable(INGEST_QUEUE)
                .deadLetterExchange(INGEST_DLX)
                .deadLetterRoutingKey(INGEST_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding ingestBinding(){
        return BindingBuilder.bind(ingestQueue()).to(ingestExchange()).with(INGEST_ROUTING_KEY);
    }

    @Bean
    public DirectExchange ingestDlx(){
        return new DirectExchange(INGEST_DLX,true,false);
    }

    @Bean
    public Queue ingestDlq(){
        return QueueBuilder.durable(INGEST_DLQ)
                .build();
    }

    @Bean
    public Binding ingestDlqBinding(){
        return BindingBuilder.bind(ingestDlq()).to(ingestDlx()).with(INGEST_DLQ_ROUTING_KEY);
    }
    /**
     * JSON 序列化：管理台里能直接看懂消息体，
     * 比 Java 原生序列化安全（避免反序列化漏洞）也可跨语言消费。
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
