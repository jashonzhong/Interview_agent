package com.interview.web.controller;


import com.interview.agent.context.InterviewContext;
import com.interview.agent.orchestrator.InterviewOrchestrator;
import com.interview.common.api.Result;
import com.interview.web.dto.InterviewAnswerRequest;
import com.interview.web.dto.InterviewStartRequest;
import com.interview.web.dto.InterviewView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@Tag(name = "模拟面试", description = "状态机驱动的多轮面试流程，会话状态持久化在 Redis")
@RestController
@RequestMapping("/api/interview")
public class InterviewController {

    private final InterviewOrchestrator orchestrator;

    public InterviewController(InterviewOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @Operation(summary = "启动面试", description = "返回 sessionId 与第一道题")
    @PostMapping("/start")
    public Result<InterviewView> start(@Valid @RequestBody InterviewStartRequest request) {
        return Result.ok(InterviewView.of(orchestrator.start(
                request.getSessionId(), request.getTopic(), request.getTotalQuestions())));
    }

    @Operation(summary = "提交回答", description = "返回下一题 / 追问 / 本轮得分")
    @PostMapping("/answer")
    public Result<InterviewView> answer(@Valid @RequestBody InterviewAnswerRequest request) {
        return Result.ok(InterviewView.of(
                orchestrator.submitAnswer(request.getSessionId(), request.getAnswer())));
    }

    @Operation(summary = "查询面试状态", description = "返回当前进度、状态与累计得分")
    @GetMapping("/{sessionId}/status")
    public Result<InterviewView> status(
            @Parameter(description = "会话 ID") @PathVariable String sessionId) {
        return Result.ok(InterviewView.of(orchestrator.getContext(sessionId)));
    }
}
