package com.interview.agent.tool;

import com.interview.common.tool.Tool;
import com.interview.rag.retrieve.RetrievedChunk;
import com.interview.rag.service.RagService;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class KnowledgeSearchTool implements Tool {

    private static final int DEFAULT_TOP_K = 5;

    private final RagService ragService;

    public KnowledgeSearchTool(RagService ragService) {
        this.ragService = ragService;
    }

    @Override
    public String name() {
        return "knowledge_search";
    }

    @Override
    public String description() {
        return "检索本地面经知识库，返回与 query 最相关的面经片段及来源文档。"
                + "内部复用 RagService 的向量+词法混合检索能力，不调用大模型。";
    }

    @Override
    public Map<String, Object> paramSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        Map<String, Object> query = ToolSchemas.string("检索关键词或问题，例如：Redis 缓存穿透怎么解决？");
        query.put("maxLength", 2000);
        properties.put("query", query);
        properties.put("topK", ToolSchemas.integer("返回片段数量，默认 5，范围 1-10", 1, 10));
        return ToolSchemas.object(properties, List.of("query"));
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String query = ToolArgs.requiredString(arguments, "query");
        if (query.length() > 2000) {
            throw new IllegalArgumentException("参数 query 长度不能超过 2000");
        }
        int topK = ToolArgs.optionalInt(arguments, "topK", DEFAULT_TOP_K, 1, 10);

        List<RetrievedChunk> chunks = ragService.search(query, topK);
        if (chunks == null || chunks.isEmpty()) {
            return "未检索到与「" + query + "」相关的面经片段。";
        }

        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (RetrievedChunk chunk : chunks) {
            String source = chunk.source() == null || chunk.source().isBlank()
                    ? "未知来源" : chunk.source();
            sb.append('[').append(index++).append("] 来源：").append(source)
                    .append(" · 第").append(chunk.chunkIndex()).append("段")
                    .append("（score=")
                    .append(String.format(Locale.ROOT, "%.4f", chunk.score())).append("）\n")
                    .append(chunk.content()).append("\n\n");
        }
        return sb.toString().strip();
    }
}
