package com.interview.rag.ingest.splitter;

import com.interview.rag.config.RagProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 固定长度切片。
 */
@Component
public class FixedLengthSplitter implements ChunkSplitter{

    private final RagProperties props;

    public FixedLengthSplitter(RagProperties props){
        this.props=props;
    }

    @Override
    public String name() {
        return "token";
    }

    @Override
    public List<Document> split(String text, Map<String, Object> baseMetadata) {
        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(props.getChunkSize())
                .withMinChunkSizeChars(5)
                .withKeepSeparator(true)
                .build();
        return splitter.split(new Document(text,baseMetadata));
    }
}
