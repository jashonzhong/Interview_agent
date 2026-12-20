package com.interview.web;

import com.interview.mcp.InterviewMcpApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * 唯一启动类。
 *
 * 注意两处显式声明：启动类在 com.interview.web 下，而各分层模块位于
 * com.interview.rag / com.interview.dao / com.interview.agent，默认扫描范围覆盖不到，
 * 所以必须把扫描根提到 com.interview。
 */
@SpringBootApplication
@ComponentScan(
        basePackages = "com.interview",
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {InterviewMcpApplication.class}
        )
)
@EnableJpaRepositories(basePackages = "com.interview")
@EntityScan("com.interview")
public class InterviewCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterviewCopilotApplication.class, args);
    }

}
