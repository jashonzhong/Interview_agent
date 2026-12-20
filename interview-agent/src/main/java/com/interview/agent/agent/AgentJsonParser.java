package com.interview.agent.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 *模型输出解析：容忍 ```json 包裹和前后自然语言，只取第一个 { 到最后一个 }。
 */
@Component
public class AgentJsonParser {

    private static final Logger log = LoggerFactory.getLogger(AgentJsonParser.class);

    private final ObjectMapper objectMapper;

    public AgentJsonParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T parse(String raw,Class<T> type){
        String json = extractJson(raw);
        try{
            return objectMapper.readValue(json,type);
        }catch(JsonProcessingException e){
            log.warn("[AgentJson]解析失败 type={} raw={}",type.getSimpleName(),raw,e);
            throw new BizException(500,"模型输出解析失败");
        }
    }

    private String extractJson(String raw) {
        String text = raw == null ? "" : raw.strip();
        if (text.startsWith("```")) {
            int firstLine = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstLine >= 0 && lastFence > firstLine) {
                text = text.substring(firstLine + 1, lastFence).strip();
            }
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            text = text.substring(start, end + 1);
        }
        return text;
    }
}
