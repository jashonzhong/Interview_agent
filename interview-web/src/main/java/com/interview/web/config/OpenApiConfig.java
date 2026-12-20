package com.interview.web.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档元信息。
 * 访问 http://localhost:8080/doc.html 查看 Knife4j 界面。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI interviewCopilotOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Interview Copilot API")
                .description("""
                        Java 后端面试模拟 Agent 平台。
                        检索链路：bge-m3 向量召回 + PG 词法召回 → RRF 融合 → 拼 Prompt → DeepSeek。
                        """)
                .version("v0.0.1")
                .license(new License().name("Apache 2.0")));
    }
}
