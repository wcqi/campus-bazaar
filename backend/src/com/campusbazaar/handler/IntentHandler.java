package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.model.PurchaseIntent;
import com.campusbazaar.model.User;
import com.campusbazaar.service.AuthService;
import com.campusbazaar.service.PurchaseIntentService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 购买意向接口处理器：
 * - GET  /api/intents?type=sent|received       查询我发起的 / 我收到的购买意向
 * - GET  /api/intents?productId={id}           查询指定商品的购买意向（卖家/管理员）
 * - POST /api/intents                          买家发起购买意向
 * - PUT  /api/intents/{id} 或 /{id}/status     更新购买意向状态（同意/拒绝/取消/完成）
 */
public class IntentHandler implements HttpHandler {
    private final PurchaseIntentService intentService;
    private final AuthService authService;

    public IntentHandler(PurchaseIntentService intentService, AuthService authService) {
        this.intentService = intentService;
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
            User currentUser = authService.requireLogin(exchange);

            if ("/api/intents".equals(path)) {
                handleCollection(exchange, method, currentUser);
                return;
            }

            if (path.startsWith("/api/intents/")) {
                long intentId = parseIntentId(path);
                if (!"PUT".equals(method)) {
                    HttpUtil.sendError(exchange, 405, "更新购买意向状态仅支持 PUT 请求");
                    return;
                }
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                String status = JsonUtil.getString(body, "status");
                PurchaseIntent updated = intentService.updateStatus(currentUser, intentId, status);
                HttpUtil.sendSuccess(exchange, "购买意向状态已更新", updated);
                return;
            }

            HttpUtil.sendError(exchange, 404, "接口路径不存在: " + path);
        } catch (ApiException e) {
            HttpUtil.sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.sendError(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }

    private void handleCollection(HttpExchange exchange, String method, User currentUser) throws IOException {
        if ("GET".equals(method)) {
            Map<String, String> query = HttpUtil.parseQueryParams(exchange.getRequestURI());
            String productIdRaw = query.get("productId");
            if (productIdRaw != null && !productIdRaw.isBlank()) {
                long productId = parsePositiveLong(productIdRaw, "productId");
                List<PurchaseIntent> list = intentService.listProductIntents(currentUser, productId);
                HttpUtil.sendSuccess(exchange, "查询商品购买意向成功", list);
                return;
            }

            String type = query.get("type");
            if ("received".equalsIgnoreCase(type)) {
                List<PurchaseIntent> list = intentService.listReceivedIntents(currentUser);
                HttpUtil.sendSuccess(exchange, "查询我收到的购买意向成功", list);
            } else {
                List<PurchaseIntent> list = intentService.listSentIntents(currentUser);
                HttpUtil.sendSuccess(exchange, "查询我发起的购买意向成功", list);
            }
            return;
        }

        if ("POST".equals(method)) {
            Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
            PurchaseIntent created = intentService.createIntent(currentUser, body);
            HttpUtil.sendSuccess(exchange, 201, "购买意向已发送给卖家", created);
            return;
        }

        HttpUtil.sendError(exchange, 405, "不支持的请求方式: " + method);
    }

    private static long parseIntentId(String path) {
        String target = path.endsWith("/status")
                ? path.substring(0, path.length() - "/status".length())
                : path;
        return HttpUtil.extractIdFromPath(target, "/api/intents");
    }

    private static long parsePositiveLong(String raw, String fieldName) {
        try {
            long val = Long.parseLong(raw.trim());
            if (val <= 0) {
                throw new ApiException(400, fieldName + " 必须大于 0");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new ApiException(400, fieldName + " 必须是正整数");
        }
    }
}
