package com.interview.mcp.sse;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.mcp.protocol.McpProtocolHandler;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

/**
 * MCP SSE 会话管理：
 * 每个 GET /mcp/sse 长连接对应一个会话，服务端先推送 endpoint 事件告知
 * POST 消息地址；客户端 POST JSON-RPC 请求后，响应以 message 事件推回该长连接。
 */
@Component
public class McpSseSessionManager {

    private static final Logger log = LoggerFactory.getLogger(McpSseSessionManager.class);

    private final McpProtocolHandler protocolHandler;
    private final ObjectMapper objectMapper;
    private final long timeoutMs;
    private final long heartbeatIntervalMs;
    private final String messagePath;
    private final ExecutorService executor;
    private final ScheduledExecutorService heartbeatScheduler;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public McpSseSessionManager(
            McpProtocolHandler protocolHandler,
            ObjectMapper objectMapper,
            @Value("${interview.mcp.sse.timeout-ms:0}") long timeoutMs,
            @Value("${interview.mcp.sse.heartbeat-interval-ms:15000}") long heartbeatIntervalMs,
            @Value("${interview.mcp.sse.message-path:/mcp/message}") String messagePath) {
        this.protocolHandler = protocolHandler;
        this.objectMapper = objectMapper;
        this.timeoutMs = timeoutMs;
        this.heartbeatIntervalMs = heartbeatIntervalMs;
        this.messagePath = messagePath;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        if (heartbeatIntervalMs > 0) {
            this.heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "mcp-sse-heartbeat");
                thread.setDaemon(true);
                return thread;
            });
            this.heartbeatScheduler.scheduleAtFixedRate(
                    this::sendHeartbeats, heartbeatIntervalMs, heartbeatIntervalMs, TimeUnit.MILLISECONDS);
        } else {
            this.heartbeatScheduler = null;
        }
    }

    /** 创建一条的 SSE 会话，并立即推送endpoint事件*/
    public SseEmitter openSession(){
        String sessionId = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(timeoutMs);
        Session session = new Session(sessionId, emitter);
        sessions.put(sessionId, session);

        emitter.onCompletion(()->removeSession(sessionId));
        emitter.onTimeout(()->{
            removeSession(sessionId);
            try{
            emitter.complete();
            }catch (Exception e){

            }
        });
        emitter.onError(e->removeSession(sessionId));

        String endpoint = messagePath + "?sessionId=" + sessionId;
        if(!safeSend(session,"endpoint",endpoint)){
            throw new IllegalStateException("无法建立 MCP SSE 会话");
        }
        log.info("[MCP-SSE] session opened: {}", sessionId);
        return emitter;
    }
    /** 异步处理客户端 POST 过来的 JSON-RPC 报文，响应通过 SSE 推送 */
    public boolean submit(String sessionId,String rawMessage){
        Session session = sessions.get(sessionId);
        if(session == null){
            return false;
        }
        executor.execute(()->{
            try{
                String response = protocolHandler.handleLine(rawMessage);
                if(response!=null){
                    safeSend(session,"message",response);
                }
            }catch(Exception e){
                log.warn("[MCP-SSE] 处理消息失败 sessionId={}", sessionId, e);
                String error = "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32603,\"message\":\"Internal error\"}}";
                safeSend(session, "message", error);
            }
        });
        return true;
    }

    /** 向指定会话推送 JSON-RPC 通知（服务端主动推送事件） */
    public boolean pushNotification(String sessionId,String method,Map<String,Object> params){
        Session session = sessions.get(sessionId);
        if(session == null){
            return false;
        }
        Map<String,Object> notification = new LinkedHashMap<>();
        notification.put("jsonrpc","2.0");
        notification.put("method",method);
        if(params != null) {
            notification.put("params", params);
        }
        try {
            String json = objectMapper.writeValueAsString(notification);
            return safeSend(session, "message", json);
        } catch (Exception e) {
            log.warn("[MCP-SSE] 构建通知失败 method={}", method, e);
            return false;
        }
    }

    public boolean exists(String sessionId){
        return sessionId !=null && sessions.containsKey(sessionId);
    }

    /** 向所有在线会话广播 JSON-RPC 通知（如 notifications/tools/list_changed） */
    public void broadcastNotification(String method, Map<String, Object> params) {
        sessions.keySet().forEach(sessionId -> pushNotification(sessionId, method, params));
    }

    public int sessionCount() {
        return sessions.size();
    }

    private void sendHeartbeats(){
        for(Session session : sessions.values()){
            try{
                synchronized (session){
                    session.emitter.send(SseEmitter.event().comment("keep-alive"));
                }
            }catch (Exception e){
                removeSession(session.sessionId);
                try{
                    session.emitter.completeWithError(e);
                }catch (Exception ignored){

                }
            }
        }
    }

    private boolean safeSend(Session session, String event, String data) {
        try {
            synchronized (session) {
                session.emitter.send(SseEmitter.event().name(event).data(data));
            }
            return true;
        } catch (Exception e) {
            log.debug("[MCP-SSE] 推送事件失败，移除会话 sessionId={} event={}", session.sessionId, event);
            removeSession(session.sessionId);
            try {
                session.emitter.completeWithError(e);
            } catch (Exception ignored) {
            }
            return false;
        }
    }


    private void removeSession(String sessionId) {
        if (sessions.remove(sessionId) != null) {
            log.info("[MCP-SSE] session closed: {}", sessionId);
        }
    }

    @PreDestroy
    public void shutdown(){
        if(heartbeatScheduler!=null){
            heartbeatScheduler.shutdownNow();
        }
        sessions.values().forEach(session -> {
            try{
                session.emitter.complete();
            }catch (Exception ignored){

            }
        });
        sessions.clear();
        executor.shutdownNow();
    }
    private static final class Session {
        private final String sessionId;
        private final SseEmitter emitter;

        private Session(String sessionId, SseEmitter emitter) {
            this.sessionId = sessionId;
            this.emitter = emitter;
        }
    }
}
