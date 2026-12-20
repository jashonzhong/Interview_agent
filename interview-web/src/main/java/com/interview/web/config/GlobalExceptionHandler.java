package com.interview.web.config;

import com.interview.common.api.Result;
import com.interview.common.exception.BizException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：所有异常统一转成 Result。
 *
 * 约定：
 * 1. Result.code 与 HTTP 状态码保持一致，不引入 0=成功 的业务码体系；
 * 2. 对外只返回可读文案，堆栈与内部信息仅进日志；
 * 3. 显式指定 Content-Type: application/json，避免 SSE 端点的 Accept 协商失败。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务主动抛出的异常：HTTP 状态与 body code 对齐 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException e) {
        HttpStatus status = HttpStatus.resolve(e.getCode());
        if (status == null) {
            log.warn("[GlobalException] 非标准 HTTP 状态码 code={}，已降级为 400，msg={}",
                    e.getCode(), e.getMessage());
            status = HttpStatus.BAD_REQUEST;
        } else {
            log.warn("[GlobalException] 业务异常 code={} msg={}", e.getCode(), e.getMessage());
        }
        return json(status, e.getMessage());
    }

    /** @RequestBody 上的 @Valid 校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleInvalidBody(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("参数校验失败");
        log.warn("[GlobalException] 请求体校验失败: {}", e.getBindingResult().getFieldErrors());
        return json(HttpStatus.BAD_REQUEST, message);
    }

    /** Spring 6.1+：@RequestParam / @PathVariable 上的约束校验失败 */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Result<Void>> handleMethodValidation(HandlerMethodValidationException e) {
        String message = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .findFirst()
                .orElse("参数校验失败");
        log.warn("[GlobalException] 方法参数校验失败: {}", message);
        return json(HttpStatus.BAD_REQUEST, message);
    }

    /** 兜底：Bean Validation 在非 Web 边界抛出的约束异常 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(violation -> violation.getMessage())
                .orElse("参数校验失败");
        log.warn("[GlobalException] 约束校验失败: {}", message);
        return json(HttpStatus.BAD_REQUEST, message);
    }

    /** 请求体不是合法 JSON，或字段类型对不上 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("[GlobalException] 请求体解析失败: {}", e.getMessage());
        return json(HttpStatus.BAD_REQUEST, "请求体格式错误，请检查 JSON 是否合法");
    }

    /** 缺少必填的查询参数 / multipart 表单字段 */
    @ExceptionHandler({MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<Result<Void>> handleMissingParam(Exception e) {
        log.warn("[GlobalException] 缺少请求参数: {}", e.getMessage());
        return json(HttpStatus.BAD_REQUEST, "缺少必要的请求参数");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadSize(MaxUploadSizeExceededException e) {
        log.warn("[GlobalException] 上传文件超限: {}", e.getMessage());
        return json(HttpStatus.BAD_REQUEST, "文件超过大小限制");
    }

    /** 路径不存在，不处理会被 Exception 兜底成 500，排查时严重误导 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNotFound(NoResourceFoundException e) {
        return json(HttpStatus.NOT_FOUND, "接口不存在: /" + e.getResourcePath());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return json(HttpStatus.METHOD_NOT_ALLOWED, "不支持的请求方法: " + e.getMethod());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return json(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "不支持的 Content-Type: " + e.getContentType());
    }

    /** 最后一道防线：只回固定文案，细节全部进日志 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleOther(Exception e) {
        log.error("[GlobalException] 未处理异常", e);
        return json(HttpStatus.INTERNAL_SERVER_ERROR, "服务异常，请稍后重试");
    }

    private static ResponseEntity<Result<Void>> json(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.fail(status.value(), message));
    }
}
