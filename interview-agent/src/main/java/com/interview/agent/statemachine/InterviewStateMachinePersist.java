package com.interview.agent.statemachine;

import com.interview.agent.agent.store.InterviewContextStore;   // ← 修正包名
import org.springframework.statemachine.StateMachineContext;
import org.springframework.statemachine.StateMachinePersist;   // ← 4.0 的根包
import org.springframework.statemachine.support.DefaultStateMachineContext;
import org.springframework.stereotype.Component;

/**
 * 状态机与 Redis 的桥接：只持久化「当前状态」，
 * extendedState 留空，业务数据统一放 InterviewContext。
 */
@Component
public class InterviewStateMachinePersist
        implements StateMachinePersist<InterviewState, InterviewEvent, String> {

    private final InterviewContextStore store;

    public InterviewStateMachinePersist(InterviewContextStore store) {
        this.store = store;
    }

    @Override
    public StateMachineContext<InterviewState, InterviewEvent> read(String sessionId) {
        return store.find(sessionId)
                // 显式写全泛型，避免 <> 从 null 推断成 Object
                .map(ctx -> new DefaultStateMachineContext<InterviewState, InterviewEvent>(
                        ctx.getState(), null, null, null))
                .orElse(null);
    }

    @Override
    public void write(StateMachineContext<InterviewState, InterviewEvent> context, String sessionId) {
        // 状态由编排器统一写回 InterviewContext，避免双写不一致
    }
}
