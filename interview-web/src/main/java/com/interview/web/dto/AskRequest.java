package com.interview.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * POST /api/ask 请求体
 */
@Schema(description = "问答请求")
public class AskRequest {

    @Schema(description = "用户问题", example = "Redis 缓存穿透怎么解决？",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "问题不能为空")
    @Size(max = 2000, message = "问题长度不能超过 2000 字")
    private String question;

    /** 可不传，由服务端生成；传了则限制长度防止穿透到 Redis key */
    @Schema(description = "会话 ID，不传则服务端生成并通过 X-Session-Id 响应头返回",
            example = "550e8400-e29b-41d4-a716-446655440000")
    @Size(max = 64, message = "sessionId 长度不能超过 64")
    private String sessionId;

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
}
