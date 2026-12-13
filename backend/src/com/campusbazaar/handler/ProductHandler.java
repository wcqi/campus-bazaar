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
import java.util.List;
import java.util.Map;

/**
 * 商品 HTTP 接口处理器，负责路由分发和请求/响应转换：
 * - GET    /api/products       按条件查询商品列表（支持 title、categoryId、status）
 * - POST   /api/products       发布新商品
 * - GET    /api/products/{id}  查询单个商品详情
 * - PUT    /api/products/{id}  修改商品信息或状态
 * - DELETE /api/products/{id}  删除商品
 */
public class ProductHandler implements HttpHandler {
    private final ProductService productService;
    private final AuthService authService;

    public ProductHandler(ProductService productService, AuthService authService) {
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
            if ("/api/products".equals(path)) {
                handleCollectionRoute(exchange, method);
            } else if (path.startsWith("/api/products/")) {
                long productId = HttpUtil.extractIdFromPath(path, "/api/products");
                handleItemRoute(exchange, method, productId);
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

    private void handleCollectionRoute(HttpExchange exchange, String method) throws IOException {
        if ("GET".equals(method)) {
            Map<String, String> query = HttpUtil.parseQueryParams(exchange.getRequestURI());
            String title = query.get("title");
            String status = query.get("status");
            Long categoryId = parseOptionalPositiveLong(query.get("categoryId"), "categoryId");
            Long sellerId = parseOptionalPositiveLong(query.get("sellerId"), "sellerId");

            List<Product> products = productService.searchProducts(title, categoryId, status, sellerId);
            HttpUtil.sendSuccess(exchange, "查询商品列表成功", products);
            return;
        }

        if ("POST".equals(method)) {
            User currentUser = authService.requireLogin(exchange);
            String requestBody = HttpUtil.readRequestBody(exchange);
            Map<String, Object> body = JsonUtil.parseObject(requestBody);
            Product created = productService.createProduct(body, currentUser);
            HttpUtil.sendSuccess(exchange, 201, "发布商品成功", created);
            return;
        }

        HttpUtil.sendError(exchange, 405, "不支持的请求方式: " + method);
    }

    private void handleItemRoute(HttpExchange exchange, String method, long productId) throws IOException {
        if ("GET".equals(method)) {
            Product product = productService.getProductById(productId);
            HttpUtil.sendSuccess(exchange, "查询商品详情成功", product);
            return;
        }

        if ("PUT".equals(method)) {
            User currentUser = authService.requireLogin(exchange);
            String requestBody = HttpUtil.readRequestBody(exchange);
            Map<String, Object> body = JsonUtil.parseObject(requestBody);
            Product updated = productService.updateProduct(productId, body, currentUser);
            HttpUtil.sendSuccess(exchange, "更新商品成功", updated);
            return;
        }

        if ("DELETE".equals(method)) {
            User currentUser = authService.requireLogin(exchange);
            productService.deleteProduct(productId, currentUser);
            HttpUtil.sendSuccess(exchange, "删除商品成功", Map.of("id", productId));
            return;
        }

        HttpUtil.sendError(exchange, 405, "不支持的请求方式: " + method);
    }

    private static Long parseOptionalPositiveLong(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw new ApiException(400, fieldName + " 必须大于 0");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ApiException(400, fieldName + " 必须是正整数");
        }
    }
}
