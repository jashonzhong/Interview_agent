package com.interview.agent.mock;

import com.interview.agent.context.InterviewContext;
import org.springframework.stereotype.Component;

/** 固定 8 分，只验证流程，不做真实评估 */
@Component
public class MockAnswerScorer {

    public double score(InterviewContext context) {
        return 8.0;
    }
}
