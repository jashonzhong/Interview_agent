package com.interview.mcp;

import com.interview.mcp.protocol.McpStdioServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * MCP Server 启动类，支持两种传输模式：
 * - stdio（默认）：WebApplicationType.NONE，stdout 只输出 JSON-RPC 报文
 * - sse：MCP_TRANSPORT=sse 或 --mcp.transport=sse，启动 Servlet 容器暴露 /mcp/sse
 *
 * 主 Web 服务（interview-web）已依赖本模块并扫描 com.interview，
 * SSE 端点会自动挂到主服务端口上，无需单独部署。
 */
@SpringBootApplication(
        scanBasePackages = {
                "com.interview.mcp",
                "com.interview.agent",
                "com.interview.rag.config",
                "com.interview.rag.retrieve",
                "com.interview.rag.service",
                "com.interview.dao.config",
                "com.interview.dao.vector",
                "com.interview.dao.memory"
        },
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class,
                JpaRepositoriesAutoConfiguration.class,
                RabbitAutoConfiguration.class
        }
)
public class InterviewMcpApplication {

    private final static Logger log = LoggerFactory.getLogger(InterviewMcpApplication.class);

    public static void main(String[] args) {
        if (isSseTransport(args)) {
            new SpringApplicationBuilder(InterviewMcpApplication.class)
                    .web(WebApplicationType.SERVLET)
                    .bannerMode(Banner.Mode.OFF)
                    .properties("server.port=8081")
                    .run(args);
            log.info("[MCP] HTTP SSE mode started: GET /mcp/sse, POST /mcp/message");
            return;
        }

        ConfigurableApplicationContext context = new SpringApplicationBuilder(InterviewMcpApplication.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .run(args);
        int exitCode = 0;
        try {
            context.getBean(McpStdioServer.class).serve();
        } catch (Exception e) {
            log.error("[MCP] STDIO server 异常退出", e);
            exitCode = 1;
        }
        int finalExitCode = exitCode;
        System.exit(SpringApplication.exit(context, () -> finalExitCode));
    }

    private static boolean isSseTransport(String[] args) {
        String transport = System.getenv("MCP_TRANSPORT");
        if (transport == null || transport.isBlank()) {
            transport = System.getenv("INTERVIEW_MCP_TRANSPORT");
        }
        for (String arg : args) {
            if (arg.startsWith("--mcp.transport=")) {
                transport = arg.substring("--mcp.transport=".length());
            } else if (arg.startsWith("--interview.mcp.transport=")) {
                transport = arg.substring("--interview.mcp.transport=".length());
            }
        }
        return "sse".equalsIgnoreCase(transport) || "http".equalsIgnoreCase(transport);
    }
}
