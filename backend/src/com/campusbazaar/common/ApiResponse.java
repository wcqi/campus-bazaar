package com.campusbazaar.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 统一 HTTP JSON 响应结构。
 * 所有后端接口统一返回：{"success": ..., "code": ..., "message": ..., "data": ...}
 */
public class ApiResponse implements Jsonable {
    private final boolean success;
    private final int code;
    private final String message;
    private final Object data;

    private ApiResponse(boolean success, int code, String message, Object data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 构造成功响应（默认 200）。 */
    public static ApiResponse ok(String message, Object data) {
        return new ApiResponse(true, 200, message, data);
    }

    /** 构造指定状态码的成功响应（如 201 创建成功）。 */
    public static ApiResponse ok(int code, String message, Object data) {
        return new ApiResponse(true, code, message, data);
    }

    /** 构造失败响应。 */
    public static ApiResponse error(int code, String message) {
        return new ApiResponse(false, code, message, null);
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("success", success);
        map.put("code", code);
        map.put("message", message);
        map.put("data", data);
        return map;
    }
}
