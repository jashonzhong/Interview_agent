package com.interview.mcp.sse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * MCP HTTP+SSE 传输端点（MCP 2024-11-05 规范）：
 * GET  /mcp/sse                             建立 SSE 长连接，推送 endpoint 事件
 * POST /mcp/message?sessionId=xxx           提交 JSON-RPC 报文（202 Accepted）
 */
@RestController
public class McpSseController {

    private final McpSseSessionManager sessionManager;

    public McpSseController(McpSseSessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @GetMapping(value = "${interview.mcp.sse.path:/mcp/sse}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect() {
        return sessionManager.openSession();
    }

    @PostMapping(value = "${interview.mcp.sse.message-path:/mcp/message}")
    public ResponseEntity<Void> message(
            @RequestParam("sessionId") String sessionId,
            @RequestBody(required = false) String body) {
        if (!StringUtils.hasText(sessionId) || !sessionManager.exists(sessionId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        if (!StringUtils.hasText(body)) {
            return ResponseEntity.badRequest().build();
        }
        if (!sessionManager.submit(sessionId, body)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.accepted().build();
    }
}
