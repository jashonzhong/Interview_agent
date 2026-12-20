package com.interview.agent.statemachine;

/***
 * 驱动面试状态机的事件
 */
public enum InterviewEvent {
    START,
    ANSWER_SUBMITTED,
    NEED_FOLLOW_UP,
    NO_FOLLOW_UP,
    NEXT_QUESTION,
    FINISH
}
