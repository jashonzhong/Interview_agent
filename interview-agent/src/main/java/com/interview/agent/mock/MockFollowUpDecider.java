package com.interview.agent.mock;

import com.interview.agent.config.AgentProperties;
import com.interview.agent.context.InterviewContext;
import org.springframework.stereotype.Component;

@Component
public class MockFollowUpDecider {

    private final AgentProperties props;

    public MockFollowUpDecider(AgentProperties props) {
        this.props = props;
    }

    public boolean needFollowUp(InterviewContext context) {
        return props.isFollowUpEnabled()
                && context.getFollowUpCount() < props.getMaxFollowUpPerQuestion();
    }

    public String followUpQuestion(InterviewContext context) {
        return "【占位追问】针对「%s」，能再展开说说底层实现吗？"
                .formatted(context.getOriginalQuestion());
    }
}
