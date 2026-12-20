package com.interview.agent.agent;

import com.interview.agent.config.AgentProperties;
import com.interview.agent.tool.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * 知识库检索 Agent：不再直接依赖 HybridRetriever，
 * 而是从统一 ToolRegistry 中取 knowledge_search 工具执行。
 */
@Component
public class RetrievalAgent {

    private static final Logger log = LoggerFactory.getLogger(RetrievalAgent.class);

    private final ToolRegistry toolRegistry;
    private final AgentProperties props;

    public RetrievalAgent(ToolRegistry toolRegistry, AgentProperties props) {
        this.toolRegistry = toolRegistry;
        this.props = props;
    }

    public String retrieve(String question) {
        try {
            String result = toolRegistry.execute("knowledge_search", Map.of(
                    "query", question,
                    "topK", Math.max(1, props.getRetrievalTopK())));
            if (!StringUtils.hasText(result) || result.startsWith("未检索到")) {
                log.warn("[RetrievalAgent] 未召回相关内容 question={}", question);
                return "";
            }
            return result;
        } catch (Exception e) {
            log.warn("[RetrievalAgent] 检索失败，返回空参考", e);
            return "";
        }
    }
}
