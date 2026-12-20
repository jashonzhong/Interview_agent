package com.interview.agent.mock;

import com.interview.agent.context.InterviewContext;
import org.springframework.stereotype.Component;

/** 骨架阶段不接 RAG，返回固定参考 */
@Component
public class MockKnowledgeRetriever {

    public String retrieve(InterviewContext context) {
        return "【模拟参考资料】「%s」的答题要点：概念定义、适用场景、常见坑。"
                .formatted(context.getOriginalQuestion());
    }
}
