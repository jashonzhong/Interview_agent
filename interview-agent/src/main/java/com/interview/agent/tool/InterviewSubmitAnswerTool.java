package com.interview.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.agent.context.InterviewContext;
import com.interview.agent.orchestrator.InterviewOrchestrator;
import com.interview.common.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class InterviewSubmitAnswerTool implements Tool {

    private final InterviewOrchestrator orchestrator;
    private final ObjectMapper objectMapper;

    public InterviewSubmitAnswerTool(InterviewOrchestrator orchestrator, ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "interview_submit_answer";
    }

    @Override
    public String description() {
        return "提交模拟面试回答：返回追问问题或下一道题、本轮得分和面试状态。"
                + "内部复用 InterviewOrchestrator.submitAnswer()，调用前需先通过 interview_start 获取 sessionId。";
    }

    @Override
    public Map<String, Object> paramSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        Map<String, Object> sessionId = ToolSchemas.string("面试会话 ID，来自 interview_start 的返回");
        sessionId.put("maxLength", 64);
        properties.put("sessionId", sessionId);
        Map<String, Object> answer = ToolSchemas.string("候选人的回答内容");
        answer.put("maxLength", 5000);
        properties.put("answer", answer);
        return ToolSchemas.object(properties, List.of("sessionId", "answer"));
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String sessionId = ToolArgs.requiredString(arguments, "sessionId");
        if (sessionId.length() > 64) {
            throw new IllegalArgumentException("参数 sessionId 长度不能超过 64");
        }
        String answer = ToolArgs.requiredString(arguments, "answer");
        if (answer.length() > 5000) {
            throw new IllegalArgumentException("参数 answer 长度不能超过 5000");
        }

        InterviewContext context = orchestrator.submitAnswer(sessionId, answer);
        return objectMapper.valueToTree(InterviewViews.answerView(context)).toPrettyString();
    }
}
