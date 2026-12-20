package com.interview.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "面试回答请求")
public class InterviewAnswerRequest {

    @Schema(description = "会话ID", example = "会话ID")
    @NotBlank(message = "会话ID不能为空")
    @Size(max = 64, message = "会话ID长度不能超过 64")
    private String sessionId;

    @Schema(description = "回答内容", example = "回答内容")
    @NotBlank(message = "回答内容不能为空")
    @Size(max = 5000, message = "回答内容长度不能超过 5000")
    private String answer;

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
}
