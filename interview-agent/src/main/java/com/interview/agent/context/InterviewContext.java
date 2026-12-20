package com.interview.agent.context;

import com.interview.agent.statemachine.InterviewState;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 一次面试会话的全链路上下文。
 * 骨架阶段随会话保存在内存，后续可序列化到 Redis 配合 StateMachinePersister。
 */
public class InterviewContext {

    /** 单题完成后的记录*/
    public record Round(int questionNo,
                        String question,
                        String firstAnswer,
                        String followUpAnswer,
                        String reference,
                        double score,
                        String comment,
                        int followUps){
    }

    private  String sessionId;
    private  String topic;
    private  int totalQuestions;
    private  List<Round> rounds = new ArrayList<>();
    private  Instant createdAt = Instant.now();

    private InterviewState state = InterviewState.INIT;
    /** 当前第几题，1-based*/
    private int questionIndex;
    /** 本题原题，追问时保持不变 */
    private String originalQuestion;
    /** 当前要求用户回答的题目（原题或追问） */
    private String currentQuestion;
    private String userAnswer;
    private String referenceAnswer;
    private double totalScore;
    /** 当前题的追问次数 */
    private int followUpCount;
    private boolean finished;

    /** 本题首次回答 */
    private String firstAnswer;
    /** 追问回答 */
    private String followUpAnswer;
    /** 最近一次评分评语 */
    private String lastComment;
    /** 已出过的题目（追问不计入），用于避免重复出题 */
    private List<String> askedQuestions = new ArrayList<>();

    /** 当前题目难度：基础 / 中档 / 拔高 */
    private String difficulty;

    /** 本题已问过的追问，避免重复 */
    private List<String> askedFollowUps = new ArrayList<>();


    /**
     * 默认构造函数，用于序列化(Jackson)
     */
    public InterviewContext() {

    }

    public InterviewContext(String sessionId, String topic, int totalQuestions) {
        this.sessionId = sessionId;
        this.topic = topic;
        this.totalQuestions = totalQuestions;
        this.createdAt = Instant.now();
    }

    public void recordRound(double score, String comment) {
        rounds.add(new Round(questionIndex, originalQuestion, firstAnswer, followUpAnswer,
                referenceAnswer, score, comment, followUpCount));
        this.totalScore += score;
        this.lastComment = comment;
    }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public List<Round> getRounds() { return rounds; }
    public void setRounds(List<Round> rounds) { this.rounds = rounds == null ? new ArrayList<>() : rounds; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public InterviewState getState() { return state; }
    public void setState(InterviewState state) { this.state = state; }

    public int getQuestionIndex() { return questionIndex; }
    public void setQuestionIndex(int questionIndex) { this.questionIndex = questionIndex; }

    public String getOriginalQuestion() { return originalQuestion; }
    public void setOriginalQuestion(String originalQuestion) { this.originalQuestion = originalQuestion; }

    public String getCurrentQuestion() { return currentQuestion; }
    public void setCurrentQuestion(String currentQuestion) { this.currentQuestion = currentQuestion; }

    public String getUserAnswer() { return userAnswer; }
    public void setUserAnswer(String userAnswer) { this.userAnswer = userAnswer; }

    public String getFirstAnswer() { return firstAnswer; }
    public void setFirstAnswer(String firstAnswer) { this.firstAnswer = firstAnswer; }

    public String getFollowUpAnswer() { return followUpAnswer; }
    public void setFollowUpAnswer(String followUpAnswer) { this.followUpAnswer = followUpAnswer; }

    public String getReferenceAnswer() { return referenceAnswer; }
    public void setReferenceAnswer(String referenceAnswer) { this.referenceAnswer = referenceAnswer; }

    public double getTotalScore() { return totalScore; }
    public void setTotalScore(double totalScore) { this.totalScore = totalScore; }

    public int getFollowUpCount() { return followUpCount; }
    public void setFollowUpCount(int followUpCount) { this.followUpCount = followUpCount; }

    public String getLastComment() { return lastComment; }
    public void setLastComment(String lastComment) { this.lastComment = lastComment; }

    public boolean isFinished() { return finished; }
    public void setFinished(boolean finished) { this.finished = finished; }

    public List<String> getAskedQuestions() { return askedQuestions; }

    public void setAskedQuestions(List<String> askedQuestions) {
        this.askedQuestions = askedQuestions == null ? new ArrayList<>() : askedQuestions;
    }

    public void addAskedQuestion(String question) {
        if (question != null && !question.isBlank() && !askedQuestions.contains(question)) {
            askedQuestions.add(question);
        }
    }

    public String getDifficulty() { return difficulty; }

    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public List<String> getAskedFollowUps() { return askedFollowUps; }

    public void setAskedFollowUps(List<String> askedFollowUps) {
        this.askedFollowUps = askedFollowUps == null ? new ArrayList<>() : askedFollowUps;
    }

    public void addAskedFollowUp(String question) {
        if (question != null && !question.isBlank()) {
            askedFollowUps.add(question);
        }
    }

}