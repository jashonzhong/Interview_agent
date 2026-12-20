package com.interview.agent.tool;

import com.interview.agent.context.InterviewContext;

import java.util.LinkedHashMap;
import java.util.Map;

/** 把 InterviewContext 转成 MCP 工具返回结构，避免 MCP 模块反向依赖 interview-web */
public final class InterviewViews {

    private InterviewViews() {
    }

    /** interview_start 返回：sessionId + 第一道题 */
    public static Map<String, Object> startView(InterviewContext context) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("sessionId", context.getSessionId());
        view.put("question", context.getCurrentQuestion());
        view.put("direction", context.getTopic());
        view.put("questionCount", context.getTotalQuestions());
        view.put("state", context.getState() == null ? null : context.getState().name());
        view.put("difficulty", context.getDifficulty());
        return view;
    }

    /** interview_submit_answer 返回：下一题/追问、本轮得分、状态 */
    public static Map<String, Object> answerView(InterviewContext context) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("sessionId", context.getSessionId());
        view.put("state", context.getState() == null ? null : context.getState().name());
        view.put("question", context.getCurrentQuestion());
        view.put("questionIndex", context.getQuestionIndex());
        view.put("questionCount", context.getTotalQuestions());
        view.put("followUpCount", context.getFollowUpCount());
        view.put("finished", context.isFinished());
        view.put("difficulty", context.getDifficulty());
        view.put("totalScore", context.getTotalScore());

        if (context.getRounds().isEmpty()) {
            view.put("lastRound", null);
        } else {
            InterviewContext.Round last = context.getRounds().getLast();
            Map<String, Object> round = new LinkedHashMap<>();
            round.put("questionNo", last.questionNo());
            round.put("question", last.question());
            round.put("score", last.score());
            round.put("comment", last.comment());
            view.put("lastRound", round);
        }
        return view;
    }
}
