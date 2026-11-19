package com.example.library.common;

/**
 * 统一响应结果
 *
 * 前端约定：{ "success": true, "msg": "提示", "data": {...} }
 */
public class Result<T> {

    private boolean success;
    private String msg;
    private T data;

    public Result() {
    }

    public Result(boolean success, String msg, T data) {
        this.success = success;
        this.msg = msg;
        this.data = data;
    }

    public static <T> Result<T> ok() {
        return new Result<>(true, "操作成功", null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, "操作成功", data);
    }

    public static <T> Result<T> ok(String msg, T data) {
        return new Result<>(true, msg, data);
    }

    public static <T> Result<T> error(String msg) {
        return new Result<>(false, msg, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}