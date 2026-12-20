package com.interview.mcp.protocol;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.interview.agent.tool.ToolRegistry;
import com.interview.common.exception.BizException;
import com.interview.common.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * JSON-RPC 2.0 + MCP 核心子集协议处理：
 * initialize / ping / tools/list / tools/call。
 */
@Component
public class McpProtocolHandler {

    private static final Logger log = LoggerFactory.getLogger(McpProtocolHandler.class);
    private static final String JSONRPC_VERSION = "2.0";
    private static final String DEFAULT_PROTOCOL_VERSION = "2024-11-05";
    private static final Set<String> SUPPORTED_PROTOCOL_VERSIONS =
            Set.of("2024-11-05", "2025-03-26", "2025-06-18");

    private final ObjectMapper objectMapper;
    private final ToolRegistry toolRegistry;

    public McpProtocolHandler(ObjectMapper objectMapper, ToolRegistry toolRegistry) {
        this.objectMapper = objectMapper;
        this.toolRegistry = toolRegistry;
    }

    /**
     * 处理一行原始报文，返回单行 JSON 响应；notification 返回 null
     */
    public String handleLine(String line) {
        JsonNode request;
        try {
            request = objectMapper.readTree(line);
        } catch (JsonProcessingException e) {
            log.warn("[MCP] JSON 解析失败: {}", e.getOriginalMessage());
            return error(null, -32700, "Parse error").toString();
        }
        return handle(request);
    }

    public String handle(JsonNode request) {
        if (request == null || !request.isObject()) {
            return error(null, -32600, "Invalid Request").toString();
        }
        JsonNode id = request.get("id");
        boolean hasId = id != null && !id.isNull();
        boolean versionOk = JSONRPC_VERSION.equals(request.path("jsonrpc").asText());
        String method = request.path("method").isTextual() ? request.path("method").asText() : null;
        if (!versionOk || method == null || method.isBlank()) {
            return hasId ? error(id, -32600, "Invalid Request").toString() : null;
        }

        JsonNode params = request.get("params");
        if (params != null && !params.isNull() && !params.isObject()) {
            return hasId ? error(id, -32602, "Invalid params: params must be an object").toString() : null;
        }

        // JSON-RPC notification（如 notifications/initialized）：不返回任何内容
        if (!hasId) {
            log.debug("[MCP] 收到通知 method={}", method);
            return null;
        }

        try {
            return switch (method) {
                case "initialize" -> success(id, handleInitialize(params)).toString();
                case "ping" -> success(id, objectMapper.createObjectNode()).toString();
                case "tools/list" -> success(id, handleToolsList()).toString();
                case "tools/call" -> handleToolsCall(id, params).toString();
                default -> error(id, -32601, "Method not found: " + method).toString();
            };
        } catch (IllegalArgumentException e) {
            return error(id, -32602, "Invalid params: " + e.getMessage()).toString();
        } catch (Exception e) {
            log.error("[MCP] 处理请求异常 method={}", method, e);
            return error(id, -32603, "Internal error").toString();
        }
    }

    private JsonNode handleInitialize(JsonNode params) {
        String requested = params == null ? null : params.path("protocolVersion").asText(null);
        String protocolVersion = requested != null && SUPPORTED_PROTOCOL_VERSIONS.contains(requested)
                ? requested : DEFAULT_PROTOCOL_VERSION;

        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", protocolVersion);

        ObjectNode capabilities = result.putObject("capabilities");
        ObjectNode tools = capabilities.putObject("tools");
        tools.put("listChanged", false);

        ObjectNode serverInfo = result.putObject("serverInfo");
        serverInfo.put("name", "interview-mcp");
        serverInfo.put("version", "0.0.1");
        return result;
    }

    private JsonNode handleToolsList() {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode tools = result.putArray("tools");
        for (Tool tool : toolRegistry.list()) {
            ObjectNode node = tools.addObject();
            node.put("name", tool.name());
            node.put("description", tool.description());
            // MCP 协议字段仍叫 inputSchema，内部统一工具接口方法叫 paramSchema
            node.set("inputSchema", objectMapper.valueToTree(tool.paramSchema()));
        }
        return result;
    }

    private JsonNode handleToolsCall(JsonNode id, JsonNode params) {
        if (params == null || !params.path("name").isTextual() || params.path("name").asText().isBlank()) {
        return error(id, -32602, "Invalid params: missing tool name");
        }
        String name = params.get("name").asText();
        Tool tool = toolRegistry.find(name);
        if(tool == null){
            return error(id, -32602, "Invalid params: tool not found: " + name);
        }
        JsonNode argumentsNode = params.get("arguments");
        Map<String,Object> arguments = new LinkedHashMap<>();
        if(argumentsNode !=null && !argumentsNode.isNull()){
            if(!argumentsNode.isObject()){
                return error(id, -32602, "Invalid params: arguments must be an object");
            }
            arguments = objectMapper.convertValue(
                    argumentsNode,
                    new TypeReference<LinkedHashMap<String,Object>>(){}
            );
        }
        try {
            String output = tool.execute(arguments);
            return success(id, toolResult(output == null ? "" : output, false));
        } catch (IllegalArgumentException e) {
            return error(id, -32602, "Invalid params: " + e.getMessage());
        } catch (BizException e) {
            log.warn("[MCP] 工具业务异常 tool={} msg={}", name, e.getMessage());
            return success(id, toolResult(e.getMessage(), true));
        } catch (Exception e) {
            log.error("[MCP] 工具执行失败 tool={}", name, e);
            return success(id, toolResult("工具执行失败：" + safeMessage(e), true));
        }
    }

    private ObjectNode toolResult(String text, boolean isError) {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = result.putArray("content");
        ObjectNode item = content.addObject();
        item.put("type", "text");
        item.put("text", text);
        result.put("isError", isError);
        return result;
    }

    private ObjectNode success(JsonNode id,JsonNode result){
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", JSONRPC_VERSION);
        response.set("id", id == null ? NullNode.getInstance() : id);
        response.set("result", result);
        return response;
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", JSONRPC_VERSION);
        response.set("id", id == null ? NullNode.getInstance() : id);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return response;
    }

    private String safeMessage(Throwable e) {
        return e.getMessage() == null || e.getMessage().isBlank()
                ? e.getClass().getSimpleName() : e.getMessage();
    }

}
