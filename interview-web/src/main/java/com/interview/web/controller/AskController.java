package com.interview.web.controller;

import com.interview.common.api.Result;
import com.interview.rag.service.RagService;
import com.interview.web.dto.AskRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

/**
 * 流式提问（SSE）。
 *
 * curl -N -X POST http://localhost:8080/api/ask \
 *   -H "Content-Type: application/json" \
 *   -d '{"question":"Redis 缓存穿透怎么解决？"}'
 */
@Tag(name = "问答", description = "RAG 问答：混合召回 → 拼 Prompt → DeepSeek 生成，支持流式与非流式")
@RestController
public class AskController {

    private final RagService ragService;

    public AskController(RagService ragService) {
        this.ragService = ragService;
    }

    @Operation(
            summary = "流式问答（SSE）",
            description = "返回 text/event-stream 逐块推送；未传 sessionId 时由服务端生成并通过 X-Session-Id 响应头返回"
    )
    @ApiResponse(responseCode = "200", description = "SSE 事件流，每块为一段回答文本",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = String.class)))
    @PostMapping(value = "/api/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> ask(@Valid @RequestBody AskRequest request, HttpServletResponse response) {
        String sessionId = StringUtils.hasText(request.getSessionId())?request.getSessionId(): UUID.randomUUID().toString();
        response.setHeader("X-Session-Id",sessionId);
        return ragService.askStream(sessionId,request.getQuestion());
    }

    @Operation(summary = "非流式问答", description = "一次性返回完整回答，便于 curl / 简单前端调用")
    @PostMapping("/api/ask/2")
    public Result<String> ask(@Valid @RequestBody AskRequest request) {
        String sessionId = StringUtils.hasText(request.getSessionId())?request.getSessionId(): UUID.randomUUID().toString();
        return Result.ok(ragService.ask(sessionId,request.getQuestion()));
    }

    @Operation(summary = "清空会话记忆", description = "删除该 sessionId 在 Redis 中的多轮对话历史")
    @DeleteMapping("/api/memory/{sessionId}")
    public Result<Void> clearMemory(
            @Parameter(description = "会话 ID", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable String sessionId){
        ragService.clearSession(sessionId);
        return Result.ok();
    }
}
