package com.interview.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.agent.context.InterviewContext;
import com.interview.agent.context.InterviewTopic;
import com.interview.agent.orchestrator.InterviewOrchestrator;
import com.interview.common.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class InterviewStartTool implements Tool {

    private final InterviewOrchestrator orchestrator;
    private final ObjectMapper objectMapper;

    public InterviewStartTool(InterviewOrchestrator orchestrator, ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "interview_start";
    }

    @Override
    public String description() {
        return "启动一场模拟面试：按指定技术方向和题目数量生成第一道面试题，返回 sessionId 与第一题。"
                + "内部复用 InterviewOrchestrator.start()，后续用 interview_submit_answer 提交回答。";
    }

    @Override
    public Map<String, Object> paramSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("direction", ToolSchemas.stringEnum("技术方向", InterviewTopic.labels()));
        properties.put("questionCount", ToolSchemas.integer("题目数量，范围 1-20，不传默认 3", 1, 20));
        return ToolSchemas.object(properties, List.of("direction", "questionCount"));
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String rawDirection = ToolArgs.requiredString(arguments, "direction");
        String direction = InterviewTopic.fromLabel(rawDirection).getLabel();
        Integer questionCount = ToolArgs.optionalInt(arguments, "questionCount", null, 1, 20);

        InterviewContext context = orchestrator.start(null, direction, questionCount);
        return objectMapper.valueToTree(InterviewViews.startView(context)).toPrettyString();
    }
}
