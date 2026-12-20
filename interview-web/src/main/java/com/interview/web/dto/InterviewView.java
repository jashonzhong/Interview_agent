package com.interview.web.dto;

import com.interview.agent.context.InterviewContext;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "面试会话快照")
public record InterviewView(
        @Schema(description = "会话 ID") String sessionId,
        @Schema(description = "当前状态机状态") String state,
        @Schema(description = "技术方向") String topic,
        @Schema(description = "当前题号，1-based") int questionIndex,
        @Schema(description = "总题数") int totalQuestions,
        @Schema(description = "下一道待回答的题目") String question,
        @Schema(description = "标准答案参考") String reference,
        @Schema(description = "累计得分") double totalScore,
        @Schema(description = "当前题追问次数") int followUpCount,
        @Schema(description = "是否已结束") boolean finished,
        @Schema(description = "当前题目难度：基础 / 中档 / 拔高") String difficulty,
        @Schema(description = "上一题的评分结果，首题时为 null") LastRound lastRound
) {

    @Schema(description = "单题评分结果")
    public record LastRound(
            @Schema(description = "题号") int questionNo,
            @Schema(description = "题目") String question,
            @Schema(description = "得分 0-10") double score,
            @Schema(description = "评语") String comment
    ) {
    }

    public static InterviewView of(InterviewContext context) {
        InterviewContext.Round last = context.getRounds().isEmpty()
                ? null : context.getRounds().getLast();

        return new InterviewView(
                context.getSessionId(),
                context.getState().name(),
                context.getTopic(),
                context.getQuestionIndex(),
                context.getTotalQuestions(),
                context.getCurrentQuestion(),
                context.getReferenceAnswer(),
                context.getTotalScore(),
                context.getFollowUpCount(),
                context.isFinished(),
                context.getDifficulty(),
                last == null ? null
                        : new LastRound(last.questionNo(), last.question(), last.score(), last.comment())
        );
    }
}