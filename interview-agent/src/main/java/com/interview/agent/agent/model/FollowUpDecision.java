package com.interview.agent.agent.model;

/**
 * 追问判断结果。
 */
public record FollowUpDecision(boolean needFollowUp, String question) {

    public static FollowUpDecision no() {
        return new FollowUpDecision(false, "");
    }
}
