package com.interview.web.controller;

import com.interview.common.api.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查端点，用于验证工程骨架 / 启动类 / 配置是否装配成功。
 * 后续可替换为 actuator 的 /actuator/health，或在此基础上加依赖探测。
 */
@Tag(name = "健康检查", description = "服务存活状态与构建信息")
@RestController
public class HealthController {

    private final String appName;
    private final BuildProperties buildProperties;

    public HealthController(@Value("${spring.application.name:interview-copilot}") String appName,
                            ObjectProvider<BuildProperties> buildPropertiesProvider) {
        this.appName = appName;
        // build-info goal 未执行时该 bean 不存在，用 ObjectProvider 兜底避免启动失败
        this.buildProperties = buildPropertiesProvider.getIfAvailable();
    }

    @Operation(summary = "健康检查", description = "返回服务状态、应用名与构建版本")
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("app", appName);
        body.put("version", buildProperties == null ? "unknown" : buildProperties.getVersion());
        return Result.ok(body);
    }
}
