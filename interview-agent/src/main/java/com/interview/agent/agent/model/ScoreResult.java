package com.interview.agent.agent.model;

/**
 * 单题评分结果
 */
public record ScoreResult(double score,String comment) {

    public static ScoreResult fallback(){
        return new ScoreResult(6.0,"评分暂不可用，按及格分记录");
    }
}
