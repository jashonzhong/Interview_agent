package com.interview.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "interview.agent")
public class AgentProperties {

    /** 默认总题数 */
    private int maxRounds = 3;

    /** 骨架阶段默认不追问，保证「一次提交推进一题」便于验收 */
    private boolean followUpEnabled = false;

    /** 单题最多追问次数 */
    private int maxFollowUpPerQuestion = 2;

    /** 检索 Top-K */
    private int retrievalTopK = 3;

    /** 面试会话在REdis的时间 */
    private Duration sessionTtl = Duration.ofHours(2);

    public Duration getSessionTtl() { return sessionTtl; }

    public void setSessionTtl(Duration sessionTtl) { this.sessionTtl = sessionTtl; }

    public int getRetrievalTopK() { return retrievalTopK; }

    public void setRetrievalTopK(int retrievalTopK) { this.retrievalTopK = retrievalTopK; }

    public int getMaxRounds() { return maxRounds; }

    public void setMaxRounds(int maxRounds) { this.maxRounds = maxRounds; }

    public boolean isFollowUpEnabled() { return followUpEnabled; }

    public void setFollowUpEnabled(boolean followUpEnabled) { this.followUpEnabled = followUpEnabled; }

    public int getMaxFollowUpPerQuestion() { return maxFollowUpPerQuestion; }

    public void setMaxFollowUpPerQuestion(int maxFollowUpPerQuestion) {
        this.maxFollowUpPerQuestion = maxFollowUpPerQuestion;
    }
}
