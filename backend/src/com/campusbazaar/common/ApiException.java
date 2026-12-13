package com.campusbazaar.common;

/**
 * 自定义业务/接口异常，用于在 Service 或 Handler 层携带 HTTP 状态码和中文错误提示。
 */
public class ApiException extends RuntimeException {
    /** 对应的 HTTP 状态码，例如 400（参数错误）、404（资源不存在）、409（状态冲突）。 */
    private final int statusCode;

    public ApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public ApiException(int statusCode, String message, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
