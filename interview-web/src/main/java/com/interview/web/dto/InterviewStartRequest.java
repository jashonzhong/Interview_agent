package com.interview.web.dto;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "面试开始请求")
public class InterviewStartRequest {
    @Schema(description = "会话 ID，不传则服务端生成", example = "demo-session-1")
    @Size(max = 64, message = "sessionId 长度不能超过 64")
    private String sessionId;

    @Schema(description = "技术方向，可选：Java 基础 / JVM / Redis / MySQL / Spring",
            example = "Redis",
            allowableValues = {"Java 基础", "JVM", "Redis", "MySQL", "Spring"},
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "技术方向不能为空")
    @Size(max = 64, message = "topic 长度不能超过 64")
    private String topic;


    @Schema(description = "总题数，默认取 interview.agent.max-rounds", example = "3")
    @Min(value = 1, message = "总题数至少为 1")
    @Max(value = 20, message = "总题数最多为 20")
    private Integer totalQuestions;



    public String getSessionId() { return sessionId; }

    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getTopic() { return topic; }

    public void setTopic(String topic) { this.topic = topic; }

    public Integer getTotalQuestions() { return totalQuestions; }

    public void setTotalQuestions(Integer totalQuestions) { this.totalQuestions = totalQuestions; }
}
