package com.interview.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 需要先起 docker/docker-compose.yml 里的 MySQL + PGVector，并配好
 * DEEPSEEK_API_KEY / DASHSCOPE_API_KEY，否则上下文加载会失败。
 */
@SpringBootTest
class InterviewCopilotApplicationTests {

    @Test
    void contextLoads() {
    }

}
