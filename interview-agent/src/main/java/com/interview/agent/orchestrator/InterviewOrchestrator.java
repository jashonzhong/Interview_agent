package com.interview.agent.orchestrator;


import com.interview.agent.agent.FollowUpAgent;
import com.interview.agent.agent.QuestionAgent;
import com.interview.agent.agent.RetrievalAgent;
import com.interview.agent.agent.ScoringAgent;
import com.interview.agent.agent.model.FollowUpDecision;
import com.interview.agent.agent.model.ScoreResult;
import com.interview.agent.agent.store.InterviewContextStore;
import com.interview.agent.config.AgentProperties;
import com.interview.agent.context.InterviewContext;
import com.interview.agent.context.InterviewTopic;
import com.interview.agent.mock.MockAnswerScorer;
import com.interview.agent.mock.MockFollowUpDecider;
import com.interview.agent.mock.MockKnowledgeRetriever;
import com.interview.agent.mock.MockQuestionAgent;
import com.interview.agent.statemachine.InterviewEvent;
import com.interview.agent.statemachine.InterviewState;
import com.interview.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 无状态编排器：不再持有任何会话内存，
 * 每次请求 load -> restore -> 处理 -> save。
 */
@Service
public class InterviewOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(InterviewOrchestrator.class);

    private final StateMachineFactory<InterviewState, InterviewEvent> stateMachineFactory;
    private final StateMachinePersister<InterviewState, InterviewEvent,String>persister;
    private final InterviewContextStore store;
    private final AgentProperties props;
    private final QuestionAgent questionAgent;
    private final RetrievalAgent retrievalAgent;
    private final FollowUpAgent followUpAgent;
    private final ScoringAgent scoringAgent;


    public InterviewOrchestrator(
            StateMachineFactory<InterviewState, InterviewEvent> stateMachineFactory,
            StateMachinePersister<InterviewState, InterviewEvent, String> persister,
            InterviewContextStore store,
            AgentProperties props,
            QuestionAgent questionAgent,
            RetrievalAgent retrievalAgent,
            FollowUpAgent followUpAgent,
            ScoringAgent scoringAgent) {
        this.stateMachineFactory = stateMachineFactory;
        this.persister = persister;
        this.store = store;
        this.props = props;
        this.questionAgent = questionAgent;
        this.retrievalAgent = retrievalAgent;
        this.followUpAgent = followUpAgent;
        this.scoringAgent = scoringAgent;
    }

    /** INIT -> QUESTION_GENERATING->ANSWER_WAITING*/
    public InterviewContext start(String sessionId,String topic,Integer totalQuestions){
        String sid = StringUtils.hasText(sessionId)?sessionId: UUID.randomUUID().toString();
        if(store.exists(sid)){
            throw new BizException(409,"面试会话已存在："+sid);
        }
        InterviewTopic direction = InterviewTopic.fromLabel(topic);

        int total = (totalQuestions==null||totalQuestions<=0)?
                props.getMaxRounds():totalQuestions;
        InterviewContext context = new InterviewContext(sid,topic,total);
        context.setQuestionIndex(1);
        StateMachine<InterviewState, InterviewEvent> machine =stateMachineFactory.getStateMachine(sid);
        machine.startReactively().block();

        send(machine,InterviewEvent.START,InterviewState.QUESTION_GENERATING);
        askQuestion(context,machine);

        context.setState(machine.getState().getId());
        store.save(context);
        
        log.info("[Interview] start sessionId={} total={} state={}", sid, total, context.getState());
        return context;
    }

    /** 驱动：检索 -> 追问决策 -> 评分 -> 下一题 / 结束 */
    public InterviewContext submitAnswer(String sessionId,String answer){
        InterviewContext context = store.find(sessionId)
                .orElseThrow(()->new BizException(404,"面试会话不存在："+sessionId));
        if (context.isFinished() || context.getState() == InterviewState.FINISHED) {
            throw new BizException(409, "面试已结束，无法继续作答");
        }

            StateMachine<InterviewState,InterviewEvent> machine = stateMachineFactory.getStateMachine(sessionId);


        // 1. 先启动，否则 getState() 为 null
        machine.startReactively().block();
        // 2. 再恢复到 Redis 里保存的状态（ANSWER_WAITING / FOLLOW_UP_DECISION）
        try {
            machine = persister.restore(machine, sessionId);
        } catch (Exception e) {
            log.error("[Interview] 状态恢复失败 sessionId={}", sessionId, e);
            throw new BizException(500, "面试状态恢复失败：" + sessionId, e);
        }

        InterviewState current = machine.getState().getId();
        if (current != InterviewState.ANSWER_WAITING
                && current != InterviewState.FOLLOW_UP_DECISION) {
            throw new BizException(409, "当前不是作答阶段：" + current);
        }

        boolean answeringFollowUp = current == InterviewState.FOLLOW_UP_DECISION;
        context.setUserAnswer(answer);
        if (answeringFollowUp) {
            // 多轮追问时把历次回答拼起来，评分能看到全部补充内容
            String prev = context.getFollowUpAnswer();
            context.setFollowUpAnswer(prev == null || prev.isBlank()
                    ? answer : prev + "\n" + answer);
        } else {
            context.setFirstAnswer(answer);
        }

        // 两条路径都回到 KNOWLEDGE_RETRIEVING，由 FollowUpAgent 决定下一步
        send(machine, InterviewEvent.ANSWER_SUBMITTED, InterviewState.KNOWLEDGE_RETRIEVING);

        FollowUpDecision decision = followUpAgent.decide(context);
        if (decision.needFollowUp()) {
            send(machine, InterviewEvent.NEED_FOLLOW_UP, InterviewState.FOLLOW_UP_DECISION);
            context.setFollowUpCount(context.getFollowUpCount() + 1);
            context.setCurrentQuestion(decision.question());
            context.addAskedFollowUp(decision.question());   // 新增
        } else {
            send(machine, InterviewEvent.NO_FOLLOW_UP, InterviewState.SCORING);
            scoreAndAdvance(context, machine);
        }
            context.setState(machine.getState().getId());
            store.save(context);
            log.info("[Interview] answer sessionId={} q={}/{} state={} totalScore={}",
                    sessionId, context.getQuestionIndex(), context.getTotalQuestions(),
                    context.getState(), context.getTotalScore());
            return context;


    }

    public InterviewContext getContext(String sessionId) {
       return store.find(sessionId)
               .orElseThrow(()->new BizException(404,"面试会话不存在："+sessionId));
    }

    private void scoreAndAdvance(InterviewContext context,
                                 StateMachine<InterviewState, InterviewEvent> machine) {
        ScoreResult result = scoringAgent.score(context);
        context.recordRound(result.score(), result.comment());

        if (context.getQuestionIndex() >= context.getTotalQuestions()) {
            send(machine, InterviewEvent.FINISH, InterviewState.FINISHED);
            context.setFinished(true);
            return;
        }

        send(machine, InterviewEvent.NEXT_QUESTION, InterviewState.QUESTION_GENERATING);
        context.setQuestionIndex(context.getQuestionIndex() + 1);
        askQuestion(context, machine);
    }


    private void askQuestion(InterviewContext context,
                             StateMachine<InterviewState, InterviewEvent> machine) {
        String question = questionAgent.generate(context);
        context.addAskedQuestion(question);
        context.setOriginalQuestion(question);
        context.setCurrentQuestion(question);
        context.setReferenceAnswer(retrievalAgent.retrieve(question));
        context.setFollowUpCount(0);
        context.setFirstAnswer(null);
        context.setFollowUpAnswer(null);
        context.setAskedFollowUps(null);

        send(machine, InterviewEvent.NEXT_QUESTION, InterviewState.ANSWER_WAITING);
    }



    /**
     * 发事件并校验结果，避免状态机静默拒绝事件导致上下文与状态不一致。
     */
    private void send(StateMachine<InterviewState, InterviewEvent> machine, InterviewEvent interviewEvent, InterviewState interviewState) {
        boolean accepted = machine.sendEvent(interviewEvent);
        InterviewState actual = machine.getState().getId();

        if(!accepted){
            throw new BizException(409,"状态流转失败: event=" + interviewEvent + " state=" + actual);
        }
        if(actual!=interviewState&&interviewState !=null){
            throw new BizException(500, "状态流转结果异常: event=" + interviewEvent
                    + " expected=" + interviewState + " actual=" + actual);
        }
    }

}
