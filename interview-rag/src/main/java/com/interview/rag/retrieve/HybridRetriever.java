package com.interview.rag.retrieve;


import com.interview.dao.vector.ChunkHit;
import com.interview.dao.vector.LexicalSearchRepository;
import com.interview.rag.config.RagProperties;
import io.micrometer.core.instrument.Tags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 检索入口：纯向量 或 向量 + 词法 双路召回 + RRF 融合。
 *
 * 开关在 interview.rag.hybrid.enabled，关掉时行为与之前完全一致，
 * 不会破坏原有单路逻辑。
 */
@Component
public class HybridRetriever {

    private static final Logger log = LoggerFactory.getLogger(HybridRetriever.class);

    private final VectorStore vectorStore;
    private final LexicalSearchRepository lexicalSearchRepository;
    private final RagProperties props;

    public HybridRetriever(VectorStore vectorStore, LexicalSearchRepository lexicalSearchRepository, RagProperties props) {
        this.vectorStore = vectorStore;
        this.lexicalSearchRepository = lexicalSearchRepository;
        this.props = props;
    }

    public List<RetrievedChunk> retrieve(String question){
        RagProperties.Hybrid cfg = props.getHybrid();

        // ---- 纯向量模式：保持原有行为 ----
        if (!cfg.isEnabled()) {
            return vectorSearch(question, props.getTopK()).stream()
                    .map(d -> new RetrievedChunk(d.getId(), d.getText(),
                            str(d.getMetadata().get("source")),
                            toInt(d.getMetadata().get("chunkIndex")),
                            0d, "vector"))
                    .toList();
        }

        // ---- 双路召回 + RRF ----
        List<Document> vectorHits = vectorSearch(question,cfg.getRecallTopK());
        List<ChunkHit> lexicalHits = lexicalSearchRepository.search(question,cfg.getRecallTopK());
        if(lexicalHits==null){
            lexicalHits=List.of();
        }

        List<String> vectorIds = vectorHits.stream().map(Document::getId).toList();
        List<String> lexicalIds = lexicalHits.stream().map(ChunkHit::id).toList();

        Map<String,Double> scores = RrfFusion.score(List.of(vectorIds,lexicalIds),cfg.getRrfK());
        List<String> fusedIds = RrfFusion.order(scores,cfg.getFinalTopK());

        Map<String,String> contentById = new HashMap<>();
        Map<String, String> sourceById = new HashMap<>();
        Map<String, Integer> indexById = new HashMap<>();

        for (Document d : vectorHits) {
            contentById.put(d.getId(), d.getText());
            sourceById.put(d.getId(), str(d.getMetadata().get("source")));
            indexById.put(d.getId(), toInt(d.getMetadata().get("chunkIndex")));
        }
        for (ChunkHit h : lexicalHits) {
            contentById.putIfAbsent(h.id(), h.content());
            sourceById.putIfAbsent(h.id(), h.source());
            indexById.putIfAbsent(h.id(), h.chunkIndex());
        }

        Set<String> vectorSet = new HashSet<>(vectorIds);
        Set<String> lexicalSet = new HashSet<>(lexicalIds);

        log.debug("[Hybrid] vector={} lexical={} fused={}", vectorIds.size(), lexicalIds.size(), fusedIds.size());

        return fusedIds.stream()
                .map(id->new RetrievedChunk(
                        id,
                        contentById.get(id),
                        sourceById.get(id),
                        indexById.get(id),
                        scores.getOrDefault(id,0d),
                        legs(id,vectorSet,lexicalSet)
                ))
                .filter(c->!c.content().isBlank())
                .toList();

    }

    private String str(Object v) {
        return v == null ? null : v.toString();
    }

    private int toInt(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }

    private String legs(String id, Set<String> vectorSet, Set<String> lexicalSet) {
        boolean v = vectorSet.contains(id);
        boolean l = lexicalSet.contains(id);
        if (v && l) {
            return "vector+lexical";
        }
        return v ? "vector" : "lexical";
    }

    private List<Document> vectorSearch(String question, int topK) {
        List<Document> hits = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(topK)
                        .similarityThreshold(props.getSimilarityThreshold())
                        .build()
        );
        return hits == null ? List.of() : hits;
    }


}
