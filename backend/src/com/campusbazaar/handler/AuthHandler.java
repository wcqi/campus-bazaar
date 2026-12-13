package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.model.User;
import com.campusbazaar.service.AuthService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * 用户认证接口处理器：
 * - POST /api/auth/register  用户注册
 * - POST /api/auth/login     用户登录
 * - POST /api/auth/logout    退出登录
 * - GET  /api/auth/me        获取当前登录用户信息
 */
public class AuthHandler implements HttpHandler {
    private final AuthService authService;

    public AuthHandler(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handleCorsPreflight(exchange)) {
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();

        try {
            if ("/api/auth/register".equals(path)) {
                requireMethod(method, "POST");
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                Map<String, Object> data = authService.register(body);
                HttpUtil.sendSuccess(exchange, 201, "注册成功", data);
            } else if ("/api/auth/login".equals(path)) {
                requireMethod(method, "POST");
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                Map<String, Object> data = authService.login(body);
                HttpUtil.sendSuccess(exchange, "登录成功", data);
            } else if ("/api/auth/logout".equals(path)) {
                requireMethod(method, "POST");
                authService.logout(exchange);
                HttpUtil.sendSuccess(exchange, "已退出登录", Map.of("loggedOut", true));
            } else if ("/api/auth/me".equals(path)) {
                requireMethod(method, "GET");
                User user = authService.requireLogin(exchange);
                HttpUtil.sendSuccess(exchange, "获取当前用户信息成功", user);
            } else {
                HttpUtil.sendError(exchange, 404, "接口路径不存在: " + path);
            }
        } catch (ApiException e) {
            HttpUtil.sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.sendError(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }

    private static void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw new ApiException(405, "仅支持 " + expected + " 请求");
        }
    }
}
