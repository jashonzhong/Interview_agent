package com.interview.common.exception;

/**
 * 业务异常。
 * 由 web 层的全局异常处理器统一转成 Result，避免 Controller 里写一堆 try-catch。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
