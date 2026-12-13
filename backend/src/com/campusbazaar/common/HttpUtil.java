package com.campusbazaar.common;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HttpServer 公共工具类，封装 CORS 跨域头、UTF-8 读写、查询参数解析和统一 JSON 输出。
 */
public final class HttpUtil {
    private HttpUtil() { }

    /** 为响应添加跨域头，方便后续第 4 阶段原生网页直接调用接口。 */
    public static void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    /** 如果是浏览器的 OPTIONS 预检请求，直接返回 204 并结束处理。 */
    public static boolean handleCorsPreflight(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            addCorsHeaders(exchange.getResponseHeaders());
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return true;
        }
        return false;
    }

    /** 读取请求体并按 UTF-8 解码为字符串。 */
    public static String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream input = exchange.getRequestBody()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** 解析 URL 中的查询参数（例如 ?title=Java&categoryId=1）。 */
    public static Map<String, String> parseQueryParams(URI uri) {
        Map<String, String> params = new LinkedHashMap<>();
        String rawQuery = uri.getRawQuery();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String rawKey = eq >= 0 ? pair.substring(0, eq) : pair;
            String rawVal = eq >= 0 ? pair.substring(eq + 1) : "";
            String key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
            String val = URLDecoder.decode(rawVal, StandardCharsets.UTF_8);
            params.put(key, val);
        }
        return params;
    }

    /** 从形如 /api/products/12 的路径中解析出末尾的数字 ID；格式不对抛出 400。 */
    public static long extractIdFromPath(String path, String basePath) {
        String normalizedBase = basePath.endsWith("/") ? basePath : basePath + "/";
        if (!path.startsWith(normalizedBase)) {
            throw new ApiException(404, "接口路径不存在: " + path);
        }
        String suffix = path.substring(normalizedBase.length());
        if (suffix.isEmpty() || suffix.contains("/")) {
            throw new ApiException(400, "商品ID路径格式不正确，应为 " + normalizedBase + "{id}");
        }
        try {
            long id = Long.parseLong(suffix);
            if (id <= 0) {
                throw new ApiException(400, "ID 必须大于 0");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new ApiException(400, "ID 必须是正整数: " + suffix);
        }
    }

    /** 发送 200 成功 JSON 响应。 */
    public static void sendSuccess(HttpExchange exchange, String message, Object data) throws IOException {
        sendJson(exchange, 200, ApiResponse.ok(message, data));
    }

    /** 发送指定状态码（如 201）的成功 JSON 响应。 */
    public static void sendSuccess(HttpExchange exchange, int statusCode, String message, Object data) throws IOException {
        sendJson(exchange, statusCode, ApiResponse.ok(statusCode, message, data));
    }

    /** 发送错误 JSON 响应。 */
    public static void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendJson(exchange, statusCode, ApiResponse.error(statusCode, message));
    }

    /** 将对象序列化为 JSON 并写入 HTTP 响应体（UTF-8）。 */
    public static void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] bytes = JsonUtil.toJson(body).getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        addCorsHeaders(headers);
        headers.set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
