package com.interview.agent.tool;

import java.util.Map;

public final class ToolArgs {
    private ToolArgs() {
    }

    public static String requiredString(Map<String, Object> arguments, String key) {
        Object value = arguments.get(key);
        if (!(value instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException("参数 " + key + " 必须是非空字符串");
        }
        return s.strip();
    }

    public static String optionalString(Map<String, Object> arguments, String key, String defaultValue) {
        Object value = arguments.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof String s)) {
            throw new IllegalArgumentException("参数 " + key + " 必须是字符串");
        }
        String stripped = s.strip();
        return stripped.isEmpty() ? defaultValue : stripped;
    }

    public static Integer optionalInt(Map<String, Object> arguments, String key,
                                      Integer defaultValue, int min, int max) {
        Object value = arguments.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("参数 " + key + " 必须是整数");
        }
        double asDouble = number.doubleValue();
        if (asDouble != Math.rint(asDouble)) {
            throw new IllegalArgumentException("参数 " + key + " 必须是整数");
        }
        int result = number.intValue();
        if (result < min || result > max) {
            throw new IllegalArgumentException("参数 " + key + " 必须在 " + min + " 到 " + max + " 之间");
        }
        return result;
    }
}
