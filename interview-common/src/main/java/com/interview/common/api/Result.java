package com.interview.common.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 统一接口返回体。
 * 所有对外 HTTP 接口都用它包一层，方便前端 / MCP Client 统一处理。
 */
@Schema(description = "统一接口返回体")
public class Result<T> {

    @Schema(description = "状态码，与 HTTP 状态码保持一致", example = "200")
    private int code;

    @Schema(description = "提示信息，成功固定为 OK，失败为可读错误文案", example = "OK")
    private String message;

    @Schema(description = "业务数据，失败时为 null")
    private T data;

    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 成功且无返回数据，用于 void 语义的接口（如删除、清理） */
    public static <T> Result<T> ok() {
        return new Result<>(200, "OK", null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(200, "OK", data);
    }

    /** 默认 400，用于纯参数/业务提示类错误 */
    public static <T> Result<T> fail(String message) {
        return new Result<>(400, message, null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    /** 供调用方判断，不作为响应字段输出 */
    @JsonIgnore
    public boolean isSuccess() {
        return code == 200;
    }

    public int getCode() { return code; }
    public void setCode(int code) { this.code = code; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
}
