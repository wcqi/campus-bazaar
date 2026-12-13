package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.model.Product;
import com.campusbazaar.model.User;
import com.campusbazaar.service.AuthService;
import com.campusbazaar.service.ProductService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * 管理员专用接口处理器：
 * - POST /api/admin/products/{id}/off-shelf  下架违规商品（必须填写下架原因）
 * - POST /api/admin/products/{id}/restore    恢复商品为在售状态
 */
public class AdminHandler implements HttpHandler {
    private static final String PREFIX = "/api/admin/products/";

    private final ProductService productService;
    private final AuthService authService;

    public AdminHandler(ProductService productService, AuthService authService) {
        this.productService = productService;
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
            User adminUser = authService.requireAdmin(exchange);
            if (!"POST".equals(method)) {
                HttpUtil.sendError(exchange, 405, "仅支持 POST 请求");
                return;
            }

            if (path.startsWith(PREFIX) && path.endsWith("/off-shelf")) {
                String idPath = path.substring(0, path.length() - "/off-shelf".length());
                long productId = HttpUtil.extractIdFromPath(idPath, "/api/admin/products");
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                String reason = JsonUtil.getString(body, "reason");
                Product updated = productService.adminOffShelfProduct(productId, reason, adminUser);
                HttpUtil.sendSuccess(exchange, "已下架违规商品", updated);
                return;
            }

            if (path.startsWith(PREFIX) && path.endsWith("/restore")) {
                String idPath = path.substring(0, path.length() - "/restore".length());
                long productId = HttpUtil.extractIdFromPath(idPath, "/api/admin/products");
                Product updated = productService.adminRestoreProduct(productId, adminUser);
                HttpUtil.sendSuccess(exchange, "已恢复商品为在售状态", updated);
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
}
