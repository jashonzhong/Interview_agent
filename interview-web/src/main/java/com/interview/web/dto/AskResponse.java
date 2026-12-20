package com.interview.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * POST /api/ask 响应体
 */
@Schema(description = "问答响应")
public class AskResponse {

    @Schema(description = "模型回答，引用资料处带 [n] 编号")
    private String answer;



    public AskResponse() {}
    public AskResponse(String answer) { this.answer = answer; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
}
