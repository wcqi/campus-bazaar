package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.model.Category;
import com.campusbazaar.service.AuthService;
import com.campusbazaar.service.CategoryService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 商品分类接口处理器：
 * - GET    /api/categories       公开查询全部分类
 * - POST   /api/categories       管理员新增分类
 * - PUT    /api/categories/{id}  管理员修改分类
 * - DELETE /api/categories/{id}  管理员删除分类
 */
public class CategoryHandler implements HttpHandler {
    private final CategoryService categoryService;
    private final AuthService authService;

    public CategoryHandler(CategoryService categoryService, AuthService authService) {
        this.categoryService = categoryService;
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
            if ("/api/categories".equals(path)) {
                if ("GET".equals(method)) {
                    List<Category> categories = categoryService.listAll();
                    HttpUtil.sendSuccess(exchange, "获取分类列表成功", categories);
                } else if ("POST".equals(method)) {
                    authService.requireAdmin(exchange);
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                    Category created = categoryService.createCategory(body);
                    HttpUtil.sendSuccess(exchange, 201, "新增分类成功", created);
                } else {
                    HttpUtil.sendError(exchange, 405, "不支持的请求方式: " + method);
                }
                return;
            }

            if (path.startsWith("/api/categories/")) {
                long categoryId = HttpUtil.extractIdFromPath(path, "/api/categories");
                if ("PUT".equals(method)) {
                    authService.requireAdmin(exchange);
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readRequestBody(exchange));
                    Category updated = categoryService.updateCategory(categoryId, body);
                    HttpUtil.sendSuccess(exchange, "更新分类成功", updated);
                } else if ("DELETE".equals(method)) {
                    authService.requireAdmin(exchange);
                    categoryService.deleteCategory(categoryId);
                    HttpUtil.sendSuccess(exchange, "删除分类成功", Map.of("id", categoryId));
                } else {
                    HttpUtil.sendError(exchange, 405, "不支持的请求方式: " + method);
                }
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
