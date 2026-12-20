package com.interview.agent.mock;

import com.interview.agent.context.InterviewContext;
import org.springframework.stereotype.Component;

/** 骨架期间占位题目，后续改为真实出题*/
@Component
public class MockQuestionAgent {

    public String generate(InterviewContext context){
        String topic = context.getTopic()==null?"Java后端": context.getTopic();
        return "【占位题 %d/%d】请说明 %s 的核心原理与常见问题。"
                .formatted(context.getQuestionIndex(), context.getTotalQuestions(), topic);
    }
}
