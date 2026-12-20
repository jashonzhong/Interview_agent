package com.interview.agent.tool;

import com.interview.common.tool.Tool;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 全系统统一工具注册中心：
 * - 内部 Agent 通过 execute/find 调用工具
 * - MCP 协议层通过 list/find 生成 tools/list 和 tools/call
 */
@Component
public class ToolRegistry {

    private final ObjectProvider<Tool> toolProvider;
    private volatile Map<String, Tool> tools;

    public ToolRegistry(ObjectProvider<Tool> toolProvider) {
        this.toolProvider = toolProvider;
    }

    public List<Tool> list() {
        return List.copyOf(tools().values());
    }

    public Tool find(String name) {
        return tools().get(name);
    }

    public String execute(String name, Map<String, Object> arguments) {
        Tool tool = find(name);
        if (tool == null) {
            throw new IllegalArgumentException("未知工具: " + name);
        }
        return tool.execute(arguments == null ? Map.of() : arguments);
    }

    private Map<String, Tool> tools() {
        Map<String, Tool> snapshot = tools;
        if (snapshot != null) {
            return snapshot;
        }
        synchronized (this) {
            if (tools != null) {
                return tools;
            }
            Map<String, Tool> map = new TreeMap<>();
            toolProvider.orderedStream().forEach(tool -> {
                if (map.putIfAbsent(tool.name(), tool) != null) {
                    throw new IllegalStateException("存在重复的工具名: " + tool.name());
                }
            });
            tools = Collections.unmodifiableMap(map);
            return tools;
        }
    }
}
