package com.interview.rag.service;


import com.interview.dao.memory.ChatMemoryStore;
import com.interview.dao.memory.ChatTurn;
import com.interview.rag.config.RagProperties;
import com.interview.rag.retrieve.HybridRetriever;
import com.interview.rag.retrieve.RetrievedChunk;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * RAG 问答：检索（带元数据）→ 编号上下文 → 调模型 → 答案 + 来源清单。
 * 引用机制：
 * 1. 每条参考资料前缀 [n] + 来源标识
 * 2. System Prompt 强制模型用 [n] 标注
 * 3. 回答末尾统一追加来源列表，编号与上下文一一对应
 */
@Service
public class RagService {

    /** 召回为空时的兜底话术，避免把空上下文丢给模型导致编造 */
    private static final String NO_HIT = "现有知识库里没有检索到相关内容，换个问法或先补充文档。";

    /** 匹配 [1] 或【1】，容忍模型用中文括号 */
    private static final Pattern CITATION = Pattern.compile("\\[(\\d{1,2})]");
    private final RagProperties props;
    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ChatMemoryStore chatMemoryStore;
    private final HybridRetriever retriever;

    public RagService(RagProperties props, ChatClient.Builder chatClientBuilder, VectorStore vectorStore,ChatMemoryStore chatMemoryStore,HybridRetriever retriever) {
        this.props = props;
        this.chatClient = chatClientBuilder
                .defaultSystem("""
                你是一个 Java 后端面试教练。根据下面提供的参考资料回答用户问题。
                规则：
                1. 只使用参考资料里的信息，不要编造
                2. 如果资料里没有相关内容，直接说"根据现有资料无法回答这个问题"。
                3. 回答要简洁、有条理，适合面试场景。
                4. 引用参考资料时要在句末标注编号，格式如 [1]；同时用到多条写成 [1][3]。
                5. 只能引用"参考资料"中出现过的编号，不要自己编造编号。
                6. 没有资料支撑的内容不要写。
                """ )
                .build();
        this.vectorStore = vectorStore;
        this.chatMemoryStore = chatMemoryStore;
        this.retriever = retriever;
    }
    /**
     * 纯检索：复用问答链路中的混合检索
     */
    public List<RetrievedChunk> search(String query,int topK){
        if(query==null||query.isBlank()||topK<=0){
            return List.of();
        }
        return retriever.retrieve(query).stream()
                .limit(topK)
                .toList();
    }


    /**
     * 非流式问答。
     */
    public String ask(String sessionId,String question) {
        List<RetrievedChunk> chunks = retriever.retrieve(question);
        if (chunks.isEmpty()) {
            return NO_HIT;
        }
        List<ChatTurn> history = chatMemoryStore.load(sessionId, props.getMaxMemoryTurns() * 2);
        String prompt = buildPrompt(buildContext(chunks), question, history);

        remember(sessionId, ChatTurn.user(question));
        String answer = chatClient.prompt().user(prompt).call().content();
        remember(sessionId, ChatTurn.assistant(answer));

        return answer + buildCitedSources(chunks,answer);
    }

    /**
     * 流式问答。
     */
    public Flux<String> askStream(String sessionId,String question) {
        return Flux.defer(() -> {
            List<RetrievedChunk> chunks = retriever.retrieve(question);
            if(chunks.isEmpty()){
                return Flux.just(NO_HIT);
            }
            List<ChatTurn> history = chatMemoryStore.load(sessionId,props.getMaxMemoryTurns()*2);
            String prompt = buildPrompt(buildContext(chunks), question,history);

            //记录用户问题
            remember(sessionId, ChatTurn.user(question));

            StringBuilder answer = new StringBuilder();
            Flux<String> body = chatClient.prompt()
                    .user(prompt)
                    .stream()
                    .content()
                    .doOnNext(answer::append)
                    .doOnComplete(() -> remember(sessionId, ChatTurn.assistant(answer.toString())));

            // defer 的执行时机在 body 完成之后，此时 answer 已完整
            Flux<String> footer = Flux.defer(() ->
                    Flux.just(buildCitedSources(chunks, answer.toString())));

            return body.concatWith(footer)
                    .onErrorResume(e -> Flux.just("\n[中断] " + e.getMessage()));

        });
    }


    public void clearSession(String sessionId) {
        chatMemoryStore.clear(sessionId);
    }
    /**
     * 只输出答案里真正引用过的来源。
     * 保留原始编号（不重排），避免与已经流式发出的正文对不上。
     */
    private String buildCitedSources(List<RetrievedChunk> chunks, String answer) {
        Set<Integer> cited = new LinkedHashSet<>();
        Matcher matcher = CITATION.matcher(answer);
        while (matcher.find()) {
            int n = Integer.parseInt(matcher.group(1));
            if (n >= 1 && n <= chunks.size()) {
                cited.add(n);
            }
        }

        boolean fallback = cited.isEmpty();
        if (fallback) {
            // 模型没标引用：退回前 3 条，并明确告知，避免用户以为答案无出处
            for (int i = 1; i <= Math.min(3, chunks.size()); i++) {
                cited.add(i);
            }
        }

        StringBuilder sb = new StringBuilder("\n\n---\n");
        sb.append(fallback ? "参考来源（模型未标注引用，展示召回片段）：\n" : "参考来源：\n");
        for (int n : cited) {
            sb.append('[').append(n).append("] ").append(labelOf(chunks.get(n - 1))).append('\n');
        }
        return sb.toString();
    }

    private void remember(String sessionId, ChatTurn user) {
        chatMemoryStore.append(sessionId,user,props.getMaxMemoryTurns()*2,props.getMemoryTtl());
    }

    /** 拼接带编号的参考资料，编号顺序 = 后续来源清单顺序 */
    private String buildContext(List<RetrievedChunk> chunks) {
        StringBuilder sb = new StringBuilder();
        for(int i =0;i<chunks.size();i++){
            sb.append('[').append(i+1).append("] 来源：")
                    .append(labelOf(chunks.get(i))).append("\n")
                    .append(chunks.get(i).content()).append("\n---\n");
        }
        return sb.toString().strip();
    }

    private String labelOf(RetrievedChunk chunk) {
        String source = (chunk.source() == null || chunk.source().isBlank())
                ? "未知文档" : chunk.source();
        return chunk.chunkIndex() > 0
                ? source + " · 第" + chunk.chunkIndex() + "段"
                : source + " · 段号未知";
    }

    private String retrieveContext(String question) {
        return retriever.retrieve(question).stream()
                .map(RetrievedChunk::content)
                .collect(Collectors.joining("\n---\n"));
    }

    private String buildPrompt(String context, String question,List<ChatTurn> history) {
        String historyText =history.isEmpty()?"(无)":history.stream()
                                                 .map(t -> ("user".equals(t.role()) ? "用户：" : "助手：") + t.content())
                                                 .collect(Collectors.joining("\n"));
        return """
                参考资料：
                %s
                
                历史对话：
                %s

                当前问题：
                %s
                """.formatted(context,historyText, question);
    }

}
