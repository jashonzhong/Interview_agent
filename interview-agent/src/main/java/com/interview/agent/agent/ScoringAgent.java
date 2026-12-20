package com.interview.agent.agent;

import com.interview.agent.agent.model.ScoreResult;
import com.interview.agent.context.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 评分 Agent：知识点准确性 0.6 + 逻辑清晰度 0.4，输出 0-10 分与评语。
 */
@Component
public class ScoringAgent {

    private static final Logger log = LoggerFactory.getLogger(ScoringAgent.class);

    private static final String SYSTEM = """
            你是资深 Java 后端面试官，负责给候选人的回答打分。
            评分维度与权重：
            1. 知识点准确性（权重 0.6）：概念是否正确、关键要点是否齐全
            2. 逻辑清晰度（权重 0.4）：表达是否有层次、因果关系是否清楚
            要求：
            1. 分数范围 0-10，保留一位小数
            2. 评语不超过 60 字，先肯定亮点，再指出主要不足
            3. 严格按标准答案评估，不要放水
            4. 只输出 JSON，不要 markdown 代码块，不要任何解释
            """;

    private final ChatClient chatClient;
    private final AgentJsonParser jsonParser;

    public ScoringAgent(ChatClient.Builder builder, AgentJsonParser jsonParser) {
        this.chatClient = builder.defaultSystem(SYSTEM).build();
        this.jsonParser = jsonParser;
    }

    public ScoreResult score(InterviewContext context){
        String user= """
                面试题目：%s
                标准答案：%s
                首次回答：%s
                追问回答：%s

                请输出 JSON：{"score": 8.5, "comment": "评语"}
                """.formatted(
                nullSafe(context.getOriginalQuestion()),
                nullSafe(context.getReferenceAnswer()),
                nullSafe(context.getFirstAnswer()),
                nullSafe(context.getFollowUpAnswer()));
        try {
            String raw = chatClient.prompt().user(user).call().content();
            ScoreResult result = jsonParser.parse(raw, ScoreResult.class);
            if (result == null) {
                return ScoreResult.fallback();
            }
            double score = Math.clamp(result.score(), 0, 10);
            String comment = StringUtils.hasText(result.comment())
                    ? result.comment().strip() : "无评语";
            return new ScoreResult(score, comment);
        } catch (Exception e) {
            log.warn("[ScoringAgent] 评分失败，使用兜底分", e);
            return ScoreResult.fallback();
        }
    }

    private String nullSafe(String value) {
        return StringUtils.hasText(value) ? value : "(无)";
    }
}
