package com.interview.agent.agent;


import com.interview.agent.config.AgentProperties;
import com.interview.agent.context.InterviewContext;
import com.interview.agent.context.InterviewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;

/**
 * 出题 Agent：只看技术方向、题号和历史题目，产出单道面试题。
 */
@Component
public class QuestionAgent {

    private static  final Logger log = LoggerFactory.getLogger(QuestionAgent.class);

    private static final String SYSTEM = """
            你是一位有 5 年经验的 Java 后端面试官，正在对候选人进行技术面试。
            出题要求：
            1. 严格围绕候选人指定的技术方向，不要跑题
            2. 严格按给定的「当前题目难度」出题：基础考概念辨析，中档考原理与实现，拔高考场景设计与问题排查
            3. 严禁与历史题目重复，也不要换汤不换药
            4. 一次只问一个点，不要在一道题里堆叠多个问题
            5. 只输出题目正文，不要编号、不要答案、不要解释、不要任何前缀
            """;

    private final ChatClient chatClient;

    private final AgentProperties props;

    public QuestionAgent(ChatClient.Builder builder, AgentProperties props) {
        this.chatClient = builder.defaultSystem(SYSTEM).build();
        this.props = props;
    }

    public String generate(InterviewContext context) {
        String topic = StringUtils.hasText(context.getTopic())
                ? context.getTopic() : InterviewTopic.JAVA_BASIC.getLabel();
        String difficulty = difficultyOf(context.getQuestionIndex(), context.getTotalQuestions());
        context.setDifficulty(difficulty);

        String history = context.getAskedQuestions().isEmpty()
                ? "(暂无)"
                : context.getAskedQuestions().stream()
                  .map(q -> "- " + q)
                  .collect(Collectors.joining("\n"));

        String user = """
                技术方向：%s
                当前第 %d 题（共 %d 题）
                当前题目难度：%s
                已出过的题目（严禁重复，也不要换个说法再问）：
                %s

                请给出第 %d 题。
                """.formatted(topic, context.getQuestionIndex(), context.getTotalQuestions(),
                difficulty, history, context.getQuestionIndex());

        try {
            String question = chatClient.prompt().user(user).call().content();
            if (StringUtils.hasText(question)) {
                return question.strip();
            }
        } catch (Exception e) {
            log.warn("[QuestionAgent] 出题失败，使用兜底题目", e);
        }
        return "请谈谈你对 %s 中「核心机制」的理解，并结合一个实际场景说明。".formatted(topic);
    }

    /**
     * 难度梯度：前 30% 基础、中间 40% 中档、后 30% 拔高。
     */
    private String difficultyOf(int index, int total) {
        if (total <= 1) {
            return "基础";
        }
        int basic = Math.max(1, (int) Math.round(total * 0.3));
        int mid = Math.max(1, (int) Math.round(total * 0.4));
        if (index <= basic) {
            return "基础";
        }
        if (index <= basic + mid) {
            return "中档";
        }
        return "拔高";
    }


}
