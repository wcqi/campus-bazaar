package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.model.Category;
import com.campusbazaar.service.ProductService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;

/**
 * 商品分类接口处理器：GET /api/categories
 */
public class CategoryHandler implements HttpHandler {
    private final ProductService productService;

    public CategoryHandler(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handleCorsPreflight(exchange)) {
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtil.sendError(exchange, 405, "仅支持 GET 请求");
            return;
        }
        try {
            List<Category> categories = productService.listCategories();
            HttpUtil.sendSuccess(exchange, "获取分类列表成功", categories);
        } catch (ApiException e) {
            HttpUtil.sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.sendError(exchange, 500, "服务器内部错误: " + e.getMessage());
        }
    }
}
