package com.interview.web.controller;

import com.interview.common.api.Result;
import com.interview.rag.retrieve.HybridRetriever;
import com.interview.rag.retrieve.RetrievedChunk;
import com.interview.web.dto.AskRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 检索调试：只看召回了什么，不调大模型。
 * 用来对比纯向量 / 混合检索的召回差异。
 */
@Tag(name = "检索调试", description = "只看召回结果，不调用大模型，用于对比纯向量与混合检索的差异")
@RestController
@RequestMapping("/api/debug")
public class RetrievalDebugController {

    private final HybridRetriever retriever;

    public RetrievalDebugController(HybridRetriever retriever) {
        this.retriever = retriever;
    }

    @Operation(summary = "混合检索", description = "向量召回 + 词法召回经 RRF 融合后返回 Top-K 切片")
    @PostMapping("/retrieve")
    public Result<List<RetrievedChunk>> retrieve(@Valid @RequestBody AskRequest request) {
        return Result.ok(retriever.retrieve(request.getQuestion()));
    }
}
