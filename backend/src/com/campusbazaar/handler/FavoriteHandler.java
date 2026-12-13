package com.campusbazaar.handler;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.model.Product;
import com.campusbazaar.model.User;
import com.campusbazaar.service.AuthService;
import com.campusbazaar.service.FavoriteService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 商品收藏接口处理器：
 * - GET    /api/favorites              查看当前用户收藏的商品列表
 * - GET    /api/favorites/{productId}  检查当前用户是否已收藏某商品
 * - POST   /api/favorites/{productId}  收藏商品
 * - DELETE /api/favorites/{productId}  取消收藏商品
 */
public class FavoriteHandler implements HttpHandler {
    private final FavoriteService favoriteService;
    private final AuthService authService;

    public FavoriteHandler(FavoriteService favoriteService, AuthService authService) {
        this.favoriteService = favoriteService;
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

            if ("/api/favorites".equals(path)) {
                if (!"GET".equals(method)) {
                    HttpUtil.sendError(exchange, 405, "仅支持 GET 请求");
                    return;
                }
                List<Product> favorites = favoriteService.listMyFavorites(currentUser);
                HttpUtil.sendSuccess(exchange, "获取我的收藏成功", favorites);
                return;
            }

            if (path.startsWith("/api/favorites/")) {
                long productId = HttpUtil.extractIdFromPath(path, "/api/favorites");
                if ("GET".equals(method)) {
                    Map<String, Object> data = favoriteService.checkFavorited(currentUser, productId);
                    HttpUtil.sendSuccess(exchange, "查询收藏状态成功", data);
                } else if ("POST".equals(method)) {
                    Map<String, Object> data = favoriteService.addFavorite(currentUser, productId);
                    HttpUtil.sendSuccess(exchange, "收藏成功", data);
                } else if ("DELETE".equals(method)) {
                    Map<String, Object> data = favoriteService.removeFavorite(currentUser, productId);
                    HttpUtil.sendSuccess(exchange, "已取消收藏", data);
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
