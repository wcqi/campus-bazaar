package com.campusbazaar.handler;

import com.campusbazaar.common.HttpUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * 静态资源处理器：将 frontend/ 目录下的 HTML、CSS、JS 文件通过 HttpServer 提供访问。
 * 这样启动 Main 后，直接在浏览器访问 http://localhost:8080 即可打开拾物集市首页。
 */
public class StaticFileHandler implements HttpHandler {
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            ".html", "text/html; charset=UTF-8",
            ".css", "text/css; charset=UTF-8",
            ".js", "application/javascript; charset=UTF-8",
            ".json", "application/json; charset=UTF-8",
            ".svg", "image/svg+xml",
            ".png", "image/png",
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".ico", "image/x-icon"
    );

    private final Path frontendRoot;

    public StaticFileHandler(Path frontendRoot) {
        this.frontendRoot = frontendRoot.toAbsolutePath().normalize();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            HttpUtil.sendError(exchange, 405, "静态资源仅支持 GET 请求");
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        // /api/* 请求如果走到这里，说明接口路径不存在，返回 JSON 404 而不是静态页
        if (requestPath.startsWith("/api/")) {
            HttpUtil.sendError(exchange, 404, "接口路径不存在: " + requestPath);
            return;
        }

        String relativePath = ("/".equals(requestPath) || requestPath.isBlank())
                ? "index.html"
                : requestPath.substring(1);

        // 规范化路径并防止目录穿越攻击（例如 /../../etc/passwd）
        Path targetFile = frontendRoot.resolve(relativePath).normalize();
        if (!targetFile.startsWith(frontendRoot) || !Files.isRegularFile(targetFile)) {
            sendNotFoundPage(exchange, requestPath);
            return;
        }

        byte[] content = Files.readAllBytes(targetFile);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", resolveContentType(targetFile.getFileName().toString()));
        if ("HEAD".equals(method)) {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            return;
        }
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(content);
        }
    }

    private static String resolveContentType(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0) {
            String ext = fileName.substring(dot).toLowerCase();
            String type = CONTENT_TYPES.get(ext);
            if (type != null) {
                return type;
            }
        }
        return "application/octet-stream";
    }

    private static void sendNotFoundPage(HttpExchange exchange, String path) throws IOException {
        byte[] bytes = ("<h1>404 页面不存在</h1><p>未找到资源: " + path + "</p><p><a href=\"/\">返回首页</a></p>")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(404, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
