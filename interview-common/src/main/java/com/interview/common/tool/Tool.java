package com.interview.common.tool;

import java.util.Map;

/**
 * 全系统统一工具接口：内部 Agent 和 MCP 对外工具共用同一套定义。
 */
public interface Tool {

    /** 工具唯一名称 */
    String name();

    /** 工具功能描述，给大模型看 */
    String description();

    /** 参数 JSON Schema，用于 MCP tools/list 以及内部 LLM 工具声明 */
    Map<String, Object> paramSchema();

    /** 执行工具；参数非法时抛出 IllegalArgumentException */
    String execute(Map<String, Object> arguments);
}
