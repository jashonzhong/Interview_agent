package com.interview.web.config;

import com.interview.rag.ingest.DocumentIngestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 启动时把 classpath:knowledge/demo.md 灌进向量库，省去手工调接口。
 * 后续文档多了以后会改成走 MQ 异步摄取。
 */
@Component
@ConditionalOnProperty(name = "interview.rag.load-demo-on-startup", havingValue = "true")
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final DocumentIngestService ingestService;

    public DataInitializer(DocumentIngestService ingestService) {
        this.ingestService = ingestService;
    }

    @Override
    public void run(ApplicationArguments args) {
        ClassPathResource resource = new ClassPathResource("knowledge/demo.md");
        if (!resource.exists()) {
            return;
        }
        try {
            String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            var result = ingestService.ingestText(content, "demo-redis-interview.md");
            log.info("[DataInitializer] demo 面经已入库：{} 字符 / {} 切片", content.length(), result.chunkCount());

        } catch (Exception e) {
            log.warn("[DataInitializer] demo 面经灌库失败，已跳过（不影响服务启动）：{}", e.getMessage());
        }
    }

}
