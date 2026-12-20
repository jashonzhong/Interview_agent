package com.interview.dao.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.data.redis.core.StringRedisTemplate;

import org.slf4j.Logger;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Redis List 的会话记忆存储。
 *
 * Key:  interview:chat:memory:{sessionId}
 * 结构: List，元素是 JSON 化的 ChatTurn，最新的在尾部
 * 过期: 每次写入刷新 TTL（滑动过期）
 */
@Component
public class ChatMemoryStore {

    private static final Logger log = LoggerFactory.getLogger(ChatMemoryStore.class);
    private static final String KEY_PREFIX = "interview:chat:memory:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ChatMemoryStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 追加一条记录，并把长度截断到 maxMessages、刷新 TTL*/
    public void append(String sessionId, ChatTurn chatTurn, int maxMessages, Duration ttl){
        String key = key(sessionId);
        try{
            redis.opsForList().rightPush(key,objectMapper.writeValueAsString(chatTurn));
            redis.opsForList().trim(key,-maxMessages,-1);
            redis.expire(key,ttl);
        }catch(Exception e){
            // 记忆是增强功能，写失败不能影响主流程
            log.warn("[ChatMemory] 写入失败 sessionId={}, err={}", sessionId, e.getMessage());
        }

    }

    /** 按时间顺序读取最近 limit 条 */
    public List<ChatTurn> load(String sessionId,int limit){
        String key = key(sessionId);
        try{
            List<String> raw = redis.opsForList().range(key,-limit,-1);
            if(raw == null || raw.isEmpty()){
                return List.of();
            }
            List<ChatTurn> turns = new ArrayList<>(raw.size());
            for(String s : raw){
                turns.add(objectMapper.readValue(s,ChatTurn.class));
            }
            return turns;
        }catch(Exception e){
            log.warn("[ChatMemory] 读取失败 sessionId={}, err={}", sessionId, e.getMessage());
            return List.of();
        }
    }
    public void clear(String sessionId){
        redis.delete(key(sessionId));
    }

    private String key(String sessionId){
        return KEY_PREFIX + sessionId;
    }
}
