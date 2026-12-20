package com.interview.agent.agent.store;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.agent.config.AgentProperties;
import com.interview.agent.context.InterviewContext;
import com.interview.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 面试上下文存储：JSON 化后存 Redis，服务重启不丢。
 *
 * Key: interview:session:{sessionId}
 * TTL: 默认 2 小时，每次写回刷新（滑动过期）
 */
@Component
public class InterviewContextStore {

    private static final Logger log = LoggerFactory.getLogger(InterviewContextStore.class);
    private static final String KEY_PREFIX = "interview:session:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final AgentProperties props;

    public InterviewContextStore(StringRedisTemplate redis, ObjectMapper objectMapper, AgentProperties props) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.props = props;
    }

    private String key(String sessionId){
        return KEY_PREFIX + sessionId;
    }

    public void save( InterviewContext context){
        String key = key(context.getSessionId());
        try{
            redis.opsForValue().set(key, objectMapper.writeValueAsString(context),props.getSessionTtl());
        }catch (JsonProcessingException e){
            log.error("[InterviewStore] 序列化失败 sessionId={}", context.getSessionId(), e);
            throw new BizException(500, "面试上下文保存失败");

        }

    }

    public Optional<InterviewContext> find(String sessionId){
        String json = redis.opsForValue().get(key(sessionId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, InterviewContext.class));
        }catch (JsonProcessingException e){
            log.error("[InterviewStore] 反序列化失败 sessionId={}", sessionId, e);
            throw new BizException(500, "面试上下文读取失败");
        }
    }

    public boolean exists(String sessionId) {
        return Boolean.TRUE.equals(redis.hasKey(key(sessionId)));
    }

    public void delete(String sessionId) {
        redis.delete(key(sessionId));
    }
}
