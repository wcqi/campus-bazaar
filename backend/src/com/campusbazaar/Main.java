package com.campusbazaar;

import com.campusbazaar.handler.AdminHandler;
import com.campusbazaar.handler.AuthHandler;
import com.campusbazaar.handler.CategoryHandler;
import com.campusbazaar.handler.FavoriteHandler;
import com.campusbazaar.handler.HealthHandler;
import com.campusbazaar.handler.IntentHandler;
import com.campusbazaar.handler.ProductHandler;
import com.campusbazaar.handler.StaticFileHandler;
import com.campusbazaar.service.AuthService;
import com.campusbazaar.service.CategoryService;
import com.campusbazaar.service.FavoriteService;
import com.campusbazaar.service.ProductService;
import com.campusbazaar.service.PurchaseIntentService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;

/**
 * 拾物集市（CampusBazaar）后端服务启动入口。
 * 使用 Java 标准库自带的 HttpServer 对外提供 HTTP + JSON 接口。
 */
public class Main {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        AuthService authService = new AuthService();
        ProductService productService = new ProductService();
        CategoryService categoryService = new CategoryService();
        FavoriteService favoriteService = new FavoriteService();
        PurchaseIntentService intentService = new PurchaseIntentService();

        // 创建监听指定端口的 HttpServer，backlog=0 表示使用系统默认连接队列长度
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        // 注册各功能路由；注意 /api/products 会同时匹配 /api/products 和 /api/products/{id}
        server.createContext("/api/health", new HealthHandler());
        server.createContext("/api/auth", new AuthHandler(authService));
        server.createContext("/api/categories", new CategoryHandler(categoryService, authService));
        server.createContext("/api/products", new ProductHandler(productService, authService));
        server.createContext("/api/favorites", new FavoriteHandler(favoriteService, authService));
        server.createContext("/api/intents", new IntentHandler(intentService, authService));
        server.createContext("/api/admin", new AdminHandler(productService, authService));

        // 挂载原生前端静态页面，启动后端后可直接访问 http://localhost:port
        Path frontendDir = resolveFrontendDir();
        if (frontendDir != null) {
            server.createContext("/", new StaticFileHandler(frontendDir));
        }

        // 使用固定大小线程池并发处理请求，避免单线程阻塞
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("====================================================");
        System.out.println("  拾物集市（CampusBazaar）服务已启动！");
        System.out.println("  网页首页: http://localhost:" + port + "/");
        System.out.println("  健康检查: http://localhost:" + port + "/api/health");
        System.out.println("  商品分类: http://localhost:" + port + "/api/categories");
        System.out.println("  商品列表: http://localhost:" + port + "/api/products");
        System.out.println("  按 Ctrl + C 可停止服务");
        System.out.println("====================================================");
    }

    private static Path resolveFrontendDir() {
        Path direct = Path.of("frontend");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = Path.of("..", "frontend");
        if (Files.isDirectory(parent)) {
            return parent;
        }
        return null;
    }

    private static int resolvePort() {
        String rawPort = System.getenv("SERVER_PORT");
        if (rawPort == null || rawPort.isBlank()) {
            return DEFAULT_PORT;
        }
        try {
            int port = Integer.parseInt(rawPort.trim());
            return (port > 0 && port <= 65535) ? port : DEFAULT_PORT;
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }
}
