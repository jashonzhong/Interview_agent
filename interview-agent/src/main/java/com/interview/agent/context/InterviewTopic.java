package com.interview.agent.context;


import com.interview.common.exception.BizException;

import java.util.Arrays;
import java.util.List;

/**
 * 预设面试方向。启动时通过 topic 参数指定，
 * 不在列表内直接拒绝，避免模型自由发挥。
 */
public enum InterviewTopic {
    JAVA_BASIC("Java 基础"),
    JVM("JVM"),
    REDIS("Redis"),
    MYSQL("MySQL"),
    SPRING("Spring");

    private final String label;

    InterviewTopic(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static List<String> labels() {
        return Arrays.stream(values()).map(InterviewTopic::getLabel).toList();
    }

    public static InterviewTopic fromLabel(String label) {
        String target = label == null ? "" : label.trim();
        return Arrays.stream(values())
                .filter(t -> t.label.equalsIgnoreCase(target))
                .findFirst()
                .orElseThrow(() -> new BizException(400,
                        "不支持的技术方向：" + label + "，可选：" + String.join("、", labels())));
    }
}
