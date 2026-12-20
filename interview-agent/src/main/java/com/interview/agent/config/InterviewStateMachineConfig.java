package com.interview.agent.config;

import com.interview.agent.statemachine.InterviewEvent;
import com.interview.agent.statemachine.InterviewState;
import com.interview.agent.statemachine.InterviewStateMachinePersist;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.config.StateMachineBuilder;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.persist.DefaultStateMachinePersister;
import org.springframework.statemachine.persist.StateMachinePersister;

import java.util.EnumSet;

/**
 * 面试状态机配置。
 * 用 StateMachineBuilder 显式构建，而不是 StateMachineConfigurerAdapter：
 * 4.x 对适配器做了调整，builder 的 API 更稳定，也避免依赖 @EnableStateMachineFactory 自动配置。
 */
@Configuration
public class InterviewStateMachineConfig {

    @Bean
    public StateMachineFactory<InterviewState, InterviewEvent> interviewStateMachineFactory() throws Exception {
        StateMachineBuilder.Builder<InterviewState, InterviewEvent> builder = StateMachineBuilder.builder();

        builder.configureConfiguration()
                .withConfiguration()
                .autoStartup(false);

        builder.configureStates()
                .withStates()
                .initial(InterviewState.INIT)
                .end(InterviewState.FINISHED)
                .states(EnumSet.allOf(InterviewState.class));

        builder.configureTransitions()
                .withExternal()
                .source(InterviewState.INIT)
                .target(InterviewState.QUESTION_GENERATING)
                .event(InterviewEvent.START)
                .and()
                .withExternal()
                .source(InterviewState.QUESTION_GENERATING)
                .target(InterviewState.ANSWER_WAITING)
                .event(InterviewEvent.NEXT_QUESTION)
                .and()
                .withExternal()
                .source(InterviewState.ANSWER_WAITING)
                .target(InterviewState.KNOWLEDGE_RETRIEVING)
                .event(InterviewEvent.ANSWER_SUBMITTED)
                .and()
                .withExternal()
                .source(InterviewState.KNOWLEDGE_RETRIEVING)
                .target(InterviewState.FOLLOW_UP_DECISION)
                .event(InterviewEvent.NEED_FOLLOW_UP)
                .and()
                .withExternal()
                .source(InterviewState.KNOWLEDGE_RETRIEVING)
                .target(InterviewState.SCORING)
                .event(InterviewEvent.NO_FOLLOW_UP)
                .and()
                .withExternal()
                .source(InterviewState.FOLLOW_UP_DECISION)
                .target(InterviewState.KNOWLEDGE_RETRIEVING)
                .event(InterviewEvent.ANSWER_SUBMITTED)
                .and()
                .withExternal()
                .source(InterviewState.FOLLOW_UP_DECISION)
                .target(InterviewState.SCORING)
                .event(InterviewEvent.NO_FOLLOW_UP)
                .and()
                .withExternal()
                .source(InterviewState.SCORING)
                .target(InterviewState.QUESTION_GENERATING)
                .event(InterviewEvent.NEXT_QUESTION)
                .and()
                .withExternal()
                .source(InterviewState.SCORING)
                .target(InterviewState.FINISHED)
                .event(InterviewEvent.FINISH);

        return builder.createFactory();
    }

    @Bean
    public StateMachinePersister<InterviewState,InterviewEvent,String> interviewStateMachinePersister(
            InterviewStateMachinePersist persist
    ){
        return new DefaultStateMachinePersister<>(persist);
    }
}
