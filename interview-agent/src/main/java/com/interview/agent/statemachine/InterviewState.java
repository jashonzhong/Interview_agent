package com.interview.agent.statemachine;

/***
 * 面试流程的状态
 */
public enum InterviewState {
    /** 会话已创建，尚未开始 */
    INIT,
    /** 正在生成题目 */
    QUESTION_GENERATING,
    /** 等待用户作答 */
    ANSWER_WAITING,
    /** 正在检索参考答案 */
    KNOWLEDGE_RETRIEVING,
    /** 已决定追问，等待补充回答 */
    FOLLOW_UP_DECISION,
    /** 正在评分 */
    SCORING,
    /** 面试结束 */
    FINISHED
}
