package com.example.library.common;

/**
 * 业务异常：由全局异常处理器转成 { "success": false, "msg": "..." }（HTTP 400）
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }

    public BizException(String message, Throwable cause) {
        super(message, cause);
    }
}