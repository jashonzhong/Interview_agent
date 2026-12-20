package com.interview.agent.agent;

import com.interview.agent.agent.model.FollowUpDecision;
import com.interview.agent.config.AgentProperties;
import com.interview.agent.context.InterviewContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;


/**
 * 追问判断 Agent：覆盖率低于 80% 时生成 1 个针对性追问。
 */
@Component
public class FollowUpAgent {

    private static final Logger log = LoggerFactory.getLogger(FollowUpAgent.class);

    private static final String SYSTEM = """
            你是资深 Java 后端面试官，负责判断是否需要追问。
            判断规则：
            1. 对照标准答案，如果候选人回答覆盖了 80% 以上的关键知识点，不需要追问
            2. 否则找出最关键的 1 个遗漏点，生成一个具体、可回答的追问
            3. 追问只聚焦 1 个知识点，只能是一个问句：严禁把两个问题拼在一起（如“A 是什么？B 有什么不同？”或“请说明 A 以及 B”），问号最多出现 1 个并放在句末
            4. 追问不要重复原问题，也不要重复已经问过的追问
            5. 只输出 JSON，不要 markdown 代码块，不要任何解释
            """;

    private final ChatClient chatClient;
    private final AgentProperties props;
    private final AgentJsonParser jsonParser;

    public FollowUpAgent(ChatClient.Builder builder, AgentProperties props, AgentJsonParser jsonParser) {
        this.chatClient = builder.defaultSystem(SYSTEM).build();
        this.props = props;
        this.jsonParser = jsonParser;
    }

    public FollowUpDecision decide(InterviewContext context){
        if(!props.isFollowUpEnabled()||context.getFollowUpCount()>=props.getMaxFollowUpPerQuestion()){
            return FollowUpDecision.no();
        }

        String asked = context.getAskedFollowUps().isEmpty()
                ? "(暂无)"
                : context.getAskedFollowUps().stream()
                  .map(q -> "- " + q)
                  .collect(Collectors.joining("\n"));

        String user = """
                面试题目：%s
                标准答案：%s
                首次回答：%s
                追问补充回答：%s
                已经问过的追问（严禁重复，也不要换角度再问同一点）：
                %s

                请输出 JSON：{"needFollowUp": true 或 false, "question": "只包含一个问句的追问内容，不需要追问时为空字符串"}
                """.formatted(
                nullSafe(context.getOriginalQuestion()),
                nullSafe(context.getReferenceAnswer()),
                nullSafe(context.getFirstAnswer()),
                nullSafe(context.getFollowUpAnswer()),
                asked);


        try{
            String question = askQuestion(user);
            if (!StringUtils.hasText(question)) {
                return FollowUpDecision.no();
            }
            if (!isSingleQuestion(question)) {
                log.warn("[FollowUpAgent] 追问包含多个问题，要求重试一次：{}", question);
                String retryPrompt = user + """

                        上一次生成的追问不符合要求：「%s」包含了多个问题，或问号后还有额外要求。
                        请重新生成：只保留最关键的 1 个遗漏点，只输出一个问句，问号最多 1 个并放在句末。
                        """.formatted(question);
                question = askQuestion(retryPrompt);
                if (!StringUtils.hasText(question)) {
                    return FollowUpDecision.no();
                }
                if (!isSingleQuestion(question)) {
                    question = firstQuestion(question);
                    if (!StringUtils.hasText(question)) {
                        return FollowUpDecision.no();
                    }
                    log.warn("[FollowUpAgent] 重试后仍非单个问句，截取首个问句：{}", question);
                }
            }
            return new FollowUpDecision(true, question);
        }catch (Exception e){
            log.warn("[FollowUpAgent] 追问决策失败，默认不追问", e);
            return FollowUpDecision.no();
        }

    }

    /** 调模型并解析结果，不需要追问或内容为空时返回 null */
    private String askQuestion(String prompt) {
        String raw = chatClient.prompt().user(prompt).call().content();
        FollowUpDecision decision = jsonParser.parse(raw, FollowUpDecision.class);
        if (decision == null || !decision.needFollowUp() || !StringUtils.hasText(decision.question())) {
            return null;
        }
        return decision.question().strip();
    }

    /**
     * 是否只包含一个问句：最多一个问号，且问号后不能还有正文。
     */
    private boolean isSingleQuestion(String question) {
        String q = question.strip();
        int markIndex = -1;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (c == '？' || c == '?') {
                if (markIndex >= 0) {
                    return false;
                }
                markIndex = i;
            }
        }
        if (markIndex >= 0) {
            String tail = q.substring(markIndex + 1).replaceAll("[\\s。.!！\"'”’」』）)]+$", "");
            return tail.isEmpty();
        }
        return true;
    }

    /** 兜底：截取到第一个问号，保证只留一个问句。 */
    private String firstQuestion(String question) {
        String q = question.strip();
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (c == '？' || c == '?') {
                return q.substring(0, i + 1).strip();
            }
        }
        return "";
    }

    private String nullSafe(String value){
        return StringUtils.hasText(value) ? value : "(无)";

    }


}
